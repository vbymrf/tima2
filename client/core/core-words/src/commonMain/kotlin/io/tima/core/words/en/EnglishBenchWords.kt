package io.tima.core.words

/** Английские надписи группы [BenchWords] — `EnglishWords.bench`. */
internal object EnglishBenchWords : BenchWords {
    override val title = "Call bench"
    override val about = "publish settings and measured numbers"

    override val flag = "Call test mode"
    override val flagAbout =
        "Opens the bench window: codec and layer choice, traffic and load numbers. " +
            "Turning it off does NOT reset the chosen preset — it stays as the app's normal behaviour."
    override fun presetNow(name: String) = "Calls use the preset \"$name\""

    override val sectionHow = "How we call"
    override val sectionPresets = "Presets"
    override val sectionRun = "Run"
    override val sectionTraffic = "What goes over the wire"
    override val sectionLoad = "What the phone pays"
    override val sectionRuns = "Earlier runs"

    override val codec = "Video codec"
    override val backup = "Backup codec"
    override val noBackup = "none"
    override val layers = "Layers"
    override val single = "single layer"
    override val simulcast = "simulcast"
    override val svc = "SVC"
    override val scalability = "SVC mode"
    override val size = "Frame size"
    override val fps = "Frames per second"
    override val bitrate = "Max bitrate"
    override val degradation = "What to give up when bandwidth runs short"
    override val keepSize = "keep resolution"
    override val keepFrames = "keep framerate"
    override val asWebrtc = "let WebRTC decide"
    override val dynacast = "Dynacast"
    override val crop = "Crop to a multiple of 16"
    override val encoderChoice = "Encoder (sending)"
    override val decoderChoice = "Decoder (receiving)"
    override val asSettings = "as in settings"
    override val adaptiveStream = "Adaptive Stream"

    override val sound = "Audio"
    override val red = "RED — redundancy"
    override val dtx = "DTX — do not encode silence"
    override val stereo = "Stereo"
    override val audioBitrate = "Audio bitrate"

    override val presetName = "Preset name"
    override val remember = "Save"
    override val forget = "Forget"
    override val noPresets = "No presets yet. Set one up and save it under a name — otherwise runs cannot be compared"

    override val apply = "Apply now"
    override val applyAbout =
        "The preset will apply to the ongoing call: the room reopens and the connection drops for two or three seconds. " +
            "The run is closed too — one run never holds two presets"
    override val arm = "Start the series"
    override val disarm = "Stop the series"
    override val armAbout =
        "The series is on: every call takes the next preset, numbers are recorded, a file lands on the phone, " +
            "and the call window shows the run number"
    override val idleAbout =
        "Until this is pressed a call goes as usual: presets do not rotate, numbers are not recorded. " +
            "The chosen preset is still published — it is the app's normal behaviour"
    override val stop = "Stop recording"
    override val sectionProbe = "Codec probe"
    override val probeRun = "Probe codecs"
    override val probeAbout = "Every encoder and decoder of the phone compresses and restores a test picture at every size WebRTC uses. About a minute, no call needed"
    override fun probeGoing(step: String) = "Probing: $step"
    override fun probeSaved(path: String) = "Probe report: $path"
    override val runsBySelf =
        "Recording goes by itself while the call is on, and the file is written when it ends"
    override val speakerOff = "Turn off the speaker"
    override val speakerOffAbout =
        "During a run, sound from the server is received and counted but not played — phones on one desk don't hear each other"
    override val speakerOffNow = "Speaker off — sound from the server isn't played"
    override val skip = "Skip the first seconds"
    override fun runAt(at: Int, total: Int) = "Run $at of $total"
    override val ringAbout =
        "Every new call takes the next preset, in a ring. Both phones simply count calls — " +
            "equal lists keep them in step; if they drift apart, the number here and in the call window shows it"
    override fun savedTo(path: String) = "Report written: $path"
    override val notSaved = "Could not write the report — see the diary"
    override fun going(seconds: Int, samples: Int) = "Running: ${seconds}s, $samples samples"
    override val startWhenSettled =
        "Start a few seconds after connecting: the first seconds are bandwidth ramp-up and they spoil the average"
    override val appliesToNextCall =
        "The preset applies to the next call: codec and layers are negotiated, and changing them mid-call means renegotiation and sometimes a drop"

    override val up = "Up, by track"
    override val down = "Down, by track"
    override val rtt = "Round trip"
    override val lost = "Packets lost"
    override val codecUp = "Codec up"
    override val codecDown = "Codec down"
    override val hardwareShort = "H"
    override val softwareShort = "S"
    override val framesUp = "Frame up, per copy"
    override val frameDown = "Frame down"
    override val fpsUp = "FPS up"
    override val qpUp = "QP up"
    override val fpsDown = "FPS down"
    override val qpDown = "QP down"
    override val current = "Current"
    override val onCharger = "charging"
    override val mahSpent = "Spent, mAh"
    override val currentAverage = "Current, average"
    override val milliAmps = "mA"
    override val hardware = "hardware"
    override val software = "software"
    override val phoneSent = "Phone sent"
    override val phoneReceived = "Phone received"

    override val cpu = "CPU"
    override val memory = "Memory"
    override val heat = "Temperature"
    override val battery = "Battery"

    override val seconds = "Seconds"
    override val upAverage = "Up, average"
    override val upPeak = "Up, peak"
    override val cpuAverage = "CPU, average"
    override val cpuPeak = "CPU, peak"
    override val heatPeak = "Temperature, peak"
    override val batterySpent = "Battery spent"
    override val millis = "ms"
    override val megabytes = "MB"
    override val megabits = "Mbit/s"
    override val kilobits = "kbit/s"

    override val on = "on"
    override val off = "off"
}
