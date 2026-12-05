package dev.mateux.caparao.ui.server

import dev.mateux.caparao.data.network.ServerUrl
import dev.mateux.caparao.model.SetupException
import dev.mateux.caparao.model.SyncError
import dev.mateux.caparao.sync.SyncErrors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class TestResult(val ok: Boolean?, val error: SyncError? = null)

class ConnectionTest(
    private val scope: CoroutineScope,
    private val check: suspend (url: String, token: String) -> Unit,
) {
    private val _result = MutableStateFlow<TestResult?>(null)
    val result: StateFlow<TestResult?> = _result.asStateFlow()

    private var job: Job? = null

    fun markRunning() {
        job?.cancel()
        job = null
        _result.value = TestResult(null)
    }

    fun run(url: String, token: String, localNetworkAllowed: Boolean = true) {
        job?.cancel()
        _result.value = TestResult(null)
        job = scope.launch {
            val outcome = test(url.trim(), token.trim(), localNetworkAllowed)
            ensureActive()
            _result.value = outcome
        }
    }

    fun clear() {
        job?.cancel()
        job = null
        _result.value = null
    }

    private suspend fun test(url: String, token: String, localNetworkAllowed: Boolean): TestResult = try {
        if (!ServerUrl.isValid(url)) throw SetupException(SyncError.Kind.INVALID_URL)
        if (!localNetworkAllowed) throw SetupException(SyncError.Kind.LOCAL_NETWORK_PERMISSION)
        check(url, token)
        TestResult(true)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        TestResult(false, SyncErrors.of(e))
    }
}
