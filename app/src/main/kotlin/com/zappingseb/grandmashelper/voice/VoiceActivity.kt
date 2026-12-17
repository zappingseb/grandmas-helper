package com.zappingseb.grandmashelper.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zappingseb.grandmashelper.BuildConfig
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.actions.Launchers
import com.zappingseb.grandmashelper.core.NameMatcher
import com.zappingseb.grandmashelper.data.FamilyContact
import com.zappingseb.grandmashelper.data.SettingsStore
import com.zappingseb.grandmashelper.settings.AppTheme
import java.util.Locale

/**
 * "Say a name and call": listens once and accepts nothing but the names on the contact cards.
 * Anything else ends in "not understood" with the names as buttons.
 */
class VoiceActivity : ComponentActivity() {

    private sealed interface State {
        data class Listening(val partial: String = "") : State
        data class Calling(val name: String, val testOnly: Boolean) : State
        data class NotUnderstood(val heard: String) : State
        data object Unavailable : State
        data object NoContacts : State
    }

    private var state: State by mutableStateOf(State.Listening())
    private var contacts: List<FamilyContact> = emptyList()
    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var noCall = false

    private val micPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startListening() else state = State.Unavailable
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        contacts = SettingsStore(this).load().contacts
        setContent {
            AppTheme {
                VoiceScreen(
                    state = state,
                    names = contacts.map { it.displayName },
                    onName = { name -> contacts.firstOrNull { it.displayName == name }?.let { call(it, delayMillis = 0) } },
                    onRetry = { begin(ignoreDebug = true) },
                    onClose = { finish() },
                    onSettings = { Launchers.openSettings(this); finish() },
                )
            }
        }
        begin(ignoreDebug = false)
    }

    /** The widget was tapped again while this screen was still open: start over. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        contacts = SettingsStore(this).load().contacts
        begin(ignoreDebug = false)
    }

    private fun begin(ignoreDebug: Boolean) {
        if (contacts.isEmpty()) {
            state = State.NoContacts
            return
        }
        // Emulators have no microphone: debug builds can be handed the "spoken" text.
        if (BuildConfig.DEBUG) {
            noCall = intent.getBooleanExtra(EXTRA_DEBUG_NO_CALL, false)
            val spoken = intent.getStringExtra(EXTRA_DEBUG_SPOKEN)
            if (spoken != null && !ignoreDebug) {
                onHeard(listOf(spoken))
                return
            }
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            micPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }
        startListening()
    }

    private fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            state = State.Unavailable
            return
        }
        releaseRecognizer()
        state = State.Listening()
        val request = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(contacts.map { it.displayName }))
            }
        }
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this).also {
                it.setRecognitionListener(listener)
                it.startListening(request)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Speech recognition refused", e)
            state = State.Unavailable
        }
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            onHeard(results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty())
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            if (state is State.Listening && text.isNotBlank()) state = State.Listening(text)
        }

        override fun onError(error: Int) {
            Log.i(TAG, "Speech recognition ended with error $error")
            if (state !is State.Listening) return
            state = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> State.Unavailable
                else -> State.NotUnderstood((state as State.Listening).partial)
            }
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    /** The only place that turns recognised text into an action. */
    private fun onHeard(alternatives: List<String>) {
        val name = NameMatcher(contacts.map { it.displayName }).match(alternatives)
        val contact = name?.let { n -> contacts.singleOrNull { it.displayName == n } }
        if (contact == null) {
            state = State.NotUnderstood(alternatives.firstOrNull().orEmpty())
        } else {
            call(contact, delayMillis = CALL_DELAY_MILLIS)
        }
    }

    private fun call(contact: FamilyContact, delayMillis: Long) {
        releaseRecognizer()
        state = State.Calling(contact.displayName, testOnly = noCall)
        if (noCall) return
        handler.postDelayed({
            if (!isFinishing && !isDestroyed) {
                Launchers.call(this, contact)
                finish()
            }
        }, delayMillis)
    }

    private fun releaseRecognizer() {
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    override fun onStop() {
        super.onStop()
        // Never keep listening in the background.
        if (state is State.Listening && recognizer != null) {
            releaseRecognizer()
            state = State.NotUnderstood("")
        }
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        releaseRecognizer()
        super.onDestroy()
    }

    @Composable
    private fun VoiceScreen(
        state: State,
        names: List<String>,
        onName: (String) -> Unit,
        onRetry: () -> Unit,
        onClose: () -> Unit,
        onSettings: () -> Unit,
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .safeDrawingPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 40.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
            ) {
                when (state) {
                    is State.Listening -> {
                        MicCircle()
                        BigText(stringResource(R.string.voice_listening))
                        if (state.partial.isNotBlank()) {
                            SmallText(stringResource(R.string.voice_heard, state.partial))
                        } else {
                            names.firstOrNull()?.let { SmallText(stringResource(R.string.voice_listening_hint, it)) }
                        }
                    }

                    is State.Calling -> {
                        MicCircle()
                        BigText(
                            stringResource(
                                if (state.testOnly) R.string.voice_would_call else R.string.voice_calling,
                                state.name,
                            ),
                        )
                    }

                    is State.NotUnderstood -> {
                        BigText(stringResource(R.string.voice_not_understood))
                        if (state.heard.isNotBlank()) SmallText(stringResource(R.string.voice_heard, state.heard))
                        SmallText(stringResource(R.string.voice_tap_name))
                        NameButtons(names, onName)
                        BigOutlinedButton(stringResource(R.string.voice_retry), onRetry)
                    }

                    State.Unavailable -> {
                        BigText(stringResource(R.string.voice_unavailable))
                        SmallText(stringResource(R.string.voice_tap_name))
                        NameButtons(names, onName)
                    }

                    State.NoContacts -> {
                        BigText(stringResource(R.string.voice_no_contacts))
                        BigOutlinedButton(stringResource(R.string.voice_open_settings), onSettings)
                    }
                }
                Spacer(Modifier.height(8.dp))
                BigOutlinedButton(stringResource(R.string.voice_close), onClose)
            }
        }
    }

    @Composable
    private fun MicCircle() {
        Box(
            modifier = Modifier
                .size(160.dp)
                .background(Brush.linearGradient(listOf(Color(0xFF8466D0), Color(0xFF5B3FA0))), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_mic),
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(84.dp),
            )
        }
    }

    @Composable
    private fun BigText(text: String) {
        Text(text, fontSize = 44.sp, lineHeight = 52.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
    }

    @Composable
    private fun SmallText(text: String) {
        Text(
            text,
            fontSize = 28.sp,
            lineHeight = 36.sp,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

    @Composable
    private fun NameButtons(names: List<String>, onName: (String) -> Unit) {
        names.forEach { name ->
            Button(
                onClick = { onName(name) },
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 96.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF146C2E), contentColor = Color.White),
            ) {
                Icon(painterResource(R.drawable.ic_phone), contentDescription = null, modifier = Modifier.size(36.dp))
                Text(name, fontSize = 36.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(start = 16.dp))
            }
        }
    }

    @Composable
    private fun BigOutlinedButton(text: String, onClick: () -> Unit) {
        OutlinedButton(onClick = onClick, modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 80.dp)) {
            Text(text, fontSize = 28.sp)
        }
    }

    companion object {
        private const val TAG = "VoiceActivity"
        private const val CALL_DELAY_MILLIS = 1500L
        const val EXTRA_DEBUG_SPOKEN = "debug_spoken"
        const val EXTRA_DEBUG_NO_CALL = "debug_no_call"
    }
}
