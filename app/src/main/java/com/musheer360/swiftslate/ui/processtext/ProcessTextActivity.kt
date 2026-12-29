package com.musheer360.swiftslate.ui.processtext

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.musheer360.swiftslate.R
import com.musheer360.swiftslate.model.Command
import com.musheer360.swiftslate.ui.components.SlateCard
import com.musheer360.swiftslate.ui.components.SlateItemCard
import com.musheer360.swiftslate.ui.components.SlateToast
import com.musheer360.swiftslate.ui.components.SlateToastTokens
import com.musheer360.swiftslate.ui.theme.PaletteStore
import com.musheer360.swiftslate.ui.theme.SwiftSlateTheme
import kotlinx.coroutines.delay

/**
 * Handles ACTION_PROCESS_TEXT: the entry point Android offers in the text-selection popup.
 * A one-shot dialog activity — no overlay, no new permissions, gone as soon as it finishes.
 *
 * Owns everything Activity-scoped (clipboard, setResult/finish); the request policy lives in
 * [ProcessTextViewModel] and the pure modules behind it.
 */
class ProcessTextActivity : ComponentActivity() {

    companion object {
        /** Opens the popup straight into an empty chat with Bell (Settings, Help). */
        const val EXTRA_CHAT_MODE = "com.musheer360.swiftslate.CHAT_MODE"
        /** Optional background text Bell reads first, like the Help manual. */
        const val EXTRA_CHAT_BACKGROUND = "com.musheer360.swiftslate.CHAT_BACKGROUND"

        fun chatIntent(context: Context, background: String = ""): Intent =
            Intent(context, ProcessTextActivity::class.java)
                .putExtra(EXTRA_CHAT_MODE, true)
                .putExtra(EXTRA_CHAT_BACKGROUND, background)
    }

    private var resultDelivered = false

    /** The picture in a Share (ACTION_SEND, any image type) intent, or null for anything else. */
    @Suppress("DEPRECATION")
    private fun sharedImageUri(intent: Intent?): Uri? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("image/") != true) return null
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
        } else {
            intent.getParcelableExtra(Intent.EXTRA_STREAM)
        } ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Edge-to-edge on every Android version, not only 15+ where it is forced: otherwise the
        // window swallows the keyboard insets on older phones and the sheet can't lift above it.
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // PROCESS_TEXT activities are always launched fresh with their Intent, so the selection
        // itself never needs saving across process death.
        val parsed = ProcessTextInput.parseSelection(
            rawText = intent?.getCharSequenceExtra(Intent.EXTRA_PROCESS_TEXT),
            readOnlyExtra = intent?.extras
                ?.takeIf { it.containsKey(Intent.EXTRA_PROCESS_TEXT_READONLY) }
                ?.getBoolean(Intent.EXTRA_PROCESS_TEXT_READONLY)
        )
        val sharedImage = sharedImageUri(intent)
        val chatMode = intent?.getBooleanExtra(EXTRA_CHAT_MODE, false) == true || sharedImage != null
        val selection = if (sharedImage != null) {
            // Shared from the gallery or another app's Share button: straight into a chat.
            Selection(text = "", readOnly = true, chatMode = true, sharedImage = sharedImage)
        } else if (chatMode) {
            Selection(
                text = intent?.getStringExtra(EXTRA_CHAT_BACKGROUND).orEmpty(),
                readOnly = true,
                chatMode = true
            )
        } else {
            parsed.getOrNull()
        }
        // Rendered in the sheet rather than as a toast: the app draws all of its own transient
        // UI, and an unusable selection is worth an explicit dismiss rather than a message that
        // disappears on its own.
        val rejectionMessage = if (selection == null) {
            getString(R.string.process_text_no_selection)
        } else {
            null
        }

        PaletteStore.load(getSharedPreferences("settings", MODE_PRIVATE))
        setContent {
            SwiftSlateTheme {
                ProcessTextRoot(
                    selection = selection,
                    rejectionMessage = rejectionMessage,
                    factory = { app, sel -> viewModelFactory { initializer { ProcessTextViewModel(app, sel) } } },
                    application = application,
                    onInsert = { original, text -> replaceAndFinish(original, text) },
                    onCopy = { text -> copyToClipboard(text) },
                    onFinish = { finish() }
                )
            }
        }
    }

    /**
     * Hands the result back for the host to substitute into the selection. Whether it actually
     * does is the host's choice — Copy is always offered as the manual fallback.
     */
    private fun replaceAndFinish(original: String, replacement: String) {
        if (resultDelivered) return
        resultDelivered = true
        ProcessTextReplacementBridge.prepare(
            original = original,
            replacement = replacement,
            sourcePackage = callingPackage,
            now = SystemClock.elapsedRealtime()
        )
        setResult(
            RESULT_OK,
            Intent().putExtra(Intent.EXTRA_PROCESS_TEXT, replacement)
        )
        finish()
    }

    private fun copyToClipboard(text: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Bell", text))
    }
}

