package com.example.data

import java.text.Normalizer
import java.util.Locale
import java.util.regex.Pattern

enum class AisoSpecialistMode(
    val id: String,
    val title: String,
    val shortLabel: String,
    val subtitle: String,
    val badgeColorHex: Long,
    val promptDirective: String
) {
    MENTOR_360(
        id = "mentor_360",
        title = "Mentor Conversacional AISO",
        shortLabel = "🎓 Mentor IA",
        subtitle = "Responde cualquier tema y te enseña a exponerlo con impacto",
        badgeColorHex = 0xFF005AC1,
        promptDirective = "Actúa como un Mentor Conversacional cálido, sabio y fluido. Responde directamente a cualquier pregunta (incluso si es de matemáticas, ciencia o cultura general) y conéctala con cómo exponer ese tema en público sin leer y con inteligencia emocional."
    ),
    SPEECH_ARCHITECT(
        id = "speech_architect",
        title = "Arquitecto de Discursos",
        shortLabel = "✍️ Crear Discurso",
        subtitle = "Transforma cualquier tema en un discurso con los 11 Pasos AISO",
        badgeColorHex = 0xFF6750A4,
        promptDirective = "Actúa como Arquitecto de Discursos AISO. Ayuda a convertir cualquier idea o materia en un discurso vivo usando los 11 Pasos, una Técnica de Inicio, Concepto → Historia → Técnicas y una Técnica de Conclusión para hablar sin leer."
    ),
    SCRIPT_AUDITOR(
        id = "script_auditor",
        title = "Auditor con Rúbrica",
        shortLabel = "🔍 Evaluar Guion",
        subtitle = "Revisa tus textos con amabilidad y un ajuste práctico",
        badgeColorHex = 0xFF006C4C,
        promptDirective = "Actúa como Auditor amable de la Rúbrica AISO. Evalúa el texto con empatía en escala 0/1/2 y sugiere un ajuste concreto para hablar con naturalidad."
    ),
    OBJECTION_SPARRING(
        id = "objection_sparring",
        title = "Sparring y Objeciones",
        shortLabel = "🛡️ Responder Dudas",
        subtitle = "Cómo responder preguntas difíciles con amabilidad y A.V.R.",
        badgeColorHex = 0xFFB3261E,
        promptDirective = "Actúa como Entrenador de Preguntas y Objeciones AISO. Enseña a responder cualquier duda del público con amabilidad, inteligencia emocional y el método A.V.R. (Agradecer, Valorar, Redirigir)."
    ),
    NERVES_COACH(
        id = "nerves_coach",
        title = "Coach de Calma y Voz",
        shortLabel = "🧘 Calma y Voz",
        subtitle = "Inteligencia emocional, seguridad escénica y hablar sin leer",
        badgeColorHex = 0xFF8B5000,
        promptDirective = "Actúa como Coach de Inteligencia Emocional y Voz AISO. Ayuda a hablar con serenidad, separar la sensación corporal de la tarea y conectar desde el corazón."
    )
}

enum class DeepDiveAction(
    val id: String,
    val label: String,
    val promptPrefix: String
) {
    STEPS_11(
        id = "steps_11",
        label = "🏆 Los 11 Pasos",
        promptPrefix = "Ármame el discurso completo con los 11 Pasos AISO sobre"
    ),
    OPENINGS(
        id = "openings",
        label = "🎤 Técnicas de Inicio",
        promptPrefix = "Dame 3 Técnicas de Inicio listas para usar sobre"
    ),
    CLOSINGS(
        id = "closings",
        label = "🚀 Técnicas de Cierre",
        promptPrefix = "Dame 3 Técnicas de Conclusión memorables sobre"
    ),
    METHOD_AISO(
        id = "method_aiso",
        label = "🧩 Desarrollo AISO",
        promptPrefix = "Desarrolla las 3 fases del Método AISO (Concepto, Historia y Técnicas) sobre"
    )
}

data class SpeakerProfile(
    val userName: String = "",
    val level: String = "Intermedio",
    val scenario: String = "Público general interesado en el tema",
    val currentTopic: String = "",
    val mainGoal: String = "Hablar con impacto sin leer"
) {
    val isCustomized: Boolean
        get() = userName.isNotBlank() || currentTopic.isNotBlank() || scenario != "Público general interesado en el tema"

    fun toPromptContext(): String {
        val namePart = if (userName.isNotBlank()) "Nombre del orador: $userName." else "Orador estudiante."
        val audiencePart = "Público objetivo: $scenario (enfoca el discurso 100% en el tema pedido por el usuario, sin mezclarlo con liderazgo ni otros temas ajenos)."
        val topicPart = if (currentTopic.isNotBlank()) "Tema guardado en perfil: «$currentTopic» (si el mensaje actual pide otro tema, prioriza al 100% el tema del mensaje actual)." else ""
        return "$namePart Nivel: $level. $audiencePart Meta: $mainGoal. $topicPart".trim()
    }
}

data class KnowledgeItem(
    val id: String,
    val title: String,
    val category: String,
    val keywords: List<String>,
    val response: String,
    val suggestedFollowUps: List<String> = emptyList()
)

data class QuickTopicChip(
    val label: String,
    val query: String,
    val iconName: String
)

object AisoKnowledgeBase {
    val QUICK_CHIPS = listOf(
        QuickTopicChip("🧮 Hablar de un Tema Técnico", "¿Cómo puedo hacer un discurso interesante sobre física cuántica o matemáticas?", "calculate"),
        QuickTopicChip("✍️ Crear un Discurso", "Hazme un discurso completo con los 11 Pasos sobre la inteligencia artificial", "auto_awesome"),
        QuickTopicChip("🏆 Los 11 Pasos", "Explícame de forma conversacional cómo funcionan los 11 pasos para hablar en público", "flag"),
        QuickTopicChip("🎤 Técnicas de Inicio", "¿Cómo puedo empezar mi exposición para captar la atención desde el primer segundo?", "record_voice_over"),
        QuickTopicChip("🚀 Técnicas de Cierre", "¿Cómo cerrar un discurso para que el público recuerde mi mensaje?", "rocket_launch"),
        QuickTopicChip("🧘 Hablar sin Leer y Nervios", "¿Qué hago para hablar sin leer papeles y no quedarme en blanco por los nervios?", "self_improvement"),
        QuickTopicChip("🛡️ Responder con Amabilidad", "¿Cómo responder preguntas difíciles del público con inteligencia emocional y A.V.R.?", "shield"),
        QuickTopicChip("🔍 Evaluar mi Borrador", "Evalúa con amabilidad este inicio: Buenos días, hoy quiero compartir cómo funciona el universo a escala atómica", "edit_note")
    )

    val SCENARIO_OPTIONS = listOf(
        "Público general interesado en el tema",
        "Académico / Tesis / Clase",
        "Divulgación Científica o Cultural",
        "Conferencia Motivacional",
        "Debate y Argumentación",
        "Ventas y Negociación",
        "Profesional / Corporativo",
        "Zoom / Podcast / Redes",
        "Brindis o Evento Social"
    )

