package app.pentotext

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.DigitalInkRecognition
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModel
import com.google.mlkit.vision.digitalink.DigitalInkRecognitionModelIdentifier
import com.google.mlkit.vision.digitalink.DigitalInkRecognizer
import com.google.mlkit.vision.digitalink.DigitalInkRecognizerOptions
import com.google.mlkit.vision.digitalink.Ink
import com.google.mlkit.vision.digitalink.RecognitionContext
import com.google.mlkit.vision.digitalink.WritingArea
import kotlinx.coroutines.tasks.await

/** On-device English handwriting recognition. The model is downloaded once, then works offline. */
object Recognizer {

    private val model: DigitalInkRecognitionModel by lazy {
        val id = DigitalInkRecognitionModelIdentifier.fromLanguageTag("en-US")
            ?: error("English handwriting model not available")
        DigitalInkRecognitionModel.builder(id).build()
    }

    private var client: DigitalInkRecognizer? = null

    private fun client(): DigitalInkRecognizer =
        client ?: DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())
            .also { client = it }

    suspend fun isModelDownloaded(): Boolean =
        RemoteModelManager.getInstance().isModelDownloaded(model).await()

    suspend fun downloadModel() {
        RemoteModelManager.getInstance().download(model, DownloadConditions.Builder().build()).await()
    }

    /**
     * Recognises one line of writing (ML Kit is built for single lines). Points are shifted by
     * [originX]/[originY] so the line starts at the writing area's corner. Returns readings, best first.
     */
    suspend fun recognizeLine(
        strokes: List<Stroke>,
        originX: Float,
        originY: Float,
        area: WritingArea,
        preContext: String,
    ): List<String> {
        val ink = Ink.builder().apply {
            for (stroke in strokes) {
                val sb = Ink.Stroke.builder()
                for (i in 0 until stroke.pointCount) {
                    sb.addPoint(Ink.Point.create(stroke.xy[2 * i] - originX, stroke.xy[2 * i + 1] - originY, stroke.t[i]))
                }
                addStroke(sb.build())
            }
        }.build()
        val context = RecognitionContext.builder()
            .setPreContext(preContext.takeLast(20))
            .setWritingArea(area)
            .build()
        return client().recognize(ink, context).await().candidates.map { it.text }.filter { it.isNotBlank() }
    }

    /** The floating pad: one recognised line per ruled band, top to bottom. */
    suspend fun recognize(lines: List<List<Stroke>>, padWidthPx: Float, bandHeightPx: Float): RecognizedText {
        val result = mutableListOf<List<Word>>()
        var context = ""
        for (strokes in lines) {
            val top = (strokes.first().centerY() / bandHeightPx).toInt() * bandHeightPx
            val candidates = recognizeLine(strokes, 0f, top, WritingArea(padWidthPx, bandHeightPx), context)
            val words = RecognizedText.lineFromCandidates(candidates)
            if (words.isNotEmpty()) {
                result += words
                context = (context + " " + words.joinToString(" ") { it.text }).trim()
            }
        }
        return RecognizedText(result)
    }
}
