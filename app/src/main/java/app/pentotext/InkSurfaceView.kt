package app.pentotext

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.MotionEvent
import android.view.SurfaceHolder
import android.view.SurfaceView
import androidx.graphics.lowlatency.CanvasFrontBufferedRenderer

/**
 * Stylus-only writing surface.
 *
 * The stroke being drawn goes to a front-buffered layer (drawn straight to the display buffer, the
 * lowest-latency path Android offers); finished strokes are committed to the normal layer.
 * Finger and palm touches are swallowed so they never draw or reach the app underneath.
 */
@SuppressLint("ViewConstructor")
class InkSurfaceView(
    context: Context,
    private val model: InkModel,
    private val bandHeightPx: Float,
) : SurfaceView(context) {

    private val density = resources.displayMetrics.density

    private val inkPaint = Paint().apply {
        color = Color.rgb(0x1E, 0x1E, 0x1E)
        style = Paint.Style.STROKE
        strokeWidth = 2.4f * density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        isAntiAlias = true
    }
    private val rulePaint = Paint().apply {
        color = Color.rgb(0xC9, 0xD6, 0xE3)
        strokeWidth = 1f * density
    }
    private val paperColor = Color.rgb(0xFF, 0xFD, 0xF7)

    private val callback = object : CanvasFrontBufferedRenderer.Callback<FloatArray> {
        override fun onDrawFrontBufferedLayer(
            canvas: Canvas,
            bufferWidth: Int,
            bufferHeight: Int,
            param: FloatArray,
        ) {
            canvas.drawColor(Color.TRANSPARENT, BlendMode.CLEAR)
            drawStroke(canvas, param)
        }

        override fun onDrawMultiBufferedLayer(
            canvas: Canvas,
            bufferWidth: Int,
            bufferHeight: Int,
            params: Collection<FloatArray>,
        ) {
            // Always repaint everything from the model, so the result never depends on what the
            // buffer held before.
            canvas.drawColor(paperColor)
            var y = bandHeightPx * BASELINE
            while (y < bufferHeight) {
                canvas.drawLine(0f, y, bufferWidth.toFloat(), y, rulePaint)
                y += bandHeightPx
            }
            for (stroke in model.strokes) drawStroke(canvas, stroke.xy)
        }
    }

    private val renderer = CanvasFrontBufferedRenderer(this, callback)

    private var activePointerId = NO_POINTER
    private val xy = FloatList()
    private val times = LongList()

    init {
        holder.addCallback(object : SurfaceHolder.Callback {
            override fun surfaceCreated(holder: SurfaceHolder) = Unit
            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                post { redrawAll() }
            }
            override fun surfaceDestroyed(holder: SurfaceHolder) = Unit
        })
    }

    fun redrawAll() {
        renderer.renderMultiBufferedLayer(emptyList())
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                val index = event.actionIndex
                if (activePointerId == NO_POINTER &&
                    event.getToolType(index) == MotionEvent.TOOL_TYPE_STYLUS
                ) {
                    activePointerId = event.getPointerId(index)
                    requestUnbufferedDispatch(event)
                    xy.clear()
                    times.clear()
                    addPoint(event.getX(index), event.getY(index), event.eventTime)
                    renderer.renderFrontBufferedLayer(xy.toArray())
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (activePointerId == NO_POINTER) return true
                val index = event.findPointerIndex(activePointerId)
                if (index < 0) return true
                for (h in 0 until event.historySize) {
                    addPoint(
                        event.getHistoricalX(index, h),
                        event.getHistoricalY(index, h),
                        event.getHistoricalEventTime(h),
                    )
                }
                addPoint(event.getX(index), event.getY(index), event.eventTime)
                renderer.renderFrontBufferedLayer(xy.toArray())
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP -> {
                if (activePointerId != NO_POINTER &&
                    event.getPointerId(event.actionIndex) == activePointerId
                ) {
                    // FLAG_CANCELED: the system decided this pointer was a palm after all.
                    if (event.flags and MotionEvent.FLAG_CANCELED != 0) cancelStroke() else finishStroke()
                }
            }

            MotionEvent.ACTION_CANCEL -> if (activePointerId != NO_POINTER) cancelStroke()
        }
        return true
    }

    private fun addPoint(x: Float, y: Float, t: Long) {
        xy.add(x)
        xy.add(y)
        times.add(t)
    }

    private fun finishStroke() {
        activePointerId = NO_POINTER
        model.add(Stroke(xy.toArray(), times.toArray()))
        renderer.commit()
    }

    private fun cancelStroke() {
        activePointerId = NO_POINTER
        renderer.cancel()
        redrawAll()
    }

    private fun drawStroke(canvas: Canvas, points: FloatArray) {
        if (points.size < 2) return
        if (points.size == 2) {
            canvas.drawPoint(points[0], points[1], inkPaint)
            return
        }
        val path = Path()
        path.moveTo(points[0], points[1])
        for (i in 2 until points.size step 2) path.lineTo(points[i], points[i + 1])
        canvas.drawPath(path, inkPaint)
    }

    override fun onDetachedFromWindow() {
        renderer.release(true)
        super.onDetachedFromWindow()
    }

    private class FloatList {
        private var data = FloatArray(512)
        private var size = 0
        fun add(v: Float) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = v
        }
        fun clear() { size = 0 }
        fun toArray(): FloatArray = data.copyOf(size)
    }

    private class LongList {
        private var data = LongArray(256)
        private var size = 0
        fun add(v: Long) {
            if (size == data.size) data = data.copyOf(size * 2)
            data[size++] = v
        }
        fun clear() { size = 0 }
        fun toArray(): LongArray = data.copyOf(size)
    }

    companion object {
        private const val NO_POINTER = -1

        /** Where the ruled line sits inside each band, leaving room below it for descenders. */
        const val BASELINE = 0.72f
    }
}
