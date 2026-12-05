package dev.mateux.caparao.watch

import android.os.SystemClock
import dev.mateux.caparao.brew.StepEvent
import dev.mateux.caparao.data.scale.ScaleSource
import dev.mateux.caparao.data.watch.WatchTransport

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.launch

class WatchLink(
    private val transport: WatchTransport,
    private val scope: CoroutineScope,
    private val timer: ScaleTimer,
    private val scale: ScaleSource,
    private val now: () -> Long = { SystemClock.elapsedRealtime() },
) {
    val brew = MutableStateFlow<WatchBrewState?>(null)

    @Volatile
    private var watchNodes: List<String> = emptyList()

    @Volatile
    private var lastSnapshot: WatchSnapshot? = null

    private var job: Job? = null
    private var watchesJob: Job? = null
    private var commandsJob: Job? = null
    private var mirrorJob: Job? = null
    private var alertsJob: Job? = null

    fun attach(brew: StateFlow<WatchBrewState?>, alerts: SharedFlow<StepEvent>): AutoCloseable {
        mirrorJob?.cancel()
        alertsJob?.cancel()
        val mirror = scope.launch { brew.collect { this@WatchLink.brew.value = it } }
        val alerting = scope.launch { alerts.collect(::alert) }
        mirrorJob = mirror
        alertsJob = alerting
        return AutoCloseable {
            mirror.cancel()
            alerting.cancel()
        }
    }

    fun start() {
        if (job != null) return
        val throttle = SnapshotThrottle()
        watchesJob = scope.launch {
            transport.watches.collect(::follow)
        }
        commandsJob = scope.launch {
            transport.commands.collect(::command)
        }
        job = scope.launch {
            val source = scale
            var lastState: WatchState? = null
            merge(source.readings, source.state, brew, timer.running).collect {
                val snapshot = WatchMirror.snapshot(source.state.value, source.reading.value, brew.value, timer.running.value)
                if (snapshot.state == WatchState.READY && lastState != WatchState.READY) openOnWatch(watchNodes)
                lastState = snapshot.state
                lastSnapshot = snapshot
                if (throttle.offer(now(), snapshot)) send(snapshot.encode())
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
        watchesJob?.cancel()
        watchesJob = null
        commandsJob?.cancel()
        commandsJob = null
        watchNodes = emptyList()
        lastSnapshot = null
    }

    private fun follow(nodes: List<String>) {
        val added = nodes - watchNodes.toSet()
        watchNodes = nodes
        if (added.isEmpty()) return
        val snapshot = lastSnapshot ?: return
        val payload = snapshot.encode()
        added.forEach { node -> transport.send(node, WatchPaths.SNAPSHOT, payload) }
        if (snapshot.state == WatchState.READY) openOnWatch(added)
    }

    private fun command(path: String) {
        when (path) {
            WatchPaths.TARE -> scale.tare()
            WatchPaths.TIMER_TOGGLE -> timer.toggle()
            WatchPaths.TIMER_RESET -> timer.reset()
        }
    }

    private fun send(payload: ByteArray) {
        watchNodes.forEach { node -> transport.send(node, WatchPaths.SNAPSHOT, payload) }
    }

    fun alert(event: StepEvent) {
        val payload = WatchMirror.alert(event).encode()
        watchNodes.forEach { node -> transport.send(node, WatchPaths.ALERT, payload) }
    }

    private fun openOnWatch(nodes: List<String>) {
        nodes.forEach { node -> transport.open(node) }
    }
}
