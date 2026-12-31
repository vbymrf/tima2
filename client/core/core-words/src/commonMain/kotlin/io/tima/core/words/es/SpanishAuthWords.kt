package io.tima.core.words

/** Испанские надписи группы [AuthWords] — `SpanishWords.auth`. */
internal object SpanishAuthWords : AuthWords {
    override fun build(version: String) = "compilación $version"

    override val welcome = "Bienvenido"
    override val enterPhone = "Escriba su número de teléfono — le enviaremos un código"
    override val sending = "Enviando…"
    override val getCode = "Recibir el código"
    override val alreadyHaveAccount =
        "¿Ya tiene cuenta en el teléfono? Este dispositivo puede conectarse a ella — " +
            "confirme el código en el teléfono."
    override val connectToAccount = "Conectar a una cuenta"
    override val confirmation = "Confirmación"
    override fun codeSentTo(phone: String) = "El código se envió a $phone"
    override fun standSentCode(code: String) = "El servidor de pruebas devolvió el código: $code"
    override val checking = "Comprobando…"
    override val confirm = "Confirmar"
    override val changeNumber = "Cambiar el número"

    override val connectingDevice = "Conexión de un dispositivo"
    override val connectingDeviceAbout =
        "Abra la cámara en el teléfono donde ya ha entrado y apúntela a este código. " +
            "El teléfono pedirá confirmación — el código dura cinco minutos."
    override val askingCode = "Pidiendo el código al servidor…"
    override val oldChatsWontMove =
        "Sus chats anteriores no pasarán a este dispositivo: las claves de los mensajes " +
            "viejos se envolvieron para otros dispositivos. Los mensajes nuevos llegarán a ambos."
    override val newCode = "Código nuevo"

    override val secretPhrase = "Frase de recuperación"
    override val secretPhraseAbout =
        "Doce palabras son la única forma de volver a la cuenta si pierde el teléfono. " +
            "Anótelas en orden y guárdelas aparte del teléfono."
    override val wroteDown = "Anotadas"
    override val phraseHint = "palabra palabra palabra…"
    override val phraseEntry = "Entrar con la frase"
    override fun accountExistsFor(phone: String) =
        "El número $phone ya tiene cuenta. Escriba su frase de recuperación — " +
            "doce palabras separadas por espacios."
    override val enter = "Entrar"
    override val otherNumber = "Otro número"
    override val noPhrase =
        "¿No tiene la frase? Puede empezar de cero: los chats anteriores no volverán, y " +
            "sus contactos verán un aviso de que la clave de identidad ha cambiado."
    override val startAnew = "Empezar de cero"

    override val virtualAccount = "Cuenta virtual"
    override val newNickname = "Apodo de la cuenta nueva"
    override val newNicknameAbout =
        "Es un usuario aparte: sus propios chats, sus propias claves, su propia frase de " +
            "recuperación. No tiene teléfono — solo se encuentra por el apodo, y por eso " +
            "el apodo es obligatorio."
    override val further = "Siguiente"
    override val fiveAtMost =
        "No más de cinco cuentas virtuales por número. Un apodo ocupado no se libera nunca."
    override val linkNotHiddenFromUs =
        "Sus contactos no verán el vínculo con su cuenta principal. De nosotros no está " +
            "oculto: el vínculo se guarda en el servidor."
    override val yourSecretPhrase = "Su frase de recuperación"
    override val yourSecretPhraseAbout =
        "La cuenta nueva se crea con su firma: no tiene teléfono y no le llegará ningún " +
            "código. Escriba las doce palabras de su cuenta principal, separadas por espacios."
    override val creating = "Creando…"
    override fun createAccount(nickname: String) = "Crear la cuenta «$nickname»"
    override val wordsGoNowhere =
        "Las palabras no se envían a ninguna parte: de ellas se calcula una firma, y ahí se olvidan."
    override fun phraseOf(nickname: String) = "Frase de recuperación de «$nickname»"
    override val virtualPhraseSaved =
        "La cuenta está creada. Estas doce palabras son la única forma de volver a ella. " +
            "Anótelas en orden: no habrá con qué mostrarlas una segunda vez."
    override val virtualEntryFromYourNumber =
        "Solo podrá volver a entrar en esta cuenta desde su propio número: ella no tiene " +
            "teléfono, y el código le llega a usted."

