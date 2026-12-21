package org.l2kserver.game.service

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.springframework.stereotype.Component

/**
 * Keyed lock service (the key is usually a character ID).
 *
 * Striped locking: an array of [stripeCount] mutexes, where a key is
 * mapped to an index via `key and (stripeCount - 1)`.
 *
 * - [withLock] — atomically locks several keys in a canonical order
 *   (ascending by stripe index). This prevents deadlocks between
 *   operations that lock overlapping key sets.
 *
 * IMPORTANT: [Mutex] is not reentrant. Calling [withLock]
 * again for a key already held by the current coroutine will deadlock.
 * Internal helper functions called while holding a lock must not
 * acquire locks themselves.
 *
 * @property stripeCount number of stripes, must be a power of two.
 */
@Component
class KeyedLockService(private val stripeCount: Int = 1024) {

    init {
        require(stripeCount > 0 && (stripeCount and (stripeCount - 1)) == 0) {
            "stripeCount must be a positive power of two, got $stripeCount"
        }
    }

    private val mutexes = Array(stripeCount) { Mutex() }

    private fun stripeOf(key: Int) = key and (stripeCount - 1)


    suspend fun <T> withLock(vararg keys: Int, block: suspend () -> T): T {
        // distinct() collapses the keys that are in the same stripe
        // sorted() provides the canonical order of locking
        val stripes = keys.map { stripeOf(it) }.distinct().sorted()
        return acquire(stripes, 0, block)
    }

    private suspend fun <T> acquire(stripes: List<Int>, index: Int, block: suspend () -> T): T =
        if (index == stripes.size) block()
        else mutexes[stripes[index]].withLock { acquire(stripes, index + 1, block) }
}
