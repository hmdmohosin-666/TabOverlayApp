package com.taboverlay.app

import android.content.Context
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View

class DrawingView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class Tool { PEN, HIGHLIGHTER, ERASER, POINTER }

    var tool = Tool.PEN
    var color = Color.BLACK
    var intensity = 8f

    private val strokes = ArrayList<Pair<Path, Paint>>()
    private var lastX = 0f
    private var lastY = 0f

    private val ptrPaint = Paint().apply { color = Color.RED; alpha = 170; isAntiAlias = true }
    private var ptrX = 0f; private var ptrY = 0f; private var ptrOn = false
    private val handler = Handler(Looper.getMainLooper())
    private val ptrHide = Runnable { ptrOn = false; invalidate() }

    init { setLayerType(LAYER_TYPE_SOFTWARE, null) } // eraser CLEAR + pressure er jonno

    override fun onTouchEvent(e: MotionEvent): Boolean {
        val t = e.getToolType(0)
        val isPen = t == MotionEvent.TOOL_TYPE_STYLUS || t == MotionEvent.TOOL_TYPE_ERASER

        // POINTER: temporary dot, auto-flicker after 2.5s. NO drawing.
        if (tool == Tool.POINTER) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    ptrX = e.x; ptrY = e.y; ptrOn = true
                    handler.removeCallbacks(ptrHide)
                    handler.postDelayed(ptrHide, 2500)
                    invalidate(); return true
                }
                MotionEvent.ACTION_MOVE -> { ptrX = e.x; ptrY = e.y; invalidate(); return true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> return true
            }
        }

        // PEN / HIGHLIGHTER / ERASER
        if (isPen) {
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> { lastX = e.x; lastY = e.y; addSegment(e.x, e.y, e.x + 0.1f, e.y + 0.1f, e); return true }
                MotionEvent.ACTION_MOVE -> { addSegment(lastX, lastY, e.x, e.y, e); lastX = e.x; lastY = e.y; return true }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> { return true }
            }
        }

        // FINGER = hand: return false -> underlying app scrolls (bug fix)
        return false
    }

    private fun width(e: MotionEvent): Float {
        val pr = if (e.pressure > 0f) e.pressure.coerceIn(0.2f, 1f) else 0.6f
        return when (tool) {
            Tool.HIGHLIGHTER -> intensity * 4f
            Tool.ERASER -> intensity * 3f
            else -> intensity * pr
        }
    }

    private fun addSegment(x1: Float, y1: Float, x2: Float, y2: Float, e: MotionEvent) {
        val p = Path(); p.moveTo(x1, y1); p.lineTo(x2, y2)
        val paint = Paint().apply {
            isAntiAlias = true; isDither = true
            style = Paint.Style.STROKE; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
            strokeWidth = width(e)
            when (tool) {
                Tool.HIGHLIGHTER -> { this.color = this@DrawingView.color; alpha = 80 }
                Tool.ERASER -> xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
                else -> this.color = this@DrawingView.color
            }
        }
        strokes.add(p to paint)
        invalidate()
    }

    fun clearAll() { strokes.clear(); invalidate() }
    fun undo() { if (strokes.isNotEmpty()) { strokes.removeAt(strokes.lastIndex); invalidate() } }

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        for ((path, paint) in strokes) c.drawPath(path, paint)
        if (ptrOn) c.drawCircle(ptrX, ptrY, 28f, ptrPaint)
    }
}
