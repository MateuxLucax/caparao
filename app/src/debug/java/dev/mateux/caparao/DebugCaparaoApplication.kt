package dev.mateux.caparao

class DebugCaparaoApplication : CaparaoApplication() {
    override val debugHooks: DebugHooks = DebugScaleHooks()
}
