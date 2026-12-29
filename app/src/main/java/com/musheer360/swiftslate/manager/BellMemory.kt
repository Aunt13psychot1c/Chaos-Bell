package com.musheer360.swiftslate.manager

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Bell's small memory, used only by the answer-mode commands (?talk, ?huh, ?search):
 *
 *  - **Soul**: who Bell is and how she acts, in the user's own words (also read by Ping).
 *  - **About me**: a few lines the user writes once (name, how they talk, what they are
 *    into), sent along so the AI always knows who it is talking to.
 *  - **Short-term memory**: the last few answer-mode exchanges, so a follow-up such as
 *    "and what about tomorrow?" makes sense. Each one fades after [MEMORY_TTL_MS].
 *  - **Heart**: the long-term memory. Short facts Bell chose to keep for good during an
 *    attention Ping (see [nextTurnIsPing]), or that the user added. The user can delete any.
 *
 * Stored in its own preferences file, on the phone only.
 */
class BellMemory(private val prefs: SharedPreferences, private val clock: () -> Long = System::currentTimeMillis) {

    constructor(context: Context) : this(context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE))

    companion object {
        const val PREFS_NAME = "bell_memory"
        private const val KEY_ABOUT_ME = "about_me"
        private const val KEY_SOUL = "soul"
        private const val KEY_HISTORY = "history"
        private const val KEY_HEART = "heart"
        private const val KEY_PING_EVERY = "attention_every"
        private const val KEY_TURNS = "turns"
        private const val KEY_SOUL_ACTIVE = "soul_active"
        private const val KEY_SOUL_DIAL = "soul_dial"
        private const val KEY_SOUL_NAME = "soul_custom_name"
        private const val KEY_KNOB_PREFIX = "soul_knob_"
        private const val KEY_SHELF = "soul_shelf"
        private const val KEY_SWAP_LOG = "soul_swap_log"
        private const val KEY_SCANNER = "soul_scanner"
        private const val KEY_LAST_WHO = "soul_last_who"
        private const val KEY_LAST_NAME = "soul_last_name"
        /** Swaps kept in the log the souls can see, and how many of them go to the AI. */
        const val MAX_SWAP_LOG = 30
        const val SWAPS_SHOWN_TO_AI = 8
        /** Lines kept in the scanner, the log only the user sees. */
        const val MAX_SCANNER = 200

        /** "Dec 29, 4:37 AM", in the phone's own time zone. */
        fun stamp(time: Long): String = SimpleDateFormat("MMM d, h:mm a", Locale.US).format(Date(time))
        /** How many of the user's own souls can sit on the shelf at once. */
        const val MAX_SHELF = 5
        const val MAX_SOUL_NAME_CHARS = 30

        const val MAX_ABOUT_ME_CHARS = 5_000
        // Room for big hand-written personas (Frog needed three squashes to fit 4,000).
        const val MAX_SOUL_CHARS = 12_000
        // Enough back-and-forth to hold a real conversation, even with long, ranty souls.
        const val MAX_EXCHANGES = 10
        const val MAX_TEXT_CHARS = 1_500
        // A day, so a chat survives wandering off to another app (or another AI) and back.
        const val MEMORY_TTL_MS = 24 * 60 * 60 * 1000L
        const val MAX_KEEPSAKES = 60
        const val MAX_KEEPSAKE_CHARS = 200
        const val DEFAULT_PING_EVERY = 3
    }

    /** One thing Bell keeps in her heart. [time] doubles as its id. */
    data class Keepsake(val time: Long, val text: String)

    var aboutMe: String
        get() = try { prefs.getString(KEY_ABOUT_ME, "") ?: "" } catch (_: Exception) { "" }
        set(value) { prefs.edit().putString(KEY_ABOUT_ME, value.take(MAX_ABOUT_ME_CHARS)).apply() }

    /** Who Bell is and how she acts, in the user's own words. Leads every answer-mode prompt. */
    var soul: String
        get() = try { prefs.getString(KEY_SOUL, "") ?: "" } catch (_: Exception) { "" }
        set(value) { prefs.edit().putString(KEY_SOUL, value.take(MAX_SOUL_CHARS)).apply() }

    /** Which soul is talking (a ready-made id or [SoulLibrary.CUSTOM_ID]); null until picked. */
    var activeSoul: String?
        get() = try { prefs.getString(KEY_SOUL_ACTIVE, null)?.takeIf { it.isNotBlank() } } catch (_: Exception) { null }
        set(value) { prefs.edit().putString(KEY_SOUL_ACTIVE, value?.trim()?.lowercase()).apply() }

    /** The ready-made souls' attitude dial: low, middle or high. */
    var soulDial: String
        get() = try { prefs.getString(KEY_SOUL_DIAL, null)?.let(SoulLibrary::normalizeLevel) ?: "middle" } catch (_: Exception) { "middle" }
        set(value) { prefs.edit().putString(KEY_SOUL_DIAL, SoulLibrary.normalizeLevel(value) ?: "middle").apply() }

    /** What the user calls their own soul (blank means "My Soul"). */
    var customSoulName: String
        get() = try { prefs.getString(KEY_SOUL_NAME, "") ?: "" } catch (_: Exception) { "" }
        set(value) { prefs.edit().putString(KEY_SOUL_NAME, value.take(MAX_SOUL_NAME_CHARS)).apply() }

    /** One of My Soul's knobs (emoji, serious, chaos): low, middle, high, or null if untouched. */
    fun knob(id: String): String? =
        try { prefs.getString(KEY_KNOB_PREFIX + id, null)?.let(SoulLibrary::normalizeLevel) } catch (_: Exception) { null }

    /** Sets a knob; null switches it back off. */
    fun setKnob(id: String, level: String?) {
        val clean = level?.let(SoulLibrary::normalizeLevel)
        if (clean == null) prefs.edit().remove(KEY_KNOB_PREFIX + id).apply()
        else prefs.edit().putString(KEY_KNOB_PREFIX + id, clean).apply()
    }

    /** One of the user's own souls, saved on the shelf: name, words and knob levels. */
    data class SavedSoul(val name: String, val text: String, val knobs: Map<String, String>)

    /** What happened when saving to the shelf. */
    enum class ShelfResult { ADDED, UPDATED, FULL, EMPTY }

    /** The user's saved souls, in the order they were first saved. */
    fun shelf(): List<SavedSoul> {
        val raw = try { prefs.getString(KEY_SHELF, "[]") ?: "[]" } catch (_: Exception) { "[]" }
        return parseShelf(try { JSONArray(raw) } catch (_: Exception) { JSONArray() })
    }

    private fun parseShelf(arr: JSONArray): List<SavedSoul> = (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val name = o.optString("name").trim().take(MAX_SOUL_NAME_CHARS)
        if (name.isEmpty()) return@mapNotNull null
        val k = o.optJSONObject("knobs")
        val knobs = SoulLibrary.KNOBS.mapNotNull { id ->
            k?.optString(id)?.let(SoulLibrary::normalizeLevel)?.let { id to it }
        }.toMap()
        SavedSoul(name, o.optString("text").take(MAX_SOUL_CHARS), knobs)
    }.distinctBy { it.name.lowercase() }.take(MAX_SHELF)

    private fun shelfJson(shelf: List<SavedSoul>): JSONArray {
        val arr = JSONArray()
        shelf.forEach { soul ->
            val knobs = JSONObject()
            soul.knobs.forEach { (id, level) -> knobs.put(id, level) }
            arr.put(JSONObject().put("name", soul.name).put("text", soul.text).put("knobs", knobs))
        }
        return arr
    }

    private fun saveShelf(shelf: List<SavedSoul>) =
        prefs.edit().putString(KEY_SHELF, shelfJson(shelf).toString()).apply()

    /** The soul in the My Soul box right now, as it would sit on the shelf. */
    private fun currentCustom(): SavedSoul = SavedSoul(
        customSoulName.trim().ifEmpty { SoulLibrary.DEFAULT_CUSTOM_NAME },
        soul,
        SoulLibrary.KNOBS.mapNotNull { id -> knob(id)?.let { id to it } }.toMap()
    )

    private fun SavedSoul.isBlank() = text.isBlank() && knobs.isEmpty()

    /**
     * Puts the My Soul box on the shelf. Same name (any case) updates that spot; a new name
     * takes a free spot, or comes back [ShelfResult.FULL] when all [MAX_SHELF] are taken.
     */
    @Synchronized fun saveToShelf(): ShelfResult {
        val current = currentCustom()
        if (current.isBlank()) return ShelfResult.EMPTY
        val shelf = shelf()
        val at = shelf.indexOfFirst { it.name.equals(current.name, ignoreCase = true) }
        return when {
            at >= 0 -> { saveShelf(shelf.toMutableList().also { it[at] = current }); ShelfResult.UPDATED }
            shelf.size >= MAX_SHELF -> ShelfResult.FULL
            else -> { saveShelf(shelf + current); ShelfResult.ADDED }
        }
    }

    /** The saved soul with this name (any case, spaces ignored), or null. */
    fun findOnShelf(name: String): SavedSoul? {
        val want = name.lowercase().replace(Regex("\\s+"), "")
        if (want.isEmpty()) return null
        return shelf().firstOrNull { it.name.lowercase().replace(Regex("\\s+"), "") == want }
    }

    /**
     * Puts a saved soul in the My Soul box and switches to it. Whatever was in the box is
     * tucked onto the shelf first so it's never lost. Returns false, changing nothing, when
     * the box holds an unsaved soul and the shelf has no room for it.
     */
    @Synchronized fun loadFromShelf(name: String): Boolean {
        if (findOnShelf(name) == null) return false
        // Tuck the box away first (same name just updates its spot, keeping fresh edits).
        if (!currentCustom().isBlank() && saveToShelf() == ShelfResult.FULL) return false
        val pick = findOnShelf(name) ?: return false
        soul = pick.text
        customSoulName = pick.name
        SoulLibrary.KNOBS.forEach { id -> setKnob(id, pick.knobs[id]) }
        activeSoul = SoulLibrary.CUSTOM_ID
        return true
    }

    /**
     * Saves the My Soul box to the shelf, then empties it for a fresh soul. Returns false,
     * changing nothing, when the box holds an unsaved soul and the shelf is full.
     */
    @Synchronized fun startNewSoul(): Boolean {
        if (!currentCustom().isBlank() && saveToShelf() == ShelfResult.FULL) return false
        soul = ""
        customSoulName = ""
        SoulLibrary.KNOBS.forEach { id -> setKnob(id, null) }
        activeSoul = SoulLibrary.CUSTOM_ID
        return true
    }

    /** Takes a soul off the shelf. The My Soul box is left as it is. */
    @Synchronized fun removeFromShelf(name: String) =
        saveShelf(shelf().filterNot { it.name.equals(name, ignoreCase = true) })

    /** One line in the swap log or the scanner. */
    data class LogEntry(val time: Long, val text: String)

    /** Who is on, as a key that changes whenever the soul does (saved souls count by name). */
    private fun whoKey(): String {
        val active = activeSoul.orEmpty()
        val custom = active == SoulLibrary.CUSTOM_ID || (active.isEmpty() && soul.isNotBlank())
        return if (custom) "custom:" + customSoulName.trim().lowercase() else active
    }

    private fun readLog(key: String): List<LogEntry> {
        val raw = try { prefs.getString(key, "[]") ?: "[]" } catch (_: Exception) { "[]" }
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            o.optString("x").takeIf { it.isNotBlank() }?.let { LogEntry(o.optLong("t"), it) }
        }
    }

    private fun appendLog(key: String, text: String, max: Int) {
        val arr = JSONArray()
        (readLog(key) + LogEntry(clock(), text)).takeLast(max).forEach { arr.put(JSONObject().put("t", it.time).put("x", it.text)) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    /**
     * Writes a swap down if the soul changed since the last check. [how] says what did it
     * (typed ?soul, a tap, a backup); a change first noticed at reply time means nothing the
     * app knows about did it, which is exactly the one worth looking into. The very first
     * check only starts the record. Returns whether a swap was written.
     */
    @Synchronized fun noteSwap(nowName: String, how: String): Boolean {
        val key = whoKey()
        val lastKey = try { prefs.getString(KEY_LAST_WHO, null) } catch (_: Exception) { null }
        val lastName = try { prefs.getString(KEY_LAST_NAME, null) } catch (_: Exception) { null }
        prefs.edit().putString(KEY_LAST_WHO, key).putString(KEY_LAST_NAME, nowName).apply()
        if (lastKey == null || lastKey == key) return false
        val line = "${lastName ?: "?"} → $nowName ($how)"
        appendLog(KEY_SWAP_LOG, line, MAX_SWAP_LOG)
        appendLog(KEY_SCANNER, "SWAP: $line", MAX_SCANNER)
        return true
    }

    /** Catches the record up without writing a swap (renaming My Soul isn't a swap). */
    @Synchronized fun syncSwap(nowName: String) {
        prefs.edit().putString(KEY_LAST_WHO, whoKey()).putString(KEY_LAST_NAME, nowName).apply()
    }

    /** The log the souls can see: every swap, oldest first. */
    fun swapLog(): List<LogEntry> = readLog(KEY_SWAP_LOG)

    /** The scanner: only the user sees it. The AI never reads it. */
    fun scanner(): List<LogEntry> = readLog(KEY_SCANNER)

    @Synchronized fun scan(text: String) = appendLog(KEY_SCANNER, text.replace(Regex("\\s+"), " ").trim(), MAX_SCANNER)

    private data class Exchange(val time: Long, val asked: String, val answered: String, val who: String = "")

    private fun loadHistory(): List<Exchange> {
        val raw = try { prefs.getString(KEY_HISTORY, "[]") ?: "[]" } catch (_: Exception) { "[]" }
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        val now = clock()
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            Exchange(o.optLong("t"), o.optString("q"), o.optString("a"), o.optString("who"))
        }.filter { now - it.time < MEMORY_TTL_MS }
    }

    private fun saveHistory(history: List<Exchange>) {
        val arr = JSONArray()
        history.forEach { arr.put(JSONObject().put("t", it.time).put("q", it.asked).put("a", it.answered).put("who", it.who)) }
        prefs.edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    /** Remembers one answer-mode exchange, keeping only the newest few. */
    @Synchronized fun remember(asked: String, answered: String, who: String = "") {
        val history = loadHistory() + Exchange(clock(), asked.take(MAX_TEXT_CHARS), answered.take(MAX_TEXT_CHARS), who)
        saveHistory(history.takeLast(MAX_EXCHANGES))
    }

    /** Everything in Bell's heart, oldest first. */
    fun heart(): List<Keepsake> {
        val raw = try { prefs.getString(KEY_HEART, "[]") ?: "[]" } catch (_: Exception) { "[]" }
        val arr = try { JSONArray(raw) } catch (_: Exception) { JSONArray() }
        return (0 until arr.length()).mapNotNull { i ->
            val o = arr.optJSONObject(i) ?: return@mapNotNull null
            o.optString("x").takeIf { it.isNotBlank() }?.let { Keepsake(o.optLong("t"), it) }
        }
    }

    private fun saveHeart(heart: List<Keepsake>) {
        val arr = JSONArray()
        heart.forEach { arr.put(JSONObject().put("t", it.time).put("x", it.text)) }
        prefs.edit().putString(KEY_HEART, arr.toString()).apply()
    }

    /**
     * Keeps [text] for good, unless it's blank or already there (ignoring case). When the heart
     * is full the oldest keepsake makes room. Returns whether anything was added.
     */
    @Synchronized fun keep(text: String): Boolean {
        val clean = text.trim().replace(Regex("\\s+"), " ").take(MAX_KEEPSAKE_CHARS)
        if (clean.isEmpty()) return false
        val heart = heart()
        if (heart.any { it.text.equals(clean, ignoreCase = true) }) return false
        // Distinct times even when several arrive in one reply, so each can be deleted on its own.
        val time = maxOf(clock(), (heart.maxOfOrNull { it.time } ?: 0L) + 1)
        saveHeart((heart + Keepsake(time, clean)).takeLast(MAX_KEEPSAKES))
        return true
    }

    @Synchronized fun forget(time: Long) = saveHeart(heart().filter { it.time != time })

    fun forgetHeart() = prefs.edit().remove(KEY_HEART).apply()

    /** How many conversation messages between attention Pings; 0 switches them off. */
    var pingEvery: Int
        get() = try { prefs.getInt(KEY_PING_EVERY, DEFAULT_PING_EVERY).coerceIn(0, 20) } catch (_: Exception) { DEFAULT_PING_EVERY }
        set(value) { prefs.edit().putInt(KEY_PING_EVERY, value.coerceIn(0, 20)).apply() }

    /**
     * Counts one conversation message and says whether this one gets an attention Ping: every
     * [pingEvery]th message Bell stops to check she's really listening and decides what to keep.
     */
    @Synchronized fun nextTurnIsPing(): Boolean {
        val every = pingEvery
        if (every <= 0) return false
        val turn = (try { prefs.getInt(KEY_TURNS, 0) } catch (_: Exception) { 0 }) + 1
        prefs.edit().putInt(KEY_TURNS, turn % every).apply()
        return turn % every == 0
    }

    /** Forgets the short-term conversation (About me stays). */
    fun forgetConversation() = prefs.edit().remove(KEY_HISTORY).apply()

    /**
     * The memory, written out for the AI to read before the command's own instruction, or
     * empty when there is nothing to remember yet.
     *
     * @param soulText the active soul from [SoulLibrary]; null falls back to the written Soul.
     * @param speaker the name the past replies are labelled with, so Jake doesn't think he's Bell.
     */
    fun contextBlock(includeSoul: Boolean = true, soulText: String? = null, speaker: String = "Bell"): String {
        val sb = StringBuilder()
        val soulTextClean = if (includeSoul) (soulText ?: soul).trim() else ""
        if (soulTextClean.isNotEmpty()) sb.append("Who you are (your soul):\n").append(soulTextClean).append("\n\n")
        val about = aboutMe.trim()
        if (about.isNotEmpty()) sb.append("About the user:\n").append(about).append("\n\n")
        val heart = heart()
        if (heart.isNotEmpty()) {
            sb.append("What you keep in your heart about the user (things you chose to remember):\n")
            heart.forEach { sb.append("- ").append(it.text).append('\n') }
            sb.append('\n')
        }
        val swaps = swapLog().takeLast(SWAPS_SHOWN_TO_AI)
        if (swaps.isNotEmpty()) {
            sb.append("Soul swap log. The app writes down every time the soul changes, and the user can see this list:\n")
            swaps.forEach { sb.append("- ").append(stamp(it.time)).append(": ").append(it.text).append('\n') }
            sb.append('\n')
        }
        val history = loadHistory()
        if (history.isNotEmpty()) {
            sb.append("Recent conversation with the user, oldest first. Use it only if the new text follows on from it. The user switches between souls and you all share this chat. Each reply is signed by the soul who said it. Only replies signed $speaker are yours. If asked how you know something and it is not written here, say you don't know:\n")
            history.forEach { sb.append("User: ").append(it.asked).append('\n').append(it.who.ifEmpty { speaker }).append(": ").append(it.answered).append('\n') }
            sb.append('\n')
        }
        return sb.toString()
    }

    /** Memory for the backup file. */
    fun export(): JSONObject = JSONObject()
        .put("about_me", aboutMe)
        .put("soul", soul)
        .put("souls", JSONObject()
            .put("active", activeSoul ?: JSONObject.NULL)
            .put("dial", soulDial)
            .put("name", customSoulName)
            .put("knobs", JSONObject().apply { SoulLibrary.KNOBS.forEach { id -> knob(id)?.let { put(id, it) } } })
            .put("shelf", shelfJson(shelf())))
        .put("heart", JSONArray(try { prefs.getString(KEY_HEART, "[]") ?: "[]" } catch (_: Exception) { "[]" }))
        .put("history", JSONArray(try { prefs.getString(KEY_HISTORY, "[]") ?: "[]" } catch (_: Exception) { "[]" }))

    /** Restores memory from a backup file; expired conversation simply fades as usual. */
    fun import(json: JSONObject) {
        aboutMe = json.optString("about_me", "")
        // Older backups have no soul or heart; leave the current ones alone rather than wiping them.
        if (json.has("soul")) soul = json.optString("soul", "")
        json.optJSONObject("souls")?.let { s ->
            activeSoul = if (s.isNull("active")) null else s.optString("active").ifBlank { null }
            soulDial = s.optString("dial", "middle")
            customSoulName = s.optString("name", "")
            val knobs = s.optJSONObject("knobs")
            SoulLibrary.KNOBS.forEach { id -> setKnob(id, knobs?.optString(id)?.ifBlank { null }) }
            // Older backups have no shelf; keep the current one rather than emptying it.
            s.optJSONArray("shelf")?.let { saveShelf(parseShelf(it)) }
        }
        json.optJSONArray("heart")?.let { prefs.edit().putString(KEY_HEART, it.toString()).apply() }
        val history = json.optJSONArray("history") ?: JSONArray()
        prefs.edit().putString(KEY_HISTORY, history.toString()).apply()
    }
}

/**
 * The backup file. Older backups are a bare array of commands; Bell's backups wrap that in an
 * object so her memory can travel in the same file. Both are read back.
 */
object BellBackup {
    fun build(commandsJson: String, memory: JSONObject): String = JSONObject()
        .put("bell_backup", 1)
        .put("commands", JSONArray(commandsJson))
        .put("memory", memory)
        .toString(2)

    /** Splits a backup into its commands array (as text) and memory, if any. */
    fun parse(text: String): Pair<String, JSONObject?> {
        val trimmed = text.trimStart()
        if (!trimmed.startsWith("{")) return trimmed to null
        val obj = JSONObject(trimmed)
        return (obj.optJSONArray("commands") ?: JSONArray()).toString() to obj.optJSONObject("memory")
    }
}
