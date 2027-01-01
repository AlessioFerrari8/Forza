package com.alessio.forza.data.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.alessio.forza.ForzaApp
import com.google.android.datatransport.cct.internal.NetworkConnectionInfo
import retrofit2.HttpException
import java.io.IOException
import java.util.concurrent.TimeUnit


// The sync in the background. WorkManager runs it even if the app is closed or the phone restarts in the meantime
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val c = (applicationContext as ForzaApp).container
        if (c.tokens.session.value == null) return Result.success()
        return try {
            c.sync.sync()
            Result.success()
        } catch (_: IOException) {
            Result.retry() // 30 secs, 1 min, then 2, ...
        } catch (e: HttpException) {
            // Server busy or restarting: later. Any other error would come back the same:
            if (e.code() == 429 || e.code() >= 500) Result.retry() else Result.failure()
        }
    }


    companion object {
        // REPLACE: ten sets in a row are one sync, [delayS] after the last one. Stopping one halfway loses nothing
        fun enqueue(context: Context, delayS: Long) {
            val work = OneTimeWorkRequestBuilder<SyncWorker>()
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .setInitialDelay(delayS, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork("sync", ExistingWorkPolicy.REPLACE, work)
        }
    }
}