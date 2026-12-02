package com.example.model

data class ClarityFlowMapCard(
    val numberBadge: String,
    val title: String,
    val steps: List<String>
)

data class ClarityExerciseSpec(
    val id: String,
    val pageNumber: Int,
    val title: String,
    val formulaText: String,
    val instruction: String,
    val modelExample: String = "",
    val placeholder: String = "Escribe o dicta aquí tu ejercicio...",
    val minLines: Int = 3
)

data class ClarityModelSpeech(
    val number: Int,
    val pages: String,
    val title: String,
    val saludoInicioNombreTema: String,
    val concepto: String,
    val historia: String,
    val tecnicasOConsejos: String,
    val conclusionYGracias: String,
    val didacticalNote: String
)

data class ClarityPoemItem(
    val id: String,
    val title: String,
    val verses: String
)

data class ClarityTongueTwisterItem(
    val number: Int,
    val pageNumber: Int,
    val title: String,
    val text: String
)

data class ClarityChapterInfo(
    val index: Int,
    val title: String,
    val subtitle: String,
    val pageRange: String
)

object AisoClarityGuideRepository {

    val chapters = listOf(
        ClarityChapterInfo(0, "1. Portada y Metodología", "Por qué en AISO aprendemos practicando", "Págs. 1–2"),
        ClarityChapterInfo(1, "2. Mapas del Discurso", "Inicio, Método AISO, Cierre y los 11 Pasos", "Págs. 3–4"),
        ClarityChapterInfo(2, "3. Los Once Pasos", "Preparar, presentarte, desarrollar y cerrar", "Págs. 5–6"),
        ClarityChapterInfo(3, "4. El Método AISO e Interacción", "Concepto → Historia → Consejos y Discursos Modelo", "Págs. 7–10"),
        ClarityChapterInfo(4, "5. Hoja: Mi Discurso (1 y 2)", "Ensayo completo de los once pasos", "Págs. 10–11"),
        ClarityChapterInfo(5, "6. Técnicas de Inicio", "Preguntas, Frases, Datos e Historias", "Págs. 12–13"),
        ClarityChapterInfo(6, "7. Técnicas de Conclusión", "Dinámica, Énfasis, Invitación y Visualización", "Págs. 14–15"),
        ClarityChapterInfo(7, "8. Persuadir e Inteligencia Emocional", "Dos enfoques y gestión de participantes", "Págs. 16–17"),
        ClarityChapterInfo(8, "9. Voz, Manos y Escenario", "Modulación, miedo escénico y los 9 puntos", "Págs. 18–19"),
        ClarityChapterInfo(9, "10. Declamación y 50 Trabalenguas", "3 poemas originales y anexo completo 1–50", "Págs. 20–22")
    )

    // PÁGINA 3: Cuatro técnicas de inicio
    val openingTechniqueMaps = listOf(
        ClarityFlowMapCard(
            numberBadge = "01",
            title = "Preguntas",
            steps = listOf("Saludo", "Pregunta retórica", "Nombre del orador", "Nombre del tema")
        ),
        ClarityFlowMapCard(
            numberBadge = "02",
            title = "Frases",
            steps = listOf("Saludo", "Frase", "Autor", "Opinión o comentario", "Nombre del orador", "Nombre del tema")
        ),
        ClarityFlowMapCard(
            numberBadge = "03",
            title = "Datos",
            steps = listOf("Saludo", "Compartir el dato", "Nombre del orador", "Nombre del tema")
        ),
        ClarityFlowMapCard(
            numberBadge = "04",
            title = "Historias",
            steps = listOf("Saludo", "Historia, cuento o anécdota", "Nombre del orador", "Nombre del tema")
        )
    )

    // PÁGINA 4: Cuatro técnicas de conclusión
    val closingTechniqueMaps = listOf(
        ClarityFlowMapCard(
            numberBadge = "01",
            title = "Dinámica",
            steps = listOf("Anunciar conclusión", "Dinámica", "Decir gracias")
        ),
        ClarityFlowMapCard(
            numberBadge = "02",
            title = "Énfasis",
            steps = listOf("Anunciar conclusión", "Énfasis en las ideas centrales", "Decir gracias")
        ),
        ClarityFlowMapCard(
            numberBadge = "03",
            title = "Invitación",
            steps = listOf("Anunciar conclusión", "Invitación", "Decir gracias")
        ),
        ClarityFlowMapCard(
            numberBadge = "04",
            title = "Visualización",
            steps = listOf("Anunciar conclusión", "Visualización de un futuro posible", "Decir gracias")
        )
    )

    // PÁGINA 4: Los once pasos (Lista vertical)
    val elevenStepsSummary = listOf(
        1 to "Entrar al escenario",
        2 to "Mirar al público",
        3 to "Saludar",
        4 to "Usar una técnica de inicio",
        5 to "Decir tu nombre",
        6 to "Presentar el tema",
        7 to "Desarrollar el discurso",
        8 to "Anunciar la conclusión",
        9 to "Aplicar una técnica de conclusión",
        10 to "Dar las gracias",
        11 to "Recibir los aplausos"
    )

    // PÁGINAS 5 y 6: Explicación detallada de los Once Pasos
    val elevenStepsDetailedPage5 = listOf(
        Triple(
            1,
            "Entrar al escenario.",
            "Ve al lugar desde el que hablarás y sitúate antes de comenzar, con los textos de preparación apartados. De pie o sentado, elige una posición cómoda que te deje atender al público. Ensaya en el espacio real: decide cuándo dejarás el material en el atril y prueba el micrófono. En virtual, activa el audio, verifica que estás listo y espera tu turno."
        ),
        Triple(
            2,
            "Mirar al público.",
            "Antes de iniciar, reconoce a quienes te escuchan y distribuye tu atención por el grupo con comodidad, sin inspeccionar ni forzar contacto visual con cada persona, y sin consultar papel o pantalla. En salas amplias, dirígete a distintas zonas; ante una cámara, mira al objetivo al explicar."
        ),
        Triple(
            3,
            "Saludar.",
            "Un saludo sencillo y claro abre la relación: «Buenos días, gracias por estar aquí» puede bastar. Si corresponde agradecer a la organización, hazlo de forma concreta y evita cadenas de fórmulas."
        ),
        Triple(
            4,
            "Usar una técnica de inicio.",
            "Da al público una razón para atender: pregunta retórica, frase, narración, experiencia, dato, beneficios, talento u objeto, palabras llamativas, actualidad o una combinación. Elige la técnica por su relación con el tema (una sorpresa que no conduce a la idea distrae) y ensaya la frase que la une con tu presentación."
        ),
        Triple(
            5,
            "Decir tu nombre.",
            "Preséntate con claridad. Si tu función o experiencia es relevante, menciónala sin convertirla en currículum; usa solo información cierta y pertinente. Si ya te presentaron, confirma tu nombre brevemente y continúa."
        )
    )

