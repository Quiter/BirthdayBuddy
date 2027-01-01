package com.heckmannch.birthdaybuddy.domain.repository

/**
 * Domain abstraction for scheduling and cancelling periodic background checks
 * that synchronize contacts and detect newly available unlinked couples.
 */
interface CoupleCheckScheduler {

    /**
     * Schedules the periodic background check for new couples if not already scheduled.
     */
    fun schedulePeriodicCheck()

    /**
     * Cancels any scheduled periodic couple check work.
     */
    fun cancelPeriodicCheck()
}
