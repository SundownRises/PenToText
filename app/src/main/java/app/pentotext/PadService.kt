package app.pentotext

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Foreground service that owns the floating pad window and everything written on it. */
class PadService : LifecycleService(), SavedStateRegistryOwner {

    private val savedStateController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private lateinit var prefs: Prefs
    private lateinit var windowManager: WindowManager
    private var overlay: ComposeView? = null
    private val params = WindowManager.LayoutParams(
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.WRAP_CONTENT,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
            WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.START }

    val ink = InkModel()
    var padView: InkSurfaceView? = null
    val bandPx get() = BAND_DP * resources.displayMetrics.density

    var expanded by mutableStateOf(true)
    var text by mutableStateOf(RecognizedText.EMPTY)
    var busy by mutableStateOf(false)
    var status by mutableStateOf<String?>(null)
    var strokeCount by mutableIntStateOf(0)
        private set
    var convertedStrokeCount by mutableIntStateOf(0)
        private set
    var keepLineBreaks by mutableStateOf(true)
        private set
    var padWidthDp by mutableIntStateOf(640)
        private set
    var bandCount by mutableIntStateOf(3)
        private set
    var editing by mutableStateOf<Pair<Int, Int>?>(null)
        private set

    private var posX = 0f
    private var posY = 0f