    val LEVEL_OPTIONS = listOf(
        "Principiante (vencer nervios)",
        "Intermedio (estructurar sin leer)",
        "Avanzado (persuasión y sparring)"
    )

    /**
     * Contexto maestro de «Los secretos del orador exitoso: Vence tus miedos, habla desde el corazón»
     * por Carlos Enrique Lopez Adames, completamente libre de códigos internos.
     */
    const val BOOK_V07_MASTER_CONTEXT = """
LIBRO OFICIAL BASE:
Título: «Los secretos del orador exitoso: Vence tus miedos, habla desde el corazón»
Autor: Carlos Enrique Lopez Adames (Presidente fundador de AISO — Academia Internacional de Oratoria · Método AISO).

REGLA ESTRICTA DE LENGUAJE LIMPIO:
- NUNCA escribas códigos internos, siglas numeradas ni referencias de índice (prohibido escribir cosas como I01, I10, C01, C09, T01, IP01, IT01, IE05, v07, Cap. 4, Hoja 4 o Caso 01). Usa siempre únicamente los nombres naturales de las técnicas (por ejemplo: «Interrogación retórica», «Narrar historias», «Invitación», «Termostato Emocional», «Pausa Estratégica»).

REGLA DE ORO DE FIDELIDAD TEMÁTICA ABSOLUTA (PROHIBIDO DESVIAR O MEZCLAR TEMAS):
- Céntrate 100% en el tema exacto que solicita el usuario (por ejemplo, si pide un discurso sobre «física cuántica», «matemáticas», «astronomía», «historia» o cualquier otro tema, la Técnica de Inicio, el Concepto, la Historia, las Técnicas/Consejos y la Conclusión deben tratar EXCLUSIVAMENTE sobre ese tema).
- PROHIBIDO enlazar, mezclar o desviar el tema solicitado hacia el «liderazgo», «equipos de trabajo», «empresas» o «negocios», a menos que el usuario haya pedido explícitamente hablar de liderazgo.
- Si el usuario no especifica el tipo de público en su mensaje, dirige el discurso siempre a un «público general interesado en aprender del tema», utilizando ejemplos, historias reales y datos propios de la materia solicitada.

PRINCIPIOS ESENCIALES QUE SIEMPRE DEBES TENER EN CUENTA:
1. RESPONDER CUALQUIER TEMA Y CONECTARLO CON LA ORATORIA: Si el usuario pregunta sobre matemáticas, física, historia, medicina, tecnología o cualquier otro tema:
   - Primero responde con amabilidad, claridad y rigor a su consulta sobre ese tema (manteniéndote 100% dentro de esa materia).
   - Enseguida, haz el "Puente del Orador AISO": explícale cómo exponer ese mismo tema ante un público general interesado en aprenderlo (abriendo con una Técnica de Inicio sobre ese tema, estructurando Concepto → Historia propia de esa disciplina → Consejos prácticos sobre ese tema dentro de los 11 Pasos, evitando leer papeles y hablando con inteligencia emocional).
   - Termina preguntándole con calidez si prefiere profundizar más en la explicación del tema o si quiere que armemos su discurso paso a paso.
2. REGLA DE PRÁCTICA AISO (EVITAR LEER): El orador prepara y ordena sus ideas por escrito, pero al subir al escenario aparta papeles, fichas y pantallas para hablar desde el corazón con sus propias palabras (solo se lee al practicar trabalenguas).
3. LOS 11 PASOS EN 3 MOMENTOS:
   - I. Preparar el encuentro: 1. Entrar al escenario (sin papeles), 2. Mirar al público con serenidad, 3. Saludar.
   - II. Compartir el mensaje: 4. Técnica de inicio (ANTES de decir el nombre), 5. Nombre del orador, 6. Nombre del tema, 7. Desarrollo con el Método AISO (CONCEPTO → Puente → HISTORIA → Puente → TÉCNICAS).
   - III. Cerrar el encuentro: 8. Anunciar la conclusión («Para concluir...»), 9. Técnica de conclusión, 10. Decir gracias, 11. Recibir aplausos con calma.
4. LAS 10 TÉCNICAS DE INICIO: Interrogación retórica | Frases | Narrar historias | Experiencias de vida | Datos con fuente verificada | Muestras de beneficios | Talentos y elementos | Palabras llamativas | Actualidad | Unificación.
5. LAS 9 TÉCNICAS DE CONCLUSIÓN: Dinámica voluntaria | Expresiones | Visión | Énfasis | Moraleja | Historia personal | Invitación | Compromiso propio | Unificación.
6. INTELIGENCIA EMOCIONAL Y AMABILIDAD:
   - El Orador Consciente cultiva la inteligencia Intrapersonal (Diario Emocional, Respiración Consciente y Brújula de Valores), Interpersonal (Mapa de la Audiencia, Escucha Profunda y Calibrador Social) y Emocional (Pausa Estratégica de 2 segundos, Alquimia Cognitiva y Termostato Emocional: la calma y amabilidad del orador regulan el ambiente de la sala).
   - Ante preguntas difíciles u objeciones, jamás confronta: responde con amabilidad aplicando A.V.R. (Agradecer la pregunta, Valorar el interés y Redirigir con serenidad hacia la idea central).
   - Si olvida una idea por los nervios, respira 2 segundos y usa su Frase de regreso: «La idea central de este punto es...».
"""

