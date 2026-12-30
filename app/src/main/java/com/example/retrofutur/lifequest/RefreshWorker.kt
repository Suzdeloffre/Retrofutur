package com.example.retrofutur.lifequest

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.retrofutur.lockscreen.LockWallpaper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.util.concurrent.TimeUnit

/**
 * Keeps the cache and the lock screen up to date: every 30 minutes from the server, and at the start
 * of the next event from the cache, so that the picture moves on to the following one.
 */
class RefreshWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val context = applicationContext
        val settings = LifeQuestSettingsStore(context).load()
        if (!settings.configured) return@withContext Result.success()
        val cacheOnly = inputData.getBoolean(CACHE_ONLY, false)
        val client = LifeQuestClient(cache = LifeQuestCache(context))
        val date = LocalDate.now()
        val day = try {
            if (cacheOnly) client.cached(date) else client.read(settings, date)
        } catch (e: LqDeniedException) {
            // The app shows the message; trying again would not help.
            return@withContext Result.success()
        }
        val now = System.currentTimeMillis()
        runCatching { LockWallpaper.applyIfChanged(context, settings, day.events, now) }
        // Last step: planning from the one-shot work appends to itself.
        runCatching { planNextEvent(context, day.events, now, fromNextEvent = cacheOnly) }
        Result.success()
    }

    companion object {
        private const val PERIODIC = "lifequest-refresh"
        private const val NEXT_EVENT = "lifequest-next-event"
        private const val CACHE_ONLY = "cacheOnly"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<RefreshWorker>(30, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(PERIODIC, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun cancel(context: Context) {
            val manager = WorkManager.getInstance(context)
            manager.cancelUniqueWork(PERIODIC)
            manager.cancelUniqueWork(NEXT_EVENT)
        }

        /** One work, without network, at the start of the next event of the day. */
        internal fun planNextEvent(context: Context, events: List<LqEvent>?, now: Long, fromNextEvent: Boolean = false) {
            val next = DayLogic.nextEvent(events ?: return, now) ?: return
            val request = OneTimeWorkRequestBuilder<RefreshWorker>()
                .setInitialDelay(next.begin - now, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(CACHE_ONLY to true))
                .build()
            // Replacing from inside the running one-shot work would cancel it.
            val policy = if (fromNextEvent) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.REPLACE
            WorkManager.getInstance(context).enqueueUniqueWork(NEXT_EVENT, policy, request)
        }
    }
}