    val elevenStepsDetailedPage6 = listOf(
        Triple(
            6,
            "Presentar el tema.",
            "Nómbralo y delimita lo que trabajarás: «Hoy veremos cómo preparar una respuesta breve para una pregunta difícil». Puedes anunciar el recorrido («primero…, después…, al final…»), pero cumple lo que prometes y no anuncies más de lo que el tiempo permite."
        ),
        Triple(
            7,
            "Desarrollar el discurso.",
            "Expón las ideas en un orden reconocible, con ejemplos, historias o datos que sirvan al propósito, y usa transiciones para indicar cuándo avanzas o contrastas. Si una pregunta revela que falta una definición, añádela y vuelve al recorrido: adaptar no es abandonar la estructura."
        ),
        Triple(
            8,
            "Anunciar la conclusión.",
            "«Para concluir» o «antes de terminar» bastan si de verdad vas al cierre y no abres otro discurso. Si siempre te falta tiempo para terminar, recorta el desarrollo y reserva espacio para la conclusión."
        ),
        Triple(
            9,
            "Aplicar una técnica de conclusión.",
            "Dinámica, expresión, visión posible, énfasis, moraleja, regreso a una historia, invitación, compromiso o una combinación. El cierre debe ser proporcional a lo que explicaste: una práctica breve no necesita prometer una transformación total."
        ),
        Triple(
            10,
            "Dar las gracias.",
            "Agradece el tiempo y la atención y, si alguien contribuyó, reconócelo brevemente. Después, deja que la frase termine: no vuelvas a una explicación olvidada salvo para corregir un error."
        ),
        Triple(
            11,
            "Recibir los aplausos.",
            "Si los hay, recíbelos con calma, sin salir precipitadamente ni llenar el momento con palabras. No toda intervención termina con aplausos —una reunión cierra con una decisión, una clase con una pregunta—; la intención es reconocer que el encuentro terminó."
        )
    )

    // PÁGINAS 8–10: Discursos Modelo 1 y 2
    val modelSpeeches = listOf(
        ClarityModelSpeech(
            number = 1,
            pages = "Págs. 8–9",
            title = "La manzana y el valor de observar",
            saludoInicioNombreTema = "«Buenos días. ¿Cuántas cosas miramos cada día sin detenernos a observarlas? Mi nombre es [Tu Nombre] y hoy quiero hablarles de la manzana y del valor de observar lo cotidiano».",
            concepto = "«La manzana es el fruto del manzano. Reconocemos su piel, su pulpa y sus semillas; según la variedad cambian el color, el sabor y la textura. La comemos fresca o en preparaciones, la llevamos y la compartimos. No necesito atribuirle poderes extraordinarios: basta comparar dos manzanas para descubrir diferencias. Esa atención a lo sencillo nos lleva a una historia conocida».",
            historia = "«William Stukeley recogió en sus memorias sobre Newton (1752) una conversación en la que Newton recordó que ver caer una manzana lo llevó a preguntarse por qué descendía hacia el suelo, reflexión ligada a su estudio de la gravedad. Stukeley no cuenta que la fruta le golpeara la cabeza ni que la teoría apareciera resuelta en un instante. Mi aplicación a la oratoria es sencilla: algo cotidiano se convierte en tema cuando aprendemos a observarlo y a explicar qué nos hace pensar».",
            tecnicasOConsejos = "«Observen un objeto habitual y descríbanlo con precisión antes de interpretarlo: ¿qué pueden afirmar por lo que ven y qué necesitarían consultar? Después, formulen una pregunta y busquen una historia relacionada. Si trata de una persona real, comprueben la fuente; si es inventada, preséntenla como ficción».",
            conclusionYGracias = "«Para concluir, los invito a elegir hoy un objeto cotidiano, observar una característica y explicar qué pregunta les despierta. Lo importante es mirar con atención y comunicar con honestidad. Gracias».",
            didacticalNote = "La observación histórica está atribuida y la aplicación a la oratoria es una propuesta didáctica. Comprende el recorrido y practícalo con tus palabras, sin leerlo."
        ),
        ClarityModelSpeech(
            number = 2,
            pages = "Págs. 9–10",
            title = "Escuchar antes de responder",
            saludoInicioNombreTema = "«Buenas tardes. ¿Alguna vez han preparado una respuesta antes de que la otra persona terminara su pregunta? Soy [Tu Nombre] y hoy hablaremos de escuchar antes de responder».",
            concepto = "«Escuchar es prestar atención a lo que la otra persona intenta comunicar y comprobar si lo entendimos. No es esperar nuestro turno: podemos oír todas las palabras y responder a otra idea por apresurarnos. Una respuesta elaborada es inútil si no atiende la duda real. Veámoslo en una escena hipotética».",
            historia = "«Una persona nueva pregunta: “¿Cómo se organiza la entrega del viernes?”. Un compañero le explica durante minutos todo el funcionamiento de la empresa; ella agradece, pero sigue sin saber a quién enviar su parte. Otro compañero aclara: “¿Necesitas el proceso completo o saber a quién enviarlo?”. “Lo segundo”. Y le responde en una frase. La diferencia no está en quién habló más, sino en reconocer la necesidad antes de explicar».",
            tecnicasOConsejos = "«Dejen terminar la pregunta. Si una palabra admite varias interpretaciones, pregunten: “Cuando hablas de la entrega, ¿te refieres al plazo o al destinatario?”. Respondan al punto y comprueben: “¿Esto responde a lo que necesitabas?”. Si no saben algo, reconózcanlo».",
            conclusionYGracias = "«Para terminar: escuchar la pregunta, aclarar su sentido y responder al punto. Los invito a probarlo en su próxima conversación. Muchas gracias».",
            didacticalNote = "El concepto define una conducta, la historia muestra una dificultad y los consejos proponen acciones. La escena es hipotética y no se atribuye a personas reales."
        )
    )