    override val giveAccount = "Ceder la cuenta"
    override val takeAccount = "Recibir una cuenta"
    override val whatHappens = "Qué ocurrirá"
    override val transferTakesAll =
        "La cuenta se va entera: chats, grupos, canales, roles y propiedad. Sus " +
            "dispositivos quedarán desconectados de ella y no podrá volver a entrar — " +
            "el código de entrada le llega al dueño, y el dueño será otra persona."
    override val transferCutsFuture =
        "Ceder corta el futuro, no el pasado: todo lo que ya ha leído sigue en su " +
            "teléfono, y la cesión no lo borra."
    override val othersWontNotice =
        "Sus contactos no notarán nada: la cuenta no tiene teléfono, y desde el principio " +
            "hablan con un apodo, no con un número."
    override val preparingCode = "Preparando el código…"
    override val issueTransferCode = "Emitir el código de cesión"
    override val transferCode = "Código de cesión"
    override fun codeLives(minutes: Int) =
        "Muéstreselo a quien recibe la cuenta: apuntará la cámara. El código dura " +
            "$minutes minutos y sirve una sola vez."
    override val phraseSeparately =
        "La frase de la cuenta envíela POR SEPARADO y por otra vía — no en el mismo " +
            "mensaje que el código. Juntos son la cuenta: quien intercepte una sola " +
            "conversación se lleva ambos."
    override val wrongPhraseCosts =
        "Una frase incorrecta gasta un intento: tras el tercero el código se quema y hay " +
            "que emitir uno nuevo."
    override val transferCancelled = "La cesión está cancelada — el código ya no sirve"
    override val cancelTransfer = "Cancelar la cesión"
    override val takeAccountAbout =
        "Hacen falta dos cosas, y ambas de quien cede: el código y la frase de " +
            "recuperación de la cuenta. El código solo no basta — sin la frase no abre nada."
    override val accountPhrase = "Frase de recuperación de la cuenta"
    override val bringCodeHint = "apunte la cámara o pegue el código"
    override val entryFromYourNumber =
        "A partir de ahora entrará en esta cuenta desde su propio número: ella no tiene " +
            "teléfono, y el código le llega a usted."
    override val accountYours = "La cuenta es suya"
    override val accountYoursAbout =
        "Los dispositivos del dueño anterior están desconectados y la entrada es ahora " +
            "suya. Cambie la frase: la anterior la conoce quien se la dio."
    override val rotateGroupKeys =
        "Hay que cambiar la clave en los grupos de esta cuenta: hasta entonces el dueño " +
            "anterior seguirá leyendo lo nuevo. Abra los miembros del grupo y cambie la clave."
    override val enterAccount = "Entrar en la cuenta"

    override val deviceConnected = "Dispositivo conectado"
    override val deviceConnectedAbout =
        "Los mensajes nuevos llegarán también a él. Sus chats anteriores no pasarán allí: " +
            "las claves de los mensajes viejos se envolvieron para otros dispositivos."
    override val notConnectionCode = "Este no es un código de conexión"
    override val notConnectionCodeAbout =
        "Se ha escaneado otro código. Abra «Conectar a una cuenta» en el ordenador y " +
            "apunte la cámara al código de allí."
    override val confirmConnection = "¿Confirmar la conexión?"
    override fun deviceNamed(name: String) = "Dispositivo: $name"
    override val deviceUnnamed = "El dispositivo no dijo su nombre"
    override val connectedDeviceCan =
        "Un dispositivo conectado podrá leer los mensajes nuevos de esta cuenta y " +
            "escribir en su nombre. Puede desconectarlo en la lista de dispositivos."
    override val connecting = "Conectando…"
    override val trust = "Confiar"
    override val reject = "Rechazar"

