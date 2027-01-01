package io.tima.core.network

/**
 * Android и ПК одним кодом, поэтому поток узнаётся по имени, а не по `Looper`: главный поток Android зовётся `main`,
 * поток окна ПК — `AWT-EventQueue-…`. На ПК `main` — не поток окна, отсюда вопрос про машину.
 */
internal actual fun onScreenThread(): Boolean {
    val name = Thread.currentThread().name
    return name.startsWith("AWT-EventQueue") || (ANDROID && name == "main")
}

private val ANDROID = System.getProperty("java.vm.name") == "Dalvik"
