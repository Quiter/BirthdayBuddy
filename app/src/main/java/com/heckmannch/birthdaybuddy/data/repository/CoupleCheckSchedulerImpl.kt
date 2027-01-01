package com.heckmannch.birthdaybuddy.data.repository

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkRequest
import com.heckmannch.birthdaybuddy.data.worker.CoupleCheckWorker
import com.heckmannch.birthdaybuddy.domain.repository.CoupleCheckScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WorkManager-backed implementation of [CoupleCheckScheduler] that enqueues a battery-friendly
 * daily periodic check for newly unlinked couples.
 */
@Singleton
class CoupleCheckSchedulerImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
) : CoupleCheckScheduler {

    override fun schedulePeriodicCheck() {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()

        val request = PeriodicWorkRequestBuilder<CoupleCheckWorker>(
            REPEAT_INTERVAL_HOURS,
            TimeUnit.HOURS,
        )
            .setConstraints(constraints)
            .setBackoffCriteria(
                BackoffPolicy.EXPONENTIAL,
                WorkRequest.MIN_BACKOFF_MILLIS,
                TimeUnit.MILLISECONDS,
            )
            .addTag(CoupleCheckWorker.WORK_TAG)
            .build()

        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            CoupleCheckWorker.WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request,
        )
    }

    override fun cancelPeriodicCheck() {
        WorkManager.getInstance(context).cancelUniqueWork(CoupleCheckWorker.WORK_NAME)
    }

    private companion object {
        const val REPEAT_INTERVAL_HOURS = 24L
    }
}
