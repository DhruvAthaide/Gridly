package com.dhruvathaide.gridly.data.net

import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException

/**
 * Runs a network operation so that every failure surfaces as an [IOException] with its cause.
 * Libraries also throw other types, for example when a captive portal answers with an HTML page.
 */
inline fun <T> networkBoundary(what: String, block: () -> T): T =
    try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: IOException) {
        throw e
    } catch (e: Exception) {
        throw IOException("$what failed: ${e.message}", e)
    }