    // TODOS LOS EJERCICIOS INTERACTIVOS DEL CUADERNO (Págs. 5 a 19)
    val exercisesById: Map<String, ClarityExerciseSpec> = listOf(
        // Página 5
        ClarityExerciseSpec(
            id = "p5_formula_1_3",
            pageNumber = 5,
            title = "Fórmula Pasos 1 al 3",
            formulaText = "Entrar al escenario → Mirar al público → Saludar",
            instruction = "Escribe un ejemplo siguiendo esta fórmula.",
            placeholder = "Ej: Me sitúo en el centro sin papeles en la mano, miro a las tres zonas del salón en silencio y digo: «Buenos días, gracias por acompañarnos hoy»."
        ),
        ClarityExerciseSpec(
            id = "p5_formula_4_5",
            pageNumber = 5,
            title = "Fórmula Pasos 4 y 5",
            formulaText = "Usar una técnica de inicio → Decir tu nombre",
            instruction = "Escribe un ejemplo siguiendo esta fórmula.",
            placeholder = "Ej: «¿Cuántas decisiones tomamos al día sin darnos cuenta? Mi nombre es Carlos y trabajo acompañando equipos...»"
        ),
        // Página 6
        ClarityExerciseSpec(
            id = "p6_formula_6_7",
            pageNumber = 6,
            title = "Fórmula Pasos 6 y 7",
            formulaText = "Presentar el tema → Desarrollar el discurso",
            instruction = "Escribe un ejemplo conectando la presentación de tu tema con el inicio de su desarrollo.",
            placeholder = "Ej: «Hoy veremos cómo preparar una reunión efectiva en 15 minutos. Primero definiremos qué es un objetivo claro, luego veremos un caso real y finalmente tres pasos para aplicarlo...»"
        ),
        ClarityExerciseSpec(
            id = "p6_formula_8_11",
            pageNumber = 6,
            title = "Fórmula Pasos 8 al 11",
            formulaText = "Anunciar la conclusión → Técnica de conclusión → Dar las gracias → Recibir los aplausos",
            instruction = "Escribe un ejemplo de cierre completo siguiendo esta fórmula.",
            placeholder = "Ej: «Para concluir, los invito a aplicar esta pregunta en su próxima reunión. Muchas gracias por su tiempo y atención». (Permanezco en calma recibiendo el cierre)."
        ),
        // Página 7
        ClarityExerciseSpec(
            id = "p7_metodo_aiso_practica",
            pageNumber = 7,
            title = "Tu práctica: El método AISO y sus transiciones",
            formulaText = "Concepto → Transición 1 → Historia → Transición 2 → Técnicas o consejos",
            instruction = "Elige un tema que conozcas y escribe el concepto, una historia, tus consejos y las dos transiciones («Para ver esta idea en una situación concreta…» y «A partir de esta escena, propongo…»). Luego dilo en voz alta.",
            minLines = 5
        ),
        // Página 10 y 11: MI DISCURSO 1 DE 2 y 2 DE 2 (Campos individuales para el ensayo completo de los once pasos)
        ClarityExerciseSpec(
            id = "p10_mi_discurso_1",
            pageNumber = 10,
            title = "1 · Entrar al escenario",
            formulaText = "Mi Discurso (1 de 2) · Paso 1",
            instruction = "Describe tu acción física o preparación al entrar al escenario o activar cámara/micrófono.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p10_mi_discurso_2",
            pageNumber = 10,
            title = "2 · Mirar al público",
            formulaText = "Mi Discurso (1 de 2) · Paso 2",
            instruction = "Describe cómo distribuirás tu mirada antes de pronunciar la primera palabra.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p10_mi_discurso_3",
            pageNumber = 10,
            title = "3 · Saludar",
            formulaText = "Mi Discurso (1 de 2) · Paso 3",
            instruction = "Escribe las palabras exactas de tu saludo sencillo y claro.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p10_mi_discurso_4",
            pageNumber = 10,
            title = "4 · Mi técnica de inicio",
            formulaText = "Mi Discurso (1 de 2) · Paso 4",
            instruction = "Escribe tu pregunta retórica, frase, dato o historia de apertura y su frase puente.",
            minLines = 3
        ),
        ClarityExerciseSpec(
            id = "p10_mi_discurso_5",
            pageNumber = 10,
            title = "5 · Nombre del orador",
            formulaText = "Mi Discurso (1 de 2) · Paso 5",
            instruction = "Escribe cómo dirás o confirmarás tu nombre y función pertinente.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p10_mi_discurso_6",
            pageNumber = 10,
            title = "6 · Nombre del tema",
            formulaText = "Mi Discurso (1 de 2) · Paso 6",
            instruction = "Nombra y delimita el tema que trabajarás.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_7_concepto",
            pageNumber = 11,
            title = "7 · Desarrollar el discurso — Concepto",
            formulaText = "Mi Discurso (2 de 2) · Método AISO: 1. Concepto",
            instruction = "Explica qué es el tema, qué lo caracteriza, por qué importa y la transición hacia la historia.",
            minLines = 3
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_7_historia",
            pageNumber = 11,
            title = "7 · Desarrollar el discurso — Historia",
            formulaText = "Mi Discurso (2 de 2) · Método AISO: 2. Historia",
            instruction = "Una situación concreta, qué sucede, su relación con el concepto y la transición hacia los consejos.",
            minLines = 3
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_7_consejos",
            pageNumber = 11,
            title = "7 · Desarrollar el discurso — Técnicas o consejos",
            formulaText = "Mi Discurso (2 de 2) · Método AISO: 3. Técnicas o consejos",
            instruction = "Qué podemos hacer, cómo hacerlo, razones y límites.",
            minLines = 3
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_8",
            pageNumber = 11,
            title = "8 · Anunciar la conclusión",
            formulaText = "Mi Discurso (2 de 2) · Paso 8",
            instruction = "Escribe tu conector de cierre («Para concluir...», «Antes de terminar...»).",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_9",
            pageNumber = 11,
            title = "9 · Mi técnica de conclusión",
            formulaText = "Mi Discurso (2 de 2) · Paso 9",
            instruction = "Escribe tu cierre (Dinámica, Énfasis, Invitación o Visualización).",
            minLines = 3
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_10",
            pageNumber = 11,
            title = "10 · Decir gracias",
            formulaText = "Mi Discurso (2 de 2) · Paso 10",
            instruction = "Escribe tu agradecimiento final claro y sin reabrir el tema.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_11",
            pageNumber = 11,
            title = "11 · Recibir los aplausos (si corresponde)",
            formulaText = "Mi Discurso (2 de 2) · Paso 11",
            instruction = "Describe cómo cerrarás tu presencia en el escenario o reunión.",
            minLines = 2
        ),
        ClarityExerciseSpec(
            id = "p11_mi_discurso_ajuste",
            pageNumber = 11,
            title = "Ajuste concreto que voy a ensayar de nuevo",
            formulaText = "Una prioridad por ronda",
            instruction = "Anota la prioridad concreta que vas a mejorar en tu próximo ensayo oral.",
            minLines = 2
        ),
        // Página 12: Técnicas de inicio (Preguntas y Frases)
        ClarityExerciseSpec(
            id = "p12_inicio_preguntas",
            pageNumber = 12,
            title = "Técnica de Inicio 01: Preguntas",
            formulaText = "Saludo → Pregunta retórica → Nombre del orador → Nombre del tema",
            instruction = "Formula una pregunta sin esperar respuesta, para reforzar un punto de vista e invitar a reflexionar. Escribe una pregunta que invite a reflexionar sin exigir respuesta en voz alta, y completa la fórmula.",
            modelExample = "«Buenas tardes a todos. ¿Creen que una persona puede ser realmente feliz sin amar lo que hace? Mi nombre es [Tu Nombre] y hoy hablaremos sobre el poder de encontrar la pasión en nuestras vidas para alcanzar la felicidad y el éxito».",
            minLines = 4
        ),
        ClarityExerciseSpec(
            id = "p12_inicio_frases",
            pageNumber = 12,
            title = "Técnica de Inicio 02: Frases",
            formulaText = "Saludo → Frase → Autor → Opinión o comentario → Nombre del orador → Nombre del tema",
            instruction = "Usa una frase de uso común, de un personaje célebre o propia, y reflexiona sobre su mensaje después de citarla. Si la frase es tuya, indica que es de tu autoría.",
            modelExample = "«Hola. “Comience con el fin en mente”. Stephen Covey. Esta es la base de mi filosofía de vida: nos invita a visualizar nuestros objetivos finales para planificar cada paso. Mi nombre es [Tu Nombre] y les guiaré por las estrategias para planificar su camino hacia el éxito».",
            minLines = 4
        ),
        // Página 13: Técnicas de inicio (Datos e Historias)
        ClarityExerciseSpec(
            id = "p13_inicio_datos",
            pageNumber = 13,
            title = "Técnica de Inicio 03: Datos",
            formulaText = "Saludo → Compartir el dato → Nombre del orador → Nombre del tema",
            instruction = "Menciona un dato, estadística, cifra, porcentaje o fecha relevante para captar la atención. Verifica la cifra, su fuente y su contexto; si no la tienes confirmada, elige otra. Nunca rellenes un espacio con un número supuesto.",
            modelExample = "«Hola a todos. ¿Sabían que el [cifra verificada] % de las nuevas empresas fracasa en sus primeros años? Este dato nos lleva a analizar qué determina el éxito o el fracaso de un negocio. Mi nombre es [Tu Nombre] y hoy hablaremos de los errores más comunes en los negocios y cómo evitarlos».",
            minLines = 4
        ),
        ClarityExerciseSpec(
            id = "p13_inicio_historias",
            pageNumber = 13,
            title = "Técnica de Inicio 04: Historias",
            formulaText = "Saludo → Historia, cuento o anécdota → Nombre del orador → Nombre del tema",
            instruction = "Cuenta una historia, cuento o anécdota, personal o de figuras históricas, relacionada con el tema.",
            modelExample = "«Muy buenas noches. Cuenta la leyenda que un samurái preguntó a un maestro zen sobre el cielo y el infierno. El maestro lo insultó y el samurái, furioso, desenvainó su espada. “Esa es la puerta al infierno”, dijo el maestro. El samurái se calmó y la envainó. “Y esa es la puerta al cielo”. Esta historia nos enseña que el cielo y el infierno están en nuestras emociones. Soy [Tu Nombre] y hoy exploraremos la inteligencia emocional y el autocontrol».",
            minLines = 5
        ),
        // Página 14: Técnicas de conclusión (Dinámica y Énfasis)
        ClarityExerciseSpec(
            id = "p14_conclusion_dinamica",
            pageNumber = 14,
            title = "Técnica de Conclusión 01: Dinámica",
            formulaText = "Anunciar conclusión → Dinámica → Decir gracias",
            instruction = "Incluye al público en el final. Explica cómo será la actividad y que participar es voluntario; ofrece una alternativa sin movimiento, contacto físico ni cerrar los ojos para quien prefiera observar.",
            modelExample = "«En conclusión, quiero invitarlos a cerrar los ojos un momento —o, si lo prefieren, a mirar un punto fijo— e imaginar que han logrado la meta más importante de su vida. Ahora, recuerden que ese futuro es posible. Gracias por su atención».",
            minLines = 4
        ),
        ClarityExerciseSpec(
            id = "p14_conclusion_enfasis",
            pageNumber = 14,
            title = "Técnica de Conclusión 02: Énfasis",
            formulaText = "Anunciar conclusión → Énfasis en las ideas centrales → Decir gracias",
            instruction = "Repite deliberadamente los tres elementos más importantes del discurso para reforzar la idea principal.",
            modelExample = "«Para terminar, no olviden el poder de la autenticidad, la empatía y la conexión emocional. Estos tres elementos son la clave para un discurso exitoso. Gracias por su atención».",
            minLines = 4
        ),
        // Página 15: Técnicas de conclusión (Invitación y Visualización)
        ClarityExerciseSpec(
            id = "p15_conclusion_invitacion",
            pageNumber = 15,
            title = "Técnica de Conclusión 03: Invitación",
            formulaText = "Anunciar conclusión → Invitación → Decir gracias",
            instruction = "Invita al público a realizar una acción concreta relacionada con el discurso.",
            modelExample = "«Para finalizar, los invito a que, a partir de hoy, sean más conscientes de sus palabras. Utilicen el poder de la palabra para inspirar y motivar a otros. Gracias a todos».",
            minLines = 4
        ),
        ClarityExerciseSpec(
            id = "p15_conclusion_visualizacion",
            pageNumber = 15,
            title = "Técnica de Conclusión 04: Visualización",
            formulaText = "Anunciar conclusión → Visualización de un futuro posible → Decir gracias",
            instruction = "Muestra un futuro posible si se aplica lo dicho. Presenta una posibilidad con sus condiciones, no una garantía, y vincúlala con acciones concretas.",
            modelExample = "«En conclusión, imaginen subir al escenario con más confianza, manejando los nervios, y ver que sus palabras tienen un impacto positivo en los demás. Ese futuro es posible si deciden trabajar hoy en su oratoria. Gracias por su tiempo».",
            minLines = 4
        ),
        // Página 16: Persuadir y convencer
        ClarityExerciseSpec(
            id = "p16_persuadir",
            pageNumber = 16,
            title = "Persuadir: despertar una emoción",
            formulaText = "Apela a lo que la persona valora: describe la experiencia que podría vivir, sin garantizar emociones ni presionar su decisión.",
            instruction = "Escribe tu ejemplo de persuadir (cinco líneas).",
            modelExample = "Inmueble: «Imagina despertar, tomar tu café mirando el Ávila y sentir la calma de un hogar donde disfrutar en familia». Carro: «Imagina preparar una escapada y compartir el camino con quienes quieres». Software: «Imagina terminar con tus tareas organizadas y dedicar tu atención a lo que más disfrutas».",
            minLines = 5
        ),
        ClarityExerciseSpec(
            id = "p16_convencer",
            pageNumber = 16,
            title = "Convencer: ofrecer razones",
            formulaText = "Explica características y razones comprobables; ayuda a comparar alternativas y resolver dudas. En una venta real, verifica los datos.",
            instruction = "Escribe tu ejemplo de convencer (cinco líneas).",
            modelExample = "Inmueble: «Tiene 100 m², planta eléctrica y tanque de agua, y está cerca del colegio». Carro: «Comparemos espacio, seguridad, consumo documentado y mantenimiento según tus recorridos y presupuesto». Software: «Permite asignar tareas y generar reportes; revisemos si responde a tus necesidades y cuánto cuesta».",
            minLines = 5
        ),
        // Página 17: Gestión de participantes conflictivos
        ClarityExerciseSpec(
            id = "p17_participante_conflictivo",
            pageNumber = 17,
            title = "Práctica: Respuesta ante una interrupción o crítica",
            formulaText = "Conserva el autocontrol → Busca lo que aporta → Transforma la tensión → Cuida el tiempo y al grupo",
            instruction = "Escribe o dicta cómo responderías con firmeza y serenidad ante una objeción difícil en tu tema sin etiquetar a la persona y retomando el hilo.",
            modelExample = "«Esto no sirve; usted no sabe explicar». → «Quiero entender qué parte no te resulta útil. Podemos cuestionar la idea sin descalificarnos. Señálame el punto y lo revisamos con un ejemplo». Tras aclarar: «Esta duda nos permite precisar la diferencia. Retomemos el siguiente paso».",
            minLines = 3
        ),
        // Página 18: Ensayo breve de voz
        ClarityExerciseSpec(
            id = "p18_ensayo_voz",
            pageNumber = 18,
            title = "Ensayo breve: Tono, Velocidad y Volumen",
            formulaText = "Frase de práctica: «Hoy podemos dar el primer paso»",
            instruction = "Di «Hoy podemos dar el primer paso» como invitación cercana y luego como cierre motivador. Registra aquí tu ensayo oral o anota qué variable cambiaste (tono, pausa o volumen) y qué transmitió cada versión.",
            minLines = 3
        ),
        // Página 19: Ensayo de los 9 puntos del escenario
        ClarityExerciseSpec(
            id = "p19_ensayo_escenario",
            pageNumber = 19,
            title = "Ensayo: Recorrido en los nueve puntos del escenario",
            formulaText = "Centro (Idea) → Frente Izquierdo (Ejemplo) → Frente Derecho (Cierre)",
            instruction = "Escribe tu breve guion de 3 momentos para ensayar desplazándote al cambiar de idea y deteniéndote para desarrollarla: una idea desde el centro, un ejemplo desde el frente izquierdo y el cierre desde el frente derecho.",
            minLines = 3
        )
    ).associateBy { it.id }

