package dev.mateux.caparao.ui.server

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.mateux.caparao.data.local.ServerConfig
import dev.mateux.caparao.data.local.SyncStatusStore
import dev.mateux.caparao.data.local.SyncStatus
import dev.mateux.caparao.data.network.LocalNetwork
import dev.mateux.caparao.data.network.ServerUrl
import dev.mateux.caparao.ui.server.ConnectionTest
import dev.mateux.caparao.ui.server.TestResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class ServerCheck { Save, Test }

data class ServerUiState(
    val configured: Boolean = false,
    val testResult: TestResult? = null,
    val justSaved: Boolean = false,
    val checking: ServerCheck? = null,
    val urlRefused: Boolean = false,
)

class ServerViewModel(
    private val server: ServerConfig,
    private val sync: SyncStatusStore,
    check: suspend (url: String, token: String) -> Unit,
    private val resendUnsynced: suspend () -> Unit,
    private val serverRemoved: () -> Unit,
    private val localNetworkBlocked: suspend (String) -> Boolean = { false },
    private val localNetwork: suspend (String) -> Boolean = { withContext(Dispatchers.IO) { LocalNetwork.isLocal(it) } },
) : ViewModel() {
    val syncStatus: StateFlow<SyncStatus> = sync.syncStatus.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        sync.currentSyncStatus(),
    )
    private val connectionTest = ConnectionTest(viewModelScope, check)
    private val justSaved = MutableStateFlow(false)
    private val checking = MutableStateFlow<ServerCheck?>(null)
    private val urlRefused = MutableStateFlow(false)

    private var edits = 0

    private var approvedUrl: String? = null

    val uiState: StateFlow<ServerUiState> =
        combine(sync.syncStatus, connectionTest.result, justSaved, checking, urlRefused) { sync, test, saved, check, refused ->
            ServerUiState(sync.serverConfigured, test, saved, check, refused)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ServerUiState(server.serverConfigured))

    val savedUrl: String get() = server.serverUrl
    val savedToken: String get() = server.token

    fun canSave(url: String, token: String) = ServerUrl.isValid(url) && token.isNotBlank()

    suspend fun checkHost(url: String, action: ServerCheck): Boolean {
        val trimmed = url.trim()
        if (!ServerUrl.isValid(trimmed) || checking.value != null) return false
        val edit = edits
        checking.value = action
        urlRefused.value = false
        return try {
            val allowed = !ServerUrl.isCleartext(trimmed) ||
                withTimeoutOrNull(CHECK_TIMEOUT_MS) { localNetwork(trimmed) } == true
            if (edit == edits) {
                if (allowed) approvedUrl = trimmed else urlRefused.value = true
            }
            allowed
        } finally {
            checking.value = null
        }
    }

    fun save(url: String, token: String): Boolean {
        if (!canSave(url, token) || approvedUrl != url.trim()) return false
        approvedUrl = null
        server.saveServer(url, token)
        justSaved.value = true
        viewModelScope.launch { resendUnsynced() }
        return true
    }

    fun remove() {
        edits++
        approvedUrl = null
        urlRefused.value = false
        server.removeServer()
        serverRemoved()
        connectionTest.clear()
        justSaved.value = false
    }

    fun edited() {
        edits++
        approvedUrl = null
        urlRefused.value = false
        connectionTest.clear()
        justSaved.value = false
    }

    suspend fun isLocalNetworkBlocked(url: String): Boolean = localNetworkBlocked(url.trim())

    fun markTestRunning() = connectionTest.markRunning()

    fun testConnection(url: String, token: String, localNetworkAllowed: Boolean): Boolean {
        if (approvedUrl != url.trim()) return false
        approvedUrl = null
        connectionTest.run(url, token, localNetworkAllowed)
        return true
    }

    fun clearTest() = connectionTest.clear()

    private companion object {
        const val CHECK_TIMEOUT_MS = 5_000L
    }
}
