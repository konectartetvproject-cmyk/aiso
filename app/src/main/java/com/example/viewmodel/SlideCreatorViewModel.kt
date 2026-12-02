package com.example.viewmodel

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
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
import com.example.network.Content
import com.example.network.GeminiClient
import com.example.network.Part
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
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

data class SlideThemePalette(
    val id: String,
    val name: String,
    val description: String,
    val bgStartColor: Int,
    val bgEndColor: Int,
    val cardBgColor: Int,
    val primaryAccentColor: Int,
    val secondaryAccentColor: Int,
    val titleTextColor: Int,
    val bodyTextColor: Int,
    val mutedTextColor: Int,
    val badgeBgColor: Int,
    val badgeTextColor: Int
)

data class SlideItem(
    val slideNumber: Int,
    val title: String,
    val subtitle: String,
    val bulletPoints: List<String>,
    val keyMetricOrQuote: String,
    val visualCaption: String,
    val imagePrompt: String,
    val visualType: String = "KEY_CONCEPT", // HERO_COVER, KEY_METRICS, PROCESS_FLOW, COMPARISON, CLOSING_ACTION
    val speakerNotes: String
)

data class SlideDeck(
    val id: String,
    val topic: String,
    val audienceAndGoal: String,
    val presenterName: String,
    val themeId: String,
    val title: String,
    val subtitle: String,
    val slides: List<SlideItem>,
    val createdAtMillis: Long = System.currentTimeMillis()
)

class SlideCreatorViewModel : ViewModel() {

    companion object {
        private const val TAG = "SlideCreatorViewModel"
        private const val PREFS_NAME = "aiso_slide_creator_prefs_v1"
        private const val KEY_SAVED_DECKS = "saved_slide_decks_json"
    }

    val availableThemes = listOf(
        SlideThemePalette(
            id = "MINIMAL_BLANCO",
            name = "Minimalista Blanco",
            description = "Fondo blanco limpio, acentos azul real y esmeralda ejecutivo",
            bgStartColor = Color.parseColor("#FFFFFF"),
            bgEndColor = Color.parseColor("#F1F5F9"),
            cardBgColor = Color.parseColor("#F8FAFC"),
            primaryAccentColor = Color.parseColor("#2563EB"),
            secondaryAccentColor = Color.parseColor("#059669"),
            titleTextColor = Color.parseColor("#0F172A"),
            bodyTextColor = Color.parseColor("#1E293B"),
            mutedTextColor = Color.parseColor("#64748B"),
            badgeBgColor = Color.parseColor("#DBEAFE"),
            badgeTextColor = Color.parseColor("#1D4ED8")
        ),
        SlideThemePalette(
            id = "CORPORATIVO_AZUL",
            name = "Ejecutivo Azul",
            description = "Estilo corporativo de alto impacto para negocios y conferencias",
            bgStartColor = Color.parseColor("#0F172A"),
            bgEndColor = Color.parseColor("#1E3A8A"),
            cardBgColor = Color.parseColor("#1E293B"),
            primaryAccentColor = Color.parseColor("#38BDF8"),
            secondaryAccentColor = Color.parseColor("#60A5FA"),
            titleTextColor = Color.parseColor("#FFFFFF"),
            bodyTextColor = Color.parseColor("#E2E8F0"),
            mutedTextColor = Color.parseColor("#94A3B8"),
            badgeBgColor = Color.parseColor("#1D4ED8"),
            badgeTextColor = Color.parseColor("#E0F2FE")
        ),
        SlideThemePalette(
            id = "ESMERALDA_PRO",
            name = "Esmeralda Moderno",
            description = "Diseño fresco para innovación, sostenibilidad, salud y educación",
            bgStartColor = Color.parseColor("#F0FDF4"),
            bgEndColor = Color.parseColor("#DCFCE7"),
            cardBgColor = Color.parseColor("#FFFFFF"),
            primaryAccentColor = Color.parseColor("#059669"),
            secondaryAccentColor = Color.parseColor("#0D9488"),
            titleTextColor = Color.parseColor("#064E3B"),
            bodyTextColor = Color.parseColor("#0F172A"),
            mutedTextColor = Color.parseColor("#047857"),
            badgeBgColor = Color.parseColor("#A7F3D0"),
            badgeTextColor = Color.parseColor("#065F46")
        ),
        SlideThemePalette(
            id = "GALA_DORADA",
            name = "Gala & Liderazgo",
            description = "Contraste elegante carbón y dorado para discursos magistrales",
            bgStartColor = Color.parseColor("#18181B"),
            bgEndColor = Color.parseColor("#27272A"),
            cardBgColor = Color.parseColor("#27272A"),
            primaryAccentColor = Color.parseColor("#F59E0B"),
            secondaryAccentColor = Color.parseColor("#FBBF24"),
            titleTextColor = Color.parseColor("#FAFAFA"),
            bodyTextColor = Color.parseColor("#E4E4E7"),
            mutedTextColor = Color.parseColor("#A1A1AA"),
            badgeBgColor = Color.parseColor("#78350F"),
            badgeTextColor = Color.parseColor("#FEF3C7")
        )
    )

    val slideCountOptions = listOf(5, 7, 10)

    private val _selectedThemeId = MutableStateFlow(availableThemes.first().id)
    val selectedThemeId: StateFlow<String> = _selectedThemeId.asStateFlow()

    private val _selectedSlideCount = MutableStateFlow(7)
    val selectedSlideCount: StateFlow<Int> = _selectedSlideCount.asStateFlow()

    private val _currentDeck = MutableStateFlow<SlideDeck?>(null)
    val currentDeck: StateFlow<SlideDeck?> = _currentDeck.asStateFlow()

    private val _savedDecks = MutableStateFlow<List<SlideDeck>>(emptyList())
    val savedDecks: StateFlow<List<SlideDeck>> = _savedDecks.asStateFlow()

    private val _currentSlideIndex = MutableStateFlow(0)
    val currentSlideIndex: StateFlow<Int> = _currentSlideIndex.asStateFlow()

    // Mapa de imágenes (Bitmaps) generadas por IA o subidas por el usuario, clave: "${deckId}_${slideNumber}"
    private val _slideBitmaps = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val slideBitmaps: StateFlow<Map<String, Bitmap>> = _slideBitmaps.asStateFlow()