    // PÁGINA 20: 3 Poemas Originales para Práctica de Declamación
    val poems = listOf(
        ClarityPoemItem(
            id = "antes_de_la_voz",
            title = "Antes de la voz",
            verses = """
                Guardo un instante de calma,
                miro el lugar donde estoy.
                La palabra toma forma
                y encuentra rumbo en mi voz.
                No necesito apresurarla
                ni esconderla por temor;
                la comparto con quien escucha
                y comienza la conversación.
            """.trimIndent()
        ),
        ClarityPoemItem(
            id = "la_ventana",
            title = "La ventana",
            verses = """
                Abro la ventana al día,
                entra una luz sin pedir.
                Sobre la mesa vacía
                hay algo por descubrir.
                Una pregunta me espera,
                no la quiero responder
                sin mirar primero afuera
                y aprender a comprender.
            """.trimIndent()
        ),
        ClarityPoemItem(
            id = "volver",
            title = "Volver",
            verses = """
                Hoy una frase se pierde,
                otra consigue llegar.
                Escucho, cambio una pausa
                y comienzo una vez más.
                No borro el paso que cuesta,
                lo convierto en ocasión:
                cada intento deja abierta
                una puerta en mi expresión.
            """.trimIndent()
        )
    )

    // PÁGINAS 20, 21 y 22: Los 50 Trabalenguas Oficiales del Anexo de Práctica
    val fiftyTongueTwisters = listOf(
        ClarityTongueTwisterItem(
            1, 20, "Turbulenta travesía en el tranvía tropical",
            "Tomás, el temerario taxidermista, transporta tigres tropicales hacia Toledo en un tren turístico. Tres trineos tricoloridos tiran tranquilamente, tropezando tercamente sobre terrenos traicioneros. Testigos temblorosos transmiten tragedias travesía tras travesía. Tardamos tres tediosas tardes tomando té tumultuoso en tumultuosos trayectos."
        ),
        ClarityTongueTwisterItem(
            2, 20, "Desafío de Don Quijote",
            "Don Quijote, el caballero que caza quimeras, cayó cual cometa que choca contra cipreses. Con coraje, cabalga con cojera, corriendo contra cascadas con cascabeles crujientes. «¡Quisiera quejarme!», quiso decir, quitándose quijadas quintas, aunque quedó quieto, quieto quedó, quedamente quebrado."
        ),
        ClarityTongueTwisterItem(
            3, 20, "Sinfonía sibilante de siete serpientes",
            "Siete serpientes sisean sinfonías susurrantes. Sus escamas suenan, susurrando secretos, sin cesar, sin sentido, sin sollozos. Sigilosas, se deslizan sobre suelos sombríos, sintiendo susurros, sintiendo susurros."
        ),
        ClarityTongueTwisterItem(
            4, 20, "El extraño enigma de la excéntrica esfinge",
            "En el exuberante Egipto existe una esfinge excéntrica. Exigiendo explicaciones exquisitas, examina a expedicionarios exhaustos. Exasperada, exhaló exabruptos, exponiendo enigmas extraordinarios, exhortando enérgicamente esforzados enigmas. Exuberante, extravió expedicionarios, exclamando: «¡Explícame el enigma, excelso explorador!»."
        ),
        ClarityTongueTwisterItem(
            5, 20, "El ermitaño espectador en el estanque esmeralda",
            "En el estanque esmeralda, el ermitaño elige escribir epopeyas. Escuchando el eco, escribe extensos escritos sobre espectros espectaculares. El espejismo esmeralda es el escenario, donde emerge el espectro, entonando ecos etéreos, embelesando a los espectadores estupefactos."
        ),
        ClarityTongueTwisterItem(
            6, 20, "Rufino, el rafio rojo",
            "Rufino, el rafio rojo, roza risueñamente ramas resplandecientes. Raudo, recoge racimos relucientes, resonando risas revoltosas. Rítmicamente, Rufino, el rafio rojo, recrea relojes rocambolescos, revelando reseñas rutilantes. Regocijado, Rufino relata relatos rocambolescos, repletos de resonancias rítmicas."
        ),
        ClarityTongueTwisterItem(
            7, 20, "Silvana, la selvática serpiente",
            "Silvana, la selvática serpiente, serpentea sigilosamente sobre suelo selvoso. Sintiendo su ser tan singular, suspira sonidos sibilantes, sorprendiendo sapos sosegados. Selecciona sabiamente su sendero, sorteando sutilmente suculentos saltamontes. Silvana, la selvática serpiente, susurra secretos solemnes, seduciendo a su séquito simpatizante."
        ),
        ClarityTongueTwisterItem(
            8, 20, "Aurora, la astrónoma avanzada",
            "Aurora, la astrónoma avanzada, ajusta ávidamente antiguos artilugios astronómicos. Asombrada, analiza arcanos astros arremolinados, anticipando anomalías astrales. Ágilmente, Aurora atisba áureos anillos astronómicos, acentuando asombrosas anomalías atmosféricas. Aventurera, Aurora alcanza alturas astronómicas, absorbiendo asombrosas auroras astrales."
        ),
        ClarityTongueTwisterItem(
            9, 21, "Quintín, el químico quirúrgico",
            "Quintín, el químico quirúrgico, quiebra quietamente cuantiosos químicos quirúrgicos. Quemando querubines quirúrgicos, Quintín cuestiona cúmulos químicos. Quedamente, Quintín quiebra quintales, quitando cuantiosas cucharas quirúrgicas. Quedo, Quintín queda quieto, cuestionando cúmulos químicos."
        ),
        ClarityTongueTwisterItem(
            10, 21, "El elixir espectral de Eulalia",
            "Eulalia elabora elixires espectrales, explorando eclécticos elementos esotéricos. Escoge esencias esmeraldas, evitando espejismos. Eulalia evoca energías espectrales, entrelazando espirales etéreas. El elixir espectral de Eulalia emerge, enriqueciendo espacios etéreos, evaporando escepticismos."
        ),
        ClarityTongueTwisterItem(
            11, 21, "Ignacio, el ilustre iglú",
            "Ignacio, el ilustre iglú, ilumina inmaculados interiores. Incrustando ígneos íconos, Ignacio innova, ilustrando insólitos índices. Incansablemente, Ignacio ilumina iglús, inaugurando instantáneas inolvidables."
        ),
        ClarityTongueTwisterItem(
            12, 21, "Viviana, la viajera volcánica",
            "Viviana, la viajera volcánica, visita valles volcánicos, visualizando vapores volátiles. Valerosa, Viviana valora vistas volcánicas, vibrando con vivos vislumbres. Volcánica, Viviana vive variedad volcánica, vadeando valles volcánicos, viajando vorazmente."
        ),
        ClarityTongueTwisterItem(
            13, 21, "Dante, el difuso diletante",
            "Dante, el difuso diletante, dilucida divinos dilemas dodecafónicos. Desafía discretos dogmas, desentrañando disonancias discordantes. Difusamente, Dante diluye desafíos disímiles, desafiando dogmas dorados."
        ),
        ClarityTongueTwisterItem(
            14, 21, "El engaño enigmático de Ezequiel",
            "Ezequiel engloba el enigma, enredando enigmas entrelazados. Entusiasmado, explora extensiones enigmáticas, evadiendo emboscadas ensordecedoras. Esquivando enérgicamente, Ezequiel elige enredarse entre ensueños enigmáticos."
        ),
        ClarityTongueTwisterItem(
            15, 21, "Leticia, la luminosa linterna",
            "Leticia, la luminosa linterna, luce lámparas luminosas, levantando luminiscencias. Localiza lagunas lúgubres, lanzando lentes luminosos. Leticia, la linterna luminosa, libera luz, llenando largas latitudes."
        ),
        ClarityTongueTwisterItem(
            16, 21, "Melancolía cinematográfica de Margarita",
            "Margarita, melómana melancólica, monta montañas mirando maravillosas melodías. Mientras, memoriza míticas manifestaciones musicales, mezclando melodías magníficas. Muestra momentos mágicos, mimetizando memorables movimientos misteriosos. Mientras, mima melancolía, mirando montañas."
        ),
        ClarityTongueTwisterItem(
            17, 21, "Aventuras arcaicas de Alejandro",
            "Alejandro, audaz aventurero, atraviesa altiplanos arcaicos, acumulando anécdotas asombrosas. Adentrándose, ansía alcanzar antiguas arquitecturas, absorbiendo anhelos artísticos. Admirando antiquísimos artefactos, Alejandro arriesga aventuras, anidando añoranzas ancestralmente."
        ),
        ClarityTongueTwisterItem(
            18, 21, "Ecos épicos de Eliza",
            "Eliza, erudita, evoca epopeyas evolutivas, embebida en enciclopedias. Encuentra escrituras encantadoras, espejeando estilos épicos. Explorando, Eliza enciende ensoñaciones, entregándose a eras emblemáticas."
        ),
        ClarityTongueTwisterItem(
            19, 21, "Los libros luminosos de Luisa",
            "Luisa, lectora lúcida, lee libros luminosos, localizando leyendas literarias. La luz le lleva a laberintos literarios, logrando lecciones luminosas. Luisa, lectora letal, la luz le lleva lejos, limitando leones literarios."
        ),
        ClarityTongueTwisterItem(
            20, 21, "Nocturno neón de Narciso",
            "Narciso, noctámbulo, navega nocturnos nimbos neón, notando narices nocturnas. Nutre notas nocturnas, naciendo notas nostálgicas. Navegando, Narciso nutre nocturnidad, navegando hacia nuevos nortes."
        ),
        ClarityTongueTwisterItem(
            21, 21, "Oráculo órfico de Octavia",
            "Octavia, oráculo órfico, observa orbes oscuros, orquestando oraciones oníricas. Ofrece ofrendas orquestales, obsequiando órdenes oraculares. Octavia, oráculo oblicuo, observa olímpicos ocultos, orientando orbes órficos."
        ),
        ClarityTongueTwisterItem(
            22, 21, "Cinéfila Clara y el ciclo cinematográfico",
            "Clara, cinéfila conspicua, contempla ciclos cinematográficos, conjugando colores cautivadores. Cautiva, Clara cincela ciclos, cimentando cinéfilos caminos."
        ),
        ClarityTongueTwisterItem(
            23, 21, "Cervantes y su cautivador caballero",
            "Cervantes, célebre creador, configura cautivadores caballeros, circunnavegando confines cervantinos. Comparte, Cervantes, crónicas caleidoscópicas, creando cálidos compases cervantinos."
        ),
        ClarityTongueTwisterItem(
            24, 21, "Tragedia teatral de Teresa",
            "Teresa, talentosa, trabaja tragedias teatrales, transformando teatros tumultuosos. Trazando, Teresa teje textos tempestuosos, tallando tragedias terrenales."
        ),
        ClarityTongueTwisterItem(
            25, 21, "Literatura lunar de Leonardo",
            "Leonardo, literato lunático, luce letras luminosas, localizando lunares lejanos. La luz le lleva, Leonardo, lírico lunar, legando letras lúdicas, liberando lunas literarias."
        ),
        ClarityTongueTwisterItem(
            26, 21, "Pandemia planetaria persistente",
            "Persiste la pandemia planetaria, propagándose por parajes públicos, planteando perplejidades para prevenir propagaciones. Profesionales pacientes persisten, proporcionando protocolos precisos, procurando parar peligros pandémicos."
        ),
        ClarityTongueTwisterItem(
            27, 22, "Cambio climático",
            "Cambian constantemente climas, desafiando ciclos climatológicos, creando crisis climáticas. Científicos concienzudos claman, cuestionando comportamientos contaminantes, construyendo conciencia ciudadana contra cambios climáticos catastróficos."
        ),
        ClarityTongueTwisterItem(
            28, 22, "Inteligencia artificial intrincada",
            "Intrincada inteligencia artificial invade, implementando innovaciones instantáneas. Investigadores insisten en investigaciones íntegras, imaginando implicaciones impredecibles. Incansables ingenieros implementan interfaces interactivas, intentando interpretar inteligencia intrínseca."
        ),
        ClarityTongueTwisterItem(
            29, 22, "Espionaje electrónico en el espacio cibernético",
            "Espías electrónicos exploran el espacio cibernético, ejecutando estrategias elusivas. Equipos especializados encriptan expedientes, evitando evidencias electrónicas. Enigmáticos expertos experimentan, empleando exquisitos enlaces, enfrentándose a espejismos electrónicos."
        ),
        ClarityTongueTwisterItem(
            30, 22, "Globalización y geopolítica",
            "Geopolítica globaliza gradualmente, generando gestiones globales. Grupos gubernamentales, guiados por generales gurús geopolíticos, generan guías para gobernantes globales."
        ),
        ClarityTongueTwisterItem(
            31, 22, "Energía renovable y reciclaje",
            "Recicladores raudos recolectan residuos reciclables, rechazando residuos no reciclables. Regiones renuevan recursos, rastreando rutas rentables. Renovables recursos reemplazan radiantes recursos no renovables."
        ),
        ClarityTongueTwisterItem(
            32, 22, "Teletrabajo tecnológico",
            "Teletrabajadores tecnológicos, utilizando tecnologías telemáticas, trabajan todo el tiempo. Trasmiten tareas telepáticas, utilizando terminales táctiles, testando técnicas teletrabajadoras."
        ),
        ClarityTongueTwisterItem(
            33, 22, "Vacunación viral voluntaria",
            "Voluntarios vacunan vastas poblaciones, venciendo variantes virales. Virólogos vigilan, verificando vacunas, validando vitalidad viral."
        ),
        ClarityTongueTwisterItem(
            34, 22, "Desinformación digital detrás del descontento",
            "Detrás de descontentos, desinformación digital desliza datos disonantes. Desarrolladores digitales despliegan desafíos, desmantelando desinformación digital."
        ),
        ClarityTongueTwisterItem(
            35, 22, "Biodiversidad y biología evolutiva",
            "Biodiversidad, base biológica, brinda beneficios biológicos. Biólogos, bajo bóvedas biodiversas, buscan balances biológicos, bregando con cambios biológicos."
        ),
        ClarityTongueTwisterItem(
            36, 22, "Arquitectura avanzada del aprendizaje automático",
            "Arquitectos avanzados aplican algoritmos asombrosos, ampliando arquitecturas de aprendizaje automático. Analistas ávidos ajustan avances, anticipando algoritmos avanzados."
        ),
        ClarityTongueTwisterItem(
            37, 22, "Criptomonedas y ciberseguridad",
            "Criptógrafos crean criptomonedas, cimentando códigos criptográficos. Ciberseguros critican, construyendo cúpulas ciberseguras, confrontando ciberataques."
        ),
        ClarityTongueTwisterItem(
            38, 22, "Exploración espacial exigente",
            "Exploradores espaciales, enfrentando escenarios espaciales, ejecutan expediciones extensas. Especialistas espaciales estudian, evaluando espacios estelares, expandiendo exploraciones espaciales."
        ),
        ClarityTongueTwisterItem(
            39, 22, "Nanotecnología nueva y nuevos materiales",
            "Nanotecnólogos, nerviosos, nucleando nuevas nociones, nutriendo nanomateriales. Navegan nuevos niveles, necesitando numerosas novedades, notando notoriedades nanotecnológicas."
        ),
        ClarityTongueTwisterItem(
            40, 22, "Intervención internacional e inmunización",
            "Inmunólogos internacionales implementan intervenciones, inyectando inmunizaciones inmediatas. Instructores intervienen, instando implementación internacional, insistiendo en inmunizar."
        ),
        ClarityTongueTwisterItem(
            41, 22, "Zilográstico zafirozanizante",
            "Zilográstico zafirozanizante, zigzaguea zumbando zarzamoras zafirinas. Zafiriza zambullendo zánganos zonambulosos, zonzeando zafiros zumbones."
        ),
        ClarityTongueTwisterItem(
            42, 22, "Quintriglífico quiblaquero",
            "Quintriglífico quiblaquero, quiescente, quirúrgico, quiebra quinientos quintales. Quirineos querubínicos quieren quietud, quemando quimeras quintaesenciales."
        ),
        ClarityTongueTwisterItem(
            43, 22, "Xilotrófico xenarcótico",
            "Xilotrófico xenarcótico, xilografía xerófagos xantófilos. Xanadúes xilográficos xenofóbicos xercean xilófagos xerocados."
        ),
        ClarityTongueTwisterItem(
            44, 22, "Umbrelífico umbrogénico",
            "Umbrelífico umbrogénico, umbrío, umbral, umbrela umbeliforme. Umbrales umbrosos, umbolíferos, umbreles umbrogénicos."
        ),
        ClarityTongueTwisterItem(
            45, 22, "Hidropéptico hipoglósico",
            "Hidropéptico hipoglósico, hidrata, hipnotiza, hidrogena hiperónimos. Hipotecas hipnagógicas."
        ),
        ClarityTongueTwisterItem(
            46, 22, "Fonética fisiopatológica",
            "Frenético fisiopatólogo, férvido frente fúngico, fervientemente formula fenómenos fisiopatológicos. Fagocita férulas frágiles, frustrando frágiles fibrinolíticos."
        ),
        ClarityTongueTwisterItem(
            47, 22, "Nefropatía nomenclatural",
            "Nefrólogo nefelibático, nefritis nefasta, negocia nefropatía. Nudillos nefelibáticos, nefrólogos nefastos, nacen nefrocalcinosis."
        ),
        ClarityTongueTwisterItem(
            48, 22, "Oncológico osteoarticular",
            "Oncólogo osteoarticular, oscila osteoblastos oncogénicos, ordena osteólisis. Ondula osteosarcomas oscuros, ostenta oncólogos oscilantes, oprimentes osteoartritis."
        ),
        ClarityTongueTwisterItem(
            49, 22, "Neurocirugía neoplasiana",
            "Neurólogo neurocirujano, neurona neoplásica, nubla neurogénesis. Nuclea neoplasias neurales, nefríticas, neuroquirúrgicas, nauseabundas."
        ),
        ClarityTongueTwisterItem(
            50, 22, "Cardiología cromosómica",
            "Cardiólogo cardíaco, cardiacamente cromosómico, convoca cromatina. Circula cardiocirugías cromosómicas, celulares, cefalocardiogramas."
        )
    )
}
