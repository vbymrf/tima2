package io.tima.core.words

/** Испанские надписи группы [WindowWords] — `SpanishWords.windows`. */
internal object SpanishWindowWords : WindowWords {

    override val call = WindowName(
        full = "Llamada",
        short = "Llamada",
        about = "hay una llamada en curso",
    )
    override val phone = WindowName(
        full = "Teléfono",
        short = "Teléfono",
        about = "chats, contactos, llamadas",
    )
    override val social = WindowName(
        full = "Red social",
        short = "Social",
        about = "común, amigos, catálogo",
    )
    override val media = WindowName(
        full = "Multimedia",
        short = "Media",
        about = "novedades y diapositivas",
    )
    override val activity = WindowName(
        full = "Conversación",
        short = "Charla",
        about = "historias, respuestas, reacciones",
    )
    override val page = WindowName(
        full = "Página personal",
        short = "Página",
        about = "perfil, colecciones, roles",
    )
    override val bench = WindowName(
        full = "Banco de llamadas",
        short = "Banco",
        about = "ajustes y números medidos",
    )

    override fun youAreHere(about: String) = "$about · está aquí"
    override val navTipTitle = "Barra de navegación"
    override val navTipText = "Abajo están las ventanas de la aplicación. El número en un icono indica cuántas notificaciones nuevas hay en la ventana."
    override val navTipHow = "Puede ocultar o mover la barra en los ajustes."
    override val navTipOk = "Entendido"
    override val navTipSettings = "Ajustes"
    override val mainSample = "Vista previa"
    override val mainLayout = "Disposición"
    override val mainHeaderFixed = "Encabezado — siempre arriba"
    override val areaTabs = "Pestañas"
    override val areaSections = "Secciones"
    override val areaContent = "— lista —"
    override val areaNav = "Barra de navegación"
    override val navShown = "visible — sin avisos en el encabezado"
    override val navHidden = "oculta — avisos de Teléfono y Social en el encabezado"
    override val transitionsTitle = "Transiciones — adónde lleva entrar en una ventana"
    override val arrivePanel = "Barra de navegación"
    override val arriveSwitcher = "Cambio de ventanas (encabezado)"
    override val arriveSwipe = "Deslizar"
    override val arriveRail = "Riel de ventanas"
    override val arrivePoint = "Donde estaba"
    override val arriveStart = "Desde el inicio"
    override val transitionsAbout = "Donde estaba — la pestaña y el chat abierto en esa ventana. Desde el inicio — la primera pestaña, nada abierto."
    override fun cameFrom(window: String) = "Viene de la ventana «$window»"
    override fun cameFromTab(window: String, tab: String) =
        "Viene de la ventana «$window», pestaña «$tab»"
}
