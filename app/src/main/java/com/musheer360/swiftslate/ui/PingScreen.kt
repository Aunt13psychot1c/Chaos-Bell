package com.musheer360.swiftslate.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.musheer360.swiftslate.manager.BellMemory
import com.musheer360.swiftslate.manager.SoulLibrary
import com.musheer360.swiftslate.ping.PingScheduler
import com.musheer360.swiftslate.ping.PingStore
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val INTERVALS = listOf(15, 30, 60, 120, 240)
/** Attention Ping choices: every Nth conversation message, 0 = off. */
private val PING_EVERY = listOf(0, 1, 2, 3, 5, 10)

/**
 * Bell's brain: her Soul (who she is), Ping (her own check-ins) and the reminders she's set.
 * Opens full screen from Settings. Everything saves as you go.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PingScreen(onClose: () -> Unit) {
    val context = LocalContext.current
    val memory = remember { BellMemory(context) }
    val store = remember { PingStore(context) }

    var soul by remember { mutableStateOf(memory.soul) }
    val souls = remember { SoulLibrary.load(context) }
    var activeSoul by remember { mutableStateOf(souls.activeId(memory)) }
    var dial by remember { mutableStateOf<String?>(memory.soulDial) }
    var customName by remember { mutableStateOf(memory.customSoulName) }
    var knobs by remember { mutableStateOf(SoulLibrary.KNOBS.associateWith { memory.knob(it) }) }
    var shelf by remember { mutableStateOf(memory.shelf()) }
    var shelfMessage by remember { mutableStateOf<String?>(null) }
    var confirmRemove by remember { mutableStateOf<String?>(null) }
    // The vault starts closed, unless a vault soul is the one talking.
    var vaultOpen by remember { mutableStateOf(souls.find(activeSoul)?.vault == true) }
    var enabled by remember { mutableStateOf(store.enabled) }
    var intervalIndex by remember { mutableIntStateOf(INTERVALS.indexOfFirst { it >= store.intervalMinutes }.coerceAtLeast(0)) }
    var startHour by remember { mutableFloatStateOf(store.startHour.toFloat()) }
    var endHour by remember { mutableFloatStateOf(store.endHour.toFloat()) }
    var prompt by remember { mutableStateOf(store.prompt) }
    var refresh by remember { mutableIntStateOf(0) }
    var pingEveryIndex by remember { mutableIntStateOf(PING_EVERY.indexOf(memory.pingEvery).takeIf { it >= 0 } ?: 3) }
    var newKeepsake by remember { mutableStateOf("") }
    var confirmForgetAll by remember { mutableStateOf(false) }
    val heart = remember(refresh) { memory.heart().reversed() }
    val log = remember(refresh) { store.log().reversed() }
    val reminders = remember(refresh) { store.reminders() }
    val swaps = remember(refresh) { memory.swapLog().reversed() }
    val scanner = remember(refresh) { memory.scanner().reversed().take(60) }
    fun noted(how: String) = memory.noteSwap(souls.displayName(memory), how)

    // The activity log fills in from the background, so keep it fresh while this is open.
    LaunchedEffect(Unit) { while (true) { delay(5_000); refresh++ } }
    // ?soul in another app can swap souls while this screen is open. Catch up, so the box never
    // shows one soul while another is on (and typing never writes the old one over the new one).
    LaunchedEffect(Unit) {
        while (true) {
            delay(500)
            val nowOn = souls.activeId(memory)
            if (nowOn != activeSoul || memory.customSoulName != customName || memory.soul != soul) {
                activeSoul = nowOn
                soul = memory.soul
                customName = memory.customSoulName
                knobs = SoulLibrary.KNOBS.associateWith { memory.knob(it) }
                dial = memory.soulDial
                shelf = memory.shelf()
            }
        }
    }

    Dialog(
        onDismissRequest = onClose,
        // decorFitsSystemWindows = false hands the keyboard's space to safeDrawingPadding, so
        // the box being typed in stays above the keyboard.
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("🧠 Soul & Ping", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onBackground)

                Section("💜 Soul") {
                    Hint("Who's talking. Pick one for your mood and swap any time. They read it before every answer, in chat, ?talk and Ping. Quick swap from any app: type a name and ?soul, like jake ?soul.")
                    souls.regular.forEach { s ->
                        SoulOption("${s.emoji} ${s.name}", s.tagline, activeSoul == s.id) {
                            activeSoul = s.id; memory.activeSoul = s.id; noted("tapped in Soul & Ping")
                        }
                    }
                    SoulOption(
                        "${SoulLibrary.CUSTOM_EMOJI} ${customName.trim().ifEmpty { SoulLibrary.DEFAULT_CUSTOM_NAME }}",
                        "Write your own, or just set the knobs",
                        activeSoul == SoulLibrary.CUSTOM_ID
                    ) { activeSoul = SoulLibrary.CUSTOM_ID; memory.activeSoul = SoulLibrary.CUSTOM_ID; noted("tapped in Soul & Ping") }

                    // 📚 The shelf: up to five of the user's own souls, tap one to put it on.
                    if (shelf.isNotEmpty()) {
                        Text("📚 My Souls shelf (${shelf.size}/${BellMemory.MAX_SHELF})", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        shelf.forEach { saved ->
                            val on = activeSoul == SoulLibrary.CUSTOM_ID && customName.trim().equals(saved.name, ignoreCase = true)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.weight(1f)) {
                                    SoulOption("📗 ${saved.name}", if (on) "On now" else "Tap to swap in", on) {
                                        confirmRemove = null
                                        if (memory.loadFromShelf(saved.name)) {
                                            soul = memory.soul
                                            customName = memory.customSoulName
                                            knobs = SoulLibrary.KNOBS.associateWith { memory.knob(it) }
                                            activeSoul = SoulLibrary.CUSTOM_ID
                                            noted("tapped on the shelf")
                                            shelfMessage = null
                                        } else {
                                            shelfMessage = "Shelf's full. Your soul in the box isn't saved yet, so delete one first to keep it safe."
                                        }
                                        shelf = memory.shelf()
                                    }
                                }
                                TextButton(onClick = {
                                    if (confirmRemove == saved.name) {
                                        memory.removeFromShelf(saved.name)
                                        shelf = memory.shelf()
                                        confirmRemove = null
                                    } else confirmRemove = saved.name
                                }) { Text(if (confirmRemove == saved.name) "Sure? 🗑️" else "🗑️") }
                            }
                        }
                        Hint("Quick swap from any app works for these too: frog ?soul")
                    }

                    // The Chaos Vault: closed until someone breaks the glass (or a vault soul is already on).
                    if (souls.vault.isNotEmpty()) {
                        if (!vaultOpen) {
                            OutlinedButton(onClick = { vaultOpen = true }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text("🚨 CHAOS VAULT · 🔨 BREAK GLASS", fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                    Text("Do not break glass. Only use in cases of extreme boredom.", fontSize = 13.sp)
                                }
                            }
                        } else {
                            Text("🚨 Chaos Vault", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Hint("Not responsible for loud outbursts of laughter that wake everyone up at 3 am. Why are you up at 3 am?")
                            souls.vault.forEach { s ->
                                SoulOption("${s.emoji} ${s.name}", s.tagline, activeSoul == s.id) {
                                    activeSoul = s.id; memory.activeSoul = s.id; noted("tapped in the Chaos Vault")
                                }
                            }
                        }
                    }

                    val preset = souls.find(activeSoul)
                    if (preset != null) {
                        if (preset.intro.isNotBlank()) Hint("\"${preset.intro}\"")
                        Text("🎚️ Dial", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        LevelRow(listOf("Low", "Middle", "High"), dial) { picked ->
                            val level = picked ?: "middle"
                            dial = level; memory.soulDial = level
                        }
                        Hint("Turns their attitude down or up. Middle is how they were written.")
                    } else {
                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it.take(BellMemory.MAX_SOUL_NAME_CHARS); memory.customSoulName = customName; memory.syncSwap(souls.displayName(memory)) },
                            label = { Text("Name") },
                            placeholder = { Text(SoulLibrary.DEFAULT_CUSTOM_NAME) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = soul,
                            onValueChange = { soul = it.take(BellMemory.MAX_SOUL_CHARS); memory.soul = soul },
                            placeholder = { Text("Example: You're sassy, Southern and kind. You use glitter emoji. You never lecture. (Or leave this empty and just use the knobs.)") },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 160.dp)
                        )
                        Hint("${soul.length}/${BellMemory.MAX_SOUL_CHARS}")
                        SoulLibrary.KNOBS.forEach { id ->
                            val k = souls.knobs[id] ?: return@forEach
                            Text("🎛️ ${k.label}", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            LevelRow(listOf(k.lowLabel, "Middle", k.highLabel), knobs[id], allowOff = true) { picked ->
                                knobs = knobs + (id to picked); memory.setKnob(id, picked)
                            }
                        }
                        Hint("Tap a lit knob again to switch it off. Off knobs leave your words exactly as written.")
                        OutlinedButton(onClick = {
                            shelfMessage = when (memory.saveToShelf()) {
                                BellMemory.ShelfResult.ADDED -> "💾 Saved to your shelf."
                                BellMemory.ShelfResult.UPDATED -> "💾 Updated on your shelf."
                                BellMemory.ShelfResult.FULL -> "Shelf's full (${BellMemory.MAX_SHELF}). Delete one to make room."
                                BellMemory.ShelfResult.EMPTY -> "Write something or set a knob first."
                            }
                            shelf = memory.shelf()
                        }, modifier = Modifier.fillMaxWidth()) { Text("💾 Save to shelf") }
                        OutlinedButton(onClick = {
                            if (memory.startNewSoul()) {
                                soul = ""
                                customName = ""
                                knobs = SoulLibrary.KNOBS.associateWith { null }
                                noted("Start a new soul")
                                shelfMessage = "✨ Fresh box. Your last one is safe on the shelf."
                            } else {
                                shelfMessage = "Shelf's full (${BellMemory.MAX_SHELF}). Delete one first so this soul isn't lost."
                            }
                            shelf = memory.shelf()
                        }, modifier = Modifier.fillMaxWidth()) { Text("✨ Start a new soul") }
                        Hint("Save keeps this soul on your shelf (same name updates it). Start a new soul saves this one first, then gives you an empty box.")
                    }
                    shelfMessage?.let { Hint(it) }
                }

                Section("📒 Swap log") {
                    Hint("Every time the soul changes: who, when and how. The souls can see this one, so they know we're keeping track.")
                    if (swaps.isEmpty()) Hint("No swaps yet.")
                    swaps.forEach { e ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(BellMemory.stamp(e.time), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(e.text, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                Section("🔍 Scanner") {
                    Hint("Only you see this. The AI never reads it. Who was really on for every reply, plus every swap. If something feels off, look here. \"noticed at reply time\" means nobody swapped on purpose.")
                    if (scanner.isEmpty()) Hint("Nothing yet.")
                    scanner.forEach { e ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text(BellMemory.stamp(e.time), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(e.text, fontSize = 14.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }

                Section("💗 Heart") {
                    Hint("Bell's long-term memory: the things she chose to keep about you for good. Every few messages in a conversation she stops for an attention Ping. She checks she's really listening, then decides if anything is worth keeping.")
                    val every = PING_EVERY[pingEveryIndex]
                    Text(
                        when (every) {
                            0 -> "Attention Ping: off"
                            1 -> "Attention Ping: every message"
                            else -> "Attention Ping: every $every messages"
                        },
                        fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = pingEveryIndex.toFloat(),
                        onValueChange = { pingEveryIndex = it.toInt() },
                        onValueChangeFinished = { memory.pingEvery = PING_EVERY[pingEveryIndex] },
                        valueRange = 0f..(PING_EVERY.size - 1).toFloat(),
                        steps = PING_EVERY.size - 2
                    )
                    if (heart.isEmpty()) Hint("Nothing kept yet. Chat with her and she'll start remembering.")
                    heart.forEach { k ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(k.text, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                Text(time(k.time), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            TextButton(onClick = { memory.forget(k.time); refresh++ }) { Text("🗑️") }
                        }
                    }
                    OutlinedTextField(
                        value = newKeepsake,
                        onValueChange = { newKeepsake = it.take(com.musheer360.swiftslate.manager.BellMemory.MAX_KEEPSAKE_CHARS) },
                        label = { Text("Tell her something to keep") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { if (memory.keep(newKeepsake)) newKeepsake = ""; refresh++ }) { Text("💗 Keep it") }
                        if (heart.isNotEmpty()) {
                            TextButton(onClick = {
                                if (confirmForgetAll) { memory.forgetHeart(); confirmForgetAll = false; refresh++ }
                                else confirmForgetAll = true
                            }) { Text(if (confirmForgetAll) "Tap again to forget everything" else "Forget all") }
                        }
                    }
                }

                Section("🔔 Check-ins") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Bell checks in by herself", fontSize = 17.sp, color = MaterialTheme.colorScheme.onSurface)
                            Hint("She looks over her soul, what she knows about you and your reminders, then either stays quiet or sends you a message.")
                        }
                        Switch(checked = enabled, onCheckedChange = {
                            enabled = it; store.enabled = it; PingScheduler.apply(context)
                        })
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Every ${label(INTERVALS[intervalIndex])}", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                    Slider(
                        value = intervalIndex.toFloat(),
                        onValueChange = { intervalIndex = it.toInt() },
                        onValueChangeFinished = { store.intervalMinutes = INTERVALS[intervalIndex]; PingScheduler.apply(context) },
                        valueRange = 0f..(INTERVALS.size - 1).toFloat(),
                        steps = INTERVALS.size - 2
                    )
                    Text("Active hours: ${hour(startHour.toInt())} to ${hour(endHour.toInt())}", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurface)
                    RangeSlider(
                        value = startHour..endHour,
                        onValueChange = { startHour = it.start; endHour = it.endInclusive },
                        onValueChangeFinished = { store.startHour = startHour.toInt(); store.endHour = endHour.toInt() },
                        valueRange = 0f..24f,
                        steps = 23
                    )
                    Hint("Each check-in uses your AI key once, like one ?talk. Android may run it a few minutes late to save battery.")
                    OutlinedTextField(
                        value = prompt,
                        onValueChange = { prompt = it.take(PingStore.MAX_PROMPT_CHARS); store.prompt = prompt },
                        label = { Text("What a check-in tells Bell") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 140.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { store.prompt = ""; prompt = store.prompt }) { Text("Reset to default") }
                    }
                    Button(
                        onClick = { PingScheduler.runNow(context); refresh++ },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                    ) { Text("🔔 Check in now (test it)") }
                }

                Section("📜 What check-ins did") {
                    if (log.isEmpty()) Hint("Nothing yet. Tap Check in now to try it.")
                    log.forEach { e ->
                        Column(Modifier.padding(vertical = 4.dp)) {
                            Text("${e.status.badge} ${time(e.time)}", fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                      
          color = if (e.status == PingStore.Status.FAIL) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(e.text, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                                                    }
                    }
                }

                Section("⏰ Reminders") {
                    Hint("Ask Bell in Chat or with ?talk, like \"remind me at 3pm to take my meds\". She'll pop up a notification then.")
                    if (reminders.isEmpty()) Hint("No reminders set.")
                    reminders.forEach { r ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.weight(1f)) {
                                Text(time(r.atMillis), fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
                                Text(r.text, fontSize = 15.sp, color = MaterialTheme.colorScheme.onSurface)
                            }
                            TextButton(onClick = { PingScheduler.cancelReminder(context, r.id); refresh++ }) { Text("🗑️") }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onClose,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)
                ) { Text("Close") }
            }
        }
    }
}
@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
            content()
        }
    }
}

/** One soul to pick: lit up when it's the one talking. */
@Composable
private fun SoulOption(title: String, tagline: String, selected: Boolean, onClick: () -> Unit) {
    val content: @Composable () -> Unit = {
        Column(Modifier.fillMaxWidth()) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            if (tagline.isNotBlank()) Text(tagline, fontSize = 13.sp)
        }
    }
    if (selected) Button(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
    else OutlinedButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) { content() }
}

