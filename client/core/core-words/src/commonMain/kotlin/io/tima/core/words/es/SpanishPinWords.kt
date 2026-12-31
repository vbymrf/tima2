package io.tima.core.words

object SpanishPinWords : PinWords {
    override val groupEntry = "Acceso"
    override val groupThisDevice = "Este dispositivo"
    override val groupDevices = "Dispositivos"
    override val groupHistory = "Historial"
    override val groupAccount = "Cuenta"

    override val title = "Código PIN"
    override val about = "4 cifras para entrar en esta cuenta en este dispositivo"
    override val on = "activado"
    override val off = "desactivado"
    override val offChoice = "Desactivado"
    override val offChoiceAbout = "entrar sin PIN"
    override val enable = "Activar"
    override val enableAbout = "4 cifras al abrir, tras 5 minutos en segundo plano y al pasar a esta cuenta"
    override val change = "Cambiar el PIN"
    override val changeAbout = "hace falta el PIN actual o la frase secreta"
    override val remove = "Quitar el PIN"
    override val removeAbout = "hace falta el PIN actual o la frase secreta"
    override val forgot = "¿Olvidó el PIN?"
    override val forgotAbout = "cambiarlo o quitarlo con la frase secreta; hace falta conexión"

    override val create = "Elija un PIN de 4 cifras"
    override val createNote = "Se guarda solo en este dispositivo"
    override val repeat = "Repita el PIN"
    override val mismatch = "No coincide, elija otro"
    override val enter = "Introduzca el PIN"
    override val enterCurrent = "Introduzca el PIN actual"
    override fun ofAccount(name: String) = "PIN de la cuenta «$name»"
    override val temporary = "cuenta temporal"
    override fun wrong(leftBeforePause: Int) =
        if (leftBeforePause <= 0) "PIN incorrecto." else "PIN incorrecto. $leftBeforePause más y habrá una pausa."
    override fun paused(seconds: Long) = "Demasiados errores. Próximo intento en ${clock(seconds)}."
    override val phraseOnlyTitle = "Solo la frase secreta"
    override val phraseOnlyAbout =
        "El PIN se introdujo mal 10 veces. Solo se puede entrar con la frase secreta de esta cuenta; después elija un PIN nuevo o quítelo. La frase necesita conexión con el servidor."
    override val phraseEnter = "Entrar con la frase"

    override val forgotTitle = "Olvidó el PIN"
    override val forgotOwn = "Introduzca la frase secreta de esta cuenta. Después podrá elegir un PIN nuevo o quitarlo."
    override val forgotTemporary =
        "Introduzca la frase secreta de esta cuenta o la del propietario que la creó. Después podrá elegir un PIN nuevo o quitarlo."
    override val noSms = "Un código por SMS no restablece el PIN: llegaría a este mismo teléfono."
    override val checkPhrase = "Comprobar la frase"
    override val phraseOk = "La frase es correcta"
    override val phraseOkAbout = "Elija un PIN nuevo o quítelo del todo."
    override val setNew = "Elegir un PIN nuevo"
    override val offline = "Sin conexión con el servidor"
    override val offlineAbout =
        "No se puede comprobar la frase: hace falta conexión. El PIN sigue igual. Si conoce el PIN, puede cambiarlo o quitarlo también sin conexión."
    override val wrongPhrase = "La frase no es la correcta, revise lo que anotó"
    override val turnedOn = "PIN activado"
    override val turnedOff = "PIN quitado"
    override val changed = "PIN cambiado"
    override val erase = "Borrar"
    override val otherAccount = "Otra cuenta"
    override val cancel = "Cancelar"

    override val signOutAsk = "¿Salir de la cuenta?"
    override val reregAsk = "¿Volver a registrar la cuenta?"
    override val reregAskText =
        "Se quitarán las certificaciones de todos sus dispositivos y sus contactos verán el cambio de clave. Hágalo solo si alguien más tiene acceso a la cuenta."
    override val banAsk = "¿Prohibirlo para siempre?"
    override val banAskText =
        "No se podrá levantar. Sin la frase secreta no habrá forma de entrar en la cuenta, ni siquiera con la SIM de este número. Si pierde la frase, la cuenta no se recupera."
    override val phoneAsk = "¿Solicitar el cambio de número?"
    override val phoneAskText =
        "Hacen falta la frase secreta y un código al número anterior. En 3 meses confirme la solicitud con la frase y un código al número nuevo; si no, caduca."
    override val next = "Siguiente"

    override val copyOn = "creada"
    override val copyOff = "sin crear"

