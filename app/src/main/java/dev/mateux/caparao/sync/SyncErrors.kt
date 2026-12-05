package dev.mateux.caparao.sync

import dev.mateux.caparao.data.exporter.HttpStatusException
import dev.mateux.caparao.model.SetupException
import dev.mateux.caparao.model.SyncError
import dev.mateux.caparao.model.SyncError.Kind
import java.io.IOException
import java.net.ConnectException
import java.net.MalformedURLException
import java.net.SocketTimeoutException

object SyncErrors {
    fun of(e: Exception): SyncError = when (e) {
        is HttpStatusException -> when {
            e.code == 401 -> SyncError(Kind.UNAUTHORIZED)
            e.code in 300..399 -> SyncError(Kind.REDIRECTED, e.message)
            e.code < 500 -> SyncError(Kind.REJECTED, e.message)
            else -> SyncError(Kind.SERVER, e.message)
        }
        is SetupException -> SyncError(e.kind)
        is MalformedURLException -> SyncError(Kind.INVALID_URL)
        is IOException -> SyncError(Kind.NETWORK, e.message)
        else -> SyncError(Kind.OTHER, "${e.javaClass.simpleName}: ${e.message}")
    }

    suspend fun of(e: Exception, localNetworkBlocked: suspend () -> Boolean): SyncError {
        val error = of(e)
        val connectFailure = e is SocketTimeoutException || e is ConnectException
        return if (connectFailure && localNetworkBlocked()) SyncError(Kind.LOCAL_NETWORK_PERMISSION) else error
    }
}