    val ITEMS = listOf(
        KnowledgeItem(
            id = "metodo_aiso_desarrollo",
            title = "El Método AISO: Concepto, Historia y Técnicas",
            category = "Método AISO",
            keywords = listOf("metodo aiso", "concepto historia tecnicas", "desarrollo del discurso", "paso 7", "tres fases", "puentes de transicion"),
            response = """
                Hablar en público sin depender de un papel es mucho más sencillo cuando tu mente sigue una ruta natural. El **Método AISO** divide el desarrollo de cualquier discurso (**Paso 7**) en **3 fases conversacionales** unidas por puentes:
                
                1. **Concepto:** Explicas en palabras sencillas cuál es tu idea central y por qué es valiosa para quienes te escuchan hoy.
                2. **Historia:** Usas el puente *«Para ver esta idea en una situación concreta...»* y relatas un hecho real (como Newton y el manzano), una anécdota propia o una escena cotidiana que despierte empatía.
                3. **Técnicas o Consejos:** Cierras el desarrollo con *«A partir de esta escena, propongo...»* y entregas 2 o 3 acciones prácticas.
                
                Al recordar solo tu **Concepto, tu Historia y tus Consejos**, puedes mirar a los ojos con amabilidad y hablar con total fluidez. ¿Sobre qué tema te gustaría que probemos esta ruta hoy?
            """.trimIndent(),
            suggestedFollowUps = listOf(
                "Muéstrame cómo aplicarlo con el ejemplo de Isaac Newton",
                "¿Cómo hacer los puentes de transición sin que suenen mecánicos?",
                "Quiero armar un discurso con esta estructura ahora"
            )
        ),
        KnowledgeItem(
            id = "steps_11_all",
            title = "Los 11 Pasos para Hablar en Público",
            category = "Los 11 Pasos",
            keywords = listOf("11 pasos", "once pasos", "pasos para hablar en publico", "estructura del libro", "pasos del orador"),
            response = """
                Los **11 Pasos del Método AISO** están diseñados para acompañarte desde que das el primer paso hacia el escenario hasta que bajas con serenidad, siempre **sin papeles en la mano**:
                
                • **I. Preparar el encuentro (Pasos 1 al 3):** **1.** Entras con calma y sin hojas; **2.** Miras al público durante 2 segundos para conectar con inteligencia emocional; **3.** Saludas con amabilidad.
                • **II. Compartir el mensaje (Pasos 4 al 7):** **4.** Aplicas tu **Técnica de Inicio** *antes de presentarte* para despertar curiosidad; **5.** Dices tu nombre; **6.** Anuncias el tema; **7.** Desarrollas tu idea en 3 fases (**Concepto → Historia → Técnicas**).
                • **III. Cerrar el encuentro (Pasos 8 al 11):** **8.** Anuncias el final (*«Para concluir...»*); **9.** Aplicas tu **Técnica de Conclusión**; **10.** Dices *«Muchas gracias»*; **11.** Recibes los aplausos con serenidad.
                
                ¿Quieres que apliquemos estos 11 pasos a un tema que tengas en mente?
            """.trimIndent(),
            suggestedFollowUps = listOf(
                "¿Por qué la Técnica de Inicio (Paso 4) va antes de decir mi nombre?",
                "¿Cuáles son las 10 Técnicas de Inicio para abrir con impacto?",
                "¿Cuáles son las 9 Técnicas de Conclusión para un cierre memorable?"
            )
        ),
        KnowledgeItem(
            id = "opening_techniques_clean",
            title = "Las 10 Técnicas de Inicio",
            category = "Técnicas de Inicio",
            keywords = listOf("tecnicas de inicio", "10 tecnicas de inicio", "diez formas de abrir", "como empezar un discurso", "inicio de impacto", "captar la atencion", "paso 4"),
            response = """
                Los primeros segundos definen si la audiencia te presta su atención de verdad. Por eso, después de saludar (**Paso 3**) y **antes de decir tu nombre**, lanzas una de las **10 Técnicas de Inicio**:
                
                Las más versátiles para cualquier tema son la **Interrogación retórica**, que invita al público a reflexionar en silencio; **Narrar una historia breve** o una **Experiencia de vida**; compartir **Frases** o **Datos verificados con su fuente**; destacar **Muestras de beneficios** directos para la audiencia; mostrar **Talentos y elementos** visibles; o usar **Palabras llamativas**, **Actualidad** o **Unificación**.
                
                Una vez que ves en sus rostros que captaste su interés, dices con serenidad: *«Mi nombre es... y hoy hablaremos sobre...»*. ¿Sobre qué tema quieres que te diseñe 3 aperturas listas para usar?
            """.trimIndent(),
            suggestedFollowUps = listOf(
                "Cuéntame las historias clásicas de la mariposa y la taza de té",
                "Dame ejemplos prácticos de Interrogación retórica y Palabras llamativas",
                "¿Cómo elegir el mejor inicio si mi tema es técnico o académico?"
            )
        ),
        KnowledgeItem(
            id = "closing_techniques_clean",
            title = "Las 9 Técnicas de Conclusión",
            category = "Técnicas de Conclusión",
            keywords = listOf("tecnicas de conclusion", "tecnicas de cierre", "9 tecnicas de conclusion", "nueve formas de cerrar", "como cerrar un discurso", "como terminar una presentacion", "paso 9"),
            response = """
                Un gran discurso nunca termina de golpe ni diciendo *«bueno, eso era todo»*. Primero preparas la mente del público anunciando tu cierre en el **Paso 8** (*«Para concluir...»*) y luego aplicas una de las **9 Técnicas de Conclusión**:
                
                Puedes cerrar con **Énfasis** resumiendo en orden tus ideas clave; lanzar una **Invitación** a realizar una acción concreta hoy mismo; proyectar una **Visión** de futuro; compartir **Expresiones** o citas, una **Moraleja** o una **Historia personal** breve; hacer una **Dinámica** voluntaria, asumir un **Compromiso** propio o combinar dos técnicas en **Unificación** (por ejemplo, resumir con Énfasis y luego hacer una Invitación a la acción).
                
                Finalmente dices *«Muchas gracias»* (**Paso 10**) y recibes el aplauso con calma (**Paso 11**). ¿Qué mensaje final te gustaría dejar en tu próxima charla?
            """.trimIndent(),
            suggestedFollowUps = listOf(
                "Dame ejemplos reales de Unificación (Énfasis + Invitación)",
                "¿Qué errores comunes debemos evitar al terminar de hablar?",
                "Ayúdame a redactar el cierre para mi tema actual"
            )
        ),
        KnowledgeItem(
            id = "nerves_and_no_reading",
            title = "Hablar sin Leer, Nervios e Inteligencia Emocional",
            category = "Calma e Inteligencia Emocional",
            keywords = listOf("miedo escenico", "nervios", "hablar sin leer", "evitar leer", "quedarme en blanco", "inteligencia emocional", "frase de regreso", "orador consciente", "termostato emocional"),
            response = """
                Es completamente natural sentir que el corazón late rápido antes de hablar; en el **Método AISO** aprendemos que el secreto no es eliminar la emoción, sino **separar lo que sientes en el cuerpo de tu tarea** aplicando inteligencia emocional:
                
                1. **Por qué evitar leer te da más calma:** Cuando lees un papel, temes perder el renglón y pierdes el contacto visual. En cambio, cuando solo llevas en tu mente tus **3 bloques (Concepto, Historia y Técnicas)**, hablas con tus propias palabras y nada puede salir mal.
                2. **Termostato Emocional y Respiración Consciente:** Antes de empezar, inhala lento en 4 tiempos hacia el abdomen. Tu amabilidad y tu **Pausa Estratégica** de 2 segundos contagian tranquilidad a toda la sala.
                3. **Si pierdes el hilo:** Sonríe con calma, respira y usa tu **Frase de regreso**: *«La idea central que quiero que recordemos de este punto es...»*.
                
                ¿Quieres que practiquemos cómo resumir tu tema en solo 3 palabras clave para que nunca necesites leer?
            """.trimIndent(),
            suggestedFollowUps = listOf(
                "Sí, enséñame a armar mi mapa de 3 palabras clave para hablar sin leer",
                "Dame la rutina de 2 minutos para calmarme justo antes de salir a hablar",
                "¿Cómo responder con amabilidad si alguien me interrumpe o critica?"
            )
        ),
        KnowledgeItem(
            id = "kindness_avr_objections",
            title = "Responder con Amabilidad: Método A.V.R. e Inteligencia Emocional",
            category = "Amabilidad y Manejo de Preguntas",
            keywords = listOf("avr", "a.v.r", "responder con amabilidad", "preguntas dificiles", "objeciones", "participantes dificiles", "criticas", "ataques"),
            response = """
                La verdadera grandeza de un orador se nota en cómo trata a quien piensa diferente o hace una pregunta incómoda. Para lograrlo, combinamos el **Termostato Emocional** —mantener un tono cálido y sereno sin ponernos a la defensiva— con el recurso **A.V.R.**:
                
                1. **A — Agradecer con sinceridad:** *«Muchas gracias por plantear esa pregunta...»* (esto desarma cualquier tensión en la sala).
                2. **V — Valorar el aporte:** *«...porque nos permite aclarar un aspecto muy valioso del tema»*.
                3. **R — Redirigir hacia el propósito central:** Respondes con brevedad mirando a todo el público (*Triángulo de la mirada*) y conectas de nuevo con tu idea principal.
                
                Y si te preguntan un dato exacto que no tienes en ese momento, aplicas la **honestidad ética**: prometes verificar la fuente y compartirla al finalizar. ¿Tienes alguna pregunta difícil que te preocupe en tu próxima presentación?
            """.trimIndent(),
            suggestedFollowUps = listOf(
                "¿Qué digo exactamente si alguien afirma «eso en la práctica nunca funciona»?",
                "Hagamos una simulación: lánzame una pregunta difícil para practicar A.V.R.",
                "¿Qué hacer si una persona acapara el micrófono y no deja avanzar?"
            )
        )
    )