    override fun onCreate() {
        savedStateController.performAttach()
        savedStateController.performRestore(null)
        super.onCreate()
        prefs = Prefs(this)
        windowManager = getSystemService(WindowManager::class.java)
        keepLineBreaks = prefs.keepLineBreaks
        padWidthDp = prefs.padWidthDp
        bandCount = prefs.bandCount
        posX = prefs.panelX.toFloat()
        posY = prefs.panelY.toFloat()
        ink.onChanged = { strokeCount = ink.strokes.size }

        startInForeground()
        if (!Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Allow \"Display over other apps\" first", Toast.LENGTH_LONG).show()
            stopSelf()
            return
        }
        addOverlay()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_HIDE -> removeOverlay()
            else -> {
                if (overlay == null && Settings.canDrawOverlays(this)) addOverlay()
                expanded = true
            }
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        super.onDestroy()
    }

    /**
     * Takes the window off screen but keeps the writing. Chrome refuses to show its permission prompts
     * while any floating window is visible.
     */
    private fun removeOverlay() {
        cancelEdit()
        overlay?.let { windowManager.removeView(it) }
        overlay = null
        padView = null
    }

    private fun addOverlay() {
        params.x = posX.roundToInt()
        params.y = posY.roundToInt()
        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@PadService)
            setViewTreeSavedStateRegistryOwner(this@PadService)
            setContent { OverlayRoot(this@PadService) }
        }
        windowManager.addView(view, params)
        overlay = view
    }

    // ---- window ----

    fun moveBy(dx: Float, dy: Float) {
        val view = overlay ?: return
        val bounds = windowManager.currentWindowMetrics.bounds
        posX = (posX + dx).coerceIn(0f, (bounds.width() - view.width).coerceAtLeast(0).toFloat())
        posY = (posY + dy).coerceIn(0f, (bounds.height() - view.height).coerceAtLeast(0).toFloat())
        params.x = posX.roundToInt()
        params.y = posY.roundToInt()
        windowManager.updateViewLayout(view, params)
    }

    fun savePosition() {
        prefs.panelX = params.x
        prefs.panelY = params.y
    }

    private var resizeStartWidth = 0
    private var resizeStartBands = 0

    fun beginResize() {
        resizeStartWidth = padWidthDp
        resizeStartBands = bandCount
    }

    fun resizeTo(totalDxPx: Float, totalDyPx: Float) {
        val density = resources.displayMetrics.density
        padWidthDp = (resizeStartWidth + totalDxPx / density).roundToInt().coerceIn(360, 1400)
        bandCount = (resizeStartBands + (totalDyPx / bandPx).roundToInt()).coerceIn(2, 8)
    }

    fun endResize() {
        prefs.padWidthDp = padWidthDp
        prefs.bandCount = bandCount
    }

    /** The panel only takes keyboard focus while a word is being edited, so the app below keeps it otherwise. */
    private fun setFocusable(focusable: Boolean) {
        val view = overlay ?: return
        params.flags = if (focusable) {
            params.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            params.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        windowManager.updateViewLayout(view, params)
    }

    fun collapse() {
        cancelEdit()
        expanded = false
    }

    // ---- writing and text ----

    fun convert() {
        if (busy || ink.strokes.isEmpty()) return
        cancelEdit()
        busy = true
        status = null
        val lines = ink.linesByBand(bandPx)
        val strokesNow = ink.strokes.size
        val widthPx = padWidthDp * resources.displayMetrics.density
        lifecycleScope.launch {
            try {
                if (!Recognizer.isModelDownloaded()) {
                    status = "The handwriting model isn't downloaded yet. Open Pen to Text and download it."
                    return@launch
                }
                text = Recognizer.recognize(lines, widthPx, bandPx)
                convertedStrokeCount = strokesNow
                if (text.isEmpty) status = "Couldn't read that. Try writing a little larger."
            } catch (e: Exception) {
                status = "Recognition failed: ${e.message}"
            } finally {
                busy = false
            }
        }
    }

    fun clearAll() {
        cancelEdit()
        ink.clear()
        padView?.redrawAll()
        text = RecognizedText.EMPTY
        convertedStrokeCount = 0
        status = null
    }

    fun updateKeepLineBreaks(keep: Boolean) {
        keepLineBreaks = keep
        prefs.keepLineBreaks = keep
    }

    fun copy(forExcalidraw: Boolean) {
        val output = text.render(keepLineBreaks)
        if (output.isBlank()) return
        if (forExcalidraw) ClipboardExport.copyForExcalidraw(this, output)
        else ClipboardExport.copyPlainText(this, output)
        clearAll()
        Toast.makeText(
            this,
            if (forExcalidraw) "Copied for Excalidraw" else "Text copied",
            Toast.LENGTH_SHORT,
        ).show()
    }

    fun startEdit(line: Int, index: Int) {
        editing = line to index
        setFocusable(true)
    }

    fun applyEdit(newText: String) {
        val (line, index) = editing ?: return
        text = text.replaceWord(line, index, newText)
        cancelEdit()
    }

    fun cancelEdit() {
        if (editing == null) return
        editing = null
        setFocusable(false)
    }

    // ---- notification ----

    private fun startInForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Writing pad", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Shown while the floating writing pad is running"
            },
        )
        val openApp = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_pen)
            .setContentTitle("Writing pad is running")
            .setContentText("Hide it if Chrome says to close overlays. Your writing is kept.")
            .setContentIntent(openApp)
            .setOngoing(true)
            .addAction(Notification.Action.Builder(null, "Show pad", serviceIntent(ACTION_SHOW, 1)).build())
            .addAction(Notification.Action.Builder(null, "Hide pad", serviceIntent(ACTION_HIDE, 3)).build())
            .addAction(Notification.Action.Builder(null, "Quit", serviceIntent(ACTION_STOP, 2)).build())
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun serviceIntent(action: String, requestCode: Int) = PendingIntent.getService(
        this,
        requestCode,
        Intent(this, PadService::class.java).setAction(action),
        PendingIntent.FLAG_IMMUTABLE,
    )

    companion object {
        /** Height of one ruled writing line. */
        const val BAND_DP = 96f

        private const val CHANNEL = "pad"
        private const val NOTIFICATION_ID = 1
        const val ACTION_SHOW = "app.pentotext.SHOW"
        const val ACTION_STOP = "app.pentotext.STOP"
        const val ACTION_HIDE = "app.pentotext.HIDE"

        fun show(context: Context) {
            ContextCompat.startForegroundService(
                context, Intent(context, PadService::class.java).setAction(ACTION_SHOW),
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, PadService::class.java))
        }
    }
}
