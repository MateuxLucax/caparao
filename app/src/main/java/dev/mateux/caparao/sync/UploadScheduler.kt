package dev.mateux.caparao.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequest
import androidx.work.WorkManager
import dev.mateux.caparao.data.local.ServerConfig
import java.util.concurrent.TimeUnit

interface UploadQueue {
    fun enqueue(brewId: String, replace: Boolean)

    fun cancel(brewId: String)

    fun cancelAll()
}

class UploadScheduler(
    private val server: ServerConfig,
    private val queue: UploadQueue,
    private val unsyncedIds: suspend () -> List<String>,
) {
    fun brewSaved(brewId: String) {
        if (server.serverConfigured) queue.enqueue(brewId, replace = false)
    }

    fun brewDeleted(brewId: String) = queue.cancel(brewId)

    suspend fun resendUnsynced() {
        if (!server.serverConfigured) return
        unsyncedIds().forEach { queue.enqueue(it, replace = true) }
    }

    suspend fun ensurePending() {
        if (!server.serverConfigured) return
        unsyncedIds().forEach { queue.enqueue(it, replace = false) }
    }

    fun serverRemoved() = queue.cancelAll()
}

class WorkManagerUploadQueue(context: Context, private val worker: Class<out ListenableWorker>) : UploadQueue {
    private val context = context.applicationContext

    override fun enqueue(brewId: String, replace: Boolean) {
        val request = OneTimeWorkRequest.Builder(worker)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
            .setInputData(Data.Builder().putString(KEY_BREW_ID, brewId).build())
            .addTag(TAG)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            workName(brewId),
            if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
            request,
        )
    }

    override fun cancel(brewId: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workName(brewId))
    }

    override fun cancelAll() {
        WorkManager.getInstance(context).cancelAllWorkByTag(TAG)
    }

    companion object {
        const val TAG = "upload"
        private const val KEY_BREW_ID = "brew_id"
        private const val BACKOFF_SECONDS = 30L

        fun workName(brewId: String) = "upload-$brewId"

        fun brewId(input: Data): String? = input.getString(KEY_BREW_ID)
    }
}
