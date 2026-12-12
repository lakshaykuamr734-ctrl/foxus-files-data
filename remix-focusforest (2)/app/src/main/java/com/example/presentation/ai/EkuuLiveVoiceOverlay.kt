package com.example.presentation.ai

import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ai.CoachMessage
import com.example.presentation.MainViewModel
import com.example.ui.theme.EmeraldAuroraBright
import com.example.ui.theme.EmeraldAuroraTeal
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldElectric
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.PlusJakartaSansFontFamily
import com.example.ui.theme.RedInterrupted
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private enum class VoiceCallPhase {
    LISTENING,
    THINKING,
    SPEAKING,
    PAUSED
}

/**
 * Full-screen ChatGPT / Siri-inspired Live Voice Conversation mode for Ekuu AI Coach (PRO).
 * Streams sentence-by-sentence directly into conversational female speech without inserting
 * text messages into the chat history, responding within ~1 second like ChatGPT Voice Mode.
 */
@Composable
fun EkuuLiveVoiceOverlay(
    viewModel: MainViewModel,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(VoiceCallPhase.LISTENING) }
    var micMuted by remember { mutableStateOf(false) }
    var showCaptions by remember { mutableStateOf(true) }
    var liveCaption by remember { mutableStateOf("I'm listening... talk to me naturally.") }
    var rmsNormalized by remember { mutableFloatStateOf(0.15f) }
    var ttsReady by remember { mutableStateOf(false) }

    // Ephemeral voice-only conversation memory (isolated from Room text chat history)
    val voiceHistory = remember { mutableStateListOf<CoachMessage>() }
    val utteranceCounter = remember { AtomicInteger(0) }
    val pendingUtterances = remember { AtomicInteger(0) }
    val streamCompleted = remember { AtomicBoolean(true) }
    var activeVoiceJob by remember { mutableStateOf<Job?>(null) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    var beginListeningFn: (() -> Unit)? = remember { null }

    val ttsEngine = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context.applicationContext) { initCode ->
            if (initCode == TextToSpeech.SUCCESS) {
                val tts = engine ?: return@TextToSpeech
                val bestGirlVoice = tts.voices
                    ?.filter { it.locale.language == "en" }
                    ?.sortedByDescending { v ->
                        var score = 0
                        if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 10
                        if (!v.isNetworkConnectionRequired) score += 3
                        val n = v.name.lowercase()
                        if ("female" in n || "sfg" in n || "ene" in n || "end" in n || "tpf" in n || "iob" in n || "khm" in n) score += 8
                        if (v.locale.country.equals("IN", ignoreCase = true)) score += 4
                        score
                    }
                    ?.firstOrNull()
                if (bestGirlVoice != null) {
                    tts.voice = bestGirlVoice
                } else {
                    tts.language = Locale.forLanguageTag("en-IN")
                }
                tts.setPitch(1.06f)
                tts.setSpeechRate(1.04f)
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        phase = VoiceCallPhase.SPEAKING
                    }

                    override fun onDone(utteranceId: String?) {
                        val remaining = pendingUtterances.decrementAndGet().coerceAtLeast(0)
                        if (remaining == 0 && streamCompleted.get()) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                if (!micMuted) {
                                    beginListeningFn?.invoke()
                                } else {
                                    phase = VoiceCallPhase.PAUSED
                                }
                            }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        pendingUtterances.decrementAndGet()
                        phase = VoiceCallPhase.PAUSED
                    }
                })
                ttsReady = true
            }
        }
        engine
    }

    fun speakChunk(sentence: String) {
        val clean = sentence
            .replace(Regex("[*_`#•✦\\[\\]]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (clean.isBlank() || !ttsReady) return
        val id = "ekuu_utt_${utteranceCounter.incrementAndGet()}"
        pendingUtterances.incrementAndGet()
        phase = VoiceCallPhase.SPEAKING
        ttsEngine.speak(clean, TextToSpeech.QUEUE_ADD, null, id)
    }

    fun handleSpokenQuery(spokenText: String) {
        activeVoiceJob?.cancel()
        runCatching { ttsEngine.stop() }
        pendingUtterances.set(0)
        streamCompleted.set(false)
        phase = VoiceCallPhase.THINKING
        liveCaption = "Thinking..."

        activeVoiceJob = scope.launch {
            val fullReply = StringBuilder()
            val sentenceBuf = StringBuilder()
            try {
                viewModel.streamVoiceOnlyTurn(spokenText, voiceHistory.toList()).collect { chunk ->
                    fullReply.append(chunk)
                    sentenceBuf.append(chunk)

                    // Stream sentence-by-sentence into TTS immediately for instant ChatGPT Voice latency
                    val bufStr = sentenceBuf.toString()
                    val splitIdx = bufStr.indexOfFirst { it == '.' || it == '!' || it == '?' || it == '\n' }
                    if (splitIdx >= 0 && splitIdx >= 10) {
                        val readySentence = bufStr.substring(0, splitIdx + 1).trim()
                        sentenceBuf.delete(0, splitIdx + 1)
                        liveCaption = readySentence
                        speakChunk(readySentence)
                    } else if (bufStr.length >= 110) {
                        val commaIdx = bufStr.lastIndexOf(',')
                        val cutAt = if (commaIdx > 24) commaIdx + 1 else bufStr.length
                        val readyPart = bufStr.substring(0, cutAt).trim()
                        sentenceBuf.delete(0, cutAt)
                        liveCaption = readyPart
                        speakChunk(readyPart)
                    }
                }
                val leftover = sentenceBuf.toString().trim()
                if (leftover.isNotBlank()) {
                    liveCaption = leftover
                    speakChunk(leftover)
                }
                streamCompleted.set(true)

                val replyStr = fullReply.toString().trim()
                if (replyStr.isNotBlank()) {
                    voiceHistory.add(CoachMessage(isUser = true, text = spokenText))
                    voiceHistory.add(CoachMessage(isUser = false, text = replyStr))
                    if (voiceHistory.size > 16) {
                        repeat(voiceHistory.size - 16) { voiceHistory.removeAt(0) }
                    }
                }
                if (pendingUtterances.get() <= 0) {
                    if (!micMuted) beginListeningFn?.invoke() else phase = VoiceCallPhase.PAUSED
                }
            } catch (e: Exception) {
                streamCompleted.set(true)
                liveCaption = e.localizedMessage ?: "Couldn't reach Ekuu. Tap orb to try again."
                phase = VoiceCallPhase.PAUSED
            }
        }
    }

    fun startListeningLoop() {
        if (micMuted || speechRecognizer == null) {
            phase = VoiceCallPhase.PAUSED
            return
        }
        activeVoiceJob?.cancel()
        runCatching { ttsEngine.stop() }
        pendingUtterances.set(0)
        phase = VoiceCallPhase.LISTENING
        rmsNormalized = 0.14f
        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                phase = VoiceCallPhase.LISTENING
                liveCaption = "Listening..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {
                val norm = ((rmsdB + 2f) / 12f).coerceIn(0.08f, 1f)
                rmsNormalized = norm
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                rmsNormalized = 0.24f
            }
            override fun onError(error: Int) {
                rmsNormalized = 0.08f
                liveCaption = "Tap the orb whenever you want to speak."
                phase = VoiceCallPhase.PAUSED
            }
            override fun onResults(results: Bundle?) {
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                if (spoken.isNotBlank()) {
                    handleSpokenQuery(spoken)
                } else {
                    phase = VoiceCallPhase.PAUSED
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) liveCaption = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching { speechRecognizer.startListening(intent) }
    }

    beginListeningFn = { startListeningLoop() }

    LaunchedEffect(Unit) {
        delay(200L)
        startListeningLoop()
    }

    // Pulse voice amplitude fluidly while Ekuu speaks
    LaunchedEffect(phase) {
        var tick = 0f
        while (phase == VoiceCallPhase.SPEAKING) {
            tick += 0.25f
            rmsNormalized = 0.44f + 0.34f * kotlin.math.abs(sin(tick * 1.9f) * cos(tick * 0.7f))
            delay(45L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activeVoiceJob?.cancel()
            runCatching { ttsEngine.stop(); ttsEngine.shutdown() }
            runCatching { speechRecognizer?.stopListening(); speechRecognizer?.destroy() }
        }
    }

    val smoothAmp by animateFloatAsState(
        targetValue = when (phase) {
            VoiceCallPhase.LISTENING -> rmsNormalized
            VoiceCallPhase.SPEAKING -> rmsNormalized
            VoiceCallPhase.THINKING -> 0.35f
            VoiceCallPhase.PAUSED -> 0.08f
        },
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "voice_amp"
    )

    val infinite = rememberInfiniteTransition(label = "siri_orb_spin")
    val phaseAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
        label = "orb_phase"
    )
    val glowHue by animateColorAsState(
        targetValue = when (phase) {
            VoiceCallPhase.LISTENING -> EmeraldBright
            VoiceCallPhase.THINKING -> Color(0xFF38BDF8)
            VoiceCallPhase.SPEAKING -> EmeraldAuroraBright
            VoiceCallPhase.PAUSED -> Color(0xFF54625A)
        },
        animationSpec = tween(360),
        label = "orb_hue"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF000000))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 20.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Ekuu Live Voice",
                    fontFamily = PlusJakartaSansFontFamily,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = Color.White
                )
                Text(
                    text = when (phase) {
                        VoiceCallPhase.LISTENING -> "Listening to you..."
                        VoiceCallPhase.THINKING -> "Ekuu is thinking..."
                        VoiceCallPhase.SPEAKING -> "Ekuu speaking · Tap orb to interrupt"
                        VoiceCallPhase.PAUSED -> "Paused · Tap orb to talk"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = glowHue
                )
            }

            Surface(
                shape = CircleShape,
                color = Color(0x22FFFFFF),
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .clickable { showCaptions = !showCaptions }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Subtitles,
                        contentDescription = "Toggle Captions",
                        tint = if (showCaptions) EmeraldBright else Color(0xFF7B8580),
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Center Siri / ChatGPT Circular Harmonic Wave Orb
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(270.dp)
                    .clip(CircleShape)
                    .clickable {
                        when (phase) {
                            VoiceCallPhase.SPEAKING, VoiceCallPhase.THINKING -> {
                                activeVoiceJob?.cancel()
                                runCatching { ttsEngine.stop() }
                                micMuted = false
                                startListeningLoop()
                            }
                            VoiceCallPhase.PAUSED -> {
                                micMuted = false
                                startListeningLoop()
                            }
                            VoiceCallPhase.LISTENING -> {
                                runCatching { speechRecognizer?.stopListening() }
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val baseR = size.minDimension * 0.28f

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                glowHue.copy(alpha = 0.34f + smoothAmp * 0.28f),
                                EmeraldAuroraTeal.copy(alpha = 0.14f),
                                Color.Transparent
                            ),
                            center = Offset(cx, cy),
                            radius = size.minDimension * (0.46f + smoothAmp * 0.12f)
                        ),
                        radius = size.minDimension * 0.54f,
                        center = Offset(cx, cy)
                    )

                    val waveColors = listOf(
                        glowHue.copy(alpha = 0.85f),
                        EmeraldElectric.copy(alpha = 0.72f),
                        EmeraldAuroraTeal.copy(alpha = 0.68f),
                        Color.White.copy(alpha = 0.45f)
                    )
                    waveColors.forEachIndexed { idx, waveColor ->
                        val path = Path()
                        val points = 96
                        val freq = (3 + idx * 2).toFloat()
                        val wobbleScale = baseR * (0.06f + smoothAmp * (0.24f - idx * 0.025f))
                        val phaseShift = phaseAngle * (if (idx % 2 == 0) 1f else -1.35f) + idx * 1.1f
                        val ringRadius = baseR * (1.0f + idx * 0.10f + smoothAmp * 0.16f)

                        for (p in 0..points) {
                            val theta = (p.toFloat() / points.toFloat()) * (2f * PI.toFloat())
                            val displacement = sin(theta * freq + phaseShift) * wobbleScale *
                                (0.7f + 0.3f * cos(theta * 2f - phaseAngle))
                            val r = ringRadius + displacement
                            val px = cx + r * cos(theta)
                            val py = cy + r * sin(theta)
                            if (p == 0) path.moveTo(px, py) else path.lineTo(px, py)
                        }
                        path.close()
                        drawPath(
                            path = path,
                            color = waveColor,
                            style = Stroke(width = (3.2f - idx * 0.45f).dp.toPx())
                        )
                    }

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.92f),
                                glowHue.copy(alpha = 0.88f),
                                EmeraldAuroraTeal.copy(alpha = 0.78f),
                                Color(0xFF04140B)
                            ),
                            center = Offset(cx - baseR * 0.22f, cy - baseR * 0.22f),
                            radius = baseR * (1.0f + smoothAmp * 0.14f)
                        ),
                        radius = baseR * (0.76f + smoothAmp * 0.10f),
                        center = Offset(cx, cy)
                    )
                }
            }

            if (showCaptions) {
                Text(
                    text = liveCaption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFFD5DFD9),
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }

        // Bottom Voice Call Controls (Mute / End Call) matching ChatGPT Voice UI
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = CircleShape,
                color = if (micMuted) Color(0x33EF5350) else Color(0xFF1A221D),
                border = BorderStroke(1.dp, if (micMuted) RedInterrupted else GlassBorderSubtle),
                modifier = Modifier
                    .size(62.dp)
                    .clip(CircleShape)
                    .clickable {
                        micMuted = !micMuted
                        if (micMuted) {
                            runCatching { speechRecognizer?.stopListening() }
                            phase = VoiceCallPhase.PAUSED
                        } else {
                            startListeningLoop()
                        }
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        contentDescription = if (micMuted) "Unmute Mic" else "Mute Mic",
                        tint = if (micMuted) RedInterrupted else Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = RedInterrupted,
                modifier = Modifier
                    .size(66.dp)
                    .clip(CircleShape)
                    .clickable {
                        activeVoiceJob?.cancel()
                        runCatching { ttsEngine.stop() }
                        runCatching { speechRecognizer?.stopListening() }
                        onClose()
                    }
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "End Live Voice",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }
    }
}
