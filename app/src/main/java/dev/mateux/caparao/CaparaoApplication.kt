package dev.mateux.caparao

import android.app.Application

open class CaparaoApplication : Application() {
    open val debugHooks: DebugHooks = object : DebugHooks {}
    val container: AppContainer by lazy { AppContainer(this) }
}
