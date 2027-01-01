package io.tima.core.network

import platform.Foundation.NSThread

internal actual fun onScreenThread(): Boolean = NSThread.isMainThread
