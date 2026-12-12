package app.pentotext

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.webkit.ConsoleMessage
import android.webkit.JavascriptInterface
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.webkit.WebViewAssetLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/**
 * Excalidraw, bundled in the app and running offline. Pen strokes written on the canvas are
 * recognised on the device and replaced by Excalifont text elements in the same place.
 */
class ExcalidrawActivity : ComponentActivity() {

    private lateinit var webView: WebView
    private lateinit var prefs: Prefs

    private var fileChooserCallback: ValueCallback<Array<Uri>>? = null
    private val openDocument = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        fileChooserCallback?.onReceiveValue(uri?.let { arrayOf(it) })
        fileChooserCallback = null
    }

    private var pendingSave: Pair<Int, String>? = null
    private val createDocument = registerForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        val (id, json) = pendingSave ?: return@registerForActivityResult
        pendingSave = null
        lifecycleScope.launch {
            val saved = uri != null && runCatching {
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) }
                }
            }.isSuccess
            reply(id, JSONObject().put("saved", saved).toString())
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = Prefs(this)
        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse? =
                    assetLoader.shouldInterceptRequest(request.url)

                override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                    if (request.url.host == HOST) return false
                    // Help links etc. open in the browser, never inside this WebView, so no outside
                    // page can reach the bridge.
                    runCatching { startActivity(Intent(Intent.ACTION_VIEW, request.url)) }
                    return true
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onConsoleMessage(message: ConsoleMessage): Boolean {
                    Log.i("PenExcalidraw", "${message.messageLevel()}: ${message.message()} (${message.sourceId()}:${message.lineNumber()})")
                    return true
                }

                override fun onShowFileChooser(
                    view: WebView,
                    callback: ValueCallback<Array<Uri>>,
                    params: FileChooserParams,
                ): Boolean {
                    fileChooserCallback?.onReceiveValue(null)
                    fileChooserCallback = callback
                    openDocument.launch(arrayOf("*/*"))
                    return true
                }
            }
            addJavascriptInterface(Bridge(), "PenBridge")
        }
        setContentView(webView)
        webView.loadUrl("https://$HOST/assets/excalidraw/index.html")
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }

    private fun reply(id: Int, json: String) {
        webView.post { webView.evaluateJavascript("window.__penReply($id, ${JSONObject.quote(json)})", null) }
    }

    /** Called from Excalidraw's JavaScript, on a background thread. */
    private inner class Bridge {
        @JavascriptInterface
        fun recognize(id: Int, json: String) {
            lifecycleScope.launch {
                val result = try {
                    CanvasInk.recognize(json)
                } catch (e: Exception) {
                    JSONObject().put("error", "Recognition failed: ${e.message}").toString()
                }
                reply(id, result)
            }
        }

        @JavascriptInterface
        fun saveFile(id: Int, json: String) {
            val scene = JSONObject(json).getString("json")
            runOnUiThread {
                pendingSave = id to scene
                createDocument.launch("drawing.excalidraw")
            }
        }

        @JavascriptInterface
        fun keepLineBreaks(): Boolean = prefs.keepLineBreaks

        @JavascriptInterface
        fun setKeepLineBreaks(keep: Boolean) {
            prefs.keepLineBreaks = keep
        }
    }

    companion object {
        private const val HOST = "appassets.androidplatform.net"
    }
}
