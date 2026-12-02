package com.example.viewmodel

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.util.AisoOfflineEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.File

class TongueTwisterDuelViewModel : ViewModel() {
    private val _isRecordingP1 = MutableStateFlow(false)
    val isRecordingP1: StateFlow<Boolean> = _isRecordingP1.asStateFlow()

    private val _isRecordingP2 = MutableStateFlow(false)
    val isRecordingP2: StateFlow<Boolean> = _isRecordingP2.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var audioFileP1: File? = null
    private var audioFileP2: File? = null

    val hasAudioP1 = MutableStateFlow(false)
    val hasAudioP2 = MutableStateFlow(false)

    fun startRecording(context: Context, player: Int) {
        _error.value = null
        try {
            val fileName = if (player == 1) "duel_p1.mp4" else "duel_p2.mp4"
            val file = File(context.cacheDir, fileName)

            if (player == 1) audioFileP1 = file else audioFileP2 = file

            mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder?.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            if (player == 1) _isRecordingP1.value = true else _isRecordingP2.value = true
        } catch (e: Exception) {
            _error.value = "Error al iniciar la grabación J$player: ${e.message}"
            if (player == 1) _isRecordingP1.value = false else _isRecordingP2.value = false
        }
    }

    fun stopRecording(player: Int) {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            if (player == 1) {
                _isRecordingP1.value = false
                hasAudioP1.value = audioFileP1?.exists() == true
            } else {
                _isRecordingP2.value = false
                hasAudioP2.value = audioFileP2?.exists() == true
            }
        } catch (e: Exception) {
            _error.value = "Error al detener la grabación J$player: ${e.message}"
            if (player == 1) _isRecordingP1.value = false else _isRecordingP2.value = false
        }
    }

    fun analyzeDuel(twisterText: String) {
        val file1 = audioFileP1
        val file2 = audioFileP2
        if (file1?.exists() != true || file2?.exists() != true) {
            _error.value = "Ambos jugadores deben grabar su audio."
            return
        }
        _isAnalyzing.value = true
        _feedback.value = null
        _error.value = null
        viewModelScope.launch {
            try {
                val len1 = file1.length()
                val len2 = file2.length()
                val feedbackText = runCatching {
                    val bytes1 = file1.readBytes()
                    val bytes2 = file2.readBytes()
                    if (bytes1.isEmpty() || bytes2.isEmpty()) null else {
                        val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                        val prompt = """
                            Eres el Juez Maestro de Dicción AISO IA ('Los secretos del orador exitoso').
                            Escucha los dos audios adjuntos (primero Jugador 1, luego Jugador 2) compitiendo con este trabalenguas:
                            "$twisterText"
                            
                            Evalúa en español con formato emocionante y profesional:
                            1. Puntaje del Jugador 1 (Dicción, Velocidad y Precisión de 0 a 100) y análisis breve.
                            2. Puntaje del Jugador 2 (Dicción, Velocidad y Precisión de 0 a 100) y análisis breve.
                            3. Veredicto Oficial del Ganador del Duelo y un consejo práctico de articulación vocal para ambos.
                        """.trimIndent()
                        withTimeout(45_000L) {
                            model.generateContent(
                                content {
                                    inlineData(bytes1, "audio/mp4")
                                    inlineData(bytes2, "audio/mp4")
                                    text(prompt)
                                }
                            ).text?.trim()?.takeIf { it.isNotBlank() }
                        }
                    }
                }.getOrNull() ?: AisoOfflineEngine.evaluateTongueTwisterDuel(twisterText, len1, len2)

                _feedback.value = feedbackText
            } catch (e: Exception) {
                val len1 = file1.length()
                val len2 = file2.length()
                _feedback.value = AisoOfflineEngine.evaluateTongueTwisterDuel(twisterText, len1, len2)
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
        hasAudioP1.value = false
        hasAudioP2.value = false
    }

    override fun onCleared() {
        super.onCleared()
        mediaRecorder?.release()
        mediaRecorder = null
    }
}
