package io.tima.core.words

/** Испанские надписи группы [UpdateWords] — `SpanishWords.update`. */
internal object SpanishUpdateWords : UpdateWords {
    override val installed = "Actualización instalada"
    override fun runningVersion(version: String) = "Está funcionando la versión $version."
    override fun whatChanged(notes: String) = "Qué ha cambiado: $notes"
    override val broken = "La actualización no terminó"
    override fun brokenText(wanted: String, current: String) =
        "Empezó a instalar $wanted, pero la instalación no llegó al final — " +
            "sigue funcionando la anterior $current."
    override val version = "versión"
    override val chatsUntouched =
        "Sus chats y su cuenta están intactos: el instalador no los toca."
    override val importantOut = "Ha salido una actualización importante"
    override fun availableVersion(version: String) = "Está disponible $version."
    override val oldMayMisbehave = "La versión antigua puede funcionar mal."

    override fun installedVersion(version: String) = "Instalada $version"
    override val streamNotDeclared = "canal no declarado"
    override val askingServer = "Preguntando al servidor…"
    override val notConfigured = "El servidor no reparte actualizaciones"
    override fun download(megabytes: String) = "Descargar $megabytes MB"
    override val install = "Actualizar"
    override val notSelfUpdating =
        "Esta compilación no se actualiza sola: instale la nueva versión como de costumbre."
    override fun alienStream(version: String) =
        "El servidor ofrece $version — es otra compilación, no para esta versión"
    override val latestInstalled = "Está instalada la última versión"
    override val checkAgain = "Comprobar otra vez"

    override val mustUpdate = "Hay que actualizar"
    override val mustUpdateAbout =
        "El servidor ya no funciona con esta versión de la aplicación. Sus chats y su " +
            "cuenta siguen en su sitio — nada los toca —, pero enviar y recibir no " +
            "funcionará hasta que actualice."
    override val notSelfUpdatingLong =
        "Esta compilación no se actualiza sola: instale la nueva versión como de " +
            "costumbre, del mismo modo que instaló esta."

    override fun downloading(percent: Int) = "Descargando $percent%"
    override val dontCloseApp = "No cierre la aplicación mientras descarga"
    override fun installVersion(version: String) = "Instalar $version"
    override val installNow = "Instalar"
    override val downloadAndInstall = "Descargar e instalar"
    override val installCancelled = "Instalación cancelada — la ventana del sistema se cerró"
    override val installCancelledAbout = "El paquete ya está descargado: pulse «Instalar» y la ventana del sistema se abrirá de nuevo."
    override val appWillClose =
        "La aplicación se cerrará y arrancará el instalador. Tardará un minuto."
    override val confirmSystemAsk = "Si el sistema pide permiso para instalar — concédalo."
    override val comeBackAfter =
        "Cuando arranque el instalador, la aplicación se cerrará sola — vuelva a entrar después."
    override val dataStays =
        "Sus chats, su cuenta y sus ajustes se quedan: viven aparte del programa y el " +
            "instalador no los toca. Lo que no se envió saldrá al arrancar la nueva versión."
    override val notNow = "Ahora no"
    override val installerStarted = "El instalador ha arrancado"
    override val waitSystemWindow = "Esperando la ventana del sistema — hasta un minuto en teléfonos lentos."
    override val confirmInSystem = "Confirme la instalación en la ventana del sistema."
    override val pressAgain = "Si la ventana se cerró o la rechazó — pulse otra vez."
    override val notDownloaded = "La actualización no se descargó"
    override val notDownloadedAbout = "La conexión se cortó. Inténtelo otra vez."
    override val badPackage = "Lo descargado no coincide con lo que declaró el servidor"
    override val badPackageAbout =
        "Esto no se puede instalar: el archivo no terminó de descargarse o fue " +
            "sustituido. Inténtelo otra vez."
    override val noHash = "El servidor no declaró qué está repartiendo"
    override val noHashAbout =
        "Sin eso no hay con qué comprobar la descarga, así que no la instalamos. " +
            "Se arregla en el servidor."
    override val installNotStarted = "La instalación no empezó"
    override val tryAgain = "Intentar otra vez"
    override val installerDidNotStart = "el instalador no arrancó"
    override val cannotAskServer = "No se pudo preguntar al servidor — compruebe la conexión"
}