/** Long enough to read, short enough not to feel like a stall before the sheet closes. */
private const val CONFIRMATION_VISIBLE_MS = 900L

/**
 * Owns the copy-confirmation state and hands it to the sheet. Split out of the Activity so the
 * whole surface is previewable and the Activity keeps only the things that need a Context.
 */
@Composable
private fun ProcessTextRoot(
    selection: Selection?,
    rejectionMessage: String?,
    application: Application,
    factory: (Application, Selection) -> androidx.lifecycle.ViewModelProvider.Factory,
    onInsert: (String, String) -> Unit,
    onCopy: (String) -> Unit,
    onFinish: () -> Unit
) {
    val copiedMessage = stringResource(R.string.process_text_copied)
    var confirmation by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(confirmation) {
        if (confirmation != null) {
            delay(CONFIRMATION_VISIBLE_MS)
            onFinish()
        }
    }

    ProcessTextSheet(
        selection = selection,
        rejectionMessage = rejectionMessage,
        application = application,
        factory = factory,
        confirmation = confirmation,
        onInsert = onInsert,
        onCopy = { text ->
            onCopy(text)
            confirmation = copiedMessage
        },
        onDismiss = onFinish
    )
}

@Composable
private fun ProcessTextSheet(
    selection: Selection?,
    rejectionMessage: String?,
    application: Application,
    factory: (Application, Selection) -> androidx.lifecycle.ViewModelProvider.Factory,
    confirmation: String?,
    onInsert: (String, String) -> Unit,
    onCopy: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val haptic = LocalHapticFeedback.current

    // Built before the sheet so the command list is known at first composition; opening at the
    // height of an empty list and growing afterwards is what made the entrance stutter.
    val viewModel: ProcessTextViewModel? = selection?.let { viewModel(factory = factory(application, it)) }
    val state: UiState? = viewModel?.uiState?.collectAsState()?.value
    if (selection != null && state is UiState.Initializing) return

    val chatMode = selection?.chatMode == true
    SlateBottomSheet(onDismiss = onDismiss, dismissible = !chatMode) {
        Column(
            modifier = Modifier
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                // Picker -> loading -> result are different heights; animate between them with
                // the same 250ms the rest of the app uses instead of snapping.
                .animateContentSize(tween(ANIM_MS))
        ) {
            Text(
                text = if (chatMode) "💬 Chat with Bell" else stringResource(R.string.process_text_title),
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(bottom = 12.dp)
            )

            if (selection == null) {
                FatalMessage(message = rejectionMessage.orEmpty(), onDismiss = onDismiss)
                return@Column
            }

            when (val s = state) {
                null, is UiState.Initializing -> Unit
                is UiState.CommandList -> CommandRows(s.commands) { viewModel.run(it) }
                is UiState.Loading -> SlateCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = s.command.trigger,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                is UiState.Preview -> {
                    // The answer box doubles as a chat: Bell's first answer on top, any
                    // follow-ups below it, and a box at the bottom to ask her more.
                    ChatCard(
                        state = s,
                        onSend = { viewModel.followUp(it) },
                        onPickPicture = { viewModel.attachImage(it) },
                        onClearPicture = { viewModel.clearImage() }
                    )
                    if (confirmation != null) {
                        // Inside the sheet on purpose: ModalBottomSheet owns its own window, so
                        // anything drawn in the Activity's window sits behind it and would never
                        // be seen at the bottom of the screen.
                        SlateToast(
                            message = confirmation,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                        return@Column
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (s.canInsert) {
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    onInsert(selection.text, s.result)
                                },
                                shape = SlateButtonShape,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.process_text_replace))
                            }
                        }
                        // Same filled look as Replace, not the secondary TextButton style: all
                        // three read as one row of equal, equally-weighted actions rather than
                        // one primary action plus two lesser ones.
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onCopy(s.result)
                            },
                            shape = SlateButtonShape,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.process_text_copy))
                        }
                        // In chat mode there is no command list to go back to, so this closes.
                        Button(
                            onClick = { if (chatMode) onDismiss() else viewModel.backToCommands() },
                            shape = SlateButtonShape,
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(if (chatMode) "Close" else stringResource(R.string.process_text_back))
                        }
                    }
                }
                is UiState.Error -> {
                    SlateCard {
                        Text(
                            text = s.message,
                            fontSize = 14.sp,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
                    ) {
                        // Offered only for failures a re-run could actually fix.
                        s.retry?.let { command ->
                            Button(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    viewModel.run(command)
                                },
                                shape = SlateButtonShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text(stringResource(R.string.process_text_retry))
                            }
                        }
                        TextButton(
                            onClick = { viewModel.backToCommands() },
                            shape = SlateButtonShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(stringResource(R.string.process_text_back))
                        }
                    }
                }
            }
        }
    }
}