    // Estado de carga por diapositiva al generar imagen con IA
    private val _generatingImageForSlides = MutableStateFlow<Set<Int>>(emptySet())
    val generatingImageForSlides: StateFlow<Set<Int>> = _generatingImageForSlides.asStateFlow()

    private val _isGeneratingDeck = MutableStateFlow(false)
    val isGeneratingDeck: StateFlow<Boolean> = _isGeneratingDeck.asStateFlow()

    private val _isExportingPdf = MutableStateFlow(false)
    val isExportingPdf: StateFlow<Boolean> = _isExportingPdf.asStateFlow()

    private val _includeSpeakerNotesInPdf = MutableStateFlow(true)
    val includeSpeakerNotesInPdf: StateFlow<Boolean> = _includeSpeakerNotesInPdf.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _lastExportedPdfName = MutableStateFlow<String?>(null)
    val lastExportedPdfName: StateFlow<String?> = _lastExportedPdfName.asStateFlow()

    private var isInitialized = false

    private val presentationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Título principal impactante y profesional de la presentación"),
                "subtitle" to Schema.string("Subtítulo ejecutivo o promesa central de la presentación"),
                "slides" to Schema.array(
                    Schema.obj(
                        properties = mapOf(
                            "slideNumber" to Schema.integer("Número secuencial de la diapositiva empezando en 1"),
                            "title" to Schema.string("Título claro y contundente de la diapositiva (máximo 8 palabras)"),
                            "subtitle" to Schema.string("Subtítulo o enfoque de esta diapositiva"),
                            "bulletPoints" to Schema.array(
                                Schema.string("Punto clave conciso, con datos concretos, ejemplos o acciones claras (3 a 4 puntos por diapositiva)")
                            ),
                            "keyMetricOrQuote" to Schema.string("Dato estadístico relevante, cifra clave o frase memorable para destacar en la diapositiva"),
                            "visualCaption" to Schema.string("Descripción breve del gráfico o ilustración visual que acompaña la diapositiva"),
                            "imagePrompt" to Schema.string("Prompt visual detallado para generar una ilustración o fotografía profesional limpia y moderna (sin texto incrustado) que represente esta diapositiva"),
                            "visualType" to Schema.string("Uno de: HERO_COVER, KEY_METRICS, PROCESS_FLOW, COMPARISON, CLOSING_ACTION"),
                            "speakerNotes" to Schema.string("Guion sugerido para el orador al presentar esta diapositiva, incluyendo consejo de voz, pausa o lenguaje corporal según AISO IA")
                        )
                    )
                )
            )
        )
    }

    private val deckModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = presentationSchema
                temperature = 0.4f
            }
        )
    }

    private val deckLiteModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = presentationSchema
                temperature = 0.4f
            }
        )
    }

    private val imageGenModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            }
        )
    }

    fun initializeIfNeeded(context: Context) {
        if (isInitialized) return
        isInitialized = true
        loadSavedDecks(context)
    }

    fun selectTheme(themeId: String) {
        _selectedThemeId.value = themeId
        val active = _currentDeck.value
        if (active != null) {
            _currentDeck.value = active.copy(themeId = themeId)
        }
    }

    fun selectSlideCount(count: Int) {
        _selectedSlideCount.value = count
    }

    fun selectSlideIndex(index: Int) {
        val deck = _currentDeck.value ?: return
        if (index in deck.slides.indices) {
            _currentSlideIndex.value = index
        }
    }

    fun setIncludeSpeakerNotesInPdf(include: Boolean) {
        _includeSpeakerNotesInPdf.value = include
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearStatus() {
        _statusMessage.value = null
    }

    fun startNewPresentationPrompt() {
        _currentDeck.value = null
        _currentSlideIndex.value = 0
        _errorMessage.value = null
        _statusMessage.value = null
    }

    fun selectSavedDeck(deck: SlideDeck) {
        _currentDeck.value = deck
        _selectedThemeId.value = deck.themeId
        _currentSlideIndex.value = 0
        _errorMessage.value = null
    }

    fun deleteSavedDeck(context: Context, deckId: String) {
        val updated = _savedDecks.value.filterNot { it.id == deckId }
        _savedDecks.value = updated
        if (_currentDeck.value?.id == deckId) {
            _currentDeck.value = null
            _currentSlideIndex.value = 0
        }
        persistDecks(context, updated)
    }

    fun getThemeById(themeId: String): SlideThemePalette {
        return availableThemes.firstOrNull { it.id == themeId } ?: availableThemes.first()
    }

    fun bitmapKey(deckId: String, slideNumber: Int): String = "${deckId}_$slideNumber"

    fun setCustomSlideBitmap(context: Context, slideNumber: Int, uri: Uri) {
        val deck = _currentDeck.value ?: return
        viewModelScope.launch {
            try {
                val bitmap = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                }
                if (bitmap != null) {
                    val scaled = scaleBitmapDown(bitmap, 1024)
                    val key = bitmapKey(deck.id, slideNumber)
                    _slideBitmaps.value = _slideBitmaps.value + (key to scaled)
                    _statusMessage.value = "Imagen aplicada a la diapositiva #$slideNumber."
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error cargando imagen de galería", e)
                _errorMessage.value = "No se pudo cargar la imagen seleccionada."
            }
        }
    }

    fun generatePresentation(
        context: Context,
        rawTopic: String,
        audienceAndGoal: String,
        presenterName: String,
        autoGenerateImages: Boolean = true
    ) {
        val topic = rawTopic.trim()
        if (topic.isBlank()) {
            _errorMessage.value = "Escribe el tema de la presentación que deseas diseñar."
            return
        }

        val count = _selectedSlideCount.value
        val themeId = _selectedThemeId.value
        val cleanAudience = audienceAndGoal.trim().ifBlank { "Público profesional y académico" }
        val cleanPresenter = presenterName.trim().ifBlank { "Orador AISO" }

        viewModelScope.launch {
            _isGeneratingDeck.value = true
            _errorMessage.value = null
            _statusMessage.value = "Diseñando estructura, contenido visual y notas de oratoria ($count diapositivas)..."

            val prompt = """
                Eres AISO IA, diseñador experto de presentaciones ejecutivas y mentor de oratoria basado en "Los secretos del orador exitoso".
                Diseña una presentación profesional completa de EXACTAMENTE $count diapositivas sobre el siguiente tema:
                - TEMA CENTRAL: "$topic"
                - AUDIENCIA Y OBJETIVO: "$cleanAudience"
                - PRESENTADOR: "$cleanPresenter"

                REGLAS DE DISEÑO DE DIAPOSITIVAS:
                1. La Diapositiva 1 debe ser la portada de alto impacto (visualType = "HERO_COVER") con una apertura magnética (interrogación retórica, dato impactante o promesa clara).
                2. Las diapositivas intermedias deben desarrollar el tema con estructura lógica, datos verificables, ejemplos prácticos, marcos de trabajo y comparativas (alterna visualType entre "KEY_METRICS", "PROCESS_FLOW" y "COMPARISON").
                3. La última diapositiva (#$count) debe ser un cierre memorable con llamado a la acción (visualType = "CLOSING_ACTION").
                4. Cada diapositiva debe incluir entre 3 y 4 bulletPoints claros, directos y visuales (máximo 16 palabras por viñeta para que luzcan impecables en formato 16:9).
                5. En `keyMetricOrQuote` coloca una cifra clave, porcentaje, fórmula o cita corta de alto impacto relacionada con esa diapositiva.
                6. En `imagePrompt` redacta una descripción visual fotográfica o de ilustración moderna (sin texto dentro de la imagen) para generar la imagen de esa diapositiva.
                7. En `speakerNotes` escribe qué debe decir el orador y cómo modular la voz, hacer pausas o moverse en el escenario.
                Responde únicamente con el JSON válido según el esquema.
            """.trimIndent()

            try {
                val jsonText = generateDeckJsonWithFallback(prompt)
                val parsedDeck = parseDeckJson(
                    jsonText = jsonText,
                    topic = topic,
                    audienceAndGoal = cleanAudience,
                    presenterName = cleanPresenter,
                    themeId = themeId
                )

                _currentDeck.value = parsedDeck
                _currentSlideIndex.value = 0

                val updatedSaved = listOf(parsedDeck) + _savedDecks.value.filterNot { it.id == parsedDeck.id }.take(14)
                _savedDecks.value = updatedSaved
                persistDecks(context, updatedSaved)

                _statusMessage.value = "Presentación de ${parsedDeck.slides.size} diapositivas creada. Generando ilustraciones con IA..."
                _isGeneratingDeck.value = false

                // Generar automáticamente imágenes IA para las primeras diapositivas (o cuando el usuario lo solicite)
                if (autoGenerateImages && parsedDeck.slides.isNotEmpty()) {
                    // Generamos la imagen IA de la portada inmediatamente en segundo plano
                    generateAiImageForSlide(parsedDeck.slides.first().slideNumber, silentOnQuota = true)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout generando presentación", e)
                _isGeneratingDeck.value = false
                _errorMessage.value = "La creación de las diapositivas tardó más de 60 segundos. Intenta nuevamente."
                _statusMessage.value = null
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generando presentación", e)
                _isGeneratingDeck.value = false
                _errorMessage.value = "No se pudo generar la presentación: ${e.localizedMessage ?: "Verifica tu conexión."}"
                _statusMessage.value = null
            }
        }
    }

    private suspend fun generateDeckJsonWithFallback(prompt: String): String {
        val primaryAttempt = runCatching {
            withTimeout(60_000L) {
                deckModel.generateContent(prompt).text
            }
        }.getOrNull()

        if (!primaryAttempt.isNullOrBlank()) return primaryAttempt

        val liteAttempt = withTimeout(60_000L) {
            deckLiteModel.generateContent(prompt).text
        }
        if (!liteAttempt.isNullOrBlank()) return liteAttempt

        throw IllegalStateException("El servicio de IA no devolvió contenido para las diapositivas.")
    }

    fun generateAiImageForSlide(
        slideNumber: Int,
        customPromptOverride: String? = null,
        silentOnQuota: Boolean = false
    ) {
        val deck = _currentDeck.value ?: return
        val slide = deck.slides.firstOrNull { it.slideNumber == slideNumber } ?: return
        if (_generatingImageForSlides.value.contains(slideNumber)) return

        val promptToUse = (customPromptOverride?.takeIf { it.isNotBlank() } ?: slide.imagePrompt).trim()
        val enhancedVisualPrompt = """
            High quality professional presentation illustration for a 16:9 corporate slide about "${deck.topic}" - "${slide.title}".
            Visual scene: $promptToUse.
            Clean modern editorial style, vibrant lighting, sharp focus, no embedded text or letters.
        """.trimIndent()

        viewModelScope.launch {
            _generatingImageForSlides.value = _generatingImageForSlides.value + slideNumber
            if (!silentOnQuota) {
                _errorMessage.value = null
                _statusMessage.value = "Generando imagen con AISO IA para la diapositiva #$slideNumber (puede tomar 20-45 s)..."
            }

            try {
                val response = withTimeout(60_000L) {
                    imageGenModel.generateContent(enhancedVisualPrompt)
                }
                val generatedBitmap = response.candidates.firstOrNull()
                    ?.content?.parts?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image

                if (generatedBitmap != null) {
                    val scaled = scaleBitmapDown(generatedBitmap, 1024)
                    val key = bitmapKey(deck.id, slideNumber)
                    _slideBitmaps.value = _slideBitmaps.value + (key to scaled)
                    _statusMessage.value = "Imagen IA generada para la diapositiva #$slideNumber."
                } else if (!silentOnQuota) {
                    _errorMessage.value = "No se recibió imagen del modelo para la diapositiva #$slideNumber."
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timeout generando imagen de diapositiva #$slideNumber", e)
                if (!silentOnQuota) {
                    _errorMessage.value = "La generación de imagen para la diapositiva #$slideNumber superó los 60 segundos."
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Error generando imagen IA para diapositiva #$slideNumber", e)
                if (!silentOnQuota) {
                    _errorMessage.value = "No se pudo generar la imagen IA: ${e.localizedMessage ?: "Intenta de nuevo o elige una foto de tu galería."}"
                }
            } finally {
                _generatingImageForSlides.value = _generatingImageForSlides.value - slideNumber
            }
        }
    }

    fun generateAllMissingSlideImages() {
        val deck = _currentDeck.value ?: return
        viewModelScope.launch {
            _statusMessage.value = "Generando ilustraciones IA para las diapositivas..."
            for (slide in deck.slides) {
                val key = bitmapKey(deck.id, slide.slideNumber)
                if (!_slideBitmaps.value.containsKey(key)) {
                    generateAiImageForSlide(slide.slideNumber, silentOnQuota = true)
                }
            }
            _statusMessage.value = "Ilustraciones actualizadas. Ya puedes descargar tu PDF."
        }
    }

    fun updateSlideContent(
        context: Context,
        slideNumber: Int,
        newTitle: String,
        newSubtitle: String,
        newBullets: List<String>,
        newKeyMetric: String,
        newSpeakerNotes: String,
        newImagePrompt: String
    ) {
        val deck = _currentDeck.value ?: return
        val updatedSlides = deck.slides.map { slide ->
            if (slide.slideNumber == slideNumber) {
                slide.copy(
                    title = newTitle.trim().ifBlank { slide.title },
                    subtitle = newSubtitle.trim(),
                    bulletPoints = newBullets.map { it.trim() }.filter { it.isNotBlank() }.ifEmpty { slide.bulletPoints },
                    keyMetricOrQuote = newKeyMetric.trim(),
                    speakerNotes = newSpeakerNotes.trim(),
                    imagePrompt = newImagePrompt.trim().ifBlank { slide.imagePrompt }
                )
            } else {
                slide
            }
        }
        val updatedDeck = deck.copy(slides = updatedSlides)
        _currentDeck.value = updatedDeck
        val updatedSaved = _savedDecks.value.map { if (it.id == updatedDeck.id) updatedDeck else it }
        _savedDecks.value = updatedSaved
        persistDecks(context, updatedSaved)
        _statusMessage.value = "Diapositiva #$slideNumber actualizada."
    }

    /**
     * Renderiza una diapositiva completa en formato 16:9 HD (1280 x 720 px) en un Canvas,
     * combinando la paleta del tema, tipografía ejecutiva, tarjetas de puntos clave y la
     * imagen IA/galería o infografía visual temática en el panel derecho.
     */
    fun renderSlideToBitmap(
        deck: SlideDeck,
        slide: SlideItem,
        theme: SlideThemePalette,
        customBitmap: Bitmap?,
        width: Int = 1280,
        height: Int = 720
    ): Bitmap {
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        drawSlideOnCanvas(
            canvas = canvas,
            deck = deck,
            slide = slide,
            theme = theme,
            customBitmap = customBitmap,
            width = width.toFloat(),
            height = height.toFloat()
        )
        return bmp
    }

    private fun drawSlideOnCanvas(
        canvas: Canvas,
        deck: SlideDeck,
        slide: SlideItem,
        theme: SlideThemePalette,
        customBitmap: Bitmap?,
        width: Float,
        height: Float
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Fondo en gradiente suave 16:9
        paint.shader = LinearGradient(
            0f, 0f, width, height,
            theme.bgStartColor, theme.bgEndColor,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, paint)
        paint.shader = null

        // Decoración geométrica sutil en las esquinas
        paint.color = theme.primaryAccentColor
        paint.alpha = 22
        canvas.drawCircle(width - 90f, 80f, 180f, paint)
        paint.color = theme.secondaryAccentColor
        paint.alpha = 18
        canvas.drawCircle(width * 0.62f, height - 40f, 150f, paint)
        paint.alpha = 255

        // Barra superior de acento
        paint.color = theme.primaryAccentColor
        canvas.drawRect(0f, 0f, width, 10f, paint)

        // 2. Encabezado superior (Tema + Número de diapositiva)
        val padX = 56f
        val topY = 38f

        // Pastilla "DIAPOSITIVA X / N"
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.badgeBgColor
        }
        val badgeRect = RectF(padX, topY, padX + 195f, topY + 36f)
        canvas.drawRoundRect(badgeRect, 18f, 18f, badgePaint)

        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.badgeTextColor
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "DIAPOSITIVA ${slide.slideNumber} / ${deck.slides.size}",
            padX + 18f,
            topY + 23f,
            badgeTextPaint
        )

        // Nombre de la presentación a la derecha del encabezado
        val headerDeckPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.mutedTextColor
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.RIGHT
        }
        val deckHeaderTitle = if (deck.title.length > 58) deck.title.take(55) + "..." else deck.title
        canvas.drawText(deckHeaderTitle.uppercase(), width - padX, topY + 24f, headerDeckPaint)

        // 3. Columnas: Izquierda (54% contenido) y Derecha (40% Imagen / Infografía visual)
        val leftColumnWidth = width * 0.53f
        val rightColumnLeft = padX + leftColumnWidth + 32f
        val rightColumnWidth = width - rightColumnLeft - padX

        // Título de la diapositiva
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.titleTextColor
            textSize = if (slide.slideNumber == 1) 40f else 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val titleBottomY = drawMultilineText(
            canvas = canvas,
            text = slide.title,
            textPaint = titlePaint,
            x = padX,
            y = 92f,
            maxWidth = leftColumnWidth.toInt(),
            maxLines = 2
        )

        // Subtítulo
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primaryAccentColor
            textSize = 19f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitleBottomY = if (slide.subtitle.isNotBlank()) {
            drawMultilineText(
                canvas = canvas,
                text = slide.subtitle,
                textPaint = subtitlePaint,
                x = padX,
                y = titleBottomY + 8f,
                maxWidth = leftColumnWidth.toInt(),
                maxLines = 2
            )
        } else {
            titleBottomY + 4f
        }

        // 4. Tarjetas de Viñetas (Bullet Points)
        var currentBulletY = subtitleBottomY + 18f
        val bullets = slide.bulletPoints.take(4)
        val availableBulletsHeight = (height - 155f) - currentBulletY
        val singleBulletMaxH = ((availableBulletsHeight / bullets.size.coerceAtLeast(1)) - 10f).coerceIn(58f, 92f)

        val bulletCardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.cardBgColor
        }
        val bulletBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primaryAccentColor
            alpha = 55
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val bulletTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.bodyTextColor
            textSize = 17.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val numberCirclePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primaryAccentColor
        }
        val numberTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 15f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }

        bullets.forEachIndexed { idx, bullet ->
            val cardRect = RectF(
                padX,
                currentBulletY,
                padX + leftColumnWidth,
                currentBulletY + singleBulletMaxH
            )
            canvas.drawRoundRect(cardRect, 14f, 14f, bulletCardPaint)
            canvas.drawRoundRect(cardRect, 14f, 14f, bulletBorderPaint)

            // Círculo numerado
            val cx = padX + 26f
            val cy = currentBulletY + singleBulletMaxH / 2f
            canvas.drawCircle(cx, cy, 14f, numberCirclePaint)
            canvas.drawText("${idx + 1}", cx, cy + 5f, numberTextPaint)

            // Texto de la viñeta
            drawMultilineText(
                canvas = canvas,
                text = bullet,
                textPaint = bulletTextPaint,
                x = padX + 52f,
                y = currentBulletY + 12f,
                maxWidth = (leftColumnWidth - 68f).toInt(),
                maxLines = 2
            )

            currentBulletY += singleBulletMaxH + 10f
        }

        // 5. Franja destacada inferior (Dato Clave / Cita de Impacto)
        if (slide.keyMetricOrQuote.isNotBlank()) {
            val quoteTop = (height - 122f).coerceAtLeast(currentBulletY + 2f)
            val quoteRect = RectF(padX, quoteTop, padX + leftColumnWidth, height - 60f)
            val quoteBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.badgeBgColor
            }
            canvas.drawRoundRect(quoteRect, 12f, 12f, quoteBgPaint)

            // Barra lateral de acento en la cita
            val accentStripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.secondaryAccentColor
            }
            canvas.drawRoundRect(
                RectF(padX, quoteTop, padX + 8f, height - 60f),
                4f,
                4f,
                accentStripePaint
            )

            val quoteTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.badgeTextColor
                textSize = 15.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            drawMultilineText(
                canvas = canvas,
                text = "★ ${slide.keyMetricOrQuote}",
                textPaint = quoteTextPaint,
                x = padX + 20f,
                y = quoteTop + 10f,
                maxWidth = (leftColumnWidth - 32f).toInt(),
                maxLines = 2
            )
        }

        // 6. Panel Derecho: Imagen IA / Foto del usuario o Ilustración Infográfica Temática
        val imageFrameRect = RectF(
            rightColumnLeft,
            96f,
            rightColumnLeft + rightColumnWidth,
            height - 60f
        )

        drawRightVisualPanel(
            canvas = canvas,
            frameRect = imageFrameRect,
            slide = slide,
            deck = deck,
            theme = theme,
            customBitmap = customBitmap
        )

        // 7. Pie de página
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.mutedTextColor
            textSize = 13.5f
        }
        canvas.drawText(
            "${deck.presenterName}  •  ${deck.audienceAndGoal.take(48)}  •  Diseñado con AISO IA",
            padX,
            height - 22f,
            footerPaint
        )
    }

    private fun drawRightVisualPanel(
        canvas: Canvas,
        frameRect: RectF,
        slide: SlideItem,
        deck: SlideDeck,
        theme: SlideThemePalette,
        customBitmap: Bitmap?
    ) {
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.cardBgColor
        }
        canvas.drawRoundRect(frameRect, 22f, 22f, cardPaint)

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primaryAccentColor
            alpha = 80
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }

        if (customBitmap != null && !customBitmap.isRecycled) {
            // Dibujar la imagen generada por IA o subida por el usuario con esquinas redondeadas y leyenda inferior
            val captionHeight = 74f
            val imgRect = RectF(
                frameRect.left + 10f,
                frameRect.top + 10f,
                frameRect.right - 10f,
                frameRect.bottom - captionHeight
            )

            val saveCount = canvas.save()
            val clipPath = Path().apply {
                addRoundRect(imgRect, 16f, 16f, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)

            // Center-crop scaling
            val bw = customBitmap.width.toFloat()
            val bh = customBitmap.height.toFloat()
            val targetW = imgRect.width()
            val targetH = imgRect.height()
            val scale = maxOf(targetW / bw, targetH / bh)
            val scaledW = bw * scale
            val scaledH = bh * scale
            val dx = imgRect.left + (targetW - scaledW) / 2f
            val dy = imgRect.top + (targetH - scaledH) / 2f
            val destRect = RectF(dx, dy, dx + scaledW, dy + scaledH)
            canvas.drawBitmap(customBitmap, null, destRect, Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restoreToCount(saveCount)

            // Leyenda debajo de la imagen
            val captionTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.primaryAccentColor
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            canvas.drawText(
                "VISUAL IA • DIAPOSITIVA #${slide.slideNumber}",
                frameRect.left + 18f,
                frameRect.bottom - captionHeight + 22f,
                captionTitlePaint
            )

            val captionBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = theme.bodyTextColor
                textSize = 14f
            }
            drawMultilineText(
                canvas = canvas,
                text = slide.visualCaption.ifBlank { slide.title },
                textPaint = captionBodyPaint,
                x = frameRect.left + 18f,
                y = frameRect.bottom - captionHeight + 28f,
                maxWidth = (frameRect.width() - 36f).toInt(),
                maxLines = 2
            )
            canvas.drawRoundRect(frameRect, 22f, 22f, borderPaint)
            return
        }

        // Si aún no se ha generado una foto IA personalizada, renderizamos una infografía vectorial temática de alta resolución
        val saveCount = canvas.save()
        val clipPath = Path().apply {
            addRoundRect(frameRect, 22f, 22f, Path.Direction.CW)
        }
        canvas.clipPath(clipPath)

        // Gradiente superior del bloque visual
        val heroHeight = frameRect.height() * 0.56f
        val heroRect = RectF(frameRect.left, frameRect.top, frameRect.right, frameRect.top + heroHeight)
        val gradPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                heroRect.left, heroRect.top, heroRect.right, heroRect.bottom,
                theme.primaryAccentColor, theme.secondaryAccentColor,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(heroRect, gradPaint)

        // Círculos y gráficos vectoriales según el tipo visual de la diapositiva
        val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            alpha = 35
        }
        canvas.drawCircle(heroRect.right - 40f, heroRect.top + 40f, 95f, overlayPaint)
        canvas.drawCircle(heroRect.left + 50f, heroRect.bottom - 20f, 70f, overlayPaint)

        // Dibujar diagrama temático limpio en el centro del bloque superior
        val centerX = heroRect.centerX()
        val centerY = heroRect.centerY()
        val graphicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        val strokeGraphicPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }

        when (slide.visualType.uppercase()) {
            "KEY_METRICS" -> {
                // Gráfico de barras ascendentes + línea de tendencia
                val barW = 34f
                val gap = 22f
                val startX = centerX - ((barW * 4 + gap * 3) / 2f)
                val baseY = heroRect.bottom - 42f
                val heights = listOf(65f, 105f, 145f, 190f)
                heights.forEachIndexed { i, h ->
                    val bx = startX + i * (barW + gap)
                    graphicPaint.alpha = 180 + (i * 20).coerceAtMost(75)
                    canvas.drawRoundRect(
                        RectF(bx, baseY - h, bx + barW, baseY),
                        8f, 8f, graphicPaint
                    )
                }
            }
            "PROCESS_FLOW" -> {
                // Diagrama de 3 nodos conectados
                val nodeR = 32f
                val yNode = centerY - 6f
                val x1 = centerX - 115f
                val x2 = centerX
                val x3 = centerX + 115f
                canvas.drawLine(x1 + nodeR, yNode, x2 - nodeR, yNode, strokeGraphicPaint)
                canvas.drawLine(x2 + nodeR, yNode, x3 - nodeR, yNode, strokeGraphicPaint)
                listOf(x1, x2, x3).forEachIndexed { idx, nx ->
                    graphicPaint.alpha = 235
                    canvas.drawCircle(nx, yNode, nodeR, graphicPaint)
                    val numP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = theme.primaryAccentColor
                        textSize = 22f
                        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                        textAlign = Paint.Align.CENTER
                    }
                    canvas.drawText("0${idx + 1}", nx, yNode + 8f, numP)
                }
            }
            "COMPARISON" -> {
                // Dos columnas comparativas de alto contraste
                val boxW = (heroRect.width() - 84f) / 2f
                val boxH = heroRect.height() - 84f
                val leftBox = RectF(heroRect.left + 28f, heroRect.top + 42f, heroRect.left + 28f + boxW, heroRect.top + 42f + boxH)
                val rightBox = RectF(leftBox.right + 28f, leftBox.top, leftBox.right + 28f + boxW, leftBox.bottom)
                graphicPaint.alpha = 45
                canvas.drawRoundRect(leftBox, 16f, 16f, graphicPaint)
                graphicPaint.alpha = 85
                canvas.drawRoundRect(rightBox, 16f, 16f, graphicPaint)
                canvas.drawRoundRect(leftBox, 16f, 16f, strokeGraphicPaint)
                canvas.drawRoundRect(rightBox, 16f, 16f, strokeGraphicPaint)

                val cmpTextP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.WHITE
                    textSize = 24f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("A", leftBox.centerX(), leftBox.centerY() + 8f, cmpTextP)
                canvas.drawText("B+", rightBox.centerX(), rightBox.centerY() + 8f, cmpTextP)
            }
            else -> {
                // Emblema ejecutivo central con anillos concéntricos
                graphicPaint.alpha = 40
                canvas.drawCircle(centerX, centerY, 92f, graphicPaint)
                graphicPaint.alpha = 75
                canvas.drawCircle(centerX, centerY, 68f, graphicPaint)
                graphicPaint.alpha = 245
                canvas.drawCircle(centerX, centerY, 44f, graphicPaint)

                val iconTextP = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = theme.primaryAccentColor
                    textSize = 26f
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                }
                canvas.drawText("#${slide.slideNumber}", centerX, centerY + 9f, iconTextP)
            }
        }

        // Parte inferior del panel visual: Resumen visual + Idea Clave
        val infoTop = heroRect.bottom + 20f
        val tagPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.primaryAccentColor
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "ESQUEMA VISUAL • ${deck.topic.take(28).uppercase()}",
            frameRect.left + 22f,
            infoTop + 14f,
            tagPaint
        )

        val captionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.titleTextColor
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val capBottom = drawMultilineText(
            canvas = canvas,
            text = slide.visualCaption.ifBlank { slide.title },
            textPaint = captionPaint,
            x = frameRect.left + 22f,
            y = infoTop + 26f,
            maxWidth = (frameRect.width() - 44f).toInt(),
            maxLines = 3
        )

        val subCaptionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = theme.mutedTextColor
            textSize = 14.5f
        }
        drawMultilineText(
            canvas = canvas,
            text = slide.keyMetricOrQuote.ifBlank { slide.subtitle },
            textPaint = subCaptionPaint,
            x = frameRect.left + 22f,
            y = capBottom + 10f,
            maxWidth = (frameRect.width() - 44f).toInt(),
            maxLines = 3
        )

        canvas.restoreToCount(saveCount)
        canvas.drawRoundRect(frameRect, 22f, 22f, borderPaint)
    }

    private fun drawMultilineText(
        canvas: Canvas,
        text: String,
        textPaint: TextPaint,
        x: Float,
        y: Float,
        maxWidth: Int,
        maxLines: Int
    ): Float {
        if (text.isBlank() || maxWidth <= 0) return y
        val safeWidth = maxWidth.coerceAtLeast(60)
        val staticLayout = StaticLayout.Builder
            .obtain(text, 0, text.length, textPaint, safeWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(2f, 1.05f)
            .setIncludePad(false)
            .setMaxLines(maxLines)
            .build()

        canvas.save()
        canvas.translate(x, y)
        staticLayout.draw(canvas)
        canvas.restore()
        return y + staticLayout.height
    }

    /**
     * Genera el archivo PDF completo con todas las diapositivas en formato panorámico 16:9 (1280 x 720)
     * e incluye opcionalmente páginas de Guion y Notas del Orador AISO al final.
     */
    private fun buildPdfBytes(deck: SlideDeck, includeNotes: Boolean): ByteArray {
        val pdfDocument = PdfDocument()
        val theme = getThemeById(deck.themeId)
        val pageWidth = 1280
        val pageHeight = 720

        try {
            // 1. Una página 16:9 por cada diapositiva con sus imágenes
            deck.slides.forEach { slide ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, slide.slideNumber).create()
                val page = pdfDocument.startPage(pageInfo)
                val customBmp = _slideBitmaps.value[bitmapKey(deck.id, slide.slideNumber)]
                drawSlideOnCanvas(
                    canvas = page.canvas,
                    deck = deck,
                    slide = slide,
                    theme = theme,
                    customBitmap = customBmp,
                    width = pageWidth.toFloat(),
                    height = pageHeight.toFloat()
                )
                pdfDocument.finishPage(page)
            }

            // 2. Si el usuario activó incluir Notas del Orador, añadimos una hoja resumen de apoyo
            if (includeNotes && deck.slides.isNotEmpty()) {
                val slidesChunks = deck.slides.chunked(4)
                slidesChunks.forEachIndexed { chunkIdx, chunkSlides ->
                    val pageNum = deck.slides.size + chunkIdx + 1
                    val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                    val page = pdfDocument.startPage(pageInfo)
                    drawSpeakerNotesAppendixPage(
                        canvas = page.canvas,
                        deck = deck,
                        slides = chunkSlides,
                        pageIndex = chunkIdx + 1,
                        totalAppendixPages = slidesChunks.size,
                        width = pageWidth.toFloat(),
                        height = pageHeight.toFloat()
                    )
                    pdfDocument.finishPage(page)
                }
            }

            val outputStream = ByteArrayOutputStream()
            pdfDocument.writeTo(outputStream)
            return outputStream.toByteArray()
        } finally {
            pdfDocument.close()
        }
    }

    private fun drawSpeakerNotesAppendixPage(
        canvas: Canvas,
        deck: SlideDeck,
        slides: List<SlideItem>,
        pageIndex: Int,
        totalAppendixPages: Int,
        width: Float,
        height: Float
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#FFFFFF")
        }
        canvas.drawRect(0f, 0f, width, height, bgPaint)

        val topBarPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
        }
        canvas.drawRect(0f, 0f, width, 10f, topBarPaint)

        val headerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 28f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            "Guion y Notas del Orador AISO IA (Hoja $pageIndex/$totalAppendixPages)",
            56f,
            58f,
            headerPaint
        )

        val subHeaderPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#475569")
            textSize = 16f
        }
        canvas.drawText(
            "Presentación: ${deck.title}  •  Consejos de voz, pausas y dominio escénico por diapositiva",
            56f,
            86f,
            subHeaderPaint
        )

        var currentY = 112f
        val cardHeight = 132f
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F8FAFC")
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 1.5f
        }
        val slideTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1D4ED8")
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val notePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 15.5f
        }

        slides.forEach { slide ->
            val rect = RectF(56f, currentY, width - 56f, currentY + cardHeight)
            canvas.drawRoundRect(rect, 14f, 14f, cardPaint)
            canvas.drawRoundRect(rect, 14f, 14f, borderPaint)

            canvas.drawText(
                "Diapositiva #${slide.slideNumber}: ${slide.title}",
                76f,
                currentY + 30f,
                slideTitlePaint
            )

            drawMultilineText(
                canvas = canvas,
                text = slide.speakerNotes.ifBlank { "Presenta los puntos clave manteniendo contacto visual y pausas estratégicas." },
                textPaint = notePaint,
                x = 76f,
                y = currentY + 42f,
                maxWidth = (width - 152f).toInt(),
                maxLines = 4
            )
            currentY += cardHeight + 14f
        }
    }

    /**
     * Descarga directamente el PDF en la carpeta pública de Descargas (Downloads) del dispositivo.
     */
    fun downloadPdfToDeviceDownloads(
        context: Context,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val deck = _currentDeck.value
        if (deck == null) {
            _errorMessage.value = "Primero genera o selecciona una presentación para descargar el PDF."
            return
        }

        viewModelScope.launch {
            _isExportingPdf.value = true
            _errorMessage.value = null
            _statusMessage.value = "Renderizando diapositivas 16:9 e imágenes en formato PDF..."

            try {
                val safeFileName = buildCleanPdfFileName(deck.title)
                val includeNotes = _includeSpeakerNotesInPdf.value

                val savedLocation = withContext(Dispatchers.IO) {
                    val pdfBytes = buildPdfBytes(deck, includeNotes)

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val resolver = context.contentResolver
                        val contentValues = ContentValues().apply {
                            put(MediaStore.Downloads.DISPLAY_NAME, safeFileName)
                            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
                            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                            put(MediaStore.Downloads.IS_PENDING, 1)
                        }
                        val collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                        val itemUri = resolver.insert(collection, contentValues)
                            ?: throw IllegalStateException("No se pudo crear el archivo en Descargas.")

                        resolver.openOutputStream(itemUri)?.use { out ->
                            out.write(pdfBytes)
                            out.flush()
                        } ?: throw IllegalStateException("No se pudo abrir el flujo de escritura del PDF.")

                        contentValues.clear()
                        contentValues.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(itemUri, contentValues, null, null)
                        "Descargas/$safeFileName"
                    } else {
                        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
                        if (!dir.exists()) dir.mkdirs()
                        val file = File(dir, safeFileName)
                        FileOutputStream(file).use { out ->
                            out.write(pdfBytes)
                            out.flush()
                        }
                        file.absolutePath
                    }
                }

                _isExportingPdf.value = false
                _lastExportedPdfName.value = safeFileName
                val msg = "PDF guardado con éxito en $savedLocation (${deck.slides.size} diapositivas)."
                _statusMessage.value = msg
                onComplete(true, msg)
            } catch (e: Exception) {
                Log.e(TAG, "Error exportando PDF a Descargas", e)
                _isExportingPdf.value = false
                val err = "No se pudo guardar el PDF: ${e.localizedMessage ?: "Error de escritura"}"
                _errorMessage.value = err
                onComplete(false, err)
            }
        }
    }

    /**
     * Escribe el PDF en el Uri elegido por el usuario mediante el selector del sistema (CreateDocument).
     */
    fun writePdfToCustomUri(
        context: Context,
        targetUri: Uri,
        onComplete: (Boolean, String) -> Unit = { _, _ -> }
    ) {
        val deck = _currentDeck.value ?: return
        viewModelScope.launch {
            _isExportingPdf.value = true
            _errorMessage.value = null
            _statusMessage.value = "Guardando PDF en la ubicación seleccionada..."
            try {
                val includeNotes = _includeSpeakerNotesInPdf.value
                withContext(Dispatchers.IO) {
                    val pdfBytes = buildPdfBytes(deck, includeNotes)
                    context.contentResolver.openOutputStream(targetUri)?.use { out ->
                        out.write(pdfBytes)
                        out.flush()
                    } ?: throw IllegalStateException("No se pudo escribir en el archivo seleccionado.")
                }
                _isExportingPdf.value = false
                val msg = "Presentación PDF descargada correctamente."
                _statusMessage.value = msg
                onComplete(true, msg)
            } catch (e: Exception) {
                Log.e(TAG, "Error guardando PDF en Uri personalizado", e)
                _isExportingPdf.value = false
                val err = "Error al guardar el PDF: ${e.localizedMessage ?: "Intenta nuevamente"}"
                _errorMessage.value = err
                onComplete(false, err)
            }
        }
    }

    fun buildCleanPdfFileName(title: String): String {
        val normalized = title
            .replace(Regex("[^A-Za-z0-9ÁÉÍÓÚáéíóúÑñ _-]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(36)
            .ifBlank { "Presentacion_AISO" }
        return "${normalized}.pdf"
    }

    private fun parseDeckJson(
        jsonText: String,
        topic: String,
        audienceAndGoal: String,
        presenterName: String,
        themeId: String
    ): SlideDeck {
        val cleaned = jsonText
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val root = JSONObject(cleaned)
        val deckTitle = root.optString("title").trim().ifBlank { topic }
        val deckSubtitle = root.optString("subtitle").trim().ifBlank { "Presentación Ejecutiva • $audienceAndGoal" }
        val slidesArray = root.optJSONArray("slides") ?: JSONArray()

        val parsedSlides = mutableListOf<SlideItem>()
        for (i in 0 until slidesArray.length()) {
            val obj = slidesArray.optJSONObject(i) ?: continue
            val bulletsArr = obj.optJSONArray("bulletPoints") ?: JSONArray()
            val bullets = mutableListOf<String>()
            for (b in 0 until bulletsArr.length()) {
                val item = bulletsArr.optString(b).trim()
                if (item.isNotBlank()) bullets.add(item)
            }

            val slideNumber = i + 1
            parsedSlides.add(
                SlideItem(
                    slideNumber = slideNumber,
                    title = obj.optString("title").trim().ifBlank { "Punto Clave #$slideNumber" },
                    subtitle = obj.optString("subtitle").trim(),
                    bulletPoints = bullets.ifEmpty {
                        listOf("Idea principal de la diapositiva #$slideNumber sobre $topic")
                    },
                    keyMetricOrQuote = obj.optString("keyMetricOrQuote").trim(),
                    visualCaption = obj.optString("visualCaption").trim().ifBlank { "Esquema visual #$slideNumber" },
                    imagePrompt = obj.optString("imagePrompt").trim().ifBlank {
                        "Professional modern editorial illustration representing $topic and ${obj.optString("title")}"
                    },
                    visualType = obj.optString("visualType").trim().ifBlank {
                        if (slideNumber == 1) "HERO_COVER" else "KEY_METRICS"
                    },
                    speakerNotes = obj.optString("speakerNotes").trim().ifBlank {
                        "Presenta esta diapositiva con voz firme, haciendo una pausa de 2 segundos tras el título."
                    }
                )
            )
        }

        if (parsedSlides.isEmpty()) {
            throw IllegalStateException("No se pudieron estructurar las diapositivas.")
        }

        return SlideDeck(
            id = UUID.randomUUID().toString(),
            topic = topic,
            audienceAndGoal = audienceAndGoal,
            presenterName = presenterName,
            themeId = themeId,
            title = deckTitle,
            subtitle = deckSubtitle,
            slides = parsedSlides
        )
    }

    private fun scaleBitmapDown(source: Bitmap, maxDimension: Int): Bitmap {
        val w = source.width
        val h = source.height
        if (w <= maxDimension && h <= maxDimension) return source
        val ratio = minOf(maxDimension.toFloat() / w, maxDimension.toFloat() / h)
        val newW = (w * ratio).toInt().coerceAtLeast(1)
        val newH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, newW, newH, true)
    }

    private fun persistDecks(context: Context, decks: List<SlideDeck>) {
        try {
            val arr = JSONArray()
            decks.take(15).forEach { deck ->
                val obj = JSONObject().apply {
                    put("id", deck.id)
                    put("topic", deck.topic)
                    put("audienceAndGoal", deck.audienceAndGoal)
                    put("presenterName", deck.presenterName)
                    put("themeId", deck.themeId)
                    put("title", deck.title)
                    put("subtitle", deck.subtitle)
                    put("createdAtMillis", deck.createdAtMillis)
                    val sArr = JSONArray()
                    deck.slides.forEach { s ->
                        val sObj = JSONObject().apply {
                            put("slideNumber", s.slideNumber)
                            put("title", s.title)
                            put("subtitle", s.subtitle)
                            put("bulletPoints", JSONArray(s.bulletPoints))
                            put("keyMetricOrQuote", s.keyMetricOrQuote)
                            put("visualCaption", s.visualCaption)
                            put("imagePrompt", s.imagePrompt)
                            put("visualType", s.visualType)
                            put("speakerNotes", s.speakerNotes)
                        }
                        sArr.put(sObj)
                    }
                    put("slides", sArr)
                }
                arr.put(obj)
            }
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_DECKS, arr.toString())
                .apply()
        } catch (e: Exception) {
            Log.e(TAG, "Error guardando presentaciones", e)
        }
    }

    private fun loadSavedDecks(context: Context) {
        try {
            val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SAVED_DECKS, null) ?: return
            val arr = JSONArray(raw)
            val list = mutableListOf<SlideDeck>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sArr = obj.optJSONArray("slides") ?: JSONArray()
                val slides = mutableListOf<SlideItem>()
                for (j in 0 until sArr.length()) {
                    val sObj = sArr.optJSONObject(j) ?: continue
                    val bArr = sObj.optJSONArray("bulletPoints") ?: JSONArray()
                    val bullets = (0 until bArr.length()).mapNotNull { idx ->
                        bArr.optString(idx).trim().takeIf { it.isNotBlank() }
                    }
                    slides.add(
                        SlideItem(
                            slideNumber = sObj.optInt("slideNumber", j + 1),
                            title = sObj.optString("title"),
                            subtitle = sObj.optString("subtitle"),
                            bulletPoints = bullets,
                            keyMetricOrQuote = sObj.optString("keyMetricOrQuote"),
                            visualCaption = sObj.optString("visualCaption"),
                            imagePrompt = sObj.optString("imagePrompt"),
                            visualType = sObj.optString("visualType", "KEY_METRICS"),
                            speakerNotes = sObj.optString("speakerNotes")
                        )
                    )
                }
                if (slides.isNotEmpty()) {
                    list.add(
                        SlideDeck(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            topic = obj.optString("topic"),
                            audienceAndGoal = obj.optString("audienceAndGoal"),
                            presenterName = obj.optString("presenterName", "Orador AISO"),
                            themeId = obj.optString("themeId", availableThemes.first().id),
                            title = obj.optString("title"),
                            subtitle = obj.optString("subtitle"),
                            slides = slides,
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }
            _savedDecks.value = list
        } catch (e: Exception) {
            Log.e(TAG, "Error cargando presentaciones guardadas", e)
        }
    }
}
