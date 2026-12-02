package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.InlineData
import com.example.network.Part
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.util.UUID
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

data class StepByStepItem(
    val stepNumber: Int,
    val title: String,
    val estimatedMinutes: Int,
    val detailedInstruction: String,
    val subTasks: List<String>,
    val expectedOutcome: String,
    val commonMistakeWarning: String,
    val proTip: String,
    val adaptationSummary: String = "",
    val isFinalStep: Boolean = false
)

data class StepPhotoEvaluation(
    val status: String, // "APROBADO", "AJUSTAR", "ORIENTACION"
    val visualObservation: String,
    val nextActionAdvice: String
)

data class StepChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val stepNumber: Int,
    val isUser: Boolean,
    val text: String,
    val attachedBitmap: Bitmap? = null,
    val photoEvaluation: StepPhotoEvaluation? = null
)

data class StepByStepGuide(
    val id: String,
    val topic: String,
    val userContextOrTools: String = "",
    val difficultyLevel: String,
    val totalEstimatedTime: String,
    val estimatedTotalSteps: Int = 5,
    val overview: String,
    val materialsNeeded: List<String>,
    val checkedMaterials: Set<Int> = emptySet(),
    val steps: List<StepByStepItem>,
    val currentStepIndex: Int = 0,
    val completedSteps: Set<Int> = emptySet(),
    val checkedSubTasksByStep: Map<Int, Set<Int>> = emptyMap(),
    val isGuideFinished: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

class StepByStepViewModel : ViewModel() {

    companion object {
        private const val TAG = "StepByStepViewModel"
        private const val PREFS_NAME = "aiso_step_by_step_live_v2_prefs"
        private const val KEY_SAVED_GUIDES = "saved_live_guides_json"
    }

    val difficultyLevels = listOf(
        "Principiante (Explicado al detalle)",
        "Intermedio (Directo y técnico)",
        "Avanzado (Precisión profesional)"
    )

    val quickStepHelpPrompts = listOf(
        "❓ Explícame exactamente cómo hacer esta parte con más detalle",
        "🛠️ No tengo esta herramienta o ingrediente, ¿qué alternativa uso ahora?",
        "⚠️ Me salió algo diferente en este paso, ¿cómo lo corrijo antes de seguir?",
        "✅ ¿Qué señal exacta debo ver o medir para saber que este paso quedó perfecto?"
    )

    private val _selectedDifficulty = MutableStateFlow(difficultyLevels.first())
    val selectedDifficulty: StateFlow<String> = _selectedDifficulty.asStateFlow()

    // Inicia en null para que al entrar el usuario vaya directo a escribir qué quiere hacer (sin Guía Activa pre-cargada)
    private val _currentGuide = MutableStateFlow<StepByStepGuide?>(null)
    val currentGuide: StateFlow<StepByStepGuide?> = _currentGuide.asStateFlow()

    private val _savedGuides = MutableStateFlow<List<StepByStepGuide>>(emptyList())
    val savedGuides: StateFlow<List<StepByStepGuide>> = _savedGuides.asStateFlow()

    private val _initialSetupBitmap = MutableStateFlow<Bitmap?>(null)
    val initialSetupBitmap: StateFlow<Bitmap?> = _initialSetupBitmap.asStateFlow()

    private val _isGeneratingGuide = MutableStateFlow(false)
    val isGeneratingGuide: StateFlow<Boolean> = _isGeneratingGuide.asStateFlow()

    private val _isGeneratingNextStep = MutableStateFlow(false)
    val isGeneratingNextStep: StateFlow<Boolean> = _isGeneratingNextStep.asStateFlow()

    private val _isAnalyzingPhoto = MutableStateFlow(false)
    val isAnalyzingPhoto: StateFlow<Boolean> = _isAnalyzingPhoto.asStateFlow()

    private val _isChatLoading = MutableStateFlow(false)
    val isChatLoading: StateFlow<Boolean> = _isChatLoading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _stepBitmaps = MutableStateFlow<Map<Int, Bitmap>>(emptyMap())
    val stepBitmaps: StateFlow<Map<Int, Bitmap>> = _stepBitmaps.asStateFlow()

    private val _stepPhotoEvaluations = MutableStateFlow<Map<Int, StepPhotoEvaluation>>(emptyMap())
    val stepPhotoEvaluations: StateFlow<Map<Int, StepPhotoEvaluation>> = _stepPhotoEvaluations.asStateFlow()

    private val _chatMessagesByGuide = MutableStateFlow<Map<String, List<StepChatMessage>>>(emptyMap())
    val chatMessagesByGuide: StateFlow<Map<String, List<StepChatMessage>>> = _chatMessagesByGuide.asStateFlow()

    private val initialSessionSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "topic" to Schema.string("Título técnico y específico de lo que el usuario va a realizar"),
                "totalEstimatedTime" to Schema.string("Tiempo total realista estimado, ej. 35 minutos"),
                "estimatedTotalSteps" to Schema.integer("Cantidad total estimada de pasos que tomará completar toda la tarea, entre 4 y 8"),
                "overview" to Schema.string("Diagnóstico técnico inicial y enfoque exacto que seguiremos para lograr el objetivo"),
                "materialsNeeded" to Schema.array(
                    Schema.string("Material, herramienta, ingrediente o requisito específico con medidas o cantidades exactas")
                ),
                "firstStep" to Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string("Título técnico y accionable del Paso 1 (prohibido poner títulos genéricos como 'Preparar entorno')"),
                        "estimatedMinutes" to Schema.integer("Minutos estimados para ejecutar el Paso 1"),
                        "detailedInstruction" to Schema.string("Instrucción técnica detallada, con medidas, posiciones, cantidades, comandos o movimientos exactos para ejecutar el Paso 1"),
                        "subTasks" to Schema.array(
                            Schema.string("Acción técnica concreta y verificable dentro del Paso 1")
                        ),
                        "expectedOutcome" to Schema.string("Indicador físico, visual o funcional exacto de que el Paso 1 quedó bien ejecutado"),
                        "commonMistakeWarning" to Schema.string("Error técnico específico de esta temática que suele ocurrir en el Paso 1 y cómo evitarlo"),
                        "proTip" to Schema.string("Secreto técnico profesional específico para este Paso 1"),
                        "adaptationSummary" to Schema.string("Cómo este Paso 1 toma en cuenta los materiales, foto o contexto indicado por el usuario")
                    )
                )
            )
        )
    }

    private val nextStepSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "stepNumber" to Schema.integer("Número de este nuevo paso"),
                "title" to Schema.string("Título técnico concreto y accionable de este paso"),
                "estimatedMinutes" to Schema.integer("Minutos estimados para este paso"),
                "detailedInstruction" to Schema.string("Instrucción técnica exacta para ejecutar este paso, adaptada a lo que el usuario hizo, preguntó o mostró en su foto del paso anterior"),
                "subTasks" to Schema.array(
                    Schema.string("Micro-acción técnica concreta y verificable de este paso")
                ),
                "expectedOutcome" to Schema.string("Cómo comprobar con exactitud que este paso quedó bien hecho"),
                "commonMistakeWarning" to Schema.string("Error técnico específico a evitar en este paso"),
                "proTip" to Schema.string("Consejo experto específico para este paso"),
                "adaptationSummary" to Schema.string("Breve nota explicando cómo la IA adaptó este paso según la foto, duda o avance del paso previo"),
                "isFinalStep" to Schema.boolean("true únicamente si con este paso se concluye por completo toda la tarea; false si aún faltan pasos posteriores")
            )
        )
    }

    private val photoEvalSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "status" to Schema.string("Usa exactamente uno de estos valores: APROBADO, AJUSTAR, ORIENTACION"),
                "visualObservation" to Schema.string("Qué observas con precisión técnica en la foto respecto al paso que el usuario está ejecutando"),
                "nextActionAdvice" to Schema.string("Indicación técnica directa sobre qué corregir ahora mismo o cómo esto prepara el siguiente paso")
            )
        )
    }

    // Modelos Firebase AI Logic (Firebase.ai) con respaldo primario (gemini-3.8-flash) y lite (gemini-3.5-flash-lite)
    private val initialSessionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = initialSessionSchema
                temperature = 0.35f
            }
        )
    }

    private val initialSessionLiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = initialSessionSchema
                temperature = 0.35f
            }
        )
    }

    private val nextStepModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nextStepSchema
                temperature = 0.35f
            }
        )
    }

    private val nextStepLiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = nextStepSchema
                temperature = 0.35f
            }
        )
    }

    private val photoEvalModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = photoEvalSchema
                temperature = 0.3f
            }
        )
    }

    private val photoEvalLiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = photoEvalSchema
                temperature = 0.3f
            }
        )
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.5f
            }
        )
    }

    private var isInitialized = false

    fun initializeIfNeeded(context: Context) {
        if (isInitialized) return
        isInitialized = true
        _savedGuides.value = loadGuidesFromPrefs(context)
    }

    fun selectDifficulty(level: String) {
        _selectedDifficulty.value = level
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun startNewTaskPrompt() {
        _currentGuide.value = null
        _initialSetupBitmap.value = null
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun onInitialSetupCameraBitmap(bitmap: Bitmap) {
        _initialSetupBitmap.value = scaleBitmapDown(bitmap, 1024)
    }

    fun onInitialSetupGalleryUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (bmp != null) {
                _initialSetupBitmap.value = scaleBitmapDown(bmp, 1024)
            }
        }
    }

    fun clearInitialSetupBitmap() {
        _initialSetupBitmap.value = null
    }

    fun selectSavedGuide(guide: StepByStepGuide) {
        _currentGuide.value = guide
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun deleteSavedGuide(context: Context, guideId: String) {
        val updated = _savedGuides.value.filterNot { it.id == guideId }
        _savedGuides.value = updated
        if (_currentGuide.value?.id == guideId) {
            _currentGuide.value = null
        }
        saveGuidesToPrefs(context, updated)
    }

    fun toggleMaterialChecked(context: Context, materialIndex: Int) {
        val guide = _currentGuide.value ?: return
        val newChecked = if (guide.checkedMaterials.contains(materialIndex)) {
            guide.checkedMaterials - materialIndex
        } else {
            guide.checkedMaterials + materialIndex
        }
        updateAndPersistCurrentGuide(context, guide.copy(checkedMaterials = newChecked))
    }

    fun toggleSubTaskChecked(context: Context, stepNumber: Int, subTaskIndex: Int) {
        val guide = _currentGuide.value ?: return
        val currentSet = guide.checkedSubTasksByStep[stepNumber] ?: emptySet()
        val newSet = if (currentSet.contains(subTaskIndex)) {
            currentSet - subTaskIndex
        } else {
            currentSet + subTaskIndex
        }
        val updatedMap = guide.checkedSubTasksByStep.toMutableMap().apply {
            put(stepNumber, newSet)
        }
        updateAndPersistCurrentGuide(context, guide.copy(checkedSubTasksByStep = updatedMap))
    }

    fun goToStep(context: Context, stepIndex: Int) {
        val guide = _currentGuide.value ?: return
        val validIndex = stepIndex.coerceIn(0, (guide.steps.size - 1).coerceAtLeast(0))
        updateAndPersistCurrentGuide(context, guide.copy(currentStepIndex = validIndex))
    }

    /**
     * Inicia una sesión Paso a Paso en vivo con Firebase AI Logic:
     * Genera la lista específica de materiales/herramientas con medidas y el PASO 1 técnico real.
     */
    fun startLiveStepSession(
        context: Context,
        rawGoal: String,
        userToolsOrContext: String = ""
    ) {
        val cleanGoal = rawGoal.trim()
        val cleanContext = userToolsOrContext.trim()
        if (cleanGoal.isBlank() || _isGeneratingGuide.value) return

        _isGeneratingGuide.value = true
        _errorMessage.value = null
        _statusMessage.value = "Conectando con AISO IA para diseñar el Paso 1 de «$cleanGoal»..."

        val setupBitmap = _initialSetupBitmap.value
        val level = _selectedDifficulty.value

        viewModelScope.launch {
            try {
                val prompt = """
                    Eres un maestro especialista técnico, práctico y mentor en tiempo real.
                    El usuario quiere hacer exactamente lo siguiente: "$cleanGoal".
                    ${if (cleanContext.isNotBlank()) "Herramientas, ingredientes o situación actual declarada por el usuario: \"$cleanContext\"." else ""}
                    ${if (setupBitmap != null) "El usuario también adjuntó una fotografía inicial de sus materiales, espacio o situación actual. Analízala al diseñar los materiales y el Paso 1." else ""}
                    Nivel de detalle solicitado: "$level".

                    REGLAS ESTRICTAS DE CALIDAD (PROHIBIDO SER OBVIO O GENÉRICO):
                    1. NO inventes pasos vacíos ni obvios como "Reúne los materiales en una mesa limpia" o "Prepárate mentalmente".
                    2. Entra DIRECTO a la primera acción técnica real de "$cleanGoal" con medidas, proporciones, temperaturas, comandos, ángulos, piezas o acciones concretas de esa temática.
                    3. En `materialsNeeded`, especifica cantidades, medidas o herramientas reales para "$cleanGoal" (y adáptalas a "$cleanContext" si el usuario lo especificó).
                    4. Este motor funciona UN PASO A LA VEZ: entrega ahora únicamente el PASO 1 (`firstStep`) ultra detallado y accionable, e indica en `estimatedTotalSteps` cuántos pasos en total tomará la tarea completa (entre 4 y 7 pasos).

                    Devuelve un objeto JSON válido con las claves exactas: "topic", "totalEstimatedTime", "estimatedTotalSteps", "overview", "materialsNeeded", y "firstStep" (con "title", "estimatedMinutes", "detailedInstruction", "subTasks", "expectedOutcome", "commonMistakeWarning", "proTip", "adaptationSummary").
                """.trimIndent()

                var parsedGuide: StepByStepGuide? = null
                var lastErr: Exception? = null

                for (model in listOf(initialSessionModel, initialSessionLiteModel)) {
                    try {
                        val response = withTimeout(60_000L) {
                            if (setupBitmap != null) {
                                model.generateContent(
                                    content {
                                        image(setupBitmap)
                                        text(prompt)
                                    }
                                )
                            } else {
                                model.generateContent(prompt)
                            }
                        }
                        val rawJson = extractCleanJsonObject(response.text.orEmpty())
                        if (rawJson.isNotBlank()) {
                            parsedGuide = parseInitialSessionFromJson(
                                jsonText = rawJson,
                                fallbackGoal = cleanGoal,
                                userContext = cleanContext,
                                level = level
                            )
                            break
                        }
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                        lastErr = e
                    } catch (e: Exception) {
                        Log.e(TAG, "Fallo en modelo estructurado inicial, probando siguiente modelo", e)
                        lastErr = e
                    }
                }

                // Respaldo adicional con GeminiClient.chat (Firebase AI Logic sin restricción de schema estricto)
                if (parsedGuide == null) {
                    val parts = mutableListOf<Part>()
                    if (setupBitmap != null) {
                        parts.add(
                            Part(
                                inlineData = InlineData(
                                    mimeType = "image/jpeg",
                                    data = bitmapToBase64Jpeg(setupBitmap)
                                )
                            )
                        )
                    }
                    parts.add(Part(text = prompt))
                    val rawReply = GeminiClient.chat(
                        contents = listOf(Content(role = "user", parts = parts)),
                        systemPrompt = "Devuelve ÚNICAMENTE un objeto JSON válido sin bloques markdown con la estructura solicitada."
                    )
                    val cleanJson = extractCleanJsonObject(rawReply)
                    if (cleanJson.isNotBlank()) {
                        parsedGuide = parseInitialSessionFromJson(
                            jsonText = cleanJson,
                            fallbackGoal = cleanGoal,
                            userContext = cleanContext,
                            level = level
                        )
                    }
                }

                if (parsedGuide != null) {
                    _stepBitmaps.value = if (setupBitmap != null) mapOf(1 to setupBitmap) else emptyMap()
                    _stepPhotoEvaluations.value = emptyMap()
                    _initialSetupBitmap.value = null
                    updateAndPersistCurrentGuide(context, parsedGuide)
                    _statusMessage.value = null
                } else {
                    throw lastErr ?: IllegalStateException("No se recibió respuesta de AISO IA.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout generating initial step session", e)
                _errorMessage.value = "La conexión con AISO IA tardó más de 60 segundos. Toca Iniciar Paso 1 para reintentar."
                _statusMessage.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generating initial step session", e)
                _errorMessage.value = "No se pudo conectar con AISO IA (${e.localizedMessage ?: "revisa tu conexión"}). Toca Iniciar Paso 1 nuevamente."
                _statusMessage.value = null
            } finally {
                _isGeneratingGuide.value = false
            }
        }
    }

    /**
     * Genera en vivo el SIGUIENTE PASO (Paso N+1) adaptado al chat y foto del paso actual.
     */
    fun generateNextAdaptiveStep(
        context: Context,
        userProgressNote: String = ""
    ) {
        val guide = _currentGuide.value ?: return
        val currentStep = guide.steps.getOrNull(guide.currentStepIndex) ?: return
        if (_isGeneratingNextStep.value) return

        if (guide.currentStepIndex < guide.steps.size - 1 && userProgressNote.isBlank()) {
            val updatedCompleted = guide.completedSteps + currentStep.stepNumber
            updateAndPersistCurrentGuide(
                context,
                guide.copy(
                    completedSteps = updatedCompleted,
                    currentStepIndex = guide.currentStepIndex + 1
                )
            )
            return
        }

        if (currentStep.isFinalStep) {
            val updatedCompleted = guide.completedSteps + currentStep.stepNumber
            updateAndPersistCurrentGuide(
                context,
                guide.copy(
                    completedSteps = updatedCompleted,
                    isGuideFinished = true
                )
            )
            return
        }

        _isGeneratingNextStep.value = true
        _errorMessage.value = null
        val nextStepNumber = currentStep.stepNumber + 1
        _statusMessage.value = "AISO IA está diseñando el Paso $nextStepNumber según tu avance en el Paso ${currentStep.stepNumber}..."

        val currentStepPhoto = _stepBitmaps.value[currentStep.stepNumber]
        val currentPhotoEval = _stepPhotoEvaluations.value[currentStep.stepNumber]
        val stepChatHistory = _chatMessagesByGuide.value[guide.id]
            .orEmpty()
            .filter { it.stepNumber == currentStep.stepNumber }

        viewModelScope.launch {
            try {
                val previousStepsSummary = guide.steps.take(guide.currentStepIndex + 1).joinToString("\n") { s ->
                    "- Paso ${s.stepNumber}: ${s.title} -> ${s.detailedInstruction}"
                }

                val chatTranscript = if (stepChatHistory.isEmpty()) {
                    "El usuario ejecutó este paso sin reportar bloqueos en el chat."
                } else {
                    stepChatHistory.joinToString("\n") { msg ->
                        val author = if (msg.isUser) "Usuario" else "IA"
                        "$author: ${msg.text}"
                    }
                }

                val photoContextText = if (currentPhotoEval != null) {
                    "Evaluación visual de la foto subida en el Paso ${currentStep.stepNumber}: [${currentPhotoEval.status}] Observación: ${currentPhotoEval.visualObservation}. Consejo dado: ${currentPhotoEval.nextActionAdvice}."
                } else {
                    "No se subió foto en el Paso ${currentStep.stepNumber}."
                }

                val prompt = """
                    Eres el motor adaptativo Paso a Paso de AISO IA.
                    TAREA OBJETIVO: "${guide.topic}"
                    CONTEXTO / HERRAMIENTAS DEL USUARIO: "${guide.userContextOrTools.ifBlank { "Estándar para la tarea" }}"
                    NIVEL: "${guide.difficultyLevel}"
                    TOTAL DE PASOS ESTIMADOS AL INICIO: ${guide.estimatedTotalSteps}

                    PASOS YA EJECUTADOS HASTA AHORA:
                    $previousStepsSummary

                    LO QUE OCURRIÓ EN EL PASO ${currentStep.stepNumber} RECIÉN EJECUTADO:
                    - Conversación en el chat del Paso ${currentStep.stepNumber}:
                    $chatTranscript
                    - Diagnóstico de foto del Paso ${currentStep.stepNumber}:
                    $photoContextText
                    ${if (userProgressNote.isNotBlank()) "- Comentario del usuario al pedir el siguiente paso: \"$userProgressNote\"" else ""}

                    TU MISIÓN AHORA:
                    Genera el PASO $nextStepNumber de esta tarea.
                    REGLAS OBLIGATORIAS:
                    1. Prohibido generar texto obvio o genérico. Da instrucciones técnicas exactas para "${guide.topic}" (medidas, tiempos, piezas, código, movimientos o ajustes concretos).
                    2. ADAPTA este Paso $nextStepNumber a lo que ocurrió en el Paso ${currentStep.stepNumber}.
                    3. En `adaptationSummary`, explica en 1 frase cómo conectaste este Paso $nextStepNumber con el avance real del usuario.
                    4. Si este Paso $nextStepNumber ya completa toda la tarea "${guide.topic}", marca `isFinalStep = true`; si aún faltan pasos después de este, marca `isFinalStep = false`.

                    Devuelve un objeto JSON válido con las claves exactas: "stepNumber", "title", "estimatedMinutes", "detailedInstruction", "subTasks", "expectedOutcome", "commonMistakeWarning", "proTip", "adaptationSummary", "isFinalStep".
                """.trimIndent()

                var newStep: StepByStepItem? = null
                var lastErr: Exception? = null

                for (model in listOf(nextStepModel, nextStepLiteModel)) {
                    try {
                        val response = withTimeout(60_000L) {
                            if (currentStepPhoto != null) {
                                model.generateContent(
                                    content {
                                        image(currentStepPhoto)
                                        text(prompt)
                                    }
                                )
                            } else {
                                model.generateContent(prompt)
                            }
                        }
                        val cleanJson = extractCleanJsonObject(response.text.orEmpty())
                        if (cleanJson.isNotBlank()) {
                            newStep = parseNextStepFromJson(
                                jsonText = cleanJson,
                                expectedStepNumber = nextStepNumber,
                                totalEstimatedSteps = guide.estimatedTotalSteps
                            )
                            break
                        }
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                        lastErr = e
                    } catch (e: Exception) {
                        Log.e(TAG, "Fallo en modelo de siguiente paso, probando respaldo", e)
                        lastErr = e
                    }
                }

                if (newStep == null) {
                    val parts = mutableListOf<Part>()
                    if (currentStepPhoto != null) {
                        parts.add(
                            Part(
                                inlineData = InlineData(
                                    mimeType = "image/jpeg",
                                    data = bitmapToBase64Jpeg(currentStepPhoto)
                                )
                            )
                        )
                    }
                    parts.add(Part(text = prompt))
                    val rawReply = GeminiClient.chat(
                        contents = listOf(Content(role = "user", parts = parts)),
                        systemPrompt = "Devuelve ÚNICAMENTE un objeto JSON válido sin bloques markdown con la estructura del siguiente paso."
                    )
                    val cleanJson = extractCleanJsonObject(rawReply)
                    if (cleanJson.isNotBlank()) {
                        newStep = parseNextStepFromJson(
                            jsonText = cleanJson,
                            expectedStepNumber = nextStepNumber,
                            totalEstimatedSteps = guide.estimatedTotalSteps
                        )
                    }
                }

                if (newStep != null) {
                    val keptSteps = guide.steps.take(guide.currentStepIndex + 1)
                    val updatedSteps = keptSteps + newStep
                    val updatedCompleted = guide.completedSteps + currentStep.stepNumber
                    val newEstimatedTotal = maxOf(guide.estimatedTotalSteps, updatedSteps.size)

                    updateAndPersistCurrentGuide(
                        context,
                        guide.copy(
                            steps = updatedSteps,
                            completedSteps = updatedCompleted,
                            currentStepIndex = updatedSteps.lastIndex,
                            estimatedTotalSteps = newEstimatedTotal
                        )
                    )
                    _statusMessage.value = null
                } else {
                    throw lastErr ?: IllegalStateException("No se pudo generar el Paso $nextStepNumber.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout generating adaptive next step", e)
                _errorMessage.value = "La IA tardó más de 60 segundos en generar el Paso $nextStepNumber. Toca de nuevo para reintentar."
                _statusMessage.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed generating adaptive next step", e)
                _errorMessage.value = "Error al generar el Paso $nextStepNumber con AISO IA (${e.localizedMessage ?: "revisa tu conexión"}). Intenta nuevamente."
                _statusMessage.value = null
            } finally {
                _isGeneratingNextStep.value = false
            }
        }
    }

    fun adaptCurrentStepWithAi(context: Context, adaptationRequest: String) {
        val cleanReq = adaptationRequest.trim()
        val guide = _currentGuide.value ?: return
        val currentStep = guide.steps.getOrNull(guide.currentStepIndex) ?: return
        if (cleanReq.isBlank() || _isGeneratingNextStep.value) return

        _isGeneratingNextStep.value = true
        _errorMessage.value = null
        _statusMessage.value = "Adaptando el Paso ${currentStep.stepNumber} a tu situación real con AISO IA..."

        val currentPhoto = _stepBitmaps.value[currentStep.stepNumber]

        viewModelScope.launch {
            try {
                val prompt = """
                    El usuario está ejecutando la tarea: "${guide.topic}".
                    Actualmente está en el PASO ${currentStep.stepNumber}: "${currentStep.title}".
                    Instrucción original del paso: "${currentStep.detailedInstruction}".

                    El usuario pide ADAPTAR este mismo Paso ${currentStep.stepNumber} por la siguiente razón:
                    "$cleanReq"

                    Reescribe el PASO ${currentStep.stepNumber} completamente adaptado a la situación real del usuario, manteniendo rigor técnico y especificidad para "${guide.topic}".
                    Devuelve un objeto JSON válido con las claves: "stepNumber", "title", "estimatedMinutes", "detailedInstruction", "subTasks", "expectedOutcome", "commonMistakeWarning", "proTip", "adaptationSummary", "isFinalStep".
                """.trimIndent()

                var adaptedStep: StepByStepItem? = null
                for (model in listOf(nextStepModel, nextStepLiteModel)) {
                    try {
                        val response = withTimeout(60_000L) {
                            if (currentPhoto != null) {
                                model.generateContent(
                                    content {
                                        image(currentPhoto)
                                        text(prompt)
                                    }
                                )
                            } else {
                                model.generateContent(prompt)
                            }
                        }
                        val cleanJson = extractCleanJsonObject(response.text.orEmpty())
                        if (cleanJson.isNotBlank()) {
                            adaptedStep = parseNextStepFromJson(
                                jsonText = cleanJson,
                                expectedStepNumber = currentStep.stepNumber,
                                totalEstimatedSteps = guide.estimatedTotalSteps
                            )
                            break
                        }
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Error en modelo al adaptar paso actual", e)
                    }
                }

                if (adaptedStep != null) {
                    val updatedSteps = guide.steps.toMutableList().apply {
                        set(guide.currentStepIndex, adaptedStep)
                    }
                    val clearedSubTasks = guide.checkedSubTasksByStep.toMutableMap().apply {
                        remove(currentStep.stepNumber)
                    }

                    updateAndPersistCurrentGuide(
                        context,
                        guide.copy(
                            steps = updatedSteps,
                            checkedSubTasksByStep = clearedSubTasks
                        )
                    )
                    appendChatMessage(
                        guide.id,
                        StepChatMessage(
                            stepNumber = currentStep.stepNumber,
                            isUser = false,
                            text = "🔄 He actualizado la tarjeta del Paso ${currentStep.stepNumber} («${adaptedStep.title}») adaptándola a lo que me indicaste: ${adaptedStep.adaptationSummary}"
                        )
                    )
                    _statusMessage.value = null
                } else {
                    throw IllegalStateException("No se pudo adaptar el paso.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error adapting current step", e)
                _errorMessage.value = "No se pudo adaptar el paso en este momento: ${e.localizedMessage ?: "error de red"}."
                _statusMessage.value = null
            } finally {
                _isGeneratingNextStep.value = false
            }
        }
    }

    fun onStepCameraPhotoCaptured(bitmap: Bitmap, userQuestion: String = "") {
        val guide = _currentGuide.value ?: return
        val activeStep = guide.steps.getOrNull(guide.currentStepIndex) ?: return
        val scaled = scaleBitmapDown(bitmap, 1024)
        _stepBitmaps.value = _stepBitmaps.value.toMutableMap().apply {
            put(activeStep.stepNumber, scaled)
        }
        analyzeStepPhotoWithAi(scaled, userQuestion)
    }

    fun onStepGalleryImageSelected(context: Context, uri: Uri, userQuestion: String = "") {
        val guide = _currentGuide.value ?: return
        val activeStep = guide.steps.getOrNull(guide.currentStepIndex) ?: return

        viewModelScope.launch {
            val bitmap = withContext(Dispatchers.IO) {
                try {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } catch (_: Exception) {
                    null
                }
            }
            if (bitmap != null) {
                val scaled = scaleBitmapDown(bitmap, 1024)
                _stepBitmaps.value = _stepBitmaps.value.toMutableMap().apply {
                    put(activeStep.stepNumber, scaled)
                }
                analyzeStepPhotoWithAi(scaled, userQuestion)
            } else {
                _errorMessage.value = "No se pudo abrir la imagen seleccionada."
            }
        }
    }

    fun analyzeStepPhotoWithAi(bitmap: Bitmap, userNote: String = "") {
        val guide = _currentGuide.value ?: return
        val activeStep = guide.steps.getOrNull(guide.currentStepIndex) ?: return
        if (_isAnalyzingPhoto.value) return

        _isAnalyzingPhoto.value = true
        _errorMessage.value = null
        val userPromptDisplay = if (userNote.isNotBlank()) {
            "📸 Foto subida en el Paso ${activeStep.stepNumber}: $userNote"
        } else {
            "📸 Subí una foto de lo que estoy haciendo en el Paso ${activeStep.stepNumber} (${activeStep.title}). ¿Cómo lo ves?"
        }
        appendChatMessage(
            guide.id,
            StepChatMessage(
                stepNumber = activeStep.stepNumber,
                isUser = true,
                text = userPromptDisplay,
                attachedBitmap = bitmap
            )
        )

        viewModelScope.launch {
            try {
                val prompt = """
                    El usuario está realizando la tarea: "${guide.topic}".
                    Está ejecutando el PASO ${activeStep.stepNumber}: "${activeStep.title}".
                    Instrucción técnica del paso: "${activeStep.detailedInstruction}".
                    Resultado esperado del paso: "${activeStep.expectedOutcome}".
                    Punto crítico / error a vigilar: "${activeStep.commonMistakeWarning}".
                    Nota del usuario junto con la foto: "${userNote.ifBlank { "Revisa mi foto y dime si voy bien o qué debo ajustar antes del siguiente paso." }}"

                    Analiza con precisión técnica la imagen subida:
                    1. Si la imagen muestra que el paso está bien ejecutado, usa status = "APROBADO".
                    2. Si observas algo que corregir o ajustar en este paso, usa status = "AJUSTAR".
                    3. Si el usuario muestra sus piezas/ingredientes/pantalla para pedir orientación de cómo ejecutarlo, usa status = "ORIENTACION".
                    Devuelve un objeto JSON válido con "status", "visualObservation" y "nextActionAdvice".
                """.trimIndent()

                var evaluation: StepPhotoEvaluation? = null
                for (model in listOf(photoEvalModel, photoEvalLiteModel)) {
                    try {
                        val response = withTimeout(60_000L) {
                            model.generateContent(
                                content {
                                    image(bitmap)
                                    text(prompt)
                                }
                            )
                        }
                        val cleanJson = extractCleanJsonObject(response.text.orEmpty())
                        if (cleanJson.isNotBlank()) {
                            val json = JSONObject(cleanJson)
                            evaluation = StepPhotoEvaluation(
                                status = json.optString("status", "ORIENTACION").uppercase(),
                                visualObservation = json.optString("visualObservation", ""),
                                nextActionAdvice = json.optString("nextActionAdvice", "")
                            )
                            break
                        }
                    } catch (e: CancellationException) {
                        if (e !is TimeoutCancellationException) throw e
                    } catch (e: Exception) {
                        Log.e(TAG, "Error en modelo de evaluación de foto, probando respaldo", e)
                    }
                }

                if (evaluation != null) {
                    _stepPhotoEvaluations.value = _stepPhotoEvaluations.value.toMutableMap().apply {
                        put(activeStep.stepNumber, evaluation)
                    }

                    val badge = when (evaluation.status) {
                        "APROBADO" -> "✅ PASO ${activeStep.stepNumber} APROBADO POR VISIÓN IA"
                        "AJUSTAR" -> "⚠️ AJUSTE TÉCNICO DETECTADO EN TU FOTO"
                        else -> "💡 ORIENTACIÓN VISUAL PARA ESTE PASO"
                    }

                    appendChatMessage(
                        guide.id,
                        StepChatMessage(
                            stepNumber = activeStep.stepNumber,
                            isUser = false,
                            text = "$badge\n\n👁️ Lo que observo en tu foto: ${evaluation.visualObservation}\n\n👉 Qué hacer ahora: ${evaluation.nextActionAdvice}\n\n(Tomaré en cuenta esta foto al generar tu Paso ${activeStep.stepNumber + 1}).",
                            photoEvaluation = evaluation
                        )
                    )
                } else {
                    throw IllegalStateException("No se pudo analizar la foto.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout analyzing step photo", e)
                _errorMessage.value = "El análisis de la foto tardó más de 60 segundos. Puedes intentar subirla de nuevo."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error analyzing step photo", e)
                _errorMessage.value = "Error al analizar la foto con AISO IA: ${e.localizedMessage ?: "revisa tu conexión"}."
            } finally {
                _isAnalyzingPhoto.value = false
            }
        }
    }

    fun sendStepChatMessage(userQuestion: String) {
        val cleanQuestion = userQuestion.trim()
        val guide = _currentGuide.value ?: return
        val activeStep = guide.steps.getOrNull(guide.currentStepIndex) ?: return
        if (cleanQuestion.isBlank() || _isChatLoading.value) return

        _isChatLoading.value = true
        _errorMessage.value = null
        appendChatMessage(
            guide.id,
            StepChatMessage(
                stepNumber = activeStep.stepNumber,
                isUser = true,
                text = cleanQuestion
            )
        )

        val currentStepBitmap = _stepBitmaps.value[activeStep.stepNumber]
        val previousMessages = _chatMessagesByGuide.value[guide.id]
            .orEmpty()
            .filter { it.stepNumber == activeStep.stepNumber }
            .takeLast(6)
            .joinToString("\n") { m ->
                "${if (m.isUser) "Usuario" else "IA"}: ${m.text}"
            }

        viewModelScope.launch {
            try {
                val prompt = """
                    Eres el Mentor Técnico en Vivo de AISO IA.
                    El usuario está ejecutando la tarea: "${guide.topic}".
                    Contexto/herramientas del usuario: "${guide.userContextOrTools.ifBlank { "Estándar" }}".
                    Se encuentra ejecutando el PASO ${activeStep.stepNumber}: "${activeStep.title}".
                    Instrucción del paso: "${activeStep.detailedInstruction}".
                    Acciones del paso: ${activeStep.subTasks.joinToString("; ")}.
                    Resultado esperado: "${activeStep.expectedOutcome}".

                    Historial reciente de este paso:
                    $previousMessages

                    Nueva consulta o comentario del usuario en este paso:
                    "$cleanQuestion"

                    Responde en español con máxima precisión técnica y práctica (máximo 130 palabras), resolviendo exactamente su duda sobre "${guide.topic}" en este Paso ${activeStep.stepNumber}. Recuerda que lo que acuerden aquí se usará para adaptar el Paso ${activeStep.stepNumber + 1}.
                """.trimIndent()

                var replyText = ""
                try {
                    replyText = withTimeout(60_000L) {
                        if (currentStepBitmap != null) {
                            chatModel.generateContent(
                                content {
                                    image(currentStepBitmap)
                                    text(prompt)
                                }
                            ).text?.trim().orEmpty()
                        } else {
                            chatModel.generateContent(prompt).text?.trim().orEmpty()
                        }
                    }
                } catch (e: CancellationException) {
                    if (e !is TimeoutCancellationException) throw e
                } catch (e: Exception) {
                    Log.e(TAG, "Fallo en chatModel primario, usando GeminiClient.chat", e)
                }

                if (replyText.isBlank()) {
                    val parts = mutableListOf<Part>()
                    if (currentStepBitmap != null) {
                        parts.add(
                            Part(
                                inlineData = InlineData(
                                    mimeType = "image/jpeg",
                                    data = bitmapToBase64Jpeg(currentStepBitmap)
                                )
                            )
                        )
                    }
                    parts.add(Part(text = cleanQuestion))
                    replyText = GeminiClient.chat(
                        contents = listOf(Content(role = "user", parts = parts)),
                        systemPrompt = prompt
                    )
                }

                if (replyText.isBlank()) {
                    throw IllegalStateException("Respuesta vacía del modelo.")
                }

                appendChatMessage(
                    guide.id,
                    StepChatMessage(
                        stepNumber = activeStep.stepNumber,
                        isUser = false,
                        text = replyText
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout in step chat", e)
                _errorMessage.value = "La respuesta del chat tardó más de 60 segundos. Intenta enviar tu pregunta nuevamente."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error in step chat", e)
                _errorMessage.value = "No se pudo obtener respuesta de AISO IA (${e.localizedMessage ?: "error de conexión"})."
            } finally {
                _isChatLoading.value = false
            }
        }
    }

    private fun extractCleanJsonObject(raw: String): String {
        val trimmed = raw.trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) {
            trimmed.substring(start, end + 1)
        } else {
            ""
        }
    }

    private fun bitmapToBase64Jpeg(bitmap: Bitmap): String {
        val out = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    private fun updateAndPersistCurrentGuide(context: Context, updated: StepByStepGuide) {
        _currentGuide.value = updated
        val currentList = _savedGuides.value.toMutableList()
        val idx = currentList.indexOfFirst { it.id == updated.id }
        if (idx >= 0) {
            currentList[idx] = updated
        } else {
            currentList.add(0, updated)
        }
        _savedGuides.value = currentList
        saveGuidesToPrefs(context, currentList)
    }

    private fun appendChatMessage(guideId: String, message: StepChatMessage) {
        val currentMap = _chatMessagesByGuide.value.toMutableMap()
        val list = currentMap[guideId].orEmpty() + message
        currentMap[guideId] = list
        _chatMessagesByGuide.value = currentMap
    }

    private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val ratio = width.toFloat() / height.toFloat()
        val newWidth: Int
        val newHeight: Int
        if (width > height) {
            newWidth = maxDimension
            newHeight = (maxDimension / ratio).toInt().coerceAtLeast(1)
        } else {
            newHeight = maxDimension
            newWidth = (maxDimension * ratio).toInt().coerceAtLeast(1)
        }
        return Bitmap.createScaledBitmap(source, newWidth, newHeight, true)
    }

    private fun parseInitialSessionFromJson(
        jsonText: String,
        fallbackGoal: String,
        userContext: String,
        level: String
    ): StepByStepGuide {
        val root = JSONObject(jsonText)
        val topic = root.optString("topic", fallbackGoal).ifBlank { fallbackGoal }
        val totalTime = root.optString("totalEstimatedTime", "25 min")
        val estimatedTotalSteps = root.optInt("estimatedTotalSteps", 5).coerceIn(2, 12)
        val overview = root.optString("overview", "")

        val materialsList = mutableListOf<String>()
        val materialsArr = root.optJSONArray("materialsNeeded") ?: JSONArray()
        for (i in 0 until materialsArr.length()) {
            val item = materialsArr.optString(i).trim()
            if (item.isNotBlank()) materialsList.add(item)
        }

        val firstStepObj = root.optJSONObject("firstStep") ?: root
        val subTasks = mutableListOf<String>()
        val subArr = firstStepObj.optJSONArray("subTasks") ?: JSONArray()
        for (j in 0 until subArr.length()) {
            val st = subArr.optString(j).trim()
            if (st.isNotBlank()) subTasks.add(st)
        }

        val firstStep = StepByStepItem(
            stepNumber = 1,
            title = firstStepObj.optString("title", "Paso 1"),
            estimatedMinutes = firstStepObj.optInt("estimatedMinutes", 5).coerceAtLeast(1),
            detailedInstruction = firstStepObj.optString("detailedInstruction", ""),
            subTasks = subTasks,
            expectedOutcome = firstStepObj.optString("expectedOutcome", ""),
            commonMistakeWarning = firstStepObj.optString("commonMistakeWarning", ""),
            proTip = firstStepObj.optString("proTip", ""),
            adaptationSummary = firstStepObj.optString("adaptationSummary", "Paso 1 generado con AISO IA a la medida de tu objetivo."),
            isFinalStep = false
        )

        return StepByStepGuide(
            id = UUID.randomUUID().toString(),
            topic = topic,
            userContextOrTools = userContext,
            difficultyLevel = level,
            totalEstimatedTime = totalTime,
            estimatedTotalSteps = estimatedTotalSteps,
            overview = overview,
            materialsNeeded = materialsList,
            steps = listOf(firstStep),
            currentStepIndex = 0
        )
    }

    private fun parseNextStepFromJson(
        jsonText: String,
        expectedStepNumber: Int,
        totalEstimatedSteps: Int
    ): StepByStepItem {
        val obj = JSONObject(jsonText)
        val subTasks = mutableListOf<String>()
        val subArr = obj.optJSONArray("subTasks") ?: JSONArray()
        for (j in 0 until subArr.length()) {
            val st = subArr.optString(j).trim()
            if (st.isNotBlank()) subTasks.add(st)
        }
        val rawIsFinal = obj.optBoolean("isFinalStep", false)
        return StepByStepItem(
            stepNumber = expectedStepNumber,
            title = obj.optString("title", "Paso $expectedStepNumber"),
            estimatedMinutes = obj.optInt("estimatedMinutes", 5).coerceAtLeast(1),
            detailedInstruction = obj.optString("detailedInstruction", ""),
            subTasks = subTasks,
            expectedOutcome = obj.optString("expectedOutcome", ""),
            commonMistakeWarning = obj.optString("commonMistakeWarning", ""),
            proTip = obj.optString("proTip", ""),
            adaptationSummary = obj.optString(
                "adaptationSummary",
                "Paso generado en vivo según tu avance en el Paso ${expectedStepNumber - 1}."
            ),
            isFinalStep = rawIsFinal || expectedStepNumber >= maxOf(totalEstimatedSteps, expectedStepNumber + 1)
        )
    }

    private fun saveGuidesToPrefs(context: Context, guides: List<StepByStepGuide>) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val arr = JSONArray()
            guides.take(20).forEach { g ->
                val obj = JSONObject()
                obj.put("id", g.id)
                obj.put("topic", g.topic)
                obj.put("userContextOrTools", g.userContextOrTools)
                obj.put("difficultyLevel", g.difficultyLevel)
                obj.put("totalEstimatedTime", g.totalEstimatedTime)
                obj.put("estimatedTotalSteps", g.estimatedTotalSteps)
                obj.put("overview", g.overview)
                obj.put("currentStepIndex", g.currentStepIndex)
                obj.put("isGuideFinished", g.isGuideFinished)
                obj.put("createdAtMillis", g.createdAtMillis)

                val matArr = JSONArray()
                g.materialsNeeded.forEach { matArr.put(it) }
                obj.put("materialsNeeded", matArr)

                val chkMatArr = JSONArray()
                g.checkedMaterials.forEach { chkMatArr.put(it) }
                obj.put("checkedMaterials", chkMatArr)

                val compArr = JSONArray()
                g.completedSteps.forEach { compArr.put(it) }
                obj.put("completedSteps", compArr)

                val stepsArr = JSONArray()
                g.steps.forEach { s ->
                    val sObj = JSONObject()
                    sObj.put("stepNumber", s.stepNumber)
                    sObj.put("title", s.title)
                    sObj.put("estimatedMinutes", s.estimatedMinutes)
                    sObj.put("detailedInstruction", s.detailedInstruction)
                    sObj.put("expectedOutcome", s.expectedOutcome)
                    sObj.put("commonMistakeWarning", s.commonMistakeWarning)
                    sObj.put("proTip", s.proTip)
                    sObj.put("adaptationSummary", s.adaptationSummary)
                    sObj.put("isFinalStep", s.isFinalStep)
                    val stArr = JSONArray()
                    s.subTasks.forEach { stArr.put(it) }
                    sObj.put("subTasks", stArr)
                    stepsArr.put(sObj)
                }
                obj.put("steps", stepsArr)
                arr.put(obj)
            }
            prefs.edit().putString(KEY_SAVED_GUIDES, arr.toString()).apply()
        } catch (_: Exception) {
            // ignore storage errors
        }
    }

    private fun loadGuidesFromPrefs(context: Context): List<StepByStepGuide> {
        return try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_SAVED_GUIDES, null) ?: return emptyList()
            val arr = JSONArray(raw)
            val result = mutableListOf<StepByStepGuide>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val materials = mutableListOf<String>()
                val matArr = obj.optJSONArray("materialsNeeded") ?: JSONArray()
                for (m in 0 until matArr.length()) {
                    materials.add(matArr.optString(m))
                }

                val checkedMats = mutableSetOf<Int>()
                val chkArr = obj.optJSONArray("checkedMaterials") ?: JSONArray()
                for (c in 0 until chkArr.length()) {
                    checkedMats.add(chkArr.optInt(c))
                }

                val completed = mutableSetOf<Int>()
                val compArr = obj.optJSONArray("completedSteps") ?: JSONArray()
                for (c in 0 until compArr.length()) {
                    completed.add(compArr.optInt(c))
                }

                val steps = mutableListOf<StepByStepItem>()
                val stepsArr = obj.optJSONArray("steps") ?: JSONArray()
                for (s in 0 until stepsArr.length()) {
                    val sObj = stepsArr.optJSONObject(s) ?: continue
                    val subs = mutableListOf<String>()
                    val stArr = sObj.optJSONArray("subTasks") ?: JSONArray()
                    for (k in 0 until stArr.length()) {
                        subs.add(stArr.optString(k))
                    }
                    steps.add(
                        StepByStepItem(
                            stepNumber = sObj.optInt("stepNumber", s + 1),
                            title = sObj.optString("title", "Paso ${s + 1}"),
                            estimatedMinutes = sObj.optInt("estimatedMinutes", 5),
                            detailedInstruction = sObj.optString("detailedInstruction", ""),
                            subTasks = subs,
                            expectedOutcome = sObj.optString("expectedOutcome", ""),
                            commonMistakeWarning = sObj.optString("commonMistakeWarning", ""),
                            proTip = sObj.optString("proTip", ""),
                            adaptationSummary = sObj.optString("adaptationSummary", ""),
                            isFinalStep = sObj.optBoolean("isFinalStep", false)
                        )
                    )
                }

                if (steps.isNotEmpty()) {
                    result.add(
                        StepByStepGuide(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            topic = obj.optString("topic", ""),
                            userContextOrTools = obj.optString("userContextOrTools", ""),
                            difficultyLevel = obj.optString("difficultyLevel", difficultyLevels.first()),
                            totalEstimatedTime = obj.optString("totalEstimatedTime", "25 min"),
                            estimatedTotalSteps = obj.optInt("estimatedTotalSteps", 5),
                            overview = obj.optString("overview", ""),
                            materialsNeeded = materials,
                            checkedMaterials = checkedMats,
                            steps = steps,
                            currentStepIndex = obj.optInt("currentStepIndex", 0).coerceIn(0, steps.size - 1),
                            completedSteps = completed,
                            isGuideFinished = obj.optBoolean("isGuideFinished", false),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }
}
