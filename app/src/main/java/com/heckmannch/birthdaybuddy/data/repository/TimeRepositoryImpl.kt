package com.heckmannch.birthdaybuddy.data.repository

import android.content.BroadcastReceiver
import android.content.ComponentCallbacks
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import androidx.core.content.ContextCompat
import com.heckmannch.birthdaybuddy.di.ApplicationScope
import com.heckmannch.birthdaybuddy.domain.repository.TimeRepository
import com.heckmannch.birthdaybuddy.util.Clock
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.temporal.ChronoUnit
import java.util.Locale
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/**
 * Android implementation of [TimeRepository] providing reactive streams for the current local date
 * and the active application [Locale].
 *
 * Uses shared [callbackFlow]s backed by [shareIn] so system receivers and callbacks are registered
 * only once while active collectors exist and automatically released after [STOP_TIMEOUT_MILLIS].
 *
 * @property context Application [Context] used to register broadcast receivers and component callbacks.
 * @property clock Injected [Clock] abstraction for deterministic wall-clock and time-zone queries.
 * @property applicationScope Application-wide [CoroutineScope] hosting the shared flows.
 */
class TimeRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val clock: Clock,
    @ApplicationScope private val applicationScope: CoroutineScope,
) : TimeRepository {

    /**
     * Shared reactive stream emitting the current [LocalDate] and updating automatically:
     * - Immediately upon subscription via [Clock.nowLocalDate].
     * - On protected system broadcasts ([Intent.ACTION_DATE_CHANGED],
     *   [Intent.ACTION_TIMEZONE_CHANGED], [Intent.ACTION_TIME_CHANGED]), which emit the current
     *   date immediately and signal a conflated reschedule channel so the active midnight delay
     *   is cancelled and recalculated for the new clock time / time zone.
     * - Via a DST-safe [ZonedDateTime]-based midnight timer loop (+1s buffer).
     *
     * Redundant emissions are filtered with [distinctUntilChanged] and shared across collectors
     * via [shareIn] with [SharingStarted.WhileSubscribed] and zero replay expiration after stop.
     */
    override val currentDate: Flow<LocalDate> = callbackFlow {
        // Emit the current date immediately upon subscription
        trySend(clock.nowLocalDate())

        // Conflated trigger that cancels and recalculates the pending midnight delay on any
        // date, time, or time-zone broadcast without risking thread races with BroadcastReceiver.
        val rescheduleMidnight = Channel<Unit>(Channel.CONFLATED)
        rescheduleMidnight.trySend(Unit)

        // BroadcastReceiver for system date, time-zone, and manual clock adjustments
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(clock.nowLocalDate())
                rescheduleMidnight.trySend(Unit)
            }
        }

        val intentFilter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
        }

        // Android 14+ (API 34+):
        // Receivers for protected system broadcasts (ACTION_DATE_CHANGED, ACTION_TIMEZONE_CHANGED,
        // ACTION_TIME_CHANGED) must register with RECEIVER_EXPORTED because system_server (UID 1000)
        // dispatches them and RECEIVER_NOT_EXPORTED causes the OS to block delivery. Because these
        // actions are OS-protected, third-party apps cannot spoof them.
        ContextCompat.registerReceiver(
            context,
            receiver,
            intentFilter,
            ContextCompat.RECEIVER_EXPORTED,
        )

        // DST-safe midnight timer loop; collectLatest cancels the active delay and immediately
        // recalculates the wait duration whenever rescheduleMidnight receives a signal.
        val midnightJob = launch {
            rescheduleMidnight.receiveAsFlow().collectLatest {
                while (currentCoroutineContext().isActive) {
                    val zone = clock.zone
                    val now = clock.nowZonedDateTime(zone)
                    val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay(zone)
                    val millisUntilMidnight = ChronoUnit.MILLIS.between(now, nextMidnight)
                        .coerceAtLeast(0L)

                    // Wait until local midnight + 1 second buffer
                    delay((millisUntilMidnight + MIDNIGHT_BUFFER_MS).milliseconds)
                    trySend(clock.nowLocalDate())
                }
            }
        }

        awaitClose {
            midnightJob.cancel()
            rescheduleMidnight.close()
            context.unregisterReceiver(receiver)
        }
    }
        .distinctUntilChanged()
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(
                stopTimeoutMillis = STOP_TIMEOUT_MILLIS,
                replayExpirationMillis = 0L,
            ),
            replay = 1,
        )

    /**
     * Shared reactive stream emitting the currently active application [Locale].
     *
     * Observes both [ComponentCallbacks.onConfigurationChanged] (which reliably triggers on
     * Android 13+ per-app language switches as well as system language changes) and
     * [Intent.ACTION_LOCALE_CHANGED] broadcasts. Unrelated configuration changes (such as screen
     * rotation or dark mode toggles) emit the same [Locale] and are filtered out via
     * [distinctUntilChanged].
     */
    override val currentLocale: Flow<Locale> = callbackFlow {
        trySend(resolveCurrentLocale())

        val componentCallbacks = object : ComponentCallbacks {
            override fun onConfigurationChanged(newConfig: Configuration) {
                trySend(resolveLocale(newConfig))
            }

            @Suppress("OVERRIDE_DEPRECATION")
            override fun onLowMemory() = Unit
        }

        val localeReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                trySend(resolveCurrentLocale())
            }
        }

        context.registerComponentCallbacks(componentCallbacks)

        // Android 14+ (API 34+): ACTION_LOCALE_CHANGED is a protected system broadcast and
        // therefore requires RECEIVER_EXPORTED.
        ContextCompat.registerReceiver(
            context,
            localeReceiver,
            IntentFilter(Intent.ACTION_LOCALE_CHANGED),
            ContextCompat.RECEIVER_EXPORTED,
        )

        awaitClose {
            context.unregisterComponentCallbacks(componentCallbacks)
            context.unregisterReceiver(localeReceiver)
        }
    }
        .distinctUntilChanged()
        .shareIn(
            scope = applicationScope,
            started = SharingStarted.WhileSubscribed(
                stopTimeoutMillis = STOP_TIMEOUT_MILLIS,
                replayExpirationMillis = 0L,
            ),
            replay = 1,
        )

    /**
     * Resolves the current application [Locale] from the application [Configuration], falling back
     * to [Locale.getDefault] if the configuration or its locale list is unavailable.
     */
    private fun resolveCurrentLocale(): Locale {
        val configuration = runCatching { context.resources?.configuration }.getOrNull()
        return resolveLocale(configuration)
    }

    /**
     * Extracts the primary [Locale] from [configuration] if present and valid, otherwise falls back
     * to [Locale.getDefault].
     */
    private fun resolveLocale(configuration: Configuration?): Locale {
        val configLocale = runCatching {
            configuration?.locales
                ?.takeIf { !it.isEmpty }
                ?.get(0)
                ?.takeIf { it.language.isNotEmpty() }
        }.getOrNull()
        return configLocale ?: Locale.getDefault()
    }

    companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L
        private const val MIDNIGHT_BUFFER_MS = 1_000L
    }
}