/** Nothing usable arrived in the Intent, so the only action left is to close. */
@Composable
private fun FatalMessage(message: String, onDismiss: () -> Unit) {
    SlateCard {
        Text(
            text = message,
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End)
    ) {
        TextButton(
            onClick = onDismiss,
            shape = SlateButtonShape,
            modifier = Modifier.heightIn(min = 48.dp)
        ) {
            // Reuses an existing label that is already translated in all 39 locales, rather than
            // adding a new string that would ship English-only to everyone else.
            Text(stringResource(R.string.commands_cancel))
        }
    }
}

@Composable
private fun ChatCard(
    state: UiState.Preview,
    onSend: (String) -> Unit,
    onPickPicture: (Uri) -> Unit,
    onClearPicture: () -> Unit
) {
    val scroll = rememberScrollState()
    var draft by remember { mutableStateOf("") }
    // The system photo picker: no storage permission needed, works back to Android 6 via a fallback.
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPickPicture(uri)
    }
    val canSend = (draft.isNotBlank() || state.pictureAttached) && !state.thinking && !state.preparingPicture
    // The first answer opens the conversation. [state.result] moves on to the latest reply as
    // the chat grows, so the opener is captured once, when the card first appears.
    val opener = remember { state.opener ?: state.result }

    // The history gives up height while the keyboard is open, so the box you type in stays on
    // screen instead of being pushed down behind the keyboard on shorter phones.
    val density = LocalDensity.current
    val keyboard = with(density) { WindowInsets.ime.getBottom(density).toDp() }
    val screen = LocalConfiguration.current.screenHeightDp.dp
    val historyMax = (screen - keyboard - CHAT_CHROME_DP.dp).coerceIn(CHAT_HISTORY_MIN_DP.dp, CHAT_HISTORY_MAX_DP.dp)

    LaunchedEffect(state.chat.size, state.thinking, state.chatError, keyboard) {
        scroll.animateScrollTo(scroll.maxValue)
    }

    SlateCard {
        Column(
            modifier = Modifier
                .heightIn(max = historyMax)
                .verticalScroll(scroll)
        ) {
            Text(
                text = opener,
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurface
            )
            state.chat.forEach { turn ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = if (turn.fromUser) "You" else turn.who.ifEmpty { "Bell" },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (turn.fromUser) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = if (turn.fromUser) TextAlign.End else TextAlign.Start
                )
                Text(
                    text = turn.text,
                    fontSize = 15.sp,
                    color = if (turn.fromUser) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.fillMaxWidth(),
                    textAlign = if (turn.fromUser) TextAlign.End else TextAlign.Start
                )
            }
            if (state.thinking) {
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Bell is thinking…",
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            state.chatError?.let { err ->
                Spacer(Modifier.height(10.dp))
                Text(text = err, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (state.preparingPicture || state.pictureAttached) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 6.dp)) {
                Text(
                    text = if (state.preparingPicture) "📸 Getting the picture ready…" else "📸 Picture attached",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                if (state.pictureAttached) {
                    TextButton(onClick = onClearPicture, enabled = !state.thinking) { Text("✕ Remove") }
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                onClick = {
                    pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
                enabled = !state.thinking && !state.preparingPicture,
                contentPadding = PaddingValues(horizontal = 6.dp)
            ) {
                Text("📎", fontSize = 20.sp)
            }
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text(if (state.pictureAttached) "Ask about the picture…" else "Ask her more…") },
                maxLines = 4,
                enabled = !state.thinking,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            TextButton(
                onClick = {
                    if (canSend) {
                        onSend(draft)
                        draft = ""
                    }
                },
                enabled = canSend
            ) {
                Text("Send", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CommandRows(commands: List<Command>, onPick: (Command) -> Unit) {
    if (commands.isEmpty()) {
        SlateCard {
            Text(
                text = stringResource(R.string.process_text_no_commands),
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }
    val haptic = LocalHapticFeedback.current
    // Tiles inside one enclosing card, the same grouping and LazyColumn setup the Commands
    // screen uses (fillMaxSize/clip/spacedBy(8.dp), no overscroll override) so the two look and
    // feel identical, including the same stretch/bounce glow at the ends of the list.
    SlateCard {
        LazyColumn(
            modifier = Modifier
                .heightIn(max = 360.dp)
                .clip(RoundedCornerShape(8.dp)),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(commands, key = { it.trigger }) { command ->
                // 48dp minimum touch target (Material3).
                SlateItemCard(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onPick(command)
                        }
                ) {
                    Text(
                        text = command.trigger,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Corner radius every other button in the app uses. */
private val SlateButtonShape = RoundedCornerShape(10.dp)

private const val ANIM_MS = 250
/** Everything in the chat sheet besides the history: handle, title, type box, buttons, bars. */
private const val CHAT_CHROME_DP = 360
private const val CHAT_HISTORY_MIN_DP = 64
private const val CHAT_HISTORY_MAX_DP = 300