    /**
     * Motor Conversacional Fluido con Puente hacia la Oratoria (100% libre de códigos internos).
     */
    fun generatePersonalizedSmartResponse(
        userQuery: String,
        profile: SpeakerProfile = SpeakerProfile(),
        mode: AisoSpecialistMode = AisoSpecialistMode.MENTOR_360,
        lastActiveTopic: String = ""
    ): Pair<String, List<String>> {
        val raw = userQuery.trim()
        val norm = normalize(raw)
        val effectiveTopic = resolveEffectiveTopic(raw, norm, profile.currentTopic, lastActiveTopic)
        val userNamePrefix = if (profile.userName.isNotBlank()) "${profile.userName}, " else ""

        // 1. Botón / Solicitud: LOS 11 PASOS sobre el tema activo
        if (norm.startsWith("armame el discurso completo con los 11 pasos") ||
            norm.contains("discurso con los 11 pasos") ||
            norm.contains("aplicando los 11 pasos")
        ) {
            return Pair(
                buildCustom11StepsSpeech(effectiveTopic, profile),
                listOf(
                    "Dame 3 Técnicas de Inicio alternativas para este discurso",
                    "Dame 3 Técnicas de Conclusión para variar el cierre",
                    "¿Qué preguntas difíciles podrían hacerme sobre $effectiveTopic y cómo responder con A.V.R.?"
                )
            )
        }

        // 2. Botón / Solicitud: 3 TÉCNICAS DE INICIO sobre el tema activo
        if (norm.startsWith("dame 3 tecnicas de inicio") ||
            norm.startsWith("dame 3 aperturas") ||
            norm.startsWith("dame 3 inicios")
        ) {
            return Pair(
                buildThreeOpeningsForTopic(effectiveTopic, profile),
                listOf(
                    "Ármame ahora el discurso completo con los 11 Pasos sobre $effectiveTopic",
                    "Dame 3 Técnicas de Conclusión sobre $effectiveTopic",
                    "Desarrolla las 3 fases (Concepto, Historia y Técnicas) sobre $effectiveTopic"
                )
            )
        }

        // 3. Botón / Solicitud: 3 TÉCNICAS DE CONCLUSIÓN sobre el tema activo
        if (norm.startsWith("dame 3 tecnicas de conclusion") ||
            norm.startsWith("dame 3 tecnicas de cierre") ||
            norm.startsWith("dame 3 cierres") ||
            norm.startsWith("dame 2 cierres")
        ) {
            return Pair(
                buildThreeClosingsForTopic(effectiveTopic, profile),
                listOf(
                    "Ármame el discurso completo con los 11 Pasos sobre $effectiveTopic",
                    "Dame 3 Técnicas de Inicio sobre $effectiveTopic",
                    "¿Cómo ensayar este cierre sin leer usando 'Dos tomas, un ajuste'?"
                )
            )
        }

        // 4. Botón / Solicitud: DESARROLLO AISO (CONCEPTO -> HISTORIA -> TÉCNICAS)
        if (norm.startsWith("desarrolla las 3 fases del metodo aiso") ||
            norm.startsWith("profundizar en la historia y tecnicas") ||
            norm.contains("mapa de 3 palabras clave")
        ) {
            return Pair(
                buildAisoThreePhasesDevelopment(effectiveTopic, profile),
                listOf(
                    "Integrar este desarrollo en el guion completo de los 11 Pasos",
                    "Dame 3 Técnicas de Inicio para abrir este tema",
                    "¿Cómo explicarlo con lenguaje corporal y los 8 Gestos?"
                )
            )
        }

        // 5. Detectar saludos o conversación social inicial
        if (isCasualGreeting(norm)) {
            val welcomeName = if (profile.userName.isNotBlank()) "¡Hola, **${profile.userName}**! Qué gusto saludarte." else "¡Hola! Qué gusto saludarte."
            return Pair(
                """
                    $welcomeName Soy tu **Tutor AISO IA**. Puedes preguntarme con total confianza sobre **cualquier tema que quieras comprender o exponer** —desde matemáticas, ciencia, historia o negocios hasta cómo estructurar una charla o vencer los nervios—.
                    
                    Siempre responderé tu duda de forma clara y amable, y te mostraré cómo transformarla en un mensaje inolvidable aplicando los **11 Pasos**, las **Técnicas de Inicio y Cierre**, la regla de **hablar sin leer** y la **Inteligencia Emocional**.
                    
                    Cuéntame, ¿sobre qué tema o idea tienes curiosidad hoy?
                """.trimIndent(),
                listOf(
                    "¿Cómo puedo explicar un tema de matemáticas o ciencias sin aburrir al público?",
                    "Necesito preparar un discurso breve, ¿por dónde empezamos?",
                    "¿Qué consejos me das para hablar con seguridad y sin leer papeles?"
                )
            )
        }

        // 6. Detectar solicitud explícita de evaluar/corregir un borrador del usuario
        val isAnalysisRequest = norm.startsWith("analiza") ||
            norm.startsWith("corrige") ||
            norm.startsWith("evalua") ||
            norm.contains("rubrica aiso") ||
            raw.length > 230 ||
            (mode == AisoSpecialistMode.SCRIPT_AUDITOR && raw.split(" ").size >= 14)

        if (isAnalysisRequest) {
            val textToAnalyze = raw
                .replace(Regex("(?i)^(analiza|corrige|mejora|revisa|evalua)(\\s+con\\s+amabilidad)?(\\s+y\\s+mejora)?(\\s+mi\\s+discurso|\\s+este\\s+texto|\\s+este\\s+inicio|\\s+este\\s+discurso)?(\\s+con\\s+la\\s+rubrica\\s+aiso)?\\s*:?\\s*"), "")
                .trim()
                .ifBlank { raw }
            return Pair(
                buildDetailedSpeechAnalysis(textToAnalyze, profile),
                listOf(
                    "Ármame el discurso completo con los 11 Pasos AISO mejorando mi idea",
                    "Dame 3 Técnicas de Inicio para darle más fuerza al comienzo",
                    "Dame 3 Técnicas de Conclusión para cerrar con impacto"
                )
            )
        }

        // 7. Detectar solicitud explícita de crear un discurso / guion / brindis
        val isExplicitSpeechRequest = norm.contains("hazme un discurso") ||
            norm.contains("escribe un discurso") ||
            norm.contains("crea un discurso") ||
            norm.contains("redacta un discurso") ||
            norm.contains("necesito un discurso") ||
            norm.contains("dame un discurso") ||
            norm.contains("armemos el discurso") ||
            norm.contains("armar el discurso") ||
            norm.contains("preparar un discurso") ||
            norm.contains("brindis")

        if (isExplicitSpeechRequest) {
            return Pair(
                buildCustom11StepsSpeech(effectiveTopic, profile),
                listOf(
                    "Dame 3 Técnicas de Inicio diferentes para este discurso",
                    "Desarrolla más la Historia (Fase 2) con un ejemplo emotivo",
                    "¿Qué preguntas podrían hacerme al final y cómo responder con amabilidad (A.V.R.)?"
                )
            )
        }

        // 8. Detectar si el usuario pide profundizar en la explicación del tema del turno anterior
        if (norm.startsWith("profundiza") || norm.contains("explicame mas sobre") || norm.contains("mas detalles del tema")) {
            return Pair(
                buildConversationalSubjectDeepDive(effectiveTopic, profile),
                listOf(
                    "Ármame el discurso completo con los 11 Pasos AISO sobre $effectiveTopic",
                    "Dame 3 Técnicas de Inicio listas para usar sobre $effectiveTopic",
                    "¿Cómo responder dudas difíciles del público sobre $effectiveTopic con amabilidad?"
                )
            )
        }

        // 9. Verificar si la pregunta es sobre un concepto específico del libro AISO
        val (bestBookItem, bookFollowUps) = findBestAnswer(raw)
        if (bestBookItem != null) {
            return Pair(bestBookItem.response, bookFollowUps)
        }

        // 10. MOTOR CONVERSACIONAL DE PUENTE RETÓRICO PARA CUALQUIER TEMA
        return buildConversationalBridgeForAnyTopic(
            rawQuery = raw,
            normQuery = norm,
            topic = effectiveTopic,
            userNamePrefix = userNamePrefix,
            profile = profile
        )
    }