    override val watching = "Mirando…"
    override val listNotCame = "La lista no llegó"
    override val noDevices = "No hay dispositivos"
    override val reasonAbove = "El motivo está arriba. No significa que no haya dispositivos"
    override val emptyListIsOurs =
        "El servidor nunca devuelve una lista vacía — así que esto es cosa de este lado"
    override val nameless = "Sin nombre"
    override val thisDevice = "este dispositivo"
    override val disconnect = "Desconectar"
    override val disconnectDevice = "¿Desconectar el dispositivo?"
    override val disconnectAbout =
        "Dejará de recibir mensajes y perderá el acceso a la cuenta. No se puede " +
            "recuperar — habrá que conectarlo de nuevo desde cero."
    override val keep = "Dejarlo"
    override val signOut = "Cerrar sesión en este dispositivo"
    override val keyMissingTitle = "La clave de la copia de contactos no ha llegado"
    override val keyMissingAbout =
        "Sin ella, los contactos y secciones de tus otros dispositivos no llegarán aquí. Cualquiera de " +
            "tus dispositivos conectados enviará la clave: firma la solicitud con tu frase secreta."
    override val requestKey = "Solicitar la clave"
    override val requestKeySend = "Enviar la solicitud"
    override val requestKeySending = "Enviando…"
    override fun requestKeyAsked(devices: Int) =
        "Solicitud enviada; esperando a tus dispositivos conectados: $devices. Hasta tres minutos."
    override val requestKeyNoHelpers =
        "Nadie puede responder: ninguno de tus otros dispositivos está conectado. Abre la app en el teléfono y vuelve a intentarlo."
    override val requestKeyGot = "Clave recibida: los contactos están llegando."
    override val requestKeyNoAnswer = "La clave no llegó en tres minutos. Abre la app en el teléfono y vuelve a intentarlo."
    override fun requestKeyFailed(reason: String) =
        if (ServerRefusals.isCode(reason)) "La solicitud no se envió. " + SpanishTroubleWords.reason(reason) else "La solicitud no se envió: $reason"
    override val scanCode = "Escanear código"
    override val scanCodeAbout = "Conectar un ordenador o teléfono: el código está en su pantalla"
    override val scanTitle = "Código de conexión"
    override val scanHint = "Apunta la cámara al código de la pantalla del nuevo dispositivo"
    override val scanNotOurs = "Este no es un código de conexión de TIMA"
    override val scanNoCamera = "Sin acceso a la cámara: permítelo en los ajustes del teléfono"
    override val scanClose = "Cerrar"
    override val signOutAbout = "La cuenta quedará apartada: los chats y las claves siguen en el dispositivo. Vuelve con «Recuperar la cuenta anterior» en la pantalla de acceso"
    override val signOutLast = "Es el último dispositivo de la cuenta. También puedes volver a entrar con tu número y la frase secreta"
    override val signOutYes = "Cerrar sesión"
    override val revokedTitle = "Este dispositivo fue desconectado de la cuenta"
    override val revokedAbout = "El servidor ya no reconoce este dispositivo. Vuelve a entrar: con un código QR desde un teléfono con sesión iniciada o con tu número"
    override val signInAgain = "Volver a entrar"
    override fun identityGone(date: String) =
        "La identidad de esta cuenta fue eliminada" + (if (date.isNotBlank()) " $date" else "") +
            ". No se puede restaurar; puede volver a entrar con su número como una identidad nueva"
    override val signInByPhone = "Volver a entrar por número"
    override val readChats = "Leer los chats"
    override val readOnlyNote = "Solo lectura — acceso perdido"
    override val forgetHere = "Quitar de este teléfono"
    override val forgetHereAsk = "¿Quitar la cuenta de este teléfono? Se borrarán sus chats y claves en el teléfono"
    override val lostShort = "acceso perdido"
    override val otherAccount = "Otra cuenta"
    override val returnTitle = "Recuperar la cuenta anterior"
    override fun returnTo(name: String) = "Recuperar: $name"
    override val listTimedOut = "La lista no llegó en 20 segundos"
    override val retryList = "Reintentar"

