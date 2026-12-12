package app.pentotext

import java.util.concurrent.CopyOnWriteArrayList

/** A finished pen stroke. [xy] holds x,y pairs in pad pixels; [t] holds one timestamp (ms) per point. */
class Stroke(val xy: FloatArray, val t: LongArray) {
    val pointCount get() = t.size

    fun centerY(): Float {
        var min = Float.MAX_VALUE
        var max = -Float.MAX_VALUE
        for (i in 1 until xy.size step 2) {
            min = minOf(min, xy[i])
            max = maxOf(max, xy[i])
        }
        return (min + max) / 2f
    }
}

/**
 * Strokes on the pad. Outlives the pad view, so collapsing the panel to a bubble keeps the writing.
 * Read from the render thread, written from the UI thread, hence the copy-on-write list.
 */
class InkModel {
    val strokes = CopyOnWriteArrayList<Stroke>()
    var onChanged: (() -> Unit)? = null

    fun add(stroke: Stroke) {
        strokes.add(stroke)
        onChanged?.invoke()
    }

    fun clear() {
        strokes.clear()
        onChanged?.invoke()
    }

    /** Strokes grouped into ruled lines, top to bottom, each group in writing order. */
    fun linesByBand(bandHeightPx: Float): List<List<Stroke>> =
        strokes.groupBy { (it.centerY() / bandHeightPx).toInt().coerceAtLeast(0) }
            .toSortedMap()
            .values
            .toList()
}