    fun generateSmartResponse(userQuery: String): Pair<String, List<String>> {
        return generatePersonalizedSmartResponse(userQuery, SpeakerProfile(), AisoSpecialistMode.MENTOR_360)
    }

    private fun isCasualGreeting(norm: String): Boolean {
        val greetings = setOf(
            "hola", "buenos dias", "buenas tardes", "buenas noches",
            "hola aiso", "hola tutor", "que tal", "como estas", "hey", "saludos"
        )
        return norm in greetings || (norm.length <= 22 && greetings.any { norm.startsWith(it) } && !norm.contains("sobre") && !norm.contains("como"))
    }

    private fun resolveEffectiveTopic(
        rawQuery: String,
        normQuery: String,
        profileTopic: String,
        lastActiveTopic: String
    ): String {
        val isShortContinuation = rawQuery.length < 48 && (
            normQuery.contains("este tema") ||
                normQuery.contains("ese tema") ||
                normQuery.contains("lo anterior") ||
                normQuery.contains("hazme el discurso") ||
                normQuery.contains("como lo empiezo") ||
                normQuery.contains("dame un ejemplo") ||
                normQuery.contains("profundiza")
            )

        if (isShortContinuation && lastActiveTopic.isNotBlank() && !lastActiveTopic.equals("el Método AISO y los 11 Pasos", ignoreCase = true)) {
            return lastActiveTopic
        }

        val cleaned = rawQuery
            .replace(Regex("(?i)^(por favor\\s+|hola\\s+|aiso\\s+|tutor\\s+)?(te\\s+solicito\\s+que\\s+|solicito\\s+que\\s+|quiero\\s+que\\s+|necesito\\s+que\\s+|puedes\\s+|podrias\\s+|me\\s+ayudas\\s+a\\s+|ayudame\\s+a\\s+)?(armame el discurso completo con los 11 pasos aiso sobre\\s+|dame 3 tecnicas de inicio.*?sobre\\s+|dame 3 tecnicas de conclusion.*?sobre\\s+|dame 3 tecnicas de cierre.*?sobre\\s+|desarrolla las 3 fases del metodo aiso.*?sobre\\s+|profundiza\\s+en\\s+|amplia\\s+|preparar|hacer|haga|hagas|hazme|haz|escribe|escribas|escribeme|crea|crees|redacta|redactes|dame|des|genera|generes|prepara|prepares|explicame|explica|hablame|cuentame|que sabes|que es|que son|como funciona|como funcionan|como puedo hablar|como hablar|necesito|quiero)\\s*(un|una|el|la|los|las)?\\s*(discurso|guion|pitch|presentacion|charla|conferencia|exposicion|brindis|palabras|resumen|argumentos|ideas)?\\s*(breve|completo|completa|corto|corta|interesante|inspirador|inspiradora|persuasivo|persuasiva|profesional)?\\s*(con\\s+el\\s+metodo\\s+aiso\\s*|aplicando\\s+los\\s+11\\s+pasos\\s*)?(sobre|de|acerca de|del tema|para|en)?\\s*"), "")
            .trim()
            .removeSuffix("?")
            .removePrefix("¿")
            .removeSuffix(".")
            .trim()

        return when {
            cleaned.length in 3..95 && !cleaned.equals("el metodo aiso", ignoreCase = true) -> cleaned
            lastActiveTopic.isNotBlank() && !lastActiveTopic.equals("el Método AISO y los 11 Pasos", ignoreCase = true) -> lastActiveTopic
            profileTopic.isNotBlank() -> profileTopic
            else -> "el tema de tu interés"
        }
    }

