package com.example.viewmodel

import android.content.ContentValues
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.AisoClarityGuideRepository
import com.example.model.ClarityExerciseSpec
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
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

data class ClarityFacilitatorFeedback(
    val exerciseId: String,
    val whatAlreadyWorks: String,
    val onePriorityImprovement: String,
    val suggestedRehearsalText: String
)

class AisoClarityGuideViewModel : ViewModel() {

    companion object {
        private const val TAG = "AisoClarityGuideVM"
        private const val PREFS_NAME = "aiso_hablar_con_claridad_v10_prefs"
        private const val KEY_ANSWERS_JSON = "workbook_answers_json"
        private const val KEY_FEEDBACK_JSON = "workbook_feedback_json"
        private const val KEY_PRACTICED_TWISTERS = "practiced_twisters_json"
    }

    private val _selectedChapterIndex = MutableStateFlow(0)
    val selectedChapterIndex: StateFlow<Int> = _selectedChapterIndex.asStateFlow()

    private val _exerciseAnswers = MutableStateFlow<Map<String, String>>(emptyMap())
    val exerciseAnswers: StateFlow<Map<String, String>> = _exerciseAnswers.asStateFlow()

    private val _feedbackByExercise = MutableStateFlow<Map<String, ClarityFacilitatorFeedback>>(emptyMap())
    val feedbackByExercise: StateFlow<Map<String, ClarityFacilitatorFeedback>> = _feedbackByExercise.asStateFlow()

    private val _evaluatingExercises = MutableStateFlow<Set<String>>(emptySet())
    val evaluatingExercises: StateFlow<Set<String>> = _evaluatingExercises.asStateFlow()

    private val _practicedTwisters = MutableStateFlow<Set<Int>>(emptySet())
    val practicedTwisters: StateFlow<Set<Int>> = _practicedTwisters.asStateFlow()

    // Para el mapa interactivo de los 9 puntos del escenario (Pág. 19): fila (0=Fondo, 1=Medio, 2=Frente), col (0=Izquierda, 1=Centro, 2=Derecha)
    private val _selectedStagePoint = MutableStateFlow(1 to 1)
    val selectedStagePoint: StateFlow<Pair<Int, Int>> = _selectedStagePoint.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private var isInitialized = false

