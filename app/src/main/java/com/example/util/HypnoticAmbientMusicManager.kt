package com.example.util

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

/**
 * Motor de Música Ambiental Hipnótica y Relajante (Deep Flow & Mindfulness Synthesizer).
 * Genera en tiempo real un paisaje sonoro estéreo cálido (acordes Maj9 respiratorios,
 * ondas binaurales suaves de concentración Alfa/Theta y armónicos cristalinos tipo arpa celeste)
 * que se reproduce continuamente mientras se utiliza la app y puede activarse/desactivarse
 * en un toque desde el icono de sonido.
 */
object HypnoticAmbientMusicManager {

    private const val PREFS_NAME = "aiso_ambient_music_prefs"
    private const val KEY_MUSIC_ENABLED = "music_enabled"
    private const val SAMPLE_RATE = 24000

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var playbackJob: Job? = null

    private val _isMusicEnabled = MutableStateFlow(false)
    val isMusicEnabled: StateFlow<Boolean> = _isMusicEnabled.asStateFlow()

    private var isAppInForeground = false
    private var isInitialized = false

    fun init(context: Context) {
        if (!isInitialized) {
            // La app siempre se abre sin música; solo se activa cuando el usuario presiona el botón de sonido superior
            _isMusicEnabled.value = false
            isInitialized = true
        }
        isAppInForeground = true
        if (_isMusicEnabled.value) {
            startPlaybackIfNeeded()
        } else {
            stopPlayback()
        }
    }

    fun toggleMusic(context: Context): Boolean {
        val newState = !_isMusicEnabled.value
        _isMusicEnabled.value = newState
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_MUSIC_ENABLED, newState).apply()