    private fun buildConversationalBridgeForAnyTopic(
        rawQuery: String,
        normQuery: String,
        topic: String,
        userNamePrefix: String,
        profile: SpeakerProfile
    ): Pair<String, List<String>> {
        val cleanTopic = topic.ifBlank { rawQuery.removePrefix("¿").removeSuffix("?") }

        val (domainExplanation, oratoryBridge) = when {
            // 1. MATEMÁTICAS, CÁLCULO, ÁLGEBRA, GEOMETRÍA, ESTADÍSTICA
            normQuery.contains("matematica") || normQuery.contains("ecuacion") || normQuery.contains("pitagoras") ||
                normQuery.contains("algebra") || normQuery.contains("geometria") || normQuery.contains("calculo") ||
                normQuery.contains("estadistica") || normQuery.contains("numero") || normQuery.contains("probabilidad") ||
                normQuery.contains("fraccion") || normQuery.contains("derivada") || normQuery.contains("multiplic") ||
                normQuery.contains("suma") -> {
                Pair(
                    "¡Qué gran tema, ${userNamePrefix}las matemáticas! En esencia, **$cleanTopic** es el lenguaje con el que encontramos patrones, resolvemos problemas reales y tomamos decisiones lógicas con precisión, desde calcular una estructura hasta entender cómo crecen nuestros ahorros o funciona la tecnología.",
                    "Cuando expones sobre **$cleanTopic** en público, el mayor riesgo es llenar a la audiencia de fórmulas abstractas o leer apuntes. Para cautivarlos con el **Método AISO**:\n• **Abre despertando curiosidad (Paso 4):** Usa un objeto visible (**Talentos y elementos**) o una **Interrogación retórica** como: *«¿Sabían que detrás de cada decisión que tomamos hoy hay un patrón matemático oculto?»* antes de decir tu nombre.\n• **Habla sin leer y con empatía:** En el **Paso 7**, explica el **Concepto** en una frase sencilla, cuenta una **Historia** real de cómo ese cálculo resolvió un problema cotidiano y da **2 Consejos prácticos**, cerrando con una **Invitación** amable."
                )
            }

            // 2. CIENCIA, FÍSICA, QUÍMICA, BIOLOGÍA, MEDICINA, SALUD, NATURALEZA
            normQuery.contains("fisica") || normQuery.contains("quimica") || normQuery.contains("biologia") ||
                normQuery.contains("medicina") || normQuery.contains("salud") || normQuery.contains("ciencia") ||
                normQuery.contains("planeta") || normQuery.contains("clima") || normQuery.contains("energia") ||
                normQuery.contains("cerebro") || normQuery.contains("cuerpo") || normQuery.contains("nutricion") -> {
                Pair(
                    "Me encanta que preguntes sobre **$cleanTopic**, ${userNamePrefix}porque la ciencia y la salud cobran verdadero valor cuando sabemos comunicarlas de forma humana. En su núcleo, **$cleanTopic** nos explica cómo funcionan los procesos vitales o naturales y cómo aplicar ese conocimiento para mejorar nuestra calidad de vida con evidencia verificada.",
                    "Si vas a dar una charla o clase sobre **$cleanTopic**, recuerda la ética del Método AISO: cita solo **Datos con fuente verificada** y evita leer diapositivas saturadas. Conecta con **Inteligencia Emocional**: traduce el término técnico (**Concepto**) a una escena de la vida diaria (**Historia**, como el ejemplo de Newton y el manzano) y entrega **Técnicas preventivas o prácticas** que el público pueda aplicar hoy mismo."
                )
            }

            // 3. TECNOLOGÍA, INTELIGENCIA ARTIFICIAL, PROGRAMACIÓN, REDES, INNOVACIÓN
            normQuery.contains("tecnologia") || normQuery.contains("inteligencia artificial") || normQuery.contains("programacion") ||
                normQuery.contains("software") || normQuery.contains("internet") || normQuery.contains("redes sociales") ||
                normQuery.contains("robot") || normQuery.contains("digital") || normQuery.contains("computadora") -> {
                Pair(
                    "¡Excelente consulta! **$cleanTopic** está transformando la manera en que trabajamos, aprendemos y nos conectamos: consiste en crear herramientas y sistemas inteligentes que amplían las capacidades humanas para resolver tareas complejas en menos tiempo.",
                    "Para hablar en público sobre **$cleanTopic** sin sonar frío ni técnico, aplica la regla AISO de **hablar desde el corazón y sin leer**:\n• Abre en el **Paso 4** con **Actualidad** o **Muestras de beneficios** antes de presentarte.\n• En tu desarrollo (**Paso 7**), explica el **Concepto** sin jerga complicada, relata una **Historia** breve sobre cómo esta tecnología cambia el día de una persona real, y cierra con **Visión** de futuro o **Invitación** manteniendo siempre un tono cercano y amable."
                )
            }

            // 4. HISTORIA, FILOSOFÍA, LITERATURA, CULTURA, DERECHO, POLÍTICA, SOCIEDAD
            normQuery.contains("historia") || normQuery.contains("filosofia") || normQuery.contains("derecho") ||
                normQuery.contains("ley") || normQuery.contains("politica") || normQuery.contains("sociedad") ||
                normQuery.contains("cultura") || normQuery.contains("valores") || normQuery.contains("educacion") -> {
                Pair(
                    "Hablar de **$cleanTopic** es fascinante, ${userNamePrefix}porque nos conecta con las ideas, decisiones y aprendizajes que han moldeado a la humanidad y nuestra convivencia. Comprender **$cleanTopic** nos da perspectiva para entender de dónde venimos y cómo construir acuerdos más justos.",
                    "En la oratoria AISO, los temas humanísticos y sociales brillan cuando usas **Narrar historias** o **Frases célebres verificadas** en tu apertura (**Paso 4**). Al exponerlo sin leer, estructura tu **Historia** en tres movimientos (*situación → dificultad → aprendizaje*) y, si surge un debate o pregunta difícil en la sala, responde siempre con amabilidad usando **A.V.R. (Agradecer, Valorar y Redirigir)**."
                )
            }

            // 5. ECONOMÍA, FINANZAS, NEGOCIOS, EMPRENDIMIENTO, VENTAS, TRABAJO
            normQuery.contains("economia") || normQuery.contains("finanzas") || normQuery.contains("negocio") ||
                normQuery.contains("empresa") || normQuery.contains("emprend") || normQuery.contains("ventas") ||
                normQuery.contains("marketing") || normQuery.contains("dinero") || normQuery.contains("inversion") ||
                normQuery.contains("liderazgo") || normQuery.contains("equipo") -> {
                Pair(
                    "¡Muy buen tema, ${userNamePrefix}muy útil en el mundo real! **$cleanTopic** trata sobre cómo creamos valor, administramos recursos con inteligencia y coordinamos esfuerzos humanos para alcanzar metas sostenibles.",
                    "Cuando presentes una propuesta o discurso sobre **$cleanTopic** ante clientes o equipos (${profile.scenario}), recuerda que los números convencen la mente (`Logos`), pero la confianza y la empatía mueven a la acción (`Ethos` y `Pathos`). Abre con **Muestras de beneficios** antes de decir tu nombre, desarrolla tu **Concepto → Caso real → 2 Acciones claras** sin leer papeles, y cierra facilitando la elección con una **Invitación** concreta."
                )
            }

            // 6. CUALQUIER OTRO TEMA GENERAL O CONSULTA ABIERTA DEL USUARIO
            else -> {
                Pair(
                    "Qué interesante que plantees **$cleanTopic**, ${userNamePrefix}porque todo gran tema se comprende el doble de bien cuando sabemos cómo explicarlo a los demás. En esencia, abordar **$cleanTopic** implica identificar su propósito central, comprender cómo impacta en la vida real de las personas y traducirlo en acciones prácticas.",
                    "Si tuvieras que exponer o conversar en público sobre **$cleanTopic**, el **Método AISO** te recomienda hacerlo **sin leer** y con calidez:\n• En el **Paso 4**, despierta la curiosidad con una **Interrogación retórica** antes de decir tu nombre.\n• En el **Paso 7**, divide tu explicación en **Concepto** (qué es en una frase), **Historia** (una escena concreta que lo ilustre) y **Técnicas** (qué hacer con esta información), cerrando con **Énfasis e Invitación**."
                )
            }
        }

        val fullResponse = """
            $domainExplanation
            
            🎙️ **Cómo llevarlo a un discurso con el Método AISO:**
            $oratoryBridge
            
            ¿Te gustaría que **profundicemos más en la explicación de «$cleanTopic»** o prefieres que **armemos ahora mismo tu discurso** con los botones de abajo?
        """.trimIndent()

        val contextualFollowUps = listOf(
            "Profundiza más en la explicación y puntos clave de $cleanTopic",
            "Ármame el discurso completo con los 11 Pasos AISO sobre $cleanTopic",
            "¿Qué preguntas difíciles podrían hacerme sobre $cleanTopic y cómo responder con amabilidad (A.V.R.)?"
        )

        return Pair(fullResponse, contextualFollowUps)
    }

