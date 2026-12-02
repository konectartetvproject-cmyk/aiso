package com.example.model

data class Poem(
    val id: String,
    val title: String,
    val author: String,
    val content: String,
    val category: String = "Clásicos Universales",
    val vocalCadenceGuide: String = "Cadencia pausada • Énfasis en los finales de verso y respiración diafragmática entre estrofas.",
    val emotionTone: String = "Emoción Profunda & Matiz Intimista",
    val isFavorite: Boolean = false
)

val samplePoems = listOf(
    Poem(
        id = "p1",
        title = "Rima LIII (Volverán las oscuras golondrinas)",
        author = "Gustavo Adolfo Bécquer",
        content = """
            Volverán las oscuras golondrinas
            en tu balcón sus nidos a colgar,
            y otra vez con el ala a sus cristales
            jugando llamarán.

            Pero aquellas que el vuelo refrenaban
            tu hermosura y mi dicha a contemplar,
            aquellas que aprendieron nuestros nombres...
            ¡esas... no volverán!
        """.trimIndent(),
        category = "Lírico & Emoción",
        vocalCadenceGuide = "Inicia con tono luminoso y melódico en la primera estrofa. En «Pero aquellas...», baja media octava y haz una pausa dramática antes de «¡esas... no volverán!».",
        emotionTone = "Nostalgia & Contraste Dramático"
    ),
    Poem(
        id = "p2",
        title = "Caminante, no hay camino",
        author = "Antonio Machado",
        content = """
            Caminante, son tus huellas
            el camino y nada más;
            Caminante, no hay camino,
            se hace camino al andar.

            Al andar se hace el camino,
            y al volver la vista atrás
            se ve la senda que nunca
            se ha de volver a pisar.
        """.trimIndent(),
        category = "Filosofía & Propósito",
        vocalCadenceGuide = "Ritmo sereno y reflexivo, como quien conversa consigo mismo al caminar. Marca con convicción «se hace camino al andar».",
        emotionTone = "Sabiduría & Serenidad Estoica"
    ),
    Poem(
        id = "p3",
        title = "No te rindas (Atribuido / Inspiración Mario Benedetti)",
        author = "Tradición Poética Hispana",
        content = """
            No te rindas, aún estás a tiempo
            de alcanzar y comenzar de nuevo,
            aceptar tus sombras,
            enterrar tus miedos,
            liberar el lastre,
            retomar el vuelo.

            No te rindas que la vida es eso,
            continuar el viaje,
            perseguir tus sueños,
            destrabar el tiempo,
            correr los escombros
            y destapar el cielo.
        """.trimIndent(),
        category = "Superación & Coraje",
        vocalCadenceGuide = "Construye un crescendo progresivo verso a verso. Cada verbo en infinitivo («aceptar», «enterrar», «liberar», «retomar») debe ganar energía y proyección.",
        emotionTone = "Esperanza & Fuerza Inspiradora"
    ),
    Poem(
        id = "p4",
        title = "Invictus (Fragmento en Español)",
        author = "William Ernest Henley",
        content = """
            Más allá de la noche que me cubre,
            negra como el abismo insondable,
            doy gracias a los dioses que pudieran existir
            por mi alma inconquistable.

            No importa cuán estrecho sea el camino,
            ni cuántos castigos lleve a mi espalda:
            soy el amo de mi destino,
            soy el capitán de mi alma.
        """.trimIndent(),
        category = "Superación & Coraje",
        vocalCadenceGuide = "Voz grave de pecho y postura de columna de oro. En los dos últimos versos, haz una pausa previa de 2 segundos y declama con autoridad absoluta.",
        emotionTone = "Determinación Inquebrantable"
    ),
    Poem(
        id = "p5",
        title = "Poema 20",
        author = "Pablo Neruda",
        content = """
            Puedo escribir los versos más tristes esta noche.
            Escribir, por ejemplo: «La noche está estrellada,
            y tiritan, azules, los astros, a lo lejos».
            El viento de la noche gira en el cielo y canta.

            Puedo escribir los versos más tristes esta noche.
            Yo la quise, y a veces ella también me quiso.
        """.trimIndent(),
        category = "Lírico & Emoción",
        vocalCadenceGuide = "Usa voz confidencial, cercana al susurro proyectado. Alarga suavemente las vocales en «tiritan, azules, los astros, a lo lejos».",
        emotionTone = "Intimidad & Melancolía Poética"
    ),
    Poem(
        id = "p6",
        title = "Cultivo una rosa blanca",
        author = "José Martí",
        content = """
            Cultivo una rosa blanca
            en junio como en enero
            para el amigo sincero
            que me da su mano franca.

            Y para el cruel que me arranca
            el corazón con que vivo,
            cardo ni ortiga cultivo;
            cultivo la rosa blanca.
        """.trimIndent(),
        category = "Clásicos Universales",
        vocalCadenceGuide = "Métrica octosílaba limpia y musical. Contrasta la tensión de «el cruel que me arranca» con la paz luminosa del último verso.",
        emotionTone = "Nobleza &Grandeza Moral"
    ),
    Poem(
        id = "p7",
        title = "Si (If - Fragmento Clásico)",
        author = "Rudyard Kipling",
        content = """
            Si puedes mantener la cabeza en su sitio
            cuando todos a tu alrededor la pierden y te culpan;
            si puedes esperar y no cansarte de la espera,
            o si, siendo engañado, no pagas con engaños.

            Si puedes encontrarte con el Triunfo y el Desastre
            y tratar a esos dos impostores exactamente igual;
            tuya es la Tierra y todo lo que hay en ella,
            ¡y lo que es más: serás un Hombre, hijo mío!
        """.trimIndent(),
        category = "Filosofía & Propósito",
        vocalCadenceGuide = "Mantén equilibrio vocal en cada condicional «Si puedes...». Sube la intensidad en «Triunfo y Desastre» y cierra con calidez paternal y solemne.",
        emotionTone = "Templanza & Liderazgo Interior"
    ),
    Poem(
        id = "p8",
        title = "En Paz",
        author = "Amado Nervo",
        content = """
            Muy cerca de mi ocaso, yo te bendigo, Vida,
            porque nunca me diste ni esperanza fallida,
            ni trabajos injustos, ni pena inmerecida;

            porque veo al final de mi rudo camino
            que yo fui el arquitecto de mi propio destino;
            ¡Vida, nada me debes! ¡Vida, estamos en paz!
        """.trimIndent(),
        category = "Filosofía & Propósito",
        vocalCadenceGuide = "Articulación amplia y solemne en alejandrinos. Sonríe al pronunciar «¡Vida, nada me debes! ¡Vida, estamos en paz!».",
        emotionTone = "Gratitud & Plenitud Vital"
    ),
    Poem(
        id = "p9",
        title = "¡Piu Avanti! (No te des por vencido)",
        author = "Almafuerte (Pedro Bonifacio Palacios)",
        content = """
            No te des por vencido, ni aun vencido,
            no te sientas esclavo, ni aun esclavo;
            trémulo de pavor, piénsate bravo,
            y acomete feroz, ya malherido.

            Ten el tesón del clavo enmohecido
            que ya viejo y ruin, vuelve a ser clavo;
            no la cobarde intrepidez del pavo
            que amaina su plumaje al primer ruido.
        """.trimIndent(),
        category = "Superación & Coraje",
        vocalCadenceGuide = "Ejercicio supremo de dicción y fuerza consonántica. Marca con garra las vibrantes («trémulo», «bravo», «feroz») sin perder claridad.",
        emotionTone = "Fuerza Épica & Resiliencia"
    ),
    Poem(
        id = "p10",
        title = "Defensa de la Alegría",
        author = "Mario Benedetti",
        content = """
            Defender la alegría como una trinchera,
            defenderla del escándalo y la rutina,
            de la miseria y los miserables,
            de las ausencias transitorias
            y las definitivas.

            Defender la alegría como un principio,
            defenderla del pasmo y las pesadillas,
            de los neutrales y de los neutrones,
            de las dulces infamias
            y los graves diagnósticos.
        """.trimIndent(),
        category = "Clásicos Universales",
        vocalCadenceGuide = "Anáfora rítmica sobre «Defender la alegría». Úsalo para entrenar velocidad controlada y respiración intercostal entre versos largos.",
        emotionTone = "Convicción Vital & Claridad"
    )
)