        if (newState && isAppInForeground) {
            startPlaybackIfNeeded()
        } else {
            stopPlayback()
        }
        return newState
    }

    fun setForegroundState(inForeground: Boolean) {
        isAppInForeground = inForeground
        if (inForeground && _isMusicEnabled.value) {
            startPlaybackIfNeeded()
        } else if (!inForeground) {
            stopPlayback()
        }
    }

    private fun startPlaybackIfNeeded() {
        if (playbackJob?.isActive == true) return

        playbackJob = scope.launch {
            var audioTrack: AudioTrack? = null
            try {
                val minBufferSize = AudioTrack.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_OUT_STEREO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(SAMPLE_RATE * 2)

                audioTrack = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(SAMPLE_RATE)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(minBufferSize)
                    .setTransferMode(AudioTrack.MODE_STREAM)
                    .build()

                audioTrack.play()

                // Progresión hipnótica de 4 acordes cálidos (Cada acorde dura 8 segundos con crossfade sedoso)
                // Frecuencias afinadas con calidez orgánica (A4 = 432 Hz eq.)
                val chords = arrayOf(
                    // Acorde 1: Cmaj9 (Paz y Claridad)
                    doubleArrayOf(128.43, 192.43, 241.58, 288.33, 384.87),
                    // Acorde 2: Am9 (Profundidad e Introspección)
                    doubleArrayOf(108.00, 161.82, 216.00, 256.87, 323.63),
                    // Acorde 3: Fmaj9 (Inspiración y Calidez)
                    doubleArrayOf(171.44, 216.00, 256.87, 323.63, 384.87),
                    // Acorde 4: G6/add9 (Flujo y Elevación)
                    doubleArrayOf(144.16, 192.43, 241.58, 323.63, 432.00)
                )

                // Notas pentatónicas suaves para las gotas melódicas hipnóticas (estilo arpa/celesta)
                val melodyNotes = doubleArrayOf(
                    384.87, 432.00, 484.90, 513.74, 576.65, 647.27, 769.74
                )

                val chunkFrames = 1024
                val stereoBuffer = ShortArray(chunkFrames * 2)

                var globalFrame = 0L
                val chordDurationSec = 8.5
                val noteIntervalSec = 2.125 // 4 notas dulces por acorde

                var currentMelodyFreq = melodyNotes[0]
                var prevMelodyFreq = melodyNotes[2]
                var lastNoteIndex = -1L

                // Filtro paso-bajo simple para eliminar cualquier aspereza digital
                var lpLeft = 0.0
                var lpRight = 0.0
                val lpAlpha = 0.18

                while (isActive && _isMusicEnabled.value && isAppInForeground) {
                    for (i in 0 until chunkFrames) {
                        val t = globalFrame.toDouble() / SAMPLE_RATE.toDouble()

                        // Fade-in maestro de 2.5 segundos al iniciar para que entre con suavidad
                        val masterFadeIn = (t / 2.5).coerceIn(0.0, 1.0)

                        // Índice de acorde actual y siguiente para crossfade continuo (sin cortes)
                        val chordPos = t / chordDurationSec
                        val chordIdx = (chordPos.toInt()) % chords.size
                        val nextChordIdx = (chordIdx + 1) % chords.size
                        val frac = chordPos - chordPos.toInt()

                        // Crossfade cosenoidal suave durante los últimos 2.5 segundos de cada acorde
                        val crossfadeZone = 0.30
                        val blendNext = if (frac > (1.0 - crossfadeZone)) {
                            val x = (frac - (1.0 - crossfadeZone)) / crossfadeZone
                            0.5 * (1.0 - cos(PI * x))
                        } else {
                            0.0
                        }
                        val blendCurr = 1.0 - blendNext

                        // Respiración hipnótica lenta (LFO de 0.14 Hz = ~7 segundos por ciclo respiratorio)
                        val breathLfo = 0.82 + 0.18 * sin(2.0 * PI * 0.14 * t)

                        val currChord = chords[chordIdx]
                        val nextChord = chords[nextIdxSafe(nextChordIdx, chords.size)]

                        var padLeft = 0.0
                        var padRight = 0.0

                        for (v in currChord.indices) {
                            val f1 = currChord[v]
                            val f2 = nextChord[v]
                            // Desfase binaural sutil (+/- 0.35 Hz entre oído izquierdo y derecho)
                            // que induce ondas Alfa de concentración relajada
                            val detune = (v - 2) * 0.18

                            val voiceCurrL = sin(2.0 * PI * (f1 - detune) * t) +
                                0.25 * sin(2.0 * PI * (f1 * 2.0) * t)
                            val voiceCurrR = sin(2.0 * PI * (f1 + detune) * t) +
                                0.25 * cos(2.0 * PI * (f1 * 2.0) * t)

                            val voiceNextL = sin(2.0 * PI * (f2 - detune) * t) +
                                0.25 * sin(2.0 * PI * (f2 * 2.0) * t)
                            val voiceNextR = sin(2.0 * PI * (f2 + detune) * t) +
                                0.25 * cos(2.0 * PI * (f2 * 2.0) * t)

                            val voiceWeight = if (v == 0) 0.26 else 0.16
                            padLeft += voiceWeight * (blendCurr * voiceCurrL + blendNext * voiceNextL)
                            padRight += voiceWeight * (blendCurr * voiceCurrR + blendNext * voiceNextR)
                        }

                        // Gotas melódicas hipnóticas (Arpa / Celesta ambiental con eco estéreo)
                        val noteIndex = (t / noteIntervalSec).toLong()
                        if (noteIndex != lastNoteIndex) {
                            lastNoteIndex = noteIndex
                            prevMelodyFreq = currentMelodyFreq
                            // Selección determinista pero musicalmente variada
                            val pick = ((noteIndex * 3 + chordIdx * 2) % melodyNotes.size).toInt()
                            currentMelodyFreq = melodyNotes[pick]
                        }

                        val noteLocalTime = t - (noteIndex * noteIntervalSec)
                        // Ataque suave de 60ms y decaimiento exponencial sedoso
                        val attack = (noteLocalTime / 0.06).coerceIn(0.0, 1.0)
                        val decay = exp(-noteLocalTime * 1.85)
                        val bellEnv = attack * decay

                        val bellSignal = (sin(2.0 * PI * currentMelodyFreq * t) +
                            0.18 * sin(2.0 * PI * (currentMelodyFreq * 2.0) * t)) * bellEnv * 0.16

                        // Eco suave de la nota anterior en el canal opuesto
                        val echoDecay = exp(-noteLocalTime * 2.6)
                        val echoSignal = sin(2.0 * PI * prevMelodyFreq * t) * echoDecay * 0.07

                        // Paneo espacial lento para sensación envolvente 3D
                        val pan = 0.5 + 0.35 * sin(2.0 * PI * 0.09 * t)

                        val rawLeft = (padLeft * breathLfo * 0.36) + (bellSignal * pan) + (echoSignal * (1.0 - pan))
                        val rawRight = (padRight * breathLfo * 0.36) + (bellSignal * (1.0 - pan)) + (echoSignal * pan)

                        // Suavizado paso-bajo (Warmth Filter)
                        lpLeft += lpAlpha * (rawLeft - lpLeft)
                        lpRight += lpAlpha * (rawRight - lpRight)

                        // Volumen confortable (0.28 de amplitud máxima) para acompañar la lectura y el estudio
                        val MasterGain = 0.28 * masterFadeIn
                        val outL = (lpLeft * MasterGain).coerceIn(-0.95, 0.95)
                        val outR = (lpRight * MasterGain).coerceIn(-0.95, 0.95)

                        stereoBuffer[i * 2] = (outL * Short.MAX_VALUE).toInt().toShort()
                        stereoBuffer[i * 2 + 1] = (outR * Short.MAX_VALUE).toInt().toShort()

                        globalFrame++
                    }

                    audioTrack.write(stereoBuffer, 0, stereoBuffer.size)
                }
            } catch (_: Exception) {
                // Ignorar errores de audio en entornos sin hardware de sonido
            } finally {
                try {
                    audioTrack?.pause()
                    audioTrack?.flush()
                    audioTrack?.release()
                } catch (_: Exception) {}
            }
        }
    }

    private fun nextIdxSafe(idx: Int, size: Int): Int {
        return if (idx in 0 until size) idx else 0
    }

    private fun stopPlayback() {
        playbackJob?.cancel()
        playbackJob = null
    }
}