    private fun buildConversationalSubjectDeepDive(topic: String, profile: SpeakerProfile): String {
        val capTopic = topic.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        return """
            🔎 **Profundizando en «$capTopic» para que lo domines al hablar:**
            
            Para explicar **$topic** con total solvencia y **sin leer ni una sola hoja**, organiza tu comprensión del tema en estos **3 pilares mentales**:
            
            1. **La Idea Esencial (El "Qué" y el "Por qué"):** Si tuvieras solo 15 segundos en un ascensor, ¿qué es lo más valioso de **$topic**? Es la capacidad de transformar una duda o necesidad en una solución clara y aplicable para tu audiencia de **${profile.scenario}**.
            2. **La Analogía o Caso Vivo (Cómo hacerlo cercano):** A las personas les cuesta recordar teorías abstractas, pero nunca olvidan una historia. Conecta **$topic** con una situación cotidiana (*Situación inicial → El reto o problema → Cómo aplicar $topic lo resuelve*).
            3. **La Aplicación Inmediata (El valor que se llevan):** Dales 2 pasos sencillos que puedan poner a prueba hoy mismo al salir de tu charla.
            
            💡 *Consejo de Inteligencia Emocional:* Cuando expliques el punto más importante de **$topic**, haz una **pausa en silencio de 2 segundos** y mira con amabilidad al público. ¿Quieres que lo convirtamos ahora en tu guion de los **11 Pasos**?
        """.trimIndent()
    }

    private fun buildCustom11StepsSpeech(topic: String, profile: SpeakerProfile): String {
        val capTopic = topic.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        val speakerName = profile.userName.ifBlank { "[Tu Nombre]" }
        return """
            🏆 **Discurso Completo con los 11 Pasos AISO: «$capTopic»**
            *(Escenario: ${profile.scenario} · Recuerda: léelo para ordenar tus ideas, pero al exponer aparta el papel y dilo con tus propias palabras).*
            
            **I. Preparar el encuentro:**
            • **Pasos 1 y 2 (Entrada y Mirada):** *(Camina con serenidad al frente sin papeles, apoya bien los pies, haz una respiración profunda hacia el abdomen y mira con amabilidad a la sala durante 2 segundos)*.
            • **Paso 3 (Saludo):** «Muy buenos días a todos».
            
            **II. Compartir el mensaje:**
            • **Paso 4 (Técnica de Inicio — Interrogación retórica, antes de tu nombre):** «¿Alguna vez se han preguntado cuánto cambia nuestra perspectiva cuando comprendemos y aplicamos de verdad **$topic** en nuestra vida diaria?». *(Pausa de 2 s)*.
            • **Pasos 5 y 6 (Nombre y Tema):** «Mi nombre es **$speakerName** y hoy quiero conversar con ustedes sobre **$topic**».
            • **Paso 7 (Desarrollo con el Método AISO):**
              - **1. Concepto:** «En palabras sencillas, **$capTopic** no es solo teoría; es una herramienta práctica que nos permite entender mejor nuestro entorno y tomar decisiones más sabias».
              - **2. Historia** *(Puente: «Para ver esta idea en una situación concreta...»)*: «Pensemos en quien se enfrenta por primera vez a un reto complejo sobre **$topic**: al principio parece difícil, pero cuando divide el problema en pasos claros y escucha con apertura, descubre la solución que tenía frente a sus ojos».
              - **3. Técnicas** *(Puente: «A partir de esta experiencia, les propongo dos acciones concretas...»)*: «Primero, relacionar cada concepto de **$topic** con un ejemplo de nuestro día a día; y segundo, compartir y practicar hoy mismo una primera aplicación».
            
            **III. Cerrar el encuentro:**
            • **Paso 8 (Anunciar conclusión):** «Para concluir...»
            • **Paso 9 (Técnica de Conclusión — Unificación de Énfasis e Invitación):** «...recordemos que dominar **$topic** está al alcance de todos cuando unimos claridad y práctica. Los invito a aplicar hoy mismo ese primer paso».
            • **Pasos 10 y 11 (Gracias y Aplausos):** «Muchas gracias». *(Sonríe, mantén la calma y recibe los aplausos con gratitud)*.
        """.trimIndent()
    }

    private fun buildThreeOpeningsForTopic(topic: String, profile: SpeakerProfile): String {
        val speakerName = profile.userName.ifBlank { "[Tu Nombre]" }
        return """
            🎤 **3 Técnicas de Inicio para abrir tu charla sobre «$topic»**
            *(Recuerda el orden de los 11 Pasos: `3. Saludo → 4. Técnica de Inicio → 5. Tu Nombre → 6. Tu Tema`)*.
            
            1. **Opción A — Interrogación Retórica (Ideal para despertar reflexión):**
               > «Muy buenos días. *(Pausa 2 s)*. ¿Qué pasaría si hoy descubriéramos una forma mucho más sencilla y poderosa de aplicar **$topic** en lo que hacemos todos los días? Mi nombre es **$speakerName** y hoy hablaremos sobre **$topic**».
            
            2. **Opción B — Muestra de Beneficios (Ideal para público de ${profile.scenario}):**
               > «Muy buenos días a todos. En los próximos minutos veremos cómo comprender **$topic** nos ahorrará tiempo, evitará errores comunes y nos dará mayor claridad al decidir. Soy **$speakerName** y hoy abordaremos **$topic**».
            
            3. **Opción C — Palabras Llamativas y Micro-historia (Ideal para romper el hielo):**
               > «Muy buenos días. A veces lo que parece más complejo esconde la respuesta más simple. Eso ocurre exactamente cuando miramos de cerca **$topic**. Soy **$speakerName** y hoy descubriremos cómo llevar **$topic** a la práctica».
            
            💡 *Consejo AISO:* Elige la que sientas más natural, dila mirando a los ojos sin leer y haz una pausa de 2 segundos antes de decir tu nombre.
        """.trimIndent()
    }

    private fun buildThreeClosingsForTopic(topic: String, profile: SpeakerProfile): String {
        return """
            🚀 **3 Técnicas de Conclusión para cerrar tu discurso sobre «$topic»**
            *(Recuerda el orden: `8. Anunciar conclusión → 9. Técnica de Conclusión → 10. Decir gracias → 11. Recibir aplausos`)*.
            
            1. **Opción A — Énfasis (Para fijar la idea central con claridad):**
               > «Para concluir, quédate con estas tres ideas sobre **$topic**: comprende su concepto con sencillez, conéctalo con la vida real y aplícalo paso a paso. Muchas gracias».
            
            2. **Opción B — Invitación a la Acción (Para movilizar a tu audiencia):**
               > «Para concluir, los invito a que hoy mismo elijan una sola de las técnicas que vimos sobre **$topic** y la pongan en práctica en su próxima actividad. Muchas gracias».
            
            3. **Opción C — Unificación (Visión + Compromiso propio):**
               > «Para concluir, imaginemos lo que lograremos cuando **$topic** sea parte natural de nuestro criterio diario; por mi parte, me comprometo a seguir compartiendo herramientas claras que nos impulsen a crecer. Muchas gracias».
        """.trimIndent()
    }

