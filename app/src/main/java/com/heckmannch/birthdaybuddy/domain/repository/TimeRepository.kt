package com.heckmannch.birthdaybuddy.domain.repository

import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.Locale

/**
 * Domain repository interface for reactive date, time, and application locale observation.
 */
interface TimeRepository {
    /**
     * Reactive stream of the current local date, updating at local midnight as well as
     * immediately on system date, time, and time-zone changes.
     */
    val currentDate: Flow<LocalDate>

    /**
     * Reactive stream of the currently active application [Locale], updating on system locale
     * broadcasts and runtime configuration changes (including Android 13+ per-app language switches).
     */
    val currentLocale: Flow<Locale>
}
