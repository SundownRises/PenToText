package app.pentotext

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

object ClipboardExport {

    /** Excalidraw's font id for Excalifont (FONT_FAMILY.Excalifont in Excalidraw's source). */
    private const val EXCALIFONT = 5

    /** Excalidraw's "M" text size. */
    private const val FONT_SIZE = 20

    fun copyPlainText(context: Context, text: String) {
        clipboard(context).setPrimaryClip(ClipData.newPlainText("Handwriting", text))
    }

    /**
     * Excalidraw's "skeleton" clipboard format: Excalidraw measures the text and fills in every
     * other field itself, which keeps this working across Excalidraw updates.
     */
    fun copyForExcalidraw(context: Context, text: String) {
        clipboard(context).setPrimaryClip(ClipData.newPlainText("Excalidraw text", excalidrawJson(text)))
    }

    fun excalidrawJson(text: String): String {
        val element = JSONObject()
            .put("type", "text")
            .put("x", 0)
            .put("y", 0)
            .put("text", text)
            .put("fontFamily", EXCALIFONT)
            .put("fontSize", FONT_SIZE)
        return JSONObject()
            .put("type", "excalidraw-api/clipboard")
            .put("elements", JSONArray().put(element))
            .toString()
    }

    private fun clipboard(context: Context) =
        context.getSystemService(ClipboardManager::class.java)
}