    override fun badPhone(reason: String) = "Número incorrecto: $reason"
    override val wrongCode = "El código es incorrecto o ha caducado"
    override val codeExpired = "El código ha caducado — pida uno nuevo"
    override val timeIsUp = "Se acabó el tiempo — pida el código otra vez"
    override val wrongPhrase = "La frase no es la correcta — revise lo que anotó"
    override val identityRefused = "El servidor rechazó el cambio de clave de identidad"
    override val identityClosed =
        "Esta es la frase de tu clave de identidad anterior: alguien empezó de cero con este número. " +
            "Puedes recuperarla cancelando la nueva clave de identidad desde tu dispositivo anterior o volviendo a registrarte."
    override val codeTermOver = "El plazo del código ha terminado — pida uno nuevo"
    override val notYourVirtual = "Esa no es su cuenta virtual"
    override val cancelDidNotReach =
        "La cancelación no llegó al servidor. El código sigue activo — inténtelo otra vez"
    override val notTransferCode = "Este no es un código de cesión — compruebe que lo pegó entero"
    override val needAccountPhrase =
        "Hace falta la frase de la cuenta que se cede — la da quien la cede"
    override val phraseDoesNotFit =
        "La frase no coincide. Quedan menos intentos — tras el tercero habrá que emitir " +
            "el código de nuevo"
    override val threeTriesBurned = "Tres intentos fallidos — el código se quemó. Pida uno nuevo"
    override val codeNotValid =
        "El código no sirve: ya se usó, se canceló o tiene más de media hora"
    override val phraseNotMain =
        "La frase no coincide. Es la frase de su cuenta principal — doce palabras " +
            "separadas por espacios"
    override val nicknameTaken = "Ese apodo ya está ocupado — piense otro"
    override val nicknameRules = "Apodo — de 10 a 20 caracteres: letras latinas, cifras, guion bajo"
    override val nicknameRulesShort = "10…20 caracteres: letras latinas, cifras, guion bajo"
    override val fiveIsLimit = "No se admiten más de cinco cuentas virtuales por número"
    override val virtualHasNoVirtuals = "Una cuenta virtual no crea cuentas virtuales"
    override val nicknameFree = "Libre"
    override val nicknameBusy = "Ocupado"
    override val onlyPhoneConfirms =
        "Solo un teléfono puede confirmar la conexión — en el ordenador no funciona"
    override val phoneUnproven =
        "Primero confirme este teléfono con su frase secreta: Ajustes → Dispositivos → Confirmar con la frase"
    override val deviceCertified = "verificado"
    override val deviceUncertified = "sin verificar"
    override val confirmWithPhrase = "Confirmar con la frase"
    override val confirmWithPhraseAbout = "Este dispositivo aún no está verificado. Introduzca su frase secreta para que los contactos sepan que es suyo. En un teléfono la frase se pide una vez: después verifica él mismo sus dispositivos nuevos."
    override val confirmWithPhraseSend = "Confirmar"
    override val certifyDevice = "Verificar"
    override val trustDone = "Listo: el dispositivo está verificado"
    override val trustNoKey = "Primero confirme este teléfono con su frase"
    override fun trustFailed(reason: String) =
        if (ServerRefusals.isCode(reason)) SpanishTroubleWords.reason(reason) else "No funcionó: $reason"
    override val uncertifiedTitle = "Este dispositivo no está certificado"
    override val uncertifiedText =
        "Sus contactos no pueden leer los mensajes que envía desde él, y los suyos no llegan aquí. " +
            "Introduzca la frase secreta — una sola vez: las actualizaciones no volverán a pedirla. " +
            "Un ordenador también se puede certificar desde el teléfono: «Mostrar código de verificación» y escanéelo con el teléfono."
    override val uncertifiedConfirm = "Confirmar con la frase"
    override fun phraseCount(got: Int, need: Int) =
        "Palabras introducidas: $got, pero la frase tiene $need. Compruebe que no se hayan unido dos palabras ni falte ninguna."
    override fun phraseUnknown(list: String) =
        "Estas palabras no están en la lista de frases: $list. Revise la ortografía: solo letras latinas."
    override val phraseChecksum =
        "Todas las palabras son de la lista, pero la frase no cuadra. Revise el orden y cada palabra: una letra cambia la palabra."
    override val phraseOtherIdentity =
        "La frase es real, pero no de esta cuenta. Quizá una errata convirtió una palabra en otra de la lista; " +
            "compárela letra por letra con su nota. Si el número empezó de cero, la frase anterior no sirve."
    override fun returnSince(date: String) = "desde $date"
    override val returnChecking = "Comprobando la cuenta…"
    override val returnGone = "Esta cuenta ya no está en el servidor: el dispositivo se desconectó o la cuenta se eliminó."
    override val forgetAccount = "Olvidar"
    override val replacedTitle = "Alguien empezó de nuevo con su número"
    override val replacedAbout = "En otro dispositivo se creó una clave de identidad nueva de su cuenta: pasa cuando se pierden el teléfono y la frase o se reemite la SIM. Los contactos ahora le escriben a ella, no a usted. Si no fue usted, cancélela: necesitará su frase secreta."
    override val replacedCancel = "Cancelar la clave de identidad nueva"
    override val replacedCancelSend = "Cancelar"
    override val replacedItsMe = "Fui yo"
    override val replacedCancelled = "La clave de identidad nueva está cancelada: sus dispositivos se desconectaron, usted vuelve a ser el principal"
    override val banTitle = "Prohibir «Empezar de cero sin la frase»"
    override val banAbout =
        "Después nadie podrá entrar en la cuenta sin la frase secreta, ni siquiera con la SIM de este número. " +
            "La prohibición es para siempre: no se puede quitar."
    override val banSendCode = "Recibir código"
    override val banCodeHint = "Código del SMS"
    override val banConfirm = "Prohibir para siempre"
    override val bannedTitle = "«Empezar de cero» está prohibido"
    override val copyRotateTitle = "Cambiar la clave de la copia"
    override val copyRotateAbout =
        "Desconectaste un dispositivo: pudo llevarse la clave de la copia de tus mensajes. Escribe tu frase secreta: " +
            "la copia pasará a una clave nueva y el dispositivo desconectado ya no podrá abrirla."
    override val copyRotateSend = "Cambiar clave"
    override val copyRotated = "La copia pasó a una clave nueva"
    override val copyStartTitle = "Crear la copia de los mensajes"
    override val copyStartAbout =
        "La copia de claves guarda tus mensajes cifrados en el servidor: un teléfono nuevo con la frase secreta los recupera solo. " +
            "Escribe la frase una vez; después la copia se completa sola."
    override val copyStartSend = "Crear copia"
    override val copyStarted = "La copia de los mensajes está creada"
    override val reregTitle = "Re-registro"
    override val reregAbout =
        "Si alguien más tiene acceso a la cuenta: la frase anterior y un código SMS crean una clave de identidad nueva con una frase nueva. " +
            "Las certificaciones anteriores se retiran y luego se abre una ventana de confirmación."
    override val reregStart = "Re-registrar"
    override val reregEntryTitle = "Re-registro de la cuenta"
    override val reregEntryAbout = "Confirma el número de la cuenta con el código SMS: se creará una clave de identidad nueva con una frase secreta nueva."
    override val reregPhraseAbout =
        "La cuenta se re-registró a una clave de identidad nueva. Las certificaciones anteriores se retiraron: solo funcionan los teléfonos con la frase secreta. " +
            "En la ventana de confirmación —sus fechas están en «Frase secreta y dispositivos»— confirma el re-registro: la frase anterior, " +
            "la frase nueva y un código SMS. Sin confirmación la clave de identidad nueva se eliminará."
    override val reregOpen = "La cuenta se está re-registrando: no se puede crear otra clave de identidad hasta que se resuelva."
    override val reregStale = "La frase anterior no se confirmó: empieza el re-registro de nuevo en «Frase secreta y dispositivos»."
    override fun reregNewAbout(from: String, to: String) =
        "La cuenta se re-registró a una clave de identidad nueva. Las certificaciones anteriores se retiraron: solo funcionan los teléfonos con la frase secreta. " +
            "Entre el $from y el $to confirma el re-registro: la frase anterior, la frase nueva y un código SMS. " +
            "Sin confirmación la clave de identidad nueva se eliminará."
    override val reregOldAbout =
        "Se inició un re-registro de tu cuenta a una clave de identidad nueva. Si no fuiste tú, presenta «Cuenta robada»: " +
            "necesitas la frase y un código SMS. Si fuiste tú, no hace falta nada."
    override val reregClaim = "Cuenta robada"
    override val reregClaimed = "Solicitud aceptada"
    override fun reregClaimedAbout(from: String, to: String) =
        "Solicitud aceptada. La cuenta está en disputa hasta el $to: nadie puede certificar dispositivos ni crear una clave de identidad nueva. " +
            "Entre el $from y el $to confirma la solicitud con la frase y un código SMS."
    override fun reregDisputedNewAbout(from: String, to: String) =
        "La cuenta está en disputa hasta el $to: se presentó «Cuenta robada». Ahora no se pueden certificar dispositivos. " +
            "Entre el $from y el $to confirma el re-registro: dos frases y un código SMS."
    override fun reregWindowNew(to: String) =
        "Es hora de confirmar el re-registro: antes del $to introduce la frase anterior, la nueva y un código SMS. Sin ello la clave de identidad nueva se eliminará."
    override fun reregWindowOld(to: String) = "Es hora de confirmar «Cuenta robada»: antes del $to introduce la frase y un código SMS."
    override val reregConfirm = "Confirmar"
    override val reregConfirmed = "Confirmación aceptada"
    override val reregSenderWarn = "La cuenta se está re-registrando: los contactos escriben a la nueva clave de identidad; la respuesta a tu mensaje no llegará aquí."
    override val tooManyCodes = "Ya se enviaron varios códigos a este número: espera un poco y vuelve a intentarlo."
    override fun reregConfirmedWait(to: String) = "Tu confirmación está aceptada. El resultado llega después del $to, cuando se cierre la ventana de confirmación."
    override val reregOldPhrase = "frase anterior"
    override val reregNewPhrase = "frase nueva"
    override val reregNotInWindow = "La confirmación solo se acepta dentro de la ventana de confirmación."
    override val phoneChangeTitle = "Cambio de número"
    override val phoneChangeAbout =
        "Un teléfono o una SIM nuevos. La solicitud requiere la frase y un código enviado al número anterior. En 3 meses confírmela con la frase y un código enviado al número nuevo; entonces cambiará el número de la cuenta."
    override val phoneChangeNewHint = "número nuevo, +79991234567"
    override val phoneChangeSendOld = "Enviar un código al número anterior"
    override val phoneChangeSendNew = "Enviar un código al número nuevo"
    override val phoneChangeStart = "Presentar la solicitud"
    override fun phoneChangeFiled(from: String, to: String) =
        "La solicitud de cambio de número está aceptada. Del $from al $to confírmela con la frase y un código SMS enviado al número nuevo."
    override fun phoneChangeOthers(phone: String) =
        "El número de la cuenta cambia a $phone. Si no es usted, alguien más tiene acceso a su cuenta: para protegerla, inicie el re-registro en «Frase secreta y dispositivos»; el código llegará al número anterior."
    override fun phoneChangeWindow(to: String) =
        "Es hora de confirmar el cambio de número: antes del $to introduzca la frase y un código SMS enviado al número nuevo. Sin confirmación el número no cambia."
    override val phoneChangeConfirm = "Confirmar el cambio de número"
    override fun phoneChangeDone(phone: String) = "El número de la cuenta ha cambiado a $phone."
    override val phoneChangeExpired = "El cambio de número no se confirmó: la cuenta conserva su número."
    override val phoneChangeCancelled =
        "La solicitud de cambio de número se canceló: se inició un re-registro. Podrá presentarla de nuevo cuando termine la disputa por la cuenta."
    override val phoneChangeTaken = "Este número ya está vinculado a otra cuenta."
    override val phoneChangeReregOpen = "La cuenta se está re-registrando: el número se podrá cambiar cuando termine la disputa."
    override val phoneChangeNotMine = "Solo la clave de identidad que presentó la solicitud puede confirmar el cambio de número."
    override val phoneRequired = "Una cuenta nueva y una clave de identidad nueva solo se crean en un teléfono Android con la aplicación TIMA."
    override val reregNewWon = "Re-registro confirmado. La clave de identidad anterior se eliminó, sin restricciones: certifica tus dispositivos como siempre."
    override val reregOldLost =
        "Tu clave de identidad se eliminó: el re-registro se confirmó. Puedes luchar por la cuenta —presentar de nuevo— o crear una cuenta nueva con otro número."
    override fun reregNewLost(date: String) =
        "El re-registro no se confirmó. Tu clave de identidad se eliminará el $date, la cuenta queda con la anterior. " +
            "Puedes repetir el procedimiento o crear una cuenta nueva con otro número."
    override val reregOldWon = "Re-registro cancelado: la cuenta vuelve a ser tuya, sin restricciones."
    override fun reregExtended(from: String, to: String) =
        "Confirmaron ambas partes. La disputa se prolonga: nueva ventana de confirmación del $from al $to."
    override val revokedReregistered = "Este dispositivo está desconectado: la cuenta se re-registró. Vuelve a certificarlo desde un teléfono con QR."
    override val revokedDisputed = "Este dispositivo está desconectado: se presentó «Cuenta robada». No se pueden certificar dispositivos hasta el fin de la disputa."
    override val reregFight = "Luchar por la cuenta"
    override val reregNewAccount = "Cuenta nueva"
    override val peerReregistered =
        "El contacto re-registró la cuenta: la clave de identidad cambió. Tus mensajes anteriores siguen aquí. Si dudas de que sea él, compruébalo."
    override fun peerDisputed(to: String) = "La cuenta del contacto está en disputa hasta el $to: se presentó una denuncia de robo."
    override val peerDisputeOver = "La disputa por la cuenta del contacto terminó."
    override val peerBackToOld = "El contacto volvió a la clave de identidad anterior: el chat vuelve a ser con ella."
    override val deviceAddedTitle = "Se añadió un dispositivo nuevo"
    override fun deviceAddedText(platform: String): String {
        val what = when (platform) {
            "android" -> "un teléfono Android"
            "ios" -> "un iPhone"
            "desktop" -> "un ordenador"
            else -> "un dispositivo"
        }
        return "Se conectó $what a tu cuenta. Normalmente es un teléfono nuevo. Si no fuiste tú, desconéctalo en «Frase de recuperación y dispositivos»."
    }
    override val deviceAddedOpen = "Abrir dispositivos"
    override val bannedAbout = "Solo se puede entrar en la cuenta con la frase secreta. La prohibición no se puede quitar."
    override val banDone = "La prohibición está puesta"
    override val startAnewBanned = "El propietario prohibió «Empezar de cero» en esta cuenta. Solo se puede entrar con la frase secreta."
    override val nothingToCancel = "No hay nada que cancelar"
    override val showCertifyCode = "Mostrar código de verificación"
    override val identityChangedLine = "Su contacto cambió la clave de identidad: empezó de nuevo con el mismo número. Los mensajes anteriores siguen con usted, no con él. Si duda de que sea él, pregúntele."
    override val identityRestoredLine = "El propietario canceló la clave de identidad nueva del contacto: la conversación vuelve a ser con la anterior."
    override val identityCancelledMark = "clave de identidad cancelada por el propietario"
    override val certifyCodeAbout = "En su teléfono abra Frase secreta y dispositivos → Escanear código y apunte la cámara a este código"
    override val certifyTitle = "Verificar dispositivo"
    override val certifyAsk = "El dispositivo frente a la cámara pasará a ser de confianza: los contactos también le escribirán. Verifique solo los suyos."
    override val certifyYes = "Verificar"
    override val codeNoLongerValid = "El código ya no sirve — pida uno nuevo en aquel dispositivo"
    override val codeReadWrong = "El código se leyó mal — escanéelo de nuevo"
    override val deviceHasNoKey = "Este dispositivo no puede confirmar: no tiene clave propia"
    override val tryAgain = "Sin conexión — inténtelo otra vez"
    override val listHasNothing = "Sin conexión — no hay con qué mostrar la lista"
    override val lastDevice = "Es el único dispositivo de la cuenta — no se puede desconectar"
    override val deviceNotDisconnected = "Sin conexión — el dispositivo no se desconectó"
    override val listDidNotCome = "La lista no llegó — sin conexión con el servidor"

    override val virtualAboutShort =
        "Una cuenta virtual es un usuario aparte: sus propios chats, sus propias claves, " +
            "su propia frase de recuperación. No tiene teléfono y se encuentra por el apodo."
    override val yourAccounts = "Sus cuentas"
    override val noPhoneFoundByNickname = "sin teléfono · se encuentra por el apodo"
    override val give = "Ceder"
    override val noVirtualsYet = "Todavía no hay cuentas virtuales."
    override val actions = "Acciones"
    override val createVirtual = "Crear una cuenta virtual"
    override val fiveAtMostShort = "no más de cinco por número"
    override val takeNeedsCodeAndPhrase = "el código y la frase de quien la cede"
    override val linkNotHiddenLong =
        "El vínculo con su cuenta principal no es visible para sus contactos. De " +
            "nosotros no está oculto: se guarda en el servidor — de otro modo no " +
            "habría con qué comprobarlo."
}
