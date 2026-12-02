package com.example.viewmodel

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.Part
import com.example.util.AisoOfflineEngine
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

sealed class AINotesState {
    object Idle : AINotesState()
    object Loading : AINotesState()
    data class Success(val organizedNotes: String) : AINotesState()
    data class Error(val message: String) : AINotesState()
}

enum class AiNoteTransformMode(
    val title: String,
    val subtitle: String,
    val badge: String,
    val colorHex: Long
) {
    SPEECH_OUTLINE(
        "Esquema de Discurso",
        "Apertura, 3 pilares, cierre y guía escénica AISO",
        "ORATORIA",
        0xFFF59E0B
    ),
    EXECUTIVE_SUMMARY(
        "Resumen Ejecutivo",
        "Síntesis de alto impacto y puntos estratégicos",
        "SÍNTESIS",
        0xFF38BDF8
    ),
    ACTION_PLAN(
        "Plan de Acción",
        "Extrae tareas, prioridades y próximos pasos",
        "TAREAS",
        0xFF10B981
    ),
    MIND_MAP(
        "Mapa Conceptual",
        "Árbol jerárquico de ideas, ramas y conexiones",
        "MAPA IA",
        0xFFA78BFA
    ),
    PERSUASIVE_POLISH(
        "Pulir & Elocuencia",
        "Eleva el vocabulario, claridad y poder persuasivo",
        "ESTILO",
        0xFFF43F5E
    ),
    FLASHCARDS_QA(
        "Preguntas & Defensa",
        "Tarjetas de estudio y respuestas ante preguntas difíciles",
        "Q&A",
        0xFF06B6D4
    ),
    ENGLISH_ADAPT(
        "Inglés Ejecutivo",
        "Traduce y adapta con guía de pronunciación clave",
        "ENGLISH",
        0xFF818CF8
    )
}

enum class NoteCategory(val label: String, val emoji: String, val colorHex: Long) {
    DISCURSOS("Discursos", "🎙️", 0xFFF59E0B),
    NEGOCIOS("Negocios", "💼", 0xFF38BDF8),
    ESTUDIO("Estudio", "📚", 0xFFA78BFA),
    IDEAS("Ideas", "💡", 0xFF10B981),
    TAREAS("Tareas", "✅", 0xFFF43F5E)
}

data class NoteChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isDone: Boolean = false
)

data class SmartNoteItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val rawContent: String,
    val aiOutput: String = "",
    val lastModeUsed: AiNoteTransformMode = AiNoteTransformMode.SPEECH_OUTLINE,
    val category: NoteCategory = NoteCategory.DISCURSOS,
    val checklist: List<NoteChecklistItem> = emptyList(),
    val tags: List<String> = emptyList(),
    val isPinned: Boolean = false,
    val isFavorite: Boolean = false,
    val accentHex: Long = 0xFF6366F1,
    val updatedAt: Long = System.currentTimeMillis()
)

class AINotesViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("aiso_smart_notes_v2", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow<AINotesState>(AINotesState.Idle)
    val state: StateFlow<AINotesState> = _state.asStateFlow()

    private val _savedNotes = MutableStateFlow<List<SmartNoteItem>>(emptyList())
    val savedNotes: StateFlow<List<SmartNoteItem>> = _savedNotes.asStateFlow()

    private val _activeNoteId = MutableStateFlow<String?>(null)
    val activeNoteId: StateFlow<String?> = _activeNoteId.asStateFlow()

    private val _noteTitle = MutableStateFlow("")
    val noteTitle: StateFlow<String> = _noteTitle.asStateFlow()

    private val _rawNotes = MutableStateFlow("")
    val rawNotes: StateFlow<String> = _rawNotes.asStateFlow()

    private val _aiGeneratedOutput = MutableStateFlow("")
    val aiGeneratedOutput: StateFlow<String> = _aiGeneratedOutput.asStateFlow()

    private val _selectedCategory = MutableStateFlow(NoteCategory.DISCURSOS)
    val selectedCategory: StateFlow<NoteCategory> = _selectedCategory.asStateFlow()

    private val _selectedTransformMode = MutableStateFlow(AiNoteTransformMode.SPEECH_OUTLINE)
    val selectedTransformMode: StateFlow<AiNoteTransformMode> = _selectedTransformMode.asStateFlow()

    private val _checklist = MutableStateFlow<List<NoteChecklistItem>>(emptyList())
    val checklist: StateFlow<List<NoteChecklistItem>> = _checklist.asStateFlow()

    private val _tags = MutableStateFlow<List<String>>(emptyList())
    val tags: StateFlow<List<String>> = _tags.asStateFlow()

    private val _isPinned = MutableStateFlow(false)
    val isPinned: StateFlow<Boolean> = _isPinned.asStateFlow()

    private val _isFavorite = MutableStateFlow(false)
    val isFavorite: StateFlow<Boolean> = _isFavorite.asStateFlow()

    private val _selectedAccentHex = MutableStateFlow(0xFF6366F1L)
    val selectedAccentHex: StateFlow<Long> = _selectedAccentHex.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filterCategory = MutableStateFlow<NoteCategory?>(null)
    val filterCategory: StateFlow<NoteCategory?> = _filterCategory.asStateFlow()

    private val _isScanningImage = MutableStateFlow(false)
    val isScanningImage: StateFlow<Boolean> = _isScanningImage.asStateFlow()

    private val candidateModels = listOf(
        "gemini-3.8-flash",
        "gemini-3.5-flash-lite"
    )

    private val smartNoteResponseSchema = Schema.obj(
        mapOf(
            "suggestedTitle" to Schema.string("Título ejecutivo, atractivo y breve para la nota"),
            "formattedOutput" to Schema.string("Resultado completo, bien estructurado con viñetas, secciones numeradas y emojis estratégicos según el modo solicitado"),
            "actionItems" to Schema.array(
                items = Schema.string("Tarea accionable o paso práctico concreto extraído de la nota"),
                description = "Lista de 3 a 5 tareas concretas o pasos a seguir"
            ),
            "suggestedTags" to Schema.array(
                items = Schema.string("Etiqueta corta de 1 palabra"),
                description = "3 etiquetas temáticas clave"
            )
        )
    )

    init {
        loadSavedNotesFromStorage()
    }

    fun updateTitle(title: String) {
        _noteTitle.value = title
    }

    fun updateRawNotes(content: String) {
        _rawNotes.value = content
    }

    fun appendSpokenText(spoken: String) {
        if (spoken.isBlank()) return
        val current = _rawNotes.value.trim()
        _rawNotes.value = if (current.isEmpty()) spoken else "$current\n$spoken"
    }

    fun selectCategory(category: NoteCategory) {
        _selectedCategory.value = category
    }

    fun selectTransformMode(mode: AiNoteTransformMode) {
        _selectedTransformMode.value = mode
    }

    fun selectAccentColor(hex: Long) {
        _selectedAccentHex.value = hex
    }

    fun togglePinCurrent() {
        _isPinned.value = !_isPinned.value
    }

    fun toggleFavoriteCurrent() {
        _isFavorite.value = !_isFavorite.value
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setFilterCategory(category: NoteCategory?) {
        _filterCategory.value = category
    }

    fun addChecklistItem(text: String) {
        if (text.isBlank()) return
        _checklist.value = _checklist.value + NoteChecklistItem(text = text.trim())
    }

    fun toggleChecklistItem(itemId: String) {
        _checklist.value = _checklist.value.map {
            if (it.id == itemId) it.copy(isDone = !it.isDone) else it
        }
    }

    fun removeChecklistItem(itemId: String) {
        _checklist.value = _checklist.value.filterNot { it.id == itemId }
    }

    fun applyQuickTemplate(templateTitle: String, templateBody: String, category: NoteCategory) {
        _noteTitle.value = templateTitle
        _rawNotes.value = templateBody
        _selectedCategory.value = category
    }

    fun startNewNote() {
        _activeNoteId.value = null
        _noteTitle.value = ""
        _rawNotes.value = ""
        _aiGeneratedOutput.value = ""
        _checklist.value = emptyList()
        _tags.value = emptyList()
        _isPinned.value = false
        _isFavorite.value = false
        _selectedCategory.value = NoteCategory.DISCURSOS
        _selectedAccentHex.value = 0xFF6366F1L
        _state.value = AINotesState.Idle
    }

    fun loadNoteForEditing(note: SmartNoteItem) {
        _activeNoteId.value = note.id
        _noteTitle.value = note.title
        _rawNotes.value = note.rawContent
        _aiGeneratedOutput.value = note.aiOutput
        _selectedTransformMode.value = note.lastModeUsed
        _selectedCategory.value = note.category
        _checklist.value = note.checklist
        _tags.value = note.tags
        _isPinned.value = note.isPinned
        _isFavorite.value = note.isFavorite
        _selectedAccentHex.value = note.accentHex
        _state.value = if (note.aiOutput.isNotBlank()) {
            AINotesState.Success(note.aiOutput)
        } else {
            AINotesState.Idle
        }
    }

    fun saveCurrentNote(): SmartNoteItem? {
        val raw = _rawNotes.value.trim()
        val aiOut = _aiGeneratedOutput.value.trim()
        if (raw.isEmpty() && aiOut.isEmpty() && _noteTitle.value.isBlank()) return null

        val autoTitle = _noteTitle.value.trim().ifBlank {
            raw.lineSequence().firstOrNull()?.take(42)?.trim()?.ifBlank { "Nota Inteligente AISO" }
                ?: "Nota Inteligente AISO"
        }
        val id = _activeNoteId.value ?: UUID.randomUUID().toString()
        val savedItem = SmartNoteItem(
            id = id,
            title = autoTitle,
            rawContent = raw,
            aiOutput = aiOut,
            lastModeUsed = _selectedTransformMode.value,
            category = _selectedCategory.value,
            checklist = _checklist.value,
            tags = _tags.value.ifEmpty { listOf(_selectedCategory.value.label) },
            isPinned = _isPinned.value,
            isFavorite = _isFavorite.value,
            accentHex = _selectedAccentHex.value,
            updatedAt = System.currentTimeMillis()
        )

        val currentList = _savedNotes.value.toMutableList()
        val existingIdx = currentList.indexOfFirst { it.id == id }
        if (existingIdx >= 0) {
            currentList[existingIdx] = savedItem
        } else {
            currentList.add(0, savedItem)
        }

        // Ordenar: primero fijadas, luego más recientes
        _savedNotes.value = currentList.sortedWith(
            compareByDescending<SmartNoteItem> { it.isPinned }.thenByDescending { it.updatedAt }
        )
        _activeNoteId.value = id
        _noteTitle.value = autoTitle
        persistNotesToStorage()
        return savedItem
    }

    fun deleteNote(noteId: String) {
        _savedNotes.value = _savedNotes.value.filterNot { it.id == noteId }
        if (_activeNoteId.value == noteId) {
            startNewNote()
        }
        persistNotesToStorage()
    }

    fun togglePinOnSavedNote(note: SmartNoteItem) {
        _savedNotes.value = _savedNotes.value.map {
            if (it.id == note.id) it.copy(isPinned = !it.isPinned) else it
        }.sortedWith(compareByDescending<SmartNoteItem> { it.isPinned }.thenByDescending { it.updatedAt })
        persistNotesToStorage()
    }

    fun toggleFavoriteOnSavedNote(note: SmartNoteItem) {
        _savedNotes.value = _savedNotes.value.map {
            if (it.id == note.id) it.copy(isFavorite = !it.isFavorite) else it
        }
        persistNotesToStorage()
    }

    // OCR MULTIMODAL: ESCANEAR APUNTES, PIZARRAS O LIBROS CON CÁMARA / GALERÍA
    fun scanHandwrittenOrBoardImage(bitmap: Bitmap) {
        if (_isScanningImage.value) return
        viewModelScope.launch {
            _isScanningImage.value = true
            _state.value = AINotesState.Loading
            try {
                val prompt = """
                    Analiza esta imagen de apuntes, pizarra, diapositiva o página de libro.
                    1. Transcribe fielmente y organiza todo el texto o ideas visibles.
                    2. Estructura los puntos clave de forma clara y limpia en español.
                """.trimIndent()

                var extractedText: String? = null
                for (modelName in candidateModels) {
                    try {
                        val model = Firebase.ai.generativeModel(
                            modelName = modelName
                        )
                        val response = withTimeout(45_000L) {
                            model.generateContent(
                                content {
                                    image(bitmap)
                                    text(prompt)
                                }
                            )
                        }
                        if (!response.text.isNullOrBlank()) {
                            extractedText = response.text!!.trim()
                            break
                        }
                    } catch (_: Exception) {}
                }

                if (!extractedText.isNullOrBlank()) {
                    val currentRaw = _rawNotes.value.trim()
                    _rawNotes.value = if (currentRaw.isEmpty()) {
                        extractedText
                    } else {
                        "$currentRaw\n\n--- 📸 Texto Escaneado con IA ---\n$extractedText"
                    }
                    organizeNotes(_rawNotes.value, _selectedTransformMode.value)
                } else {
                    _state.value = AINotesState.Error("No se pudo extraer texto de la imagen. Intenta con mayor iluminación.")
                }
            } finally {
                _isScanningImage.value = false
            }
        }
    }

    // TRANSFORMACIÓN INTELIGENTE EN 7 MODOS CON GEMINI AI + FALLBACK ESTRUCTURADO
    fun organizeNotes(
        rawNotesInput: String = _rawNotes.value,
        mode: AiNoteTransformMode = _selectedTransformMode.value
    ) {
        val textToProcess = rawNotesInput.trim()
        if (textToProcess.isBlank()) return
        _rawNotes.value = textToProcess
        _selectedTransformMode.value = mode
        _state.value = AINotesState.Loading

        viewModelScope.launch {
            try {
                val modeInstruction = when (mode) {
                    AiNoteTransformMode.SPEECH_OUTLINE -> """
                        Convierte estas notas en un Esquema Maestro de Discurso basado en "Los secretos del orador exitoso":
                        - 🎯 APERTURA DE IMPACTO (sugiere una Interrogación Retórica, Dato Sorprendente y Gancho Emocional).
                        - 🏛️ DESARROLLO EN 3 PILARES (argumentos centrales, ejemplos y transiciones fluidas).
                        - 🔥 CONCLUSIÓN MEMORABLE (Cierre circular y llamado a la acción concreto).
                        - 🎭 GUÍA ESCÉNICA AISO (Trinidad de la Influencia: lenguaje corporal, pausas y modulación vocal).
                    """.trimIndent()

                    AiNoteTransformMode.EXECUTIVE_SUMMARY -> """
                        Genera un Resumen Ejecutivo de Alto Nivel:
                        - 📌 IDEA CENTRAL EN 1FRASE (Elevator Pitch).
                        - 📊 PUNTOS CLAVE Y HALLAZGOS (viñetas ejecutivas).
                        - 💡 CONCLUSIONES ESTRATÉGICAS Y RECOMENDACIÓN.
                    """.trimIndent()

                    AiNoteTransformMode.ACTION_PLAN -> """
                        Transforma las notas en un Plan de Acción Operativo (Método GTD / Eisenhower):
                        - 🚨 PRIORIDAD INMEDIATA (Qué hacer hoy).
                        - 📅 PRÓXIMOS PASOS E HITOS.
                        - 🤝 DELEGACIÓN, SEGUIMIENTO Y MÉTRICAS DE ÉXITO.
                    """.trimIndent()

                    AiNoteTransformMode.MIND_MAP -> """
                        Construye un Mapa Conceptual Jerárquico Visual en texto:
                        - 🧠 NODO CENTRAL
                        - ├── 🌿 Rama 1 (Subnodos y conexiones)
                        - ├── 🌿 Rama 2 (Subnodos y conexiones)
                        - └── 🌿 Rama 3 (Aplicaciones prácticas y síntesis)
                    """.trimIndent()

                    AiNoteTransformMode.PERSUASIVE_POLISH -> """
                        Reescribe y eleva estas notas con Redacción Ejecutiva y Elocuencia Persuasiva:
                        - ✨ VERSIÓN PULIDA Y ELOCUENTE (lista para presentar o publicar).
                        - 🗣️ FRASES DE PODER (3 citas memorables extraídas de tu idea).
                        - 🔍 MEJORAS APLICADAS (claridad, ritmo y fuerza retórica).
                    """.trimIndent()

                    AiNoteTransformMode.FLASHCARDS_QA -> """
                        Genera Tarjetas de Estudio (Flashcards) y Blindaje ante Preguntas Difíciles:
                        - 🃏 4 FLASHCARDS CLAVE (Pregunta ❓ / Respuesta Directa 💡).
                        - 🛡️ DEFENSA EN ESCENARIO (Cómo responder a preguntas críticas tipo Ernesto el Erudito o Susana la Sniper sobre este tema).
                    """.trimIndent()

                    AiNoteTransformMode.ENGLISH_ADAPT -> """
                        Traduce y adapta estas notas al Inglés Ejecutivo y de Conferencias:
                        - 🇬🇧 EXECUTIVE ENGLISH VERSION (natural, persuasive & professional).
                        - 🗣️ KEY PHRASES & PRONUNCIATION GUIDE (guía fonética de las palabras clave).
                        - 💼 VOCABULARY BOOST (5 términos de alto impacto para usar en la presentación).
                    """.trimIndent()
                }

                val fullPrompt = """
                    Eres AISO Notas IA Studio, asistente ejecutivo de productividad, síntesis y oratoria de élite.
                    $modeInstruction
                    
                    Notas originales del usuario:
                    "$textToProcess"
                """.trimIndent()

                var structuredSuccess = false

                // 1. Intentar con Firebase AI Logic (JSON estructurado con título, output, checklist y tags)
                for (modelName in candidateModels) {
                    try {
                        val model = Firebase.ai.generativeModel(
                            modelName = modelName,
                            generationConfig = generationConfig {
                                responseMimeType = "application/json"
                                responseSchema = smartNoteResponseSchema
                                temperature = 0.45f
                            }
                        )
                        val response = withTimeout(40_000L) {
                            model.generateContent(fullPrompt)
                        }
                        val rawJson = response.text?.trim()
                        if (!rawJson.isNullOrBlank()) {
                            val cleaned = rawJson.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
                            val obj = JSONObject(cleaned)
                            val suggestedTitle = obj.optString("suggestedTitle", "").trim()
                            val formattedOutput = obj.optString("formattedOutput", "").trim()
                            if (formattedOutput.isNotBlank()) {
                                if (_noteTitle.value.isBlank() && suggestedTitle.isNotBlank()) {
                                    _noteTitle.value = suggestedTitle
                                }
                                val actionsArr = obj.optJSONArray("actionItems")
                                if (actionsArr != null && actionsArr.length() > 0) {
                                    val newItems = mutableListOf<NoteChecklistItem>()
                                    for (i in 0 until actionsArr.length()) {
                                        val act = actionsArr.optString(i).trim()
                                        if (act.isNotBlank()) {
                                            newItems.add(NoteChecklistItem(text = act))
                                        }
                                    }
                                    if (newItems.isNotEmpty()) {
                                        _checklist.value = newItems
                                    }
                                }
                                val tagsArr = obj.optJSONArray("suggestedTags")
                                if (tagsArr != null && tagsArr.length() > 0) {
                                    val newTags = mutableListOf<String>()
                                    for (i in 0 until tagsArr.length()) {
                                        val t = tagsArr.optString(i).trim()
                                        if (t.isNotBlank()) newTags.add(t)
                                    }
                                    if (newTags.isNotEmpty()) {
                                        _tags.value = newTags
                                    }
                                }
                                _aiGeneratedOutput.value = formattedOutput
                                _state.value = AINotesState.Success(formattedOutput)
                                saveCurrentNote()
                                structuredSuccess = true
                                break
                            }
                        }
                    } catch (_: Exception) {}
                }

                if (structuredSuccess) return@launch

                // 2. Fallback a GeminiClient si está configurado
                if (GeminiClient.isApiKeyConfigured()) {
                    val response = GeminiClient.chat(
                        contents = listOf(Content(role = "user", parts = listOf(Part(text = fullPrompt)))),
                        systemPrompt = "Eres AISO Notas IA Studio, mentor experto en síntesis ejecutiva y estructuración de discursos."
                    )
                    if (!response.startsWith("Error:") && response.isNotBlank()) {
                        _aiGeneratedOutput.value = response
                        _state.value = AINotesState.Success(response)
                        saveCurrentNote()
                        return@launch
                    }
                }

                // 3. Motor Inteligente Local por modo
                val offlineResult = buildSmartLocalTransformation(textToProcess, mode)
                _aiGeneratedOutput.value = offlineResult
                if (_checklist.value.isEmpty()) {
                    _checklist.value = extractSmartActionItems(textToProcess)
                }
                _state.value = AINotesState.Success(offlineResult)
                saveCurrentNote()
            } catch (_: Exception) {
                val offlineResult = buildSmartLocalTransformation(textToProcess, mode)
                _aiGeneratedOutput.value = offlineResult
                _state.value = AINotesState.Success(offlineResult)
                saveCurrentNote()
            }
        }
    }

    private fun buildSmartLocalTransformation(raw: String, mode: AiNoteTransformMode): String {
        val lines = raw.lines().map { it.trim() }.filter { it.isNotBlank() }
        val mainTopic = _noteTitle.value.ifBlank { lines.firstOrNull()?.take(48) ?: "Tema Principal" }
        return when (mode) {
            AiNoteTransformMode.SPEECH_OUTLINE -> AisoOfflineEngine.organizeNotes(raw)
            AiNoteTransformMode.EXECUTIVE_SUMMARY -> """
                📌 RESUMEN EJECUTIVO: ${mainTopic.uppercase(Locale.getDefault())}
                
                • Idea Fuerza: ${lines.firstOrNull() ?: raw.take(120)}
                • Puntos Clave Detectados (${lines.size}):
                ${lines.take(5).joinToString("\n") { "  ▸ $it" }}
                
                💡 Recomendación Estratégica:
                Prioriza el primer punto como argumento ancla y respalda cada afirmación con un dato verificable o caso práctico.
            """.trimIndent()

            AiNoteTransformMode.ACTION_PLAN -> """
                ✅ PLAN DE ACCIÓN OPERATIVO: $mainTopic
                
                🚨 Prioridad Inmediata (Hoy):
                ${lines.take(2).joinToString("\n") { "  1. Ejecutar: $it" }}
                
                📅 Seguimiento y Consolidación:
                ${lines.drop(2).take(4).ifEmpty { lines }.joinToString("\n") { "  • Validar y medir: $it" }}
            """.trimIndent()

            AiNoteTransformMode.MIND_MAP -> """
                🧠 MAPA CONCEPTUAL: ${mainTopic.uppercase(Locale.getDefault())}
                
                🎯 [${mainTopic.take(35)}]
                ${lines.mapIndexed { idx, line ->
                    val prefix = if (idx == lines.lastIndex) "└──" else "├──"
                    "$prefix 🌿 Pilar ${idx + 1}: $line"
                }.joinToString("\n")}
            """.trimIndent()

            AiNoteTransformMode.PERSUASIVE_POLISH -> """
                ✨ VERSIÓN EJECUTIVA & ELOCUENTE
                
                "${lines.joinToString(". ") { it.replaceFirstChar { c -> c.uppercase() } }}."
                
                🗣️ Frase de Impacto para Escenario:
                "La verdadera ventaja competitiva en torno a $mainTopic no radica solo en la intención, sino en la claridad y firmeza con la que ejecutamos cada idea."
            """.trimIndent()

            AiNoteTransformMode.FLASHCARDS_QA -> """
                🃏 TARJETAS DE ESTUDIO & BLINDAJE ESCÉNICO
                
                ❓ Pregunta 1: ¿Cuál es el eje central de esta nota?
                💡 Respuesta: ${lines.firstOrNull() ?: raw}
                
                ❓ Pregunta 2: ¿Cómo responder a una objeción crítica del público?
                🛡️ Defensa AISO: Reconoce el punto con serenidad, presenta tu evidencia principal y reconduce hacia el beneficio colectivo.
            """.trimIndent()

            AiNoteTransformMode.ENGLISH_ADAPT -> """
                🇬🇧 EXECUTIVE ENGLISH ADAPTATION
                
                • Core Topic: $mainTopic
                • Key Points Summary:
                ${lines.take(4).joinToString("\n") { "  ▸ $it" }}
                
                🗣️ Stage Opening Phrase:
                "Today, we are going to focus on the strategic impact of our core pillars and turn these insights into measurable action."
            """.trimIndent()
        }
    }

    private fun extractSmartActionItems(raw: String): List<NoteChecklistItem> {
        val lines = raw.lines().map { it.trim().removePrefix("-").removePrefix("•").trim() }.filter { it.length > 4 }
        return if (lines.isNotEmpty()) {
            lines.take(4).map { NoteChecklistItem(text = it) }
        } else {
            listOf(
                NoteChecklistItem(text = "Revisar puntos principales de la nota"),
                NoteChecklistItem(text = "Ensayar apertura y cierre en voz alta")
            )
        }
    }

    fun resetState() {
        _state.value = AINotesState.Idle
        _aiGeneratedOutput.value = ""
    }

    private fun loadSavedNotesFromStorage() {
        val rawJson = prefs.getString("saved_smart_notes_json", null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawJson)
                val loaded = mutableListOf<SmartNoteItem>()
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val mode = runCatching {
                        AiNoteTransformMode.valueOf(o.optString("lastModeUsed", "SPEECH_OUTLINE"))
                    }.getOrDefault(AiNoteTransformMode.SPEECH_OUTLINE)
                    val category = runCatching {
                        NoteCategory.valueOf(o.optString("category", "DISCURSOS"))
                    }.getOrDefault(NoteCategory.DISCURSOS)

                    val checklistArr = o.optJSONArray("checklist")
                    val checklistItems = mutableListOf<NoteChecklistItem>()
                    if (checklistArr != null) {
                        for (j in 0 until checklistArr.length()) {
                            val c = checklistArr.getJSONObject(j)
                            checklistItems.add(
                                NoteChecklistItem(
                                    id = c.optString("id", UUID.randomUUID().toString()),
                                    text = c.optString("text"),
                                    isDone = c.optBoolean("isDone", false)
                                )
                            )
                        }
                    }

                    val tagsArr = o.optJSONArray("tags")
                    val tagsList = mutableListOf<String>()
                    if (tagsArr != null) {
                        for (j in 0 until tagsArr.length()) {
                            tagsList.add(tagsArr.optString(j))
                        }
                    }

                    loaded.add(
                        SmartNoteItem(
                            id = o.optString("id", UUID.randomUUID().toString()),
                            title = o.optString("title", "Nota IA"),
                            rawContent = o.optString("rawContent", ""),
                            aiOutput = o.optString("aiOutput", ""),
                            lastModeUsed = mode,
                            category = category,
                            checklist = checklistItems,
                            tags = tagsList,
                            isPinned = o.optBoolean("isPinned", false),
                            isFavorite = o.optBoolean("isFavorite", false),
                            accentHex = o.optLong("accentHex", 0xFF6366F1L),
                            updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                }
                _savedNotes.value = loaded.sortedWith(
                    compareByDescending<SmartNoteItem> { it.isPinned }.thenByDescending { it.updatedAt }
                )
            } catch (_: Exception) {}
        }

        if (_savedNotes.value.isEmpty()) {
            val welcomeNote = SmartNoteItem(
                id = "welcome_aiso_note",
                title = "Pitch de Liderazgo y Persuasión AISO",
                rawContent = "Idea central: Transformar el miedo escénico en energía persuasiva.\n1. Respiración diafragmática antes de salir al escenario.\n2. Empezar con una pregunta retórica que conecte con el dolor o sueño del público.\n3. Cerrar con un llamado a la acción concreto de 30 segundos.",
                aiOutput = "🎯 APERTURA DE IMPACTO\n• Interrogación Retórica: «¿Cuántas grandes ideas se han perdido en el silencio por temor a los primeros 10 segundos frente al público?»\n\n🏛️ DESARROLLO EN 3 PILARES\n1. Dominio Intrapersonal: Convierte la adrenalina en enfoque mediante respiración de caja (4-4-4-4).\n2. Conexión Interpersonal: Habla a las necesidades reales de tu audiencia, no a tu ego.\n3. Cierre Circular: Retoma la pregunta inicial y reta al auditorio a actuar hoy.",
                lastModeUsed = AiNoteTransformMode.SPEECH_OUTLINE,
                category = NoteCategory.DISCURSOS,
                checklist = listOf(
                    NoteChecklistItem(text = "Practicar apertura frente al espejo 3 veces", isDone = true),
                    NoteChecklistItem(text = "Medir el tiempo en el Cronógrafo Apple (meta: 3 min)", isDone = false)
                ),
                tags = listOf("Oratoria", "Pitch", "Liderazgo"),
                isPinned = true,
                isFavorite = true,
                accentHex = 0xFFF59E0BL
            )
            _savedNotes.value = listOf(welcomeNote)
            persistNotesToStorage()
        }
    }

    private fun persistNotesToStorage() {
        val arr = JSONArray()
        _savedNotes.value.forEach { note ->
            arr.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("rawContent", note.rawContent)
                    put("aiOutput", note.aiOutput)
                    put("lastModeUsed", note.lastModeUsed.name)
                    put("category", note.category.name)
                    put("isPinned", note.isPinned)
                    put("isFavorite", note.isFavorite)
                    put("accentHex", note.accentHex)
                    put("updatedAt", note.updatedAt)

                    val cArr = JSONArray()
                    note.checklist.forEach { item ->
                        cArr.put(
                            JSONObject().apply {
                                put("id", item.id)
                                put("text", item.text)
                                put("isDone", item.isDone)
                            }
                        )
                    }
                    put("checklist", cArr)

                    val tArr = JSONArray()
                    note.tags.forEach { tArr.put(it) }
                    put("tags", tArr)
                }
            )
        }
        prefs.edit().putString("saved_smart_notes_json", arr.toString()).apply()
    }
}
