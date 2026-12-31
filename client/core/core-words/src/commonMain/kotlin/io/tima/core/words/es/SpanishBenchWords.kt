package io.tima.core.words

/** Испанские надписи группы [BenchWords] — `SpanishWords.bench`. */
internal object SpanishBenchWords : BenchWords {
    override val title = "Banco de pruebas de llamadas"
    override val about = "ajustes de publicación y números medidos"

    override val flag = "Modo de pruebas de llamadas"
    override val flagAbout =
        "Abre la ventana del banco: elección de códec y capas, números de tráfico y carga. " +
            "Apagarlo NO borra el conjunto elegido: sigue siendo el comportamiento normal de la aplicación."
    override fun presetNow(name: String) = "Las llamadas usan el conjunto «$name»"

    override val sectionHow = "Cómo llamamos"
    override val sectionPresets = "Conjuntos"
    override val sectionRun = "Prueba"
    override val sectionTraffic = "Qué se transmite"
    override val sectionLoad = "Qué paga el teléfono"
    override val sectionRuns = "Pruebas anteriores"

    override val codec = "Códec de vídeo"
    override val backup = "Códec de reserva"
    override val noBackup = "ninguno"
    override val layers = "Capas"
    override val single = "una capa"
    override val simulcast = "simulcast"
    override val svc = "SVC"
    override val scalability = "Modo SVC"
    override val size = "Tamaño del cuadro"
    override val fps = "Cuadros por segundo"
    override val bitrate = "Bitrate máximo"
    override val degradation = "Qué sacrificar cuando falta ancho de banda"
    override val keepSize = "mantener resolución"
    override val keepFrames = "mantener cuadros"
    override val asWebrtc = "que decida WebRTC"
    override val dynacast = "Dynacast"
    override val crop = "Recorte a múltiplo de 16"
    override val encoderChoice = "Codificador (envío)"
    override val decoderChoice = "Decodificador (recepción)"
    override val asSettings = "como en ajustes"
    override val adaptiveStream = "Adaptive Stream"

    override val sound = "Audio"
    override val red = "RED — redundancia"
    override val dtx = "DTX — no codificar el silencio"
    override val stereo = "Estéreo"
    override val audioBitrate = "Bitrate de audio"

    override val presetName = "Nombre del conjunto"
    override val remember = "Guardar"
    override val forget = "Olvidar"
    override val noPresets = "Aún no hay conjuntos. Configura uno y guárdalo con nombre: si no, las pruebas no se pueden comparar"

    override val apply = "Aplicar ahora"
    override val applyAbout =
        "El conjunto se aplicará a la llamada en curso: la sala se reabre y la conexión se corta dos o tres segundos. " +
            "La prueba también se cierra: una prueba nunca contiene dos conjuntos"
    override val arm = "Iniciar la serie"
    override val disarm = "Detener la serie"
    override val armAbout =
        "La serie está en marcha: cada llamada toma el siguiente conjunto, se registran los números, " +
            "el archivo queda en el teléfono y la ventana de llamada muestra el número de prueba"
    override val idleAbout =
        "Mientras no se pulse, la llamada va como siempre: los conjuntos no rotan, los números no se registran. " +
            "El conjunto elegido se publica igualmente: es el comportamiento normal de la aplicación"
    override val stop = "Detener la grabación"
    override val sectionProbe = "Prueba de códecs"
    override val probeRun = "Probar códecs"
    override val probeAbout = "Cada codificador y decodificador del teléfono comprime y restaura una imagen de prueba en todos los tamaños que usa WebRTC. Cerca de un minuto, sin llamada"
    override fun probeGoing(step: String) = "Prueba en curso: $step"
    override fun probeSaved(path: String) = "Informe de la prueba: $path"
    override val runsBySelf =
        "La grabación corre sola mientras dura la llamada, y el archivo se escribe cuando termina"
    override val speakerOff = "Apagar el altavoz"
    override val speakerOffAbout =
        "Durante la prueba, el sonido del servidor se recibe y se cuenta, pero no suena: los teléfonos en una mesa no se oyen entre sí"
    override val speakerOffNow = "Altavoz apagado: el sonido del servidor no suena"
    override val skip = "No contar los primeros segundos"
    override fun runAt(at: Int, total: Int) = "Prueba $at de $total"
    override val ringAbout =
        "Cada llamada nueva toma el siguiente conjunto, en círculo. Ambos teléfonos solo cuentan llamadas: " +
            "con listas iguales van al paso; si se desvían, el número aquí y en la ventana de llamada lo muestra"
    override fun savedTo(path: String) = "Informe escrito: $path"
    override val notSaved = "No se pudo escribir el informe: mira el diario"
    override fun going(seconds: Int, samples: Int) = "En curso: $seconds s, $samples muestras"
    override val startWhenSettled =
        "Empieza unos segundos después de conectar: los primeros segundos son la subida del ancho de banda y estropean la media"
    override val appliesToNextCall =
        "El conjunto se aplica a la próxima llamada: el códec y las capas se negocian, y cambiarlos a mitad significa renegociar y a veces cortar"

    override val up = "Subida, por pista"
    override val down = "Bajada, por pista"
    override val rtt = "Ida y vuelta"
    override val lost = "Paquetes perdidos"
    override val codecUp = "Códec de subida"
    override val codecDown = "Códec de bajada"
    override val hardwareShort = "H"
    override val softwareShort = "S"
    override val framesUp = "Cuadro saliente, por copia"
    override val frameDown = "Cuadro entrante"
    override val fpsUp = "FPS saliente"
    override val qpUp = "QP saliente"
    override val fpsDown = "FPS entrante"
    override val qpDown = "QP entrante"
    override val current = "Corriente"
    override val onCharger = "cargando"
    override val mahSpent = "Gastado, mAh"
    override val currentAverage = "Corriente, media"
    override val milliAmps = "mA"
    override val hardware = "por hardware"
    override val software = "por software"
    override val phoneSent = "El teléfono envió"
    override val phoneReceived = "El teléfono recibió"

    override val cpu = "Procesador"
    override val memory = "Memoria"
    override val heat = "Temperatura"
    override val battery = "Batería"

    override val seconds = "Segundos"
    override val upAverage = "Subida, media"
    override val upPeak = "Subida, pico"
    override val cpuAverage = "Procesador, media"
    override val cpuPeak = "Procesador, pico"
    override val heatPeak = "Temperatura, pico"
    override val batterySpent = "Batería gastada"
    override val millis = "ms"
    override val megabytes = "MB"
    override val megabits = "Mbit/s"
    override val kilobits = "kbit/s"

    override val on = "sí"
    override val off = "no"
}