    private val facilitatorSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "whatAlreadyWorks" to Schema.string("Lo que ya funciona bien en el ejercicio del alumno y debe conservar (según la guía Los secretos del orador exitoso)"),
                "onePriorityImprovement" to Schema.string("UNA sola prioridad concreta de mejora para esta ronda (ej. añadir frase puente, ajustar la fórmula, precisar un dato o transición)"),
                "suggestedRehearsalText" to Schema.string("Versión mejorada o frase puente concreta para que el alumno la ensaye de nuevo en voz alta")
            )
        )
    }

    private val facilitatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = facilitatorSchema
                temperature = 0.35f
            }
        )
    }

    private val facilitatorLiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = facilitatorSchema
                temperature = 0.35f
            }
        )
    }

    fun initializeIfNeeded(context: Context) {
        if (isInitialized) return
        isInitialized = true
        loadPersistedWorkbook(context)
    }

    fun selectChapter(index: Int) {
        if (index in AisoClarityGuideRepository.chapters.indices) {
            _selectedChapterIndex.value = index
        }
    }

    fun selectStagePoint(row: Int, col: Int) {
        _selectedStagePoint.value = row to col
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun updateExerciseAnswer(context: Context, exerciseId: String, newText: String) {
        val updated = _exerciseAnswers.value.toMutableMap()
        updated[exerciseId] = newText
        _exerciseAnswers.value = updated
        persistAnswers(context, updated)
    }

    fun appendVoiceDictationToExercise(context: Context, exerciseId: String, transcript: String) {
        if (transcript.isBlank()) return
        val existing = _exerciseAnswers.value[exerciseId].orEmpty().trim()
        val combined = if (existing.isEmpty()) transcript.trim() else "$existing ${transcript.trim()}"
        updateExerciseAnswer(context, exerciseId, combined)
        _statusMessage.value = "Dictado por voz añadido al ejercicio."
    }

    fun toggleTwisterPracticed(context: Context, number: Int) {
        val current = _practicedTwisters.value
        val updated = if (current.contains(number)) current - number else current + number
        _practicedTwisters.value = updated
        persistPracticedTwisters(context, updated)
    }

    /**
     * Corrección en vivo de AISO IA siguiendo exactamente la metodología de la página 2 de
     * "Los secretos del orador exitoso":
     * "En la corrección en vivo, el facilitador observa, propone una mejora y te deja ensayarla de nuevo...
     * Trabajamos una prioridad por ronda para cambiar algo concreto y conservar lo que ya funciona."
     */
    fun requestLiveFacilitatorCorrection(
        context: Context,
        exercise: ClarityExerciseSpec
    ) {
        val studentAnswer = _exerciseAnswers.value[exercise.id].orEmpty().trim()
        if (studentAnswer.isBlank()) {
            _errorMessage.value = "Primero escribe o dicta con el micrófono tu respuesta en «${exercise.title}»."
            return
        }
        if (_evaluatingExercises.value.contains(exercise.id)) return

        viewModelScope.launch {
            _evaluatingExercises.value = _evaluatingExercises.value + exercise.id
            _errorMessage.value = null
            _statusMessage.value = "El facilitador AISO IA está revisando tu ejercicio (una prioridad por ronda)..."

            val prompt = """
                Eres el facilitador oficial de AISO IA de la guía "LOS SECRETOS DEL ORADOR EXITOSO — Guía práctica de oratoria" de Carlos Enrique Lopez Adames.
                Tu método pedagógico (Página 2 de la guía) es la CORRECCIÓN EN VIVO CON UNA PRIORIDAD POR RONDA:
                "Cada ejercicio trabaja una parte de la comunicación y, en la corrección en vivo, el facilitador observa, propone una mejora y te deja ensayarla de nuevo. Por ejemplo, si pasas del concepto a una historia sin conectarlos, te pedirá una frase puente; la dices, repites el fragmento y compruebas si se entiende mejor. Trabajamos una prioridad por ronda para cambiar algo concreto y conservar lo que ya funciona."

                Evalúa el siguiente ejercicio del estudiante:
                - PÁGINA DE LA GUÍA: Página ${exercise.pageNumber}
                - EJERCICIO: "${exercise.title}"
                - FÓRMULA REQUERIDA: "${exercise.formulaText}"
                - INSTRUCCIÓN DE LA GUÍA: "${exercise.instruction}"
                ${if (exercise.modelExample.isNotBlank()) "- EJEMPLO MODELO DE LA GUÍA: ${exercise.modelExample}" else ""}

                TEXTO ESCRITO O DICTADO POR EL ESTUDIANTE:
                "$studentAnswer"

                Devuelve en JSON:
                1. `whatAlreadyWorks`: Qué elementos de la fórmula o del mensaje ya funcionan bien y debe conservar.
                2. `onePriorityImprovement`: UNA sola prioridad concreta para mejorar en esta ronda (por ejemplo, un paso de la fórmula que faltó, una frase puente entre ideas, evitar números supuestos sin verificar, o aclarar la invitación).
                3. `suggestedRehearsalText`: Cómo quedaría su propio texto aplicando esa única mejora para que lo diga en voz alta ahora mismo.
            """.trimIndent()

            try {
                val jsonText = generateFacilitatorJsonWithFallback(prompt)
                val cleaned = jsonText
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val obj = JSONObject(cleaned)
                val feedback = ClarityFacilitatorFeedback(
                    exerciseId = exercise.id,
                    whatAlreadyWorks = obj.optString("whatAlreadyWorks").trim().ifBlank {
                        "Tu idea principal es clara y tiene intención comunicativa."
                    },
                    onePriorityImprovement = obj.optString("onePriorityImprovement").trim().ifBlank {
                        "Verifica que todos los pasos de la fórmula (${exercise.formulaText}) estén conectados con fluidez."
                    },
                    suggestedRehearsalText = obj.optString("suggestedRehearsalText").trim().ifBlank {
                        studentAnswer
                    }
                )

                val updatedFeedback = _feedbackByExercise.value + (exercise.id to feedback)
                _feedbackByExercise.value = updatedFeedback
                persistFeedback(context, updatedFeedback)

                // Si es parte de la hoja "Mi Discurso", y el campo de ajuste concreto de la pág. 11 está vacío, sugerimos guardar la prioridad
                if (exercise.id.startsWith("p10_mi_discurso") || exercise.id.startsWith("p11_mi_discurso")) {
                    val currentAjuste = _exerciseAnswers.value["p11_mi_discurso_ajuste"].orEmpty()
                    if (currentAjuste.isBlank()) {
                        updateExerciseAnswer(context, "p11_mi_discurso_ajuste", feedback.onePriorityImprovement)
                    }
                }

                _statusMessage.value = "Corrección en vivo lista: ensaya en voz alta la prioridad propuesta."
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout en corrección AISO IA", e)
                _errorMessage.value = "La revisión tardó más de 60 segundos. Intenta de nuevo."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error en corrección AISO IA", e)
                _errorMessage.value = "No se pudo completar la revisión: ${e.localizedMessage ?: "Verifica tu conexión."}"
            } finally {
                _evaluatingExercises.value = _evaluatingExercises.value - exercise.id
            }
        }
    }

    /**
     * Evalúa de forma integral toda la hoja doble "Mi Discurso · 1 de 2 y 2 de 2" (Págs. 10 y 11).
     */
    fun evaluateFullElevenStepsSpeech(context: Context) {
        val ids = listOf(
            "p10_mi_discurso_1", "p10_mi_discurso_2", "p10_mi_discurso_3",
            "p10_mi_discurso_4", "p10_mi_discurso_5", "p10_mi_discurso_6",
            "p11_mi_discurso_7_concepto", "p11_mi_discurso_7_historia", "p11_mi_discurso_7_consejos",
            "p11_mi_discurso_8", "p11_mi_discurso_9", "p11_mi_discurso_10", "p11_mi_discurso_11"
        )
        val filledCount = ids.count { !_exerciseAnswers.value[it].isNullOrBlank() }
        if (filledCount == 0) {
            _errorMessage.value = "Completa al menos algunos pasos de las hojas «Mi discurso 1 de 2 y 2 de 2» para recibir la corrección integral."
            return
        }

        val fullScript = buildString {
            ids.forEach { id ->
                val spec = AisoClarityGuideRepository.exercisesById[id]
                val ans = _exerciseAnswers.value[id].orEmpty().trim()
                if (spec != null) {
                    appendLine("${spec.title}: ${ans.ifBlank { "(Pendiente)" }}")
                }
            }
        }

        val ajusteSpec = AisoClarityGuideRepository.exercisesById["p11_mi_discurso_ajuste"] ?: return
        val evalKey = "p11_mi_discurso_ajuste"
        if (_evaluatingExercises.value.contains(evalKey)) return

        viewModelScope.launch {
            _evaluatingExercises.value = _evaluatingExercises.value + evalKey
            _errorMessage.value = null
            _statusMessage.value = "Analizando tu ensayo completo de los once pasos..."

            val prompt = """
                Eres el facilitador oficial de AISO IA de la guía "LOS SECRETOS DEL ORADOR EXITOSO — Guía práctica de oratoria".
                Revisa el ensayo completo de los ONCE PASOS que el alumno escribió en las hojas "MI DISCURSO · 1 DE 2 y 2 DE 2" (Páginas 10 y 11):

                $fullScript

                Siguiendo la metodología de AISO ("una prioridad por ronda para cambiar algo concreto y conservar lo que ya funciona"):
                1. `whatAlreadyWorks`: Qué pasos y conexiones entre Inicio, Método AISO (Concepto -> Historia -> Consejos) y Conclusión ya funcionan muy bien.
                2. `onePriorityImprovement`: Cuál es el "Ajuste concreto que voy a ensayar de nuevo" (la prioridad #1 para su próxima ronda oral).
                3. `suggestedRehearsalText`: El discurso completo integrado en un solo guion fluido con sus transiciones listas para leer o decir en voz alta.
            """.trimIndent()

            try {
                val jsonText = generateFacilitatorJsonWithFallback(prompt)
                val cleaned = jsonText
                    .removePrefix("```json")
                    .removePrefix("```")
                    .removeSuffix("```")
                    .trim()
                val obj = JSONObject(cleaned)
                val feedback = ClarityFacilitatorFeedback(
                    exerciseId = evalKey,
                    whatAlreadyWorks = obj.optString("whatAlreadyWorks").trim(),
                    onePriorityImprovement = obj.optString("onePriorityImprovement").trim(),
                    suggestedRehearsalText = obj.optString("suggestedRehearsalText").trim()
                )
                val updatedFeedback = _feedbackByExercise.value + (evalKey to feedback)
                _feedbackByExercise.value = updatedFeedback
                persistFeedback(context, updatedFeedback)

                if (feedback.onePriorityImprovement.isNotBlank()) {
                    updateExerciseAnswer(context, evalKey, feedback.onePriorityImprovement)
                }
                _statusMessage.value = "Evaluación de los 11 pasos completada. Se actualizó tu ajuste concreto para ensayar."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error evaluando discurso de 11 pasos", e)
                _errorMessage.value = "No se pudo evaluar el ensayo completo: ${e.localizedMessage ?: "Intenta de nuevo."}"
            } finally {
                _evaluatingExercises.value = _evaluatingExercises.value - evalKey
            }
        }
    }

    private suspend fun generateFacilitatorJsonWithFallback(prompt: String): String {
        val primary = runCatching {
            withTimeout(60_000L) {
                facilitatorModel.generateContent(prompt).text
            }
        }.getOrNull()
        if (!primary.isNullOrBlank()) return primary

        val lite = withTimeout(60_000L) {
            facilitatorLiteModel.generateContent(prompt).text
        }
        if (!lite.isNullOrBlank()) return lite

        throw IllegalStateException("El servicio de IA no devolvió respuesta.")
    }

    /**
     * Construye el PDF únicamente con los ejercicios realizados por el usuario
     * en "Los secretos del orador exitoso" y las observaciones de AISO IA.
     */
    private fun buildWorkbookPdfBytes(): ByteArray {
        val completedExercises = AisoClarityGuideRepository.exercisesById.values.filter { spec ->
            !_exerciseAnswers.value[spec.id]?.trim().isNullOrBlank()
        }
        if (completedExercises.isEmpty()) {
            throw IllegalStateException("Realiza al menos un ejercicio primero para poder descargar tus ejercicios realizados.")
        }

        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val marginX = 44f
        val contentWidth = (pageWidth - marginX * 2).toInt()

        val navyColor = Color.parseColor("#1E293B")
        val tealColor = Color.parseColor("#2B5B6C")
        val bodyColor = Color.parseColor("#334155")
        val mutedColor = Color.parseColor("#64748B")
        val cardBgColor = Color.parseColor("#F8FAFC")
        val borderColor = Color.parseColor("#CBD5E1")

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 20f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tealColor
            textSize = 13f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val exTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = navyColor
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val formulaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = tealColor
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val answerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = bodyColor
            textSize = 11.5f
        }
        val feedbackPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#065F46")
            textSize = 10.5f
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = mutedColor
            textSize = 9.5f
        }

        var pageNumber = 1
        var currentPage = pdfDocument.startPage(
            PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
        )
        var canvas = currentPage.canvas
        var currentY = 48f

        fun drawFooter(c: Canvas, pNum: Int) {
            val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = borderColor
                strokeWidth = 1f
            }
            c.drawLine(marginX, pageHeight - 42f, pageWidth - marginX, pageHeight - 42f, linePaint)
            c.drawText("AISO | Mis ejercicios realizados: Los secretos del orador exitoso", marginX, pageHeight - 25f, footerPaint)
            c.drawText("Pág. $pNum", pageWidth - marginX - 36f, pageHeight - 25f, footerPaint)
        }

        fun startNewPage() {
            drawFooter(canvas, pageNumber)
            pdfDocument.finishPage(currentPage)
            pageNumber++
            currentPage = pdfDocument.startPage(
                PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            )
            canvas = currentPage.canvas
            currentY = 48f
        }

        try {
            // Encabezado solo para los ejercicios realizados por el usuario
            val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = navyColor
            }
            canvas.drawRect(marginX, currentY, marginX + 38f, currentY + 3.5f, barPaint)
            currentY += 18f
            canvas.drawText("A I S O", marginX, currentY, subHeaderPaint)
            currentY += 26f
            canvas.drawText("LOS SECRETOS DEL ORADOR EXITOSO", marginX, currentY, titlePaint)
            currentY += 18f
            canvas.drawText("Mis ejercicios realizados (${completedExercises.size})", marginX, currentY, subHeaderPaint)
            currentY += 16f
            canvas.drawText("Carlos Enrique Lopez Adames • Presidente fundador de AISO", marginX, currentY, footerPaint)
            currentY += 24f

            completedExercises.forEach { spec ->
                val userAnswer = _exerciseAnswers.value[spec.id].orEmpty().trim()
                val feedback = _feedbackByExercise.value[spec.id]

                val answerLayout = StaticLayout.Builder
                    .obtain(userAnswer, 0, userAnswer.length, answerPaint, contentWidth - 28)
                    .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                    .setLineSpacing(2f, 1.05f)
                    .build()

                val feedbackText = if (feedback != null) {
                    "✓ Lo que ya funciona: ${feedback.whatAlreadyWorks}\n★ Prioridad por ronda: ${feedback.onePriorityImprovement}"
                } else ""

                val feedbackHeight = if (feedbackText.isNotBlank()) {
                    StaticLayout.Builder
                        .obtain(feedbackText, 0, feedbackText.length, feedbackPaint, contentWidth - 28)
                        .build().height + 14f
                } else 0f

                val blockHeight = 52f + answerLayout.height + feedbackHeight

                if (currentY + blockHeight > pageHeight - 60f) {
                    startNewPage()
                }

                // Caja del ejercicio realizado
                val rect = RectF(marginX, currentY, pageWidth - marginX, currentY + blockHeight)
                val bgP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardBgColor }
                val borderP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = borderColor
                    style = Paint.Style.STROKE
                    strokeWidth = 1f
                }
                canvas.drawRoundRect(rect, 8f, 8f, bgP)
                canvas.drawRoundRect(rect, 8f, 8f, borderP)

                canvas.drawText(
                    "Pág. ${spec.pageNumber} • ${spec.title}",
                    marginX + 14f,
                    currentY + 18f,
                    exTitlePaint
                )
                val formulaShort = if (spec.formulaText.length > 82) spec.formulaText.take(79) + "..." else spec.formulaText
                canvas.drawText(
                    formulaShort,
                    marginX + 14f,
                    currentY + 33f,
                    formulaPaint
                )

                canvas.save()
                canvas.translate(marginX + 14f, currentY + 42f)
                answerLayout.draw(canvas)
                canvas.restore()

                if (feedbackText.isNotBlank()) {
                    val fbLayout = StaticLayout.Builder
                        .obtain(feedbackText, 0, feedbackText.length, feedbackPaint, contentWidth - 28)
                        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                        .build()
                    canvas.save()
                    canvas.translate(marginX + 14f, currentY + 48f + answerLayout.height)
                    fbLayout.draw(canvas)
                    canvas.restore()
                }

                currentY += blockHeight + 12f
            }

            drawFooter(canvas, pageNumber)
            pdfDocument.finishPage(currentPage)

            val out = ByteArrayOutputStream()
            pdfDocument.writeTo(out)
            return out.toByteArray()
        } finally {
            pdfDocument.close()
        }
    }

    fun exportCompletedWorkbookToDownloads(
        context: Context,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val hasCompletedAny = _exerciseAnswers.value.values.any { it.trim().isNotBlank() }
        if (!hasCompletedAny) {
            val msg = "Realiza al menos un ejercicio primero para poder descargar tus ejercicios realizados."
            _errorMessage.value = msg
            onComplete(false, msg)
            return
        }

        viewModelScope.launch {
            _isExportingPdf.value = true
            _errorMessage.value = null
            _statusMessage.value = "Descargando tus ejercicios realizados en PDF..."

            try {
                val fileName = "Mis_Ejercicios_Los_Secretos_del_Orador_Exitoso.pdf"
                val savedPath = withContext(Dispatchers.IO) {
                    val pdfBytes = buildWorkbookPdfBytes()
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val resolver = context.contentResolver
                        val values = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        val uri = resolver.insert(collection, values)
                            ?: throw IllegalStateException("No se pudo crear el PDF en Descargas.")
                        resolver.openOutputStream(uri)?.use { out ->
                            out.write(pdfBytes)
                            out.flush()
                        } ?: throw IllegalStateException("No se pudo escribir el PDF.")
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                        "Descargas/$fileName"
                    } else {
                        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                        if (!dir.exists()) dir.mkdirs()
                        val file = File(dir, fileName)
                        FileOutputStream(file).use { out ->
                            out.write(pdfBytes)
                            out.flush()
                        }
                        file.absolutePath
                    }
                }
                _isExportingPdf.value = false
                val msg = "Mis ejercicios guardados en $savedPath"
                _statusMessage.value = msg
                onComplete(true, msg)
            } catch (e: Exception) {
                Log.e(TAG, "Error exportando ejercicios PDF", e)
                _isExportingPdf.value = false
                val err = "No se pudieron descargar tus ejercicios: ${e.localizedMessage ?: "Error"}"
                _errorMessage.value = err
                onComplete(false, err)
            }
        }
    }

    fun writeWorkbookPdfToCustomUri(
        context: Context,
        uri: Uri,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val hasCompletedAny = _exerciseAnswers.value.values.any { it.trim().isNotBlank() }
        if (!hasCompletedAny) {
            val msg = "Realiza al menos un ejercicio primero para poder descargar tus ejercicios realizados."
            _errorMessage.value = msg
            onComplete(false, msg)
            return
        }

        viewModelScope.launch {
            _isExportingPdf.value = true
            _errorMessage.value = null
            try {
                withContext(Dispatchers.IO) {
                    val pdfBytes = buildWorkbookPdfBytes()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(pdfBytes)
                        out.flush()
                    } ?: throw IllegalStateException("No se pudo abrir el archivo destino.")
                }
                _isExportingPdf.value = false
                val msg = "Tus ejercicios realizados se guardaron en PDF correctamente."
                _statusMessage.value = msg
                onComplete(true, msg)
            } catch (e: Exception) {
                Log.e(TAG, "Error guardando ejercicios en Uri", e)
                _isExportingPdf.value = false
                val err = "Error al guardar tus ejercicios: ${e.localizedMessage ?: "Intenta de nuevo"}"
                _errorMessage.value = err
                onComplete(false, err)
            }
        }
    }

    private fun persistAnswers(context: Context, answers: Map<String, String>) {
        try {
            val obj = JSONObject()
            answers.forEach { (k, v) -> obj.put(k, v) }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_ANSWERS_JSON, obj.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando respuestas del cuaderno", e)
        }
    }

    private fun persistFeedback(context: Context, feedbackMap: Map<String, ClarityFacilitatorFeedback>) {
        try {
            val arr = JSONArray()
            feedbackMap.values.forEach { fb ->
                arr.put(
                    JSONObject().apply {
                        put("exerciseId", fb.exerciseId)
                        put("whatAlreadyWorks", fb.whatAlreadyWorks)
                        put("onePriorityImprovement", fb.onePriorityImprovement)
                        put("suggestedRehearsalText", fb.suggestedRehearsalText)
                    }
                )
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_FEEDBACK_JSON, arr.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando feedback del cuaderno", e)
        }
    }

    private fun persistPracticedTwisters(context: Context, set: Set<Int>) {
        try {
            val arr = JSONArray()
            set.forEach { arr.put(it) }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PRACTICED_TWISTERS, arr.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando trabalenguas practicados", e)
        }
    }

    private fun loadPersistedWorkbook(context: Context) {
        try {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val ansRaw = prefs.getString(KEY_ANSWERS_JSON, null)
            if (!ansRaw.isNullOrBlank()) {
                val obj = JSONObject(ansRaw)
                val map = mutableMapOf<String, String>()
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    map[k] = obj.optString(k)
                }
                _exerciseAnswers.value = map
            }

            val fbRaw = prefs.getString(KEY_FEEDBACK_JSON, null)
            if (!fbRaw.isNullOrBlank()) {
                val arr = JSONArray(fbRaw)
                val fbMap = mutableMapOf<String, ClarityFacilitatorFeedback>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("exerciseId")
                    if (id.isNotBlank()) {
                        fbMap[id] = ClarityFacilitatorFeedback(
                            exerciseId = id,
                            whatAlreadyWorks = o.optString("whatAlreadyWorks"),
                            onePriorityImprovement = o.optString("onePriorityImprovement"),
                            suggestedRehearsalText = o.optString("suggestedRehearsalText")
                        )
                    }
                }
                _feedbackByExercise.value = fbMap
            }

            val twRaw = prefs.getString(KEY_PRACTICED_TWISTERS, null)
            if (!twRaw.isNullOrBlank()) {
                val arr = JSONArray(twRaw)
                val twSet = mutableSetOf<Int>()
                for (i in 0 until arr.length()) {
                    twSet.add(arr.optInt(i))
                }
                _practicedTwisters.value = twSet
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error cargando cuaderno guardado", e)
        }
    }
}
