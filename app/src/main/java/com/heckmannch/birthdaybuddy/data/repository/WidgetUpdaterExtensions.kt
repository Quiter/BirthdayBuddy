package com.heckmannch.birthdaybuddy.data.repository

import android.util.Log
import com.heckmannch.birthdaybuddy.domain.repository.WidgetUpdater
import kotlinx.coroutines.CancellationException

/**
 * Triggers a best-effort home screen widget refresh via [WidgetUpdater.updateWidget] so widget
 * rendering failures cannot abort or mask already-committed repository updates.
 *
 * Rethrows [CancellationException] to preserve structured concurrency; catches and logs any
 * other [Exception] via [Log.e] under [logTag].
 *
 * @param logTag Logcat tag identifying the caller.
 * @param errorMessage Prefix prepended to the exception message in the error log.
 */
internal suspend fun WidgetUpdater.updateWidgetSafely(
    logTag: String,
    errorMessage: String = "Error updating widget",
) {
    try {
        updateWidget()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.e(logTag, "$errorMessage: ${e.message}", e)
    }
}
