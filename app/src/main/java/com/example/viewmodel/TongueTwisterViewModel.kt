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

class TongueTwisterViewModel : ViewModel() {
    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isAnalyzing = MutableStateFlow(false)
    val isAnalyzing: StateFlow<Boolean> = _isAnalyzing.asStateFlow()

    private val _feedback = MutableStateFlow<String?>(null)
    val feedback: StateFlow<String?> = _feedback.asStateFlow()

    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    private var mediaRecorder: MediaRecorder? = null
    private var audioFile: File? = null

    fun startRecording(context: Context) {
        _error.value = null
        _feedback.value = null
        try {
            audioFile = File(context.cacheDir, "tongue_twister.mp4")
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
                setOutputFile(audioFile?.absolutePath)
                prepare()
                start()
            }
            _isRecording.value = true
        } catch (e: Exception) {
            _error.value = "Error al iniciar la grabación: ${e.message}"
            _isRecording.value = false
        }
    }

    fun stopRecordingAndAnalyze(twisterText: String, instruction: String) {
        try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            _isRecording.value = false
            val file = audioFile
            if (file != null && file.exists()) {
                analyzeAudio(file, twisterText, instruction)
            } else {
                _error.value = "No se pudo guardar el archivo de audio."
            }
        } catch (e: Exception) {
            _error.value = "Error al detener la grabación: ${e.message}"
            _isRecording.value = false
        }
    }

    private fun analyzeAudio(file: File, twisterText: String, instruction: String) {
        _isAnalyzing.value = true
        _feedback.value = null
        _error.value = null
        viewModelScope.launch {
            try {
                val feedbackText = runCatching {
                    val audioBytes = file.readBytes()
                    if (audioBytes.isEmpty()) null else {
                        val model = Firebase.ai.generativeModel(modelName = "gemini-3.8-flash")
                        val prompt = """
                            Eres AISO IA, entrenador experto en dicción, articulación fonética y agilidad verbal ('Los secretos del orador exitoso').
                            Escucha el audio adjunto donde el usuario pronuncia el siguiente trabalenguas:
                            - Trabalenguas objetivo: "$twisterText"
                            - Enfoque técnico: "$instruction"
                            
                            Evalúa en español con estructura clara:
                            1. Puntuación de Dicción, Ritmo y Claridad (0 a 100%).
                            2. Sílabas o fonemas que sonaron limpios vs aquellos donde hubo tropiezo o velocidad excesiva.
                            3. Ejercicio correctivo práctico del libro (como la técnica del lápiz entre los dientes o lectura silábica exagerada) para dominar este trabalenguas.
                        """.trimIndent()
                        withTimeout(40_000L) {
                            model.generateContent(
                                content {
                                    inlineData(audioBytes, "audio/mp4")
                                    text(prompt)
                                }
                            ).text?.trim()?.takeIf { it.isNotBlank() }
                        }
                    }
                }.getOrNull() ?: AisoOfflineEngine.evaluateTongueTwister(twisterText, instruction, file.length())

                _feedback.value = feedbackText
            } catch (e: Exception) {
                _feedback.value = AisoOfflineEngine.evaluateTongueTwister(twisterText, instruction, file.length())
            } finally {
                _isAnalyzing.value = false
            }
        }
    }

    fun clearFeedback() {
        _feedback.value = null
    }

    override fun onCleared() {
        super.onCleared()
        mediaRecorder?.release()
        mediaRecorder = null
    }
}