/**
 * Low / middle / high as three buttons. [selected] is "low", "middle", "high" or null. With
 * [allowOff], tapping the lit one again hands back null (switched off).
 */
@Composable
private fun LevelRow(labels: List<String>, selected: String?, allowOff: Boolean = false, onPick: (String?) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        SoulLibrary.LEVELS.forEachIndexed { i, level ->
            val lit = selected == level
            val click = { onPick(if (lit && allowOff) null else level) }
            val pad = PaddingValues(horizontal = 4.dp, vertical = 8.dp)
            val text: @Composable () -> Unit = {
                Text(labels.getOrElse(i) { level }, fontSize = 13.sp, textAlign = TextAlign.Center, maxLines = 2)
            }
            if (lit) Button(onClick = click, contentPadding = pad, modifier = Modifier.weight(1f)) { text() }
            else OutlinedButton(onClick = click, contentPadding = pad, modifier = Modifier.weight(1f)) { text() }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(text, fontSize = 14.sp, lineHeight = 20.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

private fun label(minutes: Int) = when {
    minutes < 60 -> "$minutes minutes"
    minutes == 60 -> "hour"
    else -> "${minutes / 60} hours"
}

private fun hour(h: Int) = when (h) {
    0, 24 -> "midnight"
    12 -> "noon"
    in 1..11 -> "$h AM"
    else -> "${h - 12} PM"
}

private fun time(millis: Long) = SimpleDateFormat("EEE MMM d, h:mm a", Locale.US).format(Date(millis))
