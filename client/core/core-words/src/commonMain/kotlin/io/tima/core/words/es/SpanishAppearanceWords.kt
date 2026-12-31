package io.tima.core.words

/** Испанские надписи группы [AppearanceWords] — `SpanishWords.appearance`. */
internal object SpanishAppearanceWords : AppearanceWords {
    override val themeLight = "Claro"
    override val themeDark = "Oscuro"
    override val themeCustom = "Personalizado"
    override val themeOlive = "Oliva"
    override val themeEmerald = "Esmeralda"

    override val slotNavigation = ColorSlotWords(
        name = "Navegación y acción",
        about = "logotipo, ventana actual, «atrás», «enviar»",
    )
    override val slotActivity = ColorSlotWords(
        name = "Actividad",
        about = "contador de no leídos",
    )
    override val slotConfirmed = ColorSlotWords(
        name = "Confirmado",
        about = "entregado, leído, la marca E2E",
    )
    override val slotSurface = ColorSlotWords(
        name = "Fondo del contenido",
        about = "novedades y chat",
    )
    override val slotFunctional = ColorSlotWords(
        name = "Fondo de los paneles",
        about = "cabecera, pestañas, línea de entrada",
    )
    override val slotText = ColorSlotWords(
        name = "Texto",
        about = "principal",
    )
    override val slotText2 = ColorSlotWords(
        name = "Texto más suave",
        about = "leyendas, hora",
    )
    override val slotText3 = ColorSlotWords(
        name = "Texto aún más suave",
        about = "tercer nivel",
    )
    override val slotMy = ColorSlotWords(
        name = "Mis mensajes",
        about = "",
    )
    override val slotAuthor = ColorSlotWords(
        name = "Mensajes de otros",
        about = "",
    )
    override val slotBorder = ColorSlotWords(
        name = "Borde del mensaje",
        about = "",
    )
    override val slotLine = ColorSlotWords(
        name = "Línea de la lista",
        about = "entre entradas",
    )
    override val slotOnAccent = ColorSlotWords(
        name = "Texto sobre verde",
        about = "en botones, pestañas y la placa de la cabecera",
    )
    override val slotOnAmber = ColorSlotWords(
        name = "Texto sobre ámbar",
        about = "en el contador de no leídos",
    )
    override val slotInPlate = ColorSlotWords(
        name = "Dentro de la placa",
        about = "logotipo y botones sobre verde claro",
    )
    override val slotSoftAccent = ColorSlotWords(
        name = "Fondo suave",
        about = "pestaña no elegida, campo de entrada",
    )
    override val slotQuiet = ColorSlotWords(
        name = "Fondo neutro",
        about = "subpestaña no elegida, cápsula del selector",
    )
    override val slotAlarm = ColorSlotWords(
        name = "Rojo",
        about = "«Terminar», «Cerrar», llamada rechazada, bloqueados, errores",
    )
    override val slotLink = ColorSlotWords(
        name = "Enlaces",
        about = "enlaces en los mensajes y la burbuja «Ir», si el mensaje no fija un color",
    )

    override val colorEmpty = "Vacío. Escriba un color: seis caracteres u ocho"
    override fun colorNotHex(listed: String) =
        "Caracteres no hexadecimales: $listed. Se admiten 0–9 y A–F"
    override fun colorWrongLength(length: Int) =
        "Hay $length caracteres y hacen falta 6 (color) u 8 (con opacidad)"

    override val qrTooLong = "No se puede mostrar el código"
    override val qrTooLongAbout = "Es demasiado largo para un QR"
    override val theme = "Tema"
    override val themeKind = "Tipo del tema propio"
    override val themeKindAbout = "define los colores de las franjas de autor en grupos"
    override val authorStrips = "Franjas de autor en color"
    override val authorStripsAbout = "cada miembro tiene la suya; apagado — color del contorno para todos"
    override val colors = "Colores"
    override val palette = "Paleta"
    override val projectColors = "Colores del proyecto"
    override val customOnly =
        "Sus colores se muestran cuando está elegido «Personalizado». " +
            "Los cambios se conservan aunque vuelva al tema claro u oscuro."
    override val alphaHint =
        "Los dos primeros caracteres son la opacidad: FF opaco, 00 invisible"
    override val apply = "Aplicar"
    override val takeFromLight = "Tomar del claro"
    override val backToLight = "Restaurar el claro"
    override val backToDark = "Restaurar el oscuro"
    override val merged = "Así no se puede salir de aquí"

    override val placePlate = "el nombre de la ventana en la cabecera y la flecha «atrás»"
    override val placeContent = "el cambio de ventana y la lista de ajustes"

    override val fontAndSize = "Fuentes y tamaños"
    override val fontChoice = "Fuente"
    override val fontRoboto = "Roboto"
    override val fontOpenSans = "Open Sans"
    override val fontSystem = "Del sistema"

    override val sizes = "Tamaño del texto"
    override val sizeMessages = "Mensajes"
    override val sizeTabs = "Pestañas de ventana"
    override val sizeMenu = "Menú y ajustes"
    override val sizeHeaders = "Cabeceras"
    override val sizeLists = "Listas: chats, contactos, catálogos"
    override val sizeSample = "Cómo se verá"
    override val sizeSampleAbout = "La muestra cambia junto con los ajustes"
    override fun points(value: Int) = value.toString()

    override val savedLooks = "Apariencias guardadas"
    override val savedNone = "Elija los colores y guarde — la apariencia aparecerá aquí"
    override val saveName = "Nombre"
    override val saveLook = "Guardar"
    override val forgetLook = "Quitar"
    override fun saveWillReplace(name: String) = "«" + name + "» se sobrescribirá"

    override fun mergedAbout(front: String, back: String, ratio: String, where: String) =
        "«$front» y «$back» se han fundido: $ratio : 1. Con ellos se dibuja $where — " +
            "sin ellos ya no se llega a la apariencia, así que «atrás» espera."
}
