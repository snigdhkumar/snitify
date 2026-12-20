package com.snitrix.snitify.data.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit

class SyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        CloudSyncProvider.init(applicationContext)
        val client = CloudSyncProvider.client
        if (!client.isConfigured || client.authState.value !is CloudAuthState.SignedIn) {
            return Result.success()
        }
        val includePull = inputData.getBoolean(KEY_INCLUDE_PULL, false)
        val result = if (includePull) {
            client.syncNow(forceFullPull = false)
        } else {
            client.flushOutboxOnly()
        }
        return if (result.isSuccess) {
            Result.success()
        } else {
            val msg = result.exceptionOrNull()?.message.orEmpty()
            if (msg.contains("RATE_LIMITED", ignoreCase = true) || runAttemptCount < 4) {
                Result.retry()
            } else {
                Result.failure()
            }
        }
    }

    companion object {
        private const val UNIQUE_PUSH_WORK = "snitify_cloud_sync_push"
        private const val UNIQUE_PULL_RETRY_WORK = "snitify_cloud_sync_pull_retry"
        private const val KEY_INCLUDE_PULL = "include_pull"

        fun scheduleDebouncedPush(context: Context, delaySeconds: Long = 8L) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .setInitialDelay(delaySeconds, TimeUnit.SECONDS)
                    .setInputData(workDataOf(KEY_INCLUDE_PULL to false))
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(UNIQUE_PUSH_WORK, ExistingWorkPolicy.REPLACE, request)
            }
        }

        fun schedulePullRetry(context: Context) {
            runCatching {
                val constraints = Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
                val request = OneTimeWorkRequestBuilder<SyncWorker>()
                    .setConstraints(constraints)
                    .setInitialDelay(15L, TimeUnit.SECONDS)
                    .setInputData(workDataOf(KEY_INCLUDE_PULL to true))
                    .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15L, TimeUnit.SECONDS)
                    .build()
                WorkManager.getInstance(context.applicationContext)
                    .enqueueUniqueWork(UNIQUE_PULL_RETRY_WORK, ExistingWorkPolicy.KEEP, request)
            }
        }

        fun cancelPending(context: Context) {
            runCatching {
                val wm = WorkManager.getInstance(context.applicationContext)
                wm.cancelUniqueWork(UNIQUE_PUSH_WORK)
                wm.cancelUniqueWork(UNIQUE_PULL_RETRY_WORK)
            }
        }
    }
}
