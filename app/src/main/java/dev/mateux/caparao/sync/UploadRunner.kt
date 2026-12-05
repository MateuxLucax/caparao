package dev.mateux.caparao.sync

import dev.mateux.caparao.data.diagnostics.DiagnosticErrorContext
import dev.mateux.caparao.data.diagnostics.DiagnosticEvent
import dev.mateux.caparao.data.diagnostics.Diagnostics
import dev.mateux.caparao.data.diagnostics.NoDiagnostics
import dev.mateux.caparao.data.exporter.ExporterClient
import dev.mateux.caparao.data.local.BrewRepository
import dev.mateux.caparao.data.local.ServerConfig
import dev.mateux.caparao.data.local.SyncStatusStore
import dev.mateux.caparao.model.SetupException
import dev.mateux.caparao.model.SyncError
import kotlinx.coroutines.CancellationException

enum class UploadOutcome { SUCCESS, RETRY, FAILURE }

class UploadRunner(
    private val repository: BrewRepository,
    private val server: ServerConfig,
    private val sync: SyncStatusStore,
    private val exporter: ExporterClient,
    private val localNetworkBlocked: suspend (String) -> Boolean = { false },
    private val diagnostics: Diagnostics = NoDiagnostics,
    private val now: () -> Long = System::currentTimeMillis,
) {
    suspend fun run(brewId: String): UploadOutcome {
        if (!server.serverConfigured) return UploadOutcome.FAILURE
        val brew = repository.get(brewId) ?: return UploadOutcome.SUCCESS
        if (brew.syncedAt != null) return UploadOutcome.SUCCESS
        val url = server.serverUrl
        var failure: Exception? = null
        val error = try {
            if (localNetworkBlocked(url)) throw SetupException(SyncError.Kind.LOCAL_NETWORK_PERMISSION)
            exporter.upload(url, server.token, brew, repository.samples(brewId))
            null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            failure = e
            SyncErrors.of(e) { localNetworkBlocked(url) }
        }
        if (error == null) {
            val at = now()
            if (!repository.markSynced(brewId, at, brew.revision)) return UploadOutcome.RETRY
            sync.lastSyncMs = at
            if (clearsLastError(brewId)) sync.setLastSyncError(null, null)
            diagnostics.event(DiagnosticEvent.UploadSucceeded)
            return UploadOutcome.SUCCESS
        }
        sync.setLastSyncError(error, brewId)
        diagnostics.event(DiagnosticEvent.UploadFailed(error.kind))
        if (error.kind.retry) {
            diagnostics.event(DiagnosticEvent.UploadRetried)
            return UploadOutcome.RETRY
        }
        if (failure != null && error.kind in REPORTABLE_KINDS) {
            diagnostics.error(failure, DiagnosticErrorContext.UPLOAD)
        }
        return UploadOutcome.FAILURE
    }

    private fun clearsLastError(brewId: String): Boolean {
        val last = sync.lastSyncError ?: return false
        return last.kind != SyncError.Kind.REJECTED || sync.lastSyncErrorBrewId == brewId
    }

    private companion object {
        val REPORTABLE_KINDS = setOf(SyncError.Kind.REJECTED, SyncError.Kind.REDIRECTED)
    }
}
