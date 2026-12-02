package com.example.model

data class HistoricalSpeech(
    val id: String,
    val title: String,
    val author: String,
    val context: String,
    val excerpt: String,
    val category: String = "Liderazgo & Historia",
    val rhetoricalTechnique: String = "Anáfora y Crescendo Emocional",
    val stageDirection: String = "Inicia con voz grave y pausada; eleva la proyección en las frases repetidas y sostén una pausa de 2 segundos antes del remate final.",
    val isFavorite: Boolean = false
)

val sampleHistoricalSpeeches = listOf(
    HistoricalSpeech(
        id = "hs1",
        title = "Tengo un sueño (I Have a Dream)",
        author = "Martin Luther King Jr.",
        context = "Pronunciado el 28 de agosto de 1963 en el Monumento a Lincoln durante la Marcha en Washington por el Trabajo y la Libertad.",
        excerpt = "Yo tengo un sueño que un día esta nación se elevará y vivirá el verdadero significado de su credo: \"Creemos que estas verdades son evidentes: que todos los hombres son creados iguales\".\n\nYo tengo un sueño que mis cuatro hijos pequeños vivirán un día en una nación donde no serán juzgados por el color de su piel sino por el contenido de su carácter. ¡Yo tengo un sueño hoy!",
        category = "Derechos & Libertad",
        rhetoricalTechnique = "Anáfora («Yo tengo un sueño») + Antítesis («color de su piel» vs. «contenido de su carácter»)",
        stageDirection = "Marca una pausa solemne tras cada «Yo tengo un sueño». En «contenido de su carácter», articula cada sílaba con firmeza y culmina con voz vibrante."
    ),
    HistoricalSpeech(
        id = "hs2",
        title = "Conectar los puntos (Discurso en Stanford)",
        author = "Steve Jobs",
        context = "Pronunciado en 2005 ante los graduados de la Universidad de Stanford. Una lección magistral de storytelling personal en tres actos.",
        excerpt = "Su tiempo es limitado, así que no lo desperdicien viviendo la vida de alguien más. No se dejen atrapar por el dogma, que es vivir con los resultados del pensamiento de otras personas. No dejen que el ruido de las opiniones de los demás ahogue su propia voz interior. Y lo más importante, tengan el coraje de seguir a su corazón y su intuición.\n\nManténganse hambrientos. Manténganse alocados.",
        category = "Innovación & Propósito",
        rhetoricalTechnique = "Tono Conversacional Íntimo + Epífora de Cierre («Manténganse...»)",
        stageDirection = "Habla con cercanía, como un mentor aconsejando a un amigo. Antes de «Manténganse hambrientos», haz una pausa de 3 segundos y sonríe."
    ),
    HistoricalSpeech(
        id = "hs3",
        title = "Lucharemos en las playas",
        author = "Winston Churchill",
        context = "Pronunciado el 4 de junio de 1940 ante la Cámara de los Comunes, infundiendo determinación inquebrantable durante la Segunda Guerra Mundial.",
        excerpt = "Llegaremos hasta el final, lucharemos en Francia, lucharemos en los mares y océanos, lucharemos con creciente confianza y creciente fuerza en el aire, defenderemos nuestra isla, cualquiera que sea el costo, lucharemos en las playas, lucharemos en las pistas de aterrizaje, lucharemos en los campos y en las calles, lucharemos en las colinas; nunca nos rendiremos.",
        category = "Liderazgo & Crisis",
        rhetoricalTechnique = "Acumulación Ascendente (Clímax) + Anáfora Marcial («lucharemos»)",
        stageDirection = "Mantén un ritmo de tambor constante. Cada «lucharemos» debe sonar un peldaño más firme que el anterior hasta un «nunca nos rendiremos» rotundo."
    ),
    HistoricalSpeech(
        id = "hs4",
        title = "Un ideal por el cual estoy dispuesto a morir",
        author = "Nelson Mandela",
        context = "Pronunciado el 20 de abril de 1964 durante el Juicio de Rivonia, defendiendo la dignidad humana frente a una posible condena a muerte.",
        excerpt = "Durante mi vida me he dedicado a esta lucha del pueblo africano. He luchado contra la dominación blanca y he luchado contra la dominación negra. He acariciado el ideal de una sociedad democrática y libre en la que todas las personas convivan en armonía y con igualdad de oportunidades. Es un ideal por el que espero vivir y que espero alcanzar. Pero si es necesario, es un ideal por el que estoy dispuesto a morir.",
        category = "Derechos & Libertad",
        rhetoricalTechnique = "Paralelismo Simétrico + Cierre de Máxima Convicción Ética",
        stageDirection = "Evita gritar: la fuerza de Mandela radica en su serenidad absoluta. Baja ligeramente el tono en la última frase y pronúnciala mirando fijo al frente."
    ),
    HistoricalSpeech(
        id = "hs5",
        title = "El hombre en la arena",
        author = "Theodore Roosevelt",
        context = "Pronunciado en La Sorbona, París, el 23 de abril de 1910. Un tributo a quienes se atreven a actuar frente a quienes solo critican desde la grada.",
        excerpt = "No es el crítico quien cuenta; ni aquel que señala cómo el hombre fuerte tropieza. El mérito pertenece al hombre que está realmente en la arena, cuyo rostro está manchado de polvo, sudor y sangre; que se esfuerza con valentía; que conoce los grandes entusiasmos y que, si fracasa, al menos fracasa atreviéndose en grande.",
        category = "Coraje & Acción",
        rhetoricalTechnique = "Contraste Dramático (Crítico pasivo vs. Protagonista en la arena)",
        stageDirection = "Usa un tono desdeñoso y rápido en la primera frase sobre el crítico; luego cambia a una voz cálida, épica y pausada al describir al hombre en la arena."
    ),
    HistoricalSpeech(
        id = "hs6",
        title = "Pregúntate qué puedes hacer por tu país",
        author = "John F. Kennedy",
        context = "Discurso inaugural como presidente de los Estados Unidos el 20 de enero de 1961, llamando a una nueva generación al servicio público.",
        excerpt = "Que salga la palabra desde este momento y lugar, a amigos y enemigos por igual, de que la antorcha ha sido pasada a una nueva generación. Así que, compatriotas: no pregunten qué puede hacer su país por ustedes; pregunten qué pueden hacer ustedes por su país.",
        category = "Liderazgo & Crisis",
        rhetoricalTechnique = "Quiasmo Retórico (Inversión cruzada de términos para impacto memorable)",
        stageDirection = "En el quiasmo final, separa claramente las dos mitades con una pausa de 1.5 segundos y enfatiza la palabra «ustedes» con gesto abierto."
    ),
    HistoricalSpeech(
        id = "hs7",
        title = "El Deber y la Bandera del Pueblo",
        author = "Eva Perón",
        context = "Fragmento de sus históricos discursos ante multitudes, ejemplo de conexión emocional intensa y cadencia dramática.",
        excerpt = "Yo no quise ni quiero nada para mí. Mi gloria es y será siempre el escudo y la bandera de mi pueblo. Y aunque deje en el camino jirones de mi vida, yo sé que ustedes recogerán mi nombre y lo llevarán como bandera a la victoria.",
        category = "Coraje & Acción",
        rhetoricalTechnique = "Pathos Emocional + Metáfora de Entrega («jirones de mi vida»)",
        stageDirection = "Proyecta desde el diafragma con alta carga emotiva, abriendo los brazos en la promesa final hacia la audiencia."
    ),
    HistoricalSpeech(
        id = "hs8",
        title = "La libertad es la atmósfera del alma",
        author = "Simón Bolívar",
        context = "Discurso de Angostura, 15 de febrero de 1819, donde traza la visión constitucional, educativa y moral de las naciones libres.",
        excerpt = "Moral y luces son los polos de una República; moral y luces son nuestras primeras necesidades. Un pueblo ignorante es un instrumento ciego de su propia destrucción; la ambición, la intriga, abusan de la credulidad y de la inexperiencia de hombres ajenos de todo conocimiento político, económico o civil.",
        category = "Derechos & Libertad",
        rhetoricalTechnique = "Sentencia Aforística («Moral y luces») + Advertencia Cívica",
        stageDirection = "Declama con porte clásico y dicción cristalina. Repite «Moral y luces» con autoridad pausada para que quede grabado en la sala."
    ),
    HistoricalSpeech(
        id = "hs9",
        title = "Un libro, un lápiz, un niño y un maestro",
        author = "Malala Yousafzai",
        context = "Pronunciado el 12 de julio de 2013 ante la Asamblea de las Naciones Unidas en defensa del derecho universal a la educación.",
        excerpt = "Tomemos nuestros libros y nuestros lápices. Son nuestras armas más poderosas. Un niño, un maestro, un libro y un lápiz pueden cambiar el mundo. La educación es la única solución. Educación primero.",
        category = "Innovación & Propósito",
        rhetoricalTechnique = "Enumeración Cuádruple Simple + Metáfora Paradójica («libros como armas»)",
        stageDirection = "Enumera «Un niño... un maestro... un libro... y un lápiz» contando con los dedos y dejando medio segundo de silencio entre cada elemento."
    ),
    HistoricalSpeech(
        id = "hs10",
        title = "El gobierno del pueblo, por el pueblo y para el pueblo",
        author = "Abraham Lincoln",
        context = "Discurso de Gettysburg, 19 de noviembre de 1863. En menos de tres minutos redefinió el sentido de la democracia moderna.",
        excerpt = "Nos corresponde a nosotros, los vivos, consagrarnos aquí a la gran tarea inconclusa que quienes aquí lucharon adelantaron tanto y tan noblemente; que resolvamos firmemente que estos muertos no habrán muerto en vano; que esta nación, bajo Dios, tendrá un nuevo nacimiento de libertad; y que el gobierno del pueblo, por el pueblo y para el pueblo, no desaparecerá de la Tierra.",
        category = "Derechos & Libertad",
        rhetoricalTechnique = "Tríada Epifórica («del pueblo, por el pueblo y para el pueblo»)",
        stageDirection = "En la tríada final, enfatiza las preposiciones («DEL pueblo, POR el pueblo y PARA el pueblo») sin apresurar el cierre."
    )
)
