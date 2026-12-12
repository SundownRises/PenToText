package app.pentotext

import com.google.mlkit.vision.digitalink.WritingArea
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.roundToInt

/**
 * Turns pen strokes from the Excalidraw canvas into positioned text blocks.
 *
 * Writing on a canvas has no ruled lines, so strokes are first grouped into lines by height
 * and horizontal closeness, then lines that sit directly under each other become one block
 * (one Excalidraw text element).
 */
object CanvasInk {

    private class Ink(val id: String, val order: Int, val stroke: Stroke) {
        val minX: Float
        val maxX: Float
        val minY: Float
        val maxY: Float

        init {
            var x0 = Float.MAX_VALUE; var x1 = -Float.MAX_VALUE
            var y0 = Float.MAX_VALUE; var y1 = -Float.MAX_VALUE
            for (i in stroke.xy.indices step 2) {
                x0 = minOf(x0, stroke.xy[i]); x1 = maxOf(x1, stroke.xy[i])
                y0 = minOf(y0, stroke.xy[i + 1]); y1 = maxOf(y1, stroke.xy[i + 1])
            }
            minX = x0; maxX = x1; minY = y0; maxY = y1
        }

        val height get() = maxY - minY
        val centerY get() = (minY + maxY) / 2
    }

    private class Line(first: Ink) {
        val members = mutableListOf(first)
        var minX = first.minX; var maxX = first.maxX
        var minY = first.minY; var maxY = first.maxY

        /** Height of the tallest stroke: a stable measure of letter size for spacing rules. */
        val letterHeight = maxOf(first.height, 1f)

        val height get() = maxY - minY

        fun add(ink: Ink) {
            members += ink
            minX = minOf(minX, ink.minX); maxX = maxOf(maxX, ink.maxX)
            minY = minOf(minY, ink.minY); maxY = maxOf(maxY, ink.maxY)
        }

        fun absorb(other: Line) = other.members.forEach(::add)

        fun accepts(centerY: Float, x0: Float, x1: Float): Boolean {
            val reach = WORD_GAP * letterHeight
            return centerY in minY..maxY && x0 <= maxX + reach && x1 >= minX - reach
        }
    }

    private class RecognizedLine(val line: Line, val candidates: List<String>)

    private class Block(first: RecognizedLine) {
        val lines = mutableListOf(first)
        var minX = first.line.minX; var maxX = first.line.maxX
        var minY = first.line.minY; var maxY = first.line.maxY

        fun add(l: RecognizedLine) {
            lines += l
            minX = minOf(minX, l.line.minX); maxX = maxOf(maxX, l.line.maxX)
            minY = minOf(minY, l.line.minY); maxY = maxOf(maxY, l.line.maxY)
        }

        fun accepts(l: RecognizedLine): Boolean {
            val h = lines.map { it.line.height }.average().toFloat()
            val gap = l.line.minY - maxY
            return gap > -0.3f * h && gap < LINE_GAP * h && l.line.minX < maxX && l.line.maxX > minX
        }
    }

    /** Request: {"keepLineBreaks":bool,"strokes":[{"id":..,"points":[x0,y0,x1,y1,..]}]} in scene units. */
    suspend fun recognize(requestJson: String): String {
        val request = JSONObject(requestJson)
        val keepLineBreaks = request.optBoolean("keepLineBreaks", true)
        val strokesJson = request.getJSONArray("strokes")
        val inks = (0 until strokesJson.length()).mapNotNull { i ->
            val s = strokesJson.getJSONObject(i)
            val pts = s.getJSONArray("points")
            if (pts.length() < 2) return@mapNotNull null
            val xy = FloatArray(pts.length()) { pts.getDouble(it).toFloat() }
            // Excalidraw doesn't keep timings; ML Kit only needs them to be in writing order.
            val t = LongArray(xy.size / 2) { k -> i * 1000L + k * 8L }
            Ink(s.getString("id"), i, Stroke(xy, t))
        }
        if (inks.isEmpty()) return error("Write with the pen first.")
        if (!Recognizer.isModelDownloaded()) {
            return error("The handwriting model isn't downloaded yet. Open Pen to Text and download it.")
        }

        var context = ""
        val recognized = groupIntoLines(inks)
            .sortedWith(compareBy({ it.minY }, { it.minX }))
            .mapNotNull { line ->
                val margin = line.letterHeight * 0.25f
                val candidates = Recognizer.recognizeLine(
                    line.members.map { it.stroke },
                    line.minX - margin,
                    line.minY - margin,
                    WritingArea(line.maxX - line.minX + 2 * margin, line.height + 2 * margin),
                    context,
                )
                candidates.firstOrNull()?.let { best ->
                    context = "$context $best".trim()
                    RecognizedLine(line, candidates)
                }
            }
        if (recognized.isEmpty()) return error("Couldn't read that. Try writing a little larger.")

        val blocks = mutableListOf<Block>()
        for (line in recognized) {
            blocks.firstOrNull { it.accepts(line) }?.add(line) ?: blocks.add(Block(line))
        }

        val out = JSONArray()
        for (block in blocks) {
            val lineHeight = block.lines.map { it.line.height }.average().toFloat()
            val fontSize = (lineHeight / WRITING_TO_FONT).roundToInt().coerceIn(8, 400)
            val text = block.lines.joinToString(if (keepLineBreaks) "\n" else " ") { it.candidates.first() }
            val alternatives = if (block.lines.size == 1) {
                block.lines[0].candidates.drop(1).filter { it != text }.distinct().take(4)
            } else {
                emptyList()
            }
            out.put(
                JSONObject()
                    .put("ids", JSONArray(block.lines.flatMap { l -> l.line.members.map { it.id } }))
                    .put("x", block.minX.toDouble())
                    .put("y", (block.minY - 0.15f * fontSize).toDouble())
                    .put("fontSize", fontSize)
                    .put("text", text)
                    .put("alternatives", JSONArray(alternatives)),
            )
        }
        return JSONObject().put("blocks", out).toString()
    }

    private fun groupIntoLines(inks: List<Ink>): List<Line> {
        val lines = mutableListOf<Line>()
        // Tall strokes first, so each line's height is set before dots and dashes are placed.
        for (ink in inks.sortedByDescending { it.height }) {
            lines.firstOrNull { it.accepts(ink.centerY, ink.minX, ink.maxX) }?.add(ink) ?: lines.add(Line(ink))
        }
        // Words of one line can start as separate lines when the far one is placed first.
        var merged = true
        while (merged) {
            merged = false
            outer@ for (a in lines) for (b in lines) {
                if (a !== b && a.accepts((b.minY + b.maxY) / 2, b.minX, b.maxX) &&
                    (b.minY + b.maxY) / 2 in a.minY..a.maxY
                ) {
                    a.absorb(b)
                    lines.remove(b)
                    merged = true
                    break@outer
                }
            }
        }
        lines.forEach { line -> line.members.sortBy { it.order } }
        return lines
    }

    private fun error(message: String) = JSONObject().put("error", message).toString()

    /** Gap between words, in letter heights, that still counts as the same line. */
    private const val WORD_GAP = 2.5f

    /** Gap between lines, in line heights, that still counts as the same paragraph. */
    private const val LINE_GAP = 0.9f

    /** Handwriting from top of tall letters to bottom of descenders, relative to the font size. */
    private const val WRITING_TO_FONT = 0.85f
}