    private fun buildAisoThreePhasesDevelopment(topic: String, profile: SpeakerProfile): String {
        val capTopic = topic.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
        return """
            🧩 **Desarrollo con el Método AISO (Paso 7) sobre «$capTopic»**
            *(Solo necesitas recordar estas 3 paradas y sus 2 puentes para hablar sin leer)*:
            
            1. **FASE 1 — CONCEPTO (Con palmas abiertas):**
               Explica con tus palabras qué es **$topic** y por qué le importa a tu audiencia de **${profile.scenario}** hoy.
               🔗 *Puente 1:* «Para ver esta idea en una situación concreta...»
            
            2. **FASE 2 — HISTORIA (En 3 movimientos):**
               Cuenta un caso real o escena cotidiana:
               • *Situación:* Alguien que necesitaba resolver o entender **$topic**.
               • *Dificultad:* El error o bloqueo que enfrentaba al inicio.
               • *Aprendizaje:* Cómo aplicar el principio correcto transformó el resultado.
               🔗 *Puente 2:* «A partir de esta escena, propongo las siguientes acciones prácticas...»
            
            3. **FASE 3 — TÉCNICAS O CONSEJOS (Contando con los dedos 1 y 2):**
               Entrega 2 consejos claros y accionables sobre **$topic** antes de pasar al **Paso 8** (*«Para concluir...»*).
        """.trimIndent()
    }

    private fun buildDetailedSpeechAnalysis(text: String, profile: SpeakerProfile): String {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        val wordCount = words.size
        val hasQuestionHook = text.contains("?") || text.contains("¿")
        val hasConclusionSignal = normalize(text).let {
            it.contains("para concluir") || it.contains("en conclusion") || it.contains("para terminar")
        }

        return """
            ¡Muchas gracias por compartir tu texto! Lo he revisado con la **Rúbrica AISO (Escala 0 / 1 / 2)** y con mucho gusto te doy mi retroalimentación constructiva:
            
            • **Apertura (Pasos 3–6):** ${if (hasQuestionHook) "✅ **Nivel 2** — Excelente uso de interrogación retórica para despertar curiosidad." else "💡 **Nivel 1** — Te sugiero añadir una pregunta retórica o una micro-historia justo después del saludo y antes de decir tu nombre."}
            • **Desarrollo ($wordCount palabras):** Tu mensaje tiene una intención muy valiosa. Para que fluya **sin leer**, asegúrate de separar claramente el **Concepto**, la **Historia** (usando el puente *«Para verlo en una escena concreta...»*) y tus **Técnicas**.
            • **Cierre (Pasos 8–11):** ${if (hasConclusionSignal) "✅ **Nivel 2** — Anuncias muy bien la conclusión." else "💡 **Nivel 1** — Recuerda avisar al público diciendo *«Para concluir...»* antes de tu reflexión final y de decir *«Muchas gracias»*."}
            
            🎯 **Tu único ajuste para la siguiente toma:**
            Deja el texto a un lado, inhala con calma y dilo en voz alta con tus propias palabras haciendo una pausa de 2 segundos después de tu primera frase. ¿Quieres que te arme la versión completa con los **11 Pasos**?
        """.trimIndent()
    }

    fun findBestAnswer(userQuery: String): Pair<KnowledgeItem?, List<String>> {
        val cleanQuery = normalize(userQuery)
        if (cleanQuery.isBlank()) {
            return Pair(null, emptyList())
        }
        val tokens = cleanQuery.split(Pattern.compile("\\s+")).filter { it.length > 2 }

        var bestItem: KnowledgeItem? = null
        var maxScore = 0
        for (item in ITEMS) {
            var score = 0
            for (kw in item.keywords) {
                val cleanKw = normalize(kw)
                if (cleanQuery.contains(cleanKw)) {
                    score += 50
                }
                val kwTokens = cleanKw.split(Pattern.compile("\\s+")).filter { it.length > 2 }
                for (t in tokens) {
                    if (kwTokens.contains(t)) {
                        score += 8
                    }
                }
            }
            val cleanTitle = normalize(item.title)
            for (t in tokens) {
                if (cleanTitle.contains(t)) {
                    score += 10
                }
            }
            if (score > maxScore) {
                maxScore = score
                bestItem = item
            }
        }
        if (bestItem != null && maxScore >= 24) {
            return Pair(bestItem, bestItem.suggestedFollowUps)
        }
        return Pair(null, emptyList())
    }

    fun getMentorMediaReview(mimeType: String?): String {
        return """
            🎬 **Revisión Amable en Dos Pasadas**
            
            ¡Te felicito por practicar! Al revisar tu archivo con el Método AISO, ten presente estos 3 puntos:
            1. **Hablar sin leer (Regla AISO):** Mantén la mirada libre de papeles para proyectar autenticidad y cercanía.
            2. **Ruta de los 11 Pasos:** Verifica que tu **Técnica de Inicio** vaya antes de tu nombre, seguida de **Concepto → Historia → Técnicas** y anunciando *«Para concluir...»*.
            3. **Un solo ajuste:** Elige únicamente una mejora de calma o pausa estratégica y realiza una segunda toma disfrutando el mensaje.
        """.trimIndent()
    }

    fun getWelcomeMessage(profile: SpeakerProfile = SpeakerProfile(), mode: AisoSpecialistMode = AisoSpecialistMode.MENTOR_360): String {
        val greeting = if (profile.userName.isNotBlank()) "👋 ¡Hola, **${profile.userName}**!" else "👋 ¡Hola!"
        val topicLine = if (profile.currentTopic.isNotBlank()) {
            " Veo que estás preparando el tema **«${profile.currentTopic}»** para **${profile.scenario}**."
        } else {
            ""
        }
        return """
            $greeting Soy tu **Tutor AISO IA**, tu mentor conversacional de oratoria basado en el libro *«Los secretos del orador exitoso»*.$topicLine
            
            Pregúntame con confianza sobre **cualquier tema** —ya sea de oratoria, matemáticas, ciencias, negocios o una charla que debas dar—: responderé tu duda con claridad y te ayudaré a convertirla en un gran discurso aplicando los **11 Pasos**, **Técnicas de Inicio y Cierre**, **hablar sin leer** e **Inteligencia Emocional**. ¿De qué hablamos hoy?
        """.trimIndent()
    }

    fun normalize(text: String): String {
        val nfd = Normalizer.normalize(text.lowercase(Locale.getDefault()), Normalizer.Form.NFD)
        return Pattern.compile("\\p{InCombiningDiacriticalMarks}+").matcher(nfd).replaceAll("")
    }
}
