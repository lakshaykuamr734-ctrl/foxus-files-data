package com.example.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.media.ToneGenerator
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

data class SanctuaryMixState(
    val isPlaying: Boolean = false,
    val isPaused: Boolean = false,
    val isBuffering: Boolean = false,
    val elapsedSeconds: Long = 0L,
    val isMediaVolumeZero: Boolean = false,
    val lastError: String? = null,
    val activePresetName: String = "Exam Lock-In",
    val masterVolume: Float = 0.85f,
    val rainLevel: Float = 0.45f,
    val brownNoiseLevel: Float = 0.55f,
    val windLevel: Float = 0.35f,
    val gamma40HzLevel: Float = 0.40f
)

/**
 * SoundFeedbackManager provides local, asset-free acoustic feedback:
 * 1. Harmonious completion chime upon focus session success.
 * 2. Gentle warning chime when physical placement baseline is violated.
 * 3. Soft synthesized forest breeze / brown-noise ambient sound during focus.
 */
class SoundFeedbackManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private var toneGenerator: ToneGenerator? = null
    private var ambientJob: Job? = null
    private var elapsedTickerJob: Job? = null
    @Volatile
    private var audioTrack: AudioTrack? = null
    @Volatile
    private var isFocusAmbientActive: Boolean = false
    @Volatile
    private var isSanctuaryRequested: Boolean = false
    @Volatile
    private var pausedByAudioFocusLoss: Boolean = false
    private var focusRequest: AudioFocusRequest? = null

    private val audioManager: AudioManager? by lazy {
        runCatching { context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager }.getOrNull()
    }

    private val audioFocusChangeListener = AudioManager.OnAudioFocusChangeListener { focusChange ->
        when (focusChange) {
            AudioManager.AUDIOFOCUS_LOSS -> {
                pausedByAudioFocusLoss = false
                pauseMixerPreserveElapsed()
            }
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                if (_sanctuaryMix.value.isPlaying) {
                    pausedByAudioFocusLoss = true
                    pauseMixerPreserveElapsed()
                }
            }
            AudioManager.AUDIOFOCUS_GAIN -> {
                if (pausedByAudioFocusLoss && _sanctuaryMix.value.isPaused) {
                    pausedByAudioFocusLoss = false
                    resumeMixer()
                }
            }
        }
    }

    init {
        // Initialize ToneGenerator asynchronously on IO so cold startup doesn't block on AudioFlinger IPC
        scope.launch(Dispatchers.IO) {
            try {
                toneGenerator = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 75)
            } catch (_: Exception) {
                // ToneGenerator fallback if audio output unavailable
            }
        }
    }

    fun playWarningChime(enabled: Boolean) {
        if (!enabled) return
        try {
            scope.launch(Dispatchers.Default) {
                toneGenerator?.startTone(ToneGenerator.TONE_PROP_NACK, 250)
            }
        } catch (_: Exception) {}
    }

    /**
     * Synthesizes a delicate, calm nature-based acoustic chime chord
     * (E major: E5, G#5, B5, E6) with gentle exponential decay,
     * fulfilling the calm forest ambiance requirement without external audio assets.
     */
    fun playCompletionChime(enabled: Boolean) {
        if (!enabled) return
        scope.launch(Dispatchers.Default) {
            try {
                val sampleRate = 22050
                val durationSec = 1.4f
                val numSamples = (sampleRate * durationSec).toInt()
                val buffer = ShortArray(numSamples)
                val freqs = floatArrayOf(659.25f, 830.61f, 987.77f, 1318.51f) // E5, G#5, B5, E6
                val amplitudes = floatArrayOf(0.28f, 0.22f, 0.18f, 0.14f)

                for (i in 0 until numSamples) {
                    val t = i.toFloat() / sampleRate
                    val envelope = Math.exp((-2.8 * t)).toFloat() // Smooth exponential fade-out
                    var sampleVal = 0f
                    for (f in freqs.indices) {
                        sampleVal += sin(2.0 * Math.PI * freqs[f] * t).toFloat() * amplitudes[f]
                    }
                    val finalSample = (sampleVal * envelope * 32767f).toInt().coerceIn(-32768, 32767)
                    buffer[i] = finalSample.toShort()
                }

                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val audioFormat = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()

                val track = AudioTrack(
                    audioAttributes,
                    audioFormat,
                    buffer.size * 2,
                    AudioTrack.MODE_STATIC,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                track.write(buffer, 0, buffer.size)
                track.play()
                // Auto release after sound finishes
                kotlinx.coroutines.delay(1600L)
                track.stop()
                track.release()
            } catch (_: Exception) {
                // Fallback to ToneGenerator if audio track cannot be allocated
                try {
                    toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
                } catch (_: Exception) {}
            }
        }
    }

    private val _sanctuaryMix = MutableStateFlow(SanctuaryMixState())
    val sanctuaryMix: StateFlow<SanctuaryMixState> = _sanctuaryMix.asStateFlow()

    fun updateSanctuaryMix(transform: (SanctuaryMixState) -> SanctuaryMixState) {
        val prev = _sanctuaryMix.value
        val next = transform(prev).copy(
            isMediaVolumeZero = isSystemMediaMuted()
        )
        when {
            next.isPlaying && !prev.isPlaying -> {
                isSanctuaryRequested = true
                pausedByAudioFocusLoss = false
                _sanctuaryMix.value = next.copy(isPaused = false, lastError = null)
                ensureStereoMixerRunning()
            }
            !next.isPlaying && prev.isPlaying -> {
                isSanctuaryRequested = false
                pausedByAudioFocusLoss = false
                _sanctuaryMix.value = next.copy(isPaused = true, isBuffering = false)
                pauseAudioHardwareKeepElapsed()
            }
            else -> {
                _sanctuaryMix.value = next
                if (next.isPlaying) {
                    ensureStereoMixerRunning()
                }
            }
        }
    }

    fun resumeSanctuary() {
        isSanctuaryRequested = true
        pausedByAudioFocusLoss = false
        _sanctuaryMix.value = _sanctuaryMix.value.copy(
            isPlaying = true,
            isPaused = false,
            lastError = null,
            isMediaVolumeZero = isSystemMediaMuted()
        )
        ensureStereoMixerRunning()
    }

    fun pauseSanctuary() {
        isSanctuaryRequested = false
        pausedByAudioFocusLoss = false
        pauseMixerPreserveElapsed()
    }

    fun stopSanctuaryCompletely() {
        isSanctuaryRequested = false
        pausedByAudioFocusLoss = false
        _sanctuaryMix.value = _sanctuaryMix.value.copy(
            isPlaying = false,
            isPaused = false,
            isBuffering = false,
            elapsedSeconds = 0L,
            lastError = null
        )
        stopAudioHardware()
    }

    fun clearSanctuaryError() {
        _sanctuaryMix.value = _sanctuaryMix.value.copy(lastError = null)
    }

    fun isSystemMediaMuted(): Boolean {
        val am = audioManager ?: return false
        return runCatching { am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0 }.getOrDefault(false)
    }

    fun applySanctuaryPreset(name: String, rain: Float, brown: Float, wind: Float, gamma: Float, autoPlay: Boolean = true) {
        updateSanctuaryMix {
            it.copy(
                isPlaying = autoPlay,
                isPaused = !autoPlay,
                activePresetName = name,
                rainLevel = rain,
                brownNoiseLevel = brown,
                windLevel = wind,
                gamma40HzLevel = gamma
            )
        }
    }

    fun startAmbientSound(enabled: Boolean) {
        if (!enabled) {
            isFocusAmbientActive = false
            if (!isSanctuaryRequested) {
                stopAudioHardware()
            }
            return
        }
        isFocusAmbientActive = true
        if (_sanctuaryMix.value.isPlaying && ambientJob?.isActive == true) return
        ensureStereoMixerRunning()
    }

    fun stopFocusAmbientOnly() {
        isFocusAmbientActive = false
        if (!isSanctuaryRequested) {
            pauseMixerPreserveElapsed()
        }
    }

    private fun requestMediaAudioFocus(): Boolean {
        val am = audioManager ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                    .setAudioAttributes(attrs)
                    .setAcceptsDelayedFocusGain(true)
                    .setOnAudioFocusChangeListener(audioFocusChangeListener)
                    .build()
                focusRequest = req
                val res = am.requestAudioFocus(req)
                res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED || res == AudioManager.AUDIOFOCUS_REQUEST_DELAYED
            } else {
                @Suppress("DEPRECATION")
                val res = am.requestAudioFocus(
                    audioFocusChangeListener,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN
                )
                res == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        } catch (_: Exception) {
            true
        }
    }

    private fun abandonMediaAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(audioFocusChangeListener)
            }
        }
    }

    private fun pauseMixerPreserveElapsed() {
        _sanctuaryMix.value = _sanctuaryMix.value.copy(
            isPlaying = false,
            isPaused = _sanctuaryMix.value.elapsedSeconds > 0L,
            isBuffering = false
        )
        pauseAudioHardwareKeepElapsed()
    }

    private fun resumeMixer() {
        _sanctuaryMix.value = _sanctuaryMix.value.copy(
            isPlaying = true,
            isPaused = false,
            lastError = null,
            isMediaVolumeZero = isSystemMediaMuted()
        )
        ensureStereoMixerRunning()
    }

    private fun pauseAudioHardwareKeepElapsed() {
        elapsedTickerJob?.cancel()
        elapsedTickerJob = null
        ambientJob?.cancel()
        ambientJob = null
        val track = audioTrack
        audioTrack = null
        runCatching { track?.pause() }
        runCatching { track?.flush() }
        runCatching { track?.stop() }
        runCatching { track?.release() }
        abandonMediaAudioFocus()
    }

    private fun stopAudioHardware() {
        elapsedTickerJob?.cancel()
        elapsedTickerJob = null
        ambientJob?.cancel()
        ambientJob = null
        val track = audioTrack
        audioTrack = null
        runCatching { track?.stop() }
        runCatching { track?.release() }
        abandonMediaAudioFocus()
    }

    private fun ensureStereoMixerRunning() {
        if (ambientJob?.isActive == true && audioTrack?.playState == AudioTrack.PLAYSTATE_PLAYING) {
            return
        }
        ambientJob?.cancel()
        elapsedTickerJob?.cancel()

        val hasFocus = requestMediaAudioFocus()
        if (!hasFocus) {
            _sanctuaryMix.value = _sanctuaryMix.value.copy(
                isPlaying = false,
                isPaused = true,
                isBuffering = false,
                lastError = "Audio focus is currently held by another app or call."
            )
            return
        }

        _sanctuaryMix.value = _sanctuaryMix.value.copy(
            isBuffering = true,
            lastError = null,
            isMediaVolumeZero = isSystemMediaMuted()
        )

        elapsedTickerJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(1000L)
                if (_sanctuaryMix.value.isPlaying) {
                    _sanctuaryMix.value = _sanctuaryMix.value.copy(
                        elapsedSeconds = _sanctuaryMix.value.elapsedSeconds + 1L,
                        isMediaVolumeZero = isSystemMediaMuted()
                    )
                }
            }
        }

        ambientJob = scope.launch(Dispatchers.Default) {
            var track: AudioTrack? = null
            try {
                // Standard 44.1 kHz hardware sample rate with strictly 4-byte-aligned stereo buffer
                val sampleRate = 44100
                val minBytes = AudioTrack.getMinBufferSize(
                    sampleRate,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBytes <= 0) {
                    throw IllegalStateException("Audio device returned invalid buffer size ($minBytes)")
                }
                val frameCount = ((minBytes / 4) * 2).coerceAtLeast(4096)
                val bufferBytes = frameCount * 4
                val shortCount = frameCount * 2

                val attributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()

                val format = AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .build()

                track = AudioTrack(
                    attributes,
                    format,
                    bufferBytes,
                    AudioTrack.MODE_STREAM,
                    AudioManager.AUDIO_SESSION_ID_GENERATE
                )
                if (track.state != AudioTrack.STATE_INITIALIZED) {
                    throw IllegalStateException("AudioTrack failed initialization (state=${track.state})")
                }
                runCatching { track.setVolume(1.0f) }
                audioTrack = track
                track.play()

                _sanctuaryMix.value = _sanctuaryMix.value.copy(
                    isBuffering = false,
                    isPlaying = true,
                    isPaused = false,
                    lastError = null
                )

                val buffer = ShortArray(shortCount)
                var brownVal = 0f
                var rainFilter = 0f
                var windEnvPhase = 0.0
                var leftPhase = 0.0
                var rightPhase = 0.0
                val twoPi = 2.0 * PI
                val leftInc = twoPi * 200.0 / sampleRate
                val rightInc = twoPi * 240.0 / sampleRate
                val windInc = twoPi * 0.14 / sampleRate

                while (isActive) {
                    val mix = _sanctuaryMix.value
                    val master = mix.masterVolume.coerceIn(0.05f, 1.0f)
                    for (f in 0 until frameCount) {
                        val white = (Random.nextFloat() * 2f - 1f)
                        brownVal = ((brownVal * 0.965f) + (white * 0.035f)).coerceIn(-1f, 1f)
                        val brownSample = (brownVal * 5.2f).coerceIn(-0.92f, 0.92f) * mix.brownNoiseLevel

                        rainFilter = (rainFilter * 0.45f) + (white * 0.55f)
                        val droplet = if (Random.nextInt(2600) == 0) 0.42f else 0f
                        val rainSample = ((rainFilter * 0.36f) + droplet) * mix.rainLevel

                        windEnvPhase = (windEnvPhase + windInc) % twoPi
                        val windMod = (0.45f + 0.55f * sin(windEnvPhase).toFloat())
                        val windSample = (brownVal * 4.2f).coerceIn(-0.85f, 0.85f) * windMod * mix.windLevel

                        leftPhase = (leftPhase + leftInc) % twoPi
                        rightPhase = (rightPhase + rightInc) % twoPi
                        val gammaL = sin(leftPhase).toFloat() * 0.18f * mix.gamma40HzLevel
                        val gammaR = sin(rightPhase).toFloat() * 0.18f * mix.gamma40HzLevel

                        val baseMono = (brownSample + rainSample + windSample) * master
                        val lMix = (baseMono + gammaL * master).coerceIn(-0.96f, 0.96f)
                        val rMix = (baseMono + gammaR * master).coerceIn(-0.96f, 0.96f)
                        buffer[f * 2] = (lMix * 32767f).toInt().toShort()
                        buffer[f * 2 + 1] = (rMix * 32767f).toInt().toShort()
                    }
                    val written = track.write(buffer, 0, buffer.size)
                    if (written < 0) {
                        throw IllegalStateException("AudioTrack write failed (code=$written)")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _sanctuaryMix.value = _sanctuaryMix.value.copy(
                    isPlaying = false,
                    isBuffering = false,
                    lastError = e.localizedMessage ?: "Audio playback failed on this device."
                )
            } finally {
                runCatching { track?.stop() }
                runCatching { track?.release() }
                if (audioTrack === track) {
                    audioTrack = null
                }
            }
        }
    }

    fun stopAmbientSound() {
        isFocusAmbientActive = false
        isSanctuaryRequested = false
        pausedByAudioFocusLoss = false
        _sanctuaryMix.value = _sanctuaryMix.value.copy(
            isPlaying = false,
            isPaused = false,
            isBuffering = false
        )
        stopAudioHardware()
    }

    fun release() {
        stopAmbientSound()
        try {
            toneGenerator?.release()
        } catch (_: Exception) {}
        toneGenerator = null
    }
}
