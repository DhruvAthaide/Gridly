package com.dhruvathaide.gridly.data.assets

import android.content.res.AssetManager
import com.dhruvathaide.gridly.data.openf1.openF1Json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val OUTLINES_ASSET = "circuits/outlines.json"

/**
 * Connector for the bundled circuit shapes: one lap of car positions per OpenF1 circuit key, as
 * x, y pairs in a box 1000 units wide or tall with y pointing down.
 */
class TrackOutlines(private val assets: AssetManager) {
    private val outlines: Map<String, List<Int>> by lazy {
        openF1Json.decodeFromString(assets.open(OUTLINES_ASSET).bufferedReader().use { it.readText() })
    }

    /** Null for a circuit no car has been tracked on yet. */
    suspend fun outline(circuitKey: Int): List<Int>? = withContext(Dispatchers.IO) { outlines["$circuitKey"] }
}