    override val signOutShort = "la cuenta queda apartada, los chats y las claves se quedan aquí"
    override val copyTitle = "Copia de los chats"
    override val copyShort = "un teléfono nuevo con la frase recupera el historial solo"
    override val phoneShort = "un teléfono o una SIM nuevos"
    override val reregShort = "una clave de identidad nueva, si alguien más tiene acceso a la cuenta"
    override val banShort = "para siempre: sin la frase secreta no se entra en la cuenta"

    override val helpDoes = "Qué hace"
    override val helpResult = "Qué se obtiene"
    override val helpOk = "Entendido"
    override fun help(topic: HelpTopic): HelpText = when (topic) {
        HelpTopic.SignOut -> HelpText(
            "Salir de la cuenta",
            "Aparta la cuenta en este dispositivo.",
            "Los chats y las claves se quedan aquí. Se vuelve desde la pantalla de acceso.",
        )
        HelpTopic.Pin -> HelpText(
            "Código PIN",
            "Cierra esta cuenta en este dispositivo con cuatro cifras. El PIN se guarda solo aquí y nunca va al servidor.",
            "La aplicación lo pide al abrir, tras 5 minutos en segundo plano y al pasar a esta cuenta. Si lo olvida, solo la frase secreta permite cambiarlo o quitarlo, y hace falta conexión.",
        )
        HelpTopic.ThisDevice -> HelpText(
            "Este dispositivo",
            "Muestra si el dispositivo está certificado con la clave de identidad de su frase.",
            "A un dispositivo certificado sus contactos le escriben y aceptan sus firmas. A uno sin certificar, no.",
        )
        HelpTopic.ConfirmWithPhrase -> HelpText(
            "Confirmar con la frase",
            "Certifica este dispositivo con la frase secreta.",
            "Sus contactos empezarán a escribirle también. Un teléfono necesita la frase una vez: después certifica él mismo sus dispositivos nuevos.",
        )
        HelpTopic.CertifyCode -> HelpText(
            "Mostrar el código de certificación",
            "Muestra un código que escanea su teléfono certificado.",
            "El dispositivo queda certificado sin escribir la frase en él.",
        )
        HelpTopic.Devices -> HelpText(
            "Dispositivos",
            "Todos los dispositivos de la cuenta y si cada uno está certificado.",
            "Uno sin certificar se puede certificar; uno ajeno, desconectar.",
        )
        HelpTopic.Disconnect -> HelpText(
            "Desconectar",
            "El servidor deja de reconocer el dispositivo.",
            "Ya no recibe mensajes. Si pudo llevarse la clave de la copia, cámbiela en Historial.",
        )
        HelpTopic.Scan -> HelpText(
            "Escanear un código",
            "Conecta un dispositivo nuevo o certifica un ordenador por el código de su pantalla.",
            "El dispositivo entra en la cuenta y recibe el historial desde este teléfono.",
        )
        HelpTopic.Copy -> HelpText(
            "Copia de los chats",
            "Guarda las claves de sus chats cifradas en el servidor.",
            "Un teléfono nuevo con la frase secreta recupera el historial solo. El servidor no puede leer la copia.",
        )
        HelpTopic.RotateCopy -> HelpText(
            "Cambiar la clave de la copia",
            "Pasa la copia a una clave nueva.",
            "Un dispositivo desconectado ya no podrá abrir la copia.",
        )
        HelpTopic.KeyRequest -> HelpText(
            "Clave de la copia de contactos",
            "Pide la clave de la copia de contactos a sus dispositivos en línea.",
            "Los contactos y nombres del teléfono aparecen en este dispositivo.",
        )
        HelpTopic.PhoneChange -> HelpText(
            "Cambio de número",
            "Solicitud de número nuevo: la frase y un código al número anterior.",
            "En 3 meses confírmela con la frase y un código al número nuevo: el número de la cuenta cambiará.",
        )
        HelpTopic.Rereg -> HelpText(
            "Nuevo registro",
            "Crea una clave de identidad nueva con una frase secreta nueva, por si alguien más tiene acceso a la cuenta. Hacen falta la frase anterior y un código por SMS.",
            "Se quitarán las certificaciones de todos sus dispositivos. Sus contactos verán que la clave cambió. Después se abre la ventana de confirmación: si no confirma, la clave nueva se borra.",
        )
        HelpTopic.Ban -> HelpText(
            "Prohibir «Empezar de cero sin la frase»",
            "Prohíbe entrar en la cuenta sin la frase secreta, incluso con la SIM de este número.",
            "Para siempre, no se puede levantar. Si pierde la frase, la cuenta no se recupera.",
        )
        HelpTopic.Disputes -> HelpText(
            "Solicitudes en disputa",
            "Muestran un nuevo registro o un cambio de número en curso y las fechas de la ventana.",
            "Confirmar o cancelar, dentro de la solicitud; si no se confirma a tiempo, caduca.",
        )
    }
}
