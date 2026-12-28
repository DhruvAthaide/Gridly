package com.dhruvathaide.gridly.data.openf1

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Sliding-window limiter: at most [perSecond] starts in any second and [perMinute] in any minute. */
class RateLimiter(
    private val perSecond: Int,
    private val perMinute: Int,
    private val nowMs: () -> Long
) {
    private val mutex = Mutex()
    private val recent: ArrayDeque<Long> = ArrayDeque()

    /** Waits for a free slot and returns it. */
    suspend fun acquire(): Long = mutex.withLock {
        var waitMs: Long = waitMillis(nowMs())
        while (waitMs > 0L) {
            delay(waitMs)
            waitMs = waitMillis(nowMs())
        }
        val slot: Long = nowMs()
        recent.addLast(slot)
        slot
    }

    /** Gives a slot back when the request never left the device. */
    suspend fun release(slot: Long) {
        mutex.withLock { recent.remove(slot) }
    }

    private fun waitMillis(now: Long): Long {
        while (recent.isNotEmpty() && now - recent.first() >= MINUTE_MS) recent.removeFirst()
        val minuteWait: Long =
            if (recent.size >= perMinute) MINUTE_MS - (now - recent.first()) else 0L
        val secondWait: Long =
            if (recent.size >= perSecond) SECOND_MS - (now - recent[recent.size - perSecond]) else 0L
        return maxOf(minuteWait, secondWait, 0L)
    }

    private companion object {
        // Longer than a second: requests sent a second apart can arrive closer together than that.
        const val SECOND_MS: Long = 1_100L
        const val MINUTE_MS: Long = 60_000L
    }
}
