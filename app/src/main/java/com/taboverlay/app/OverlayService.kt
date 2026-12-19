package com.taboverlay.app

import android.app.*
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.util.TypedValue
import android.view.*
import android.widget.*

class OverlayService : Service() {

    private lateinit var wm: WindowManager
    private lateinit var canvas: DrawingView
    private lateinit var root: FrameLayout
    private lateinit var toolbar: LinearLayout
    private lateinit var tParams: WindowManager.LayoutParams
    private lateinit var cParams: WindowManager.LayoutParams

    override fun onBind(i: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        startForegroundNotif()
        buildUI()
    }

    private fun buildUI() {
        // ---- Canvas window (full screen, transparent, pass-through for finger) ----
        canvas = DrawingView(this)
        cParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.START }
        wm.addView(canvas, cParams)

        // ---- Toolbar window (draggable, liquid glass) ----
        toolbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#B3202020")) // translucent glass
                cornerRadius = dp(28f).toFloat()
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
        }
        tParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL; y = dp(8) }

        addTool("PEN", DrawingView.Tool.PEN)
        addTool("HL", DrawingView.Tool.HIGHLIGHTER)
        addTool("ER", DrawingView.Tool.ERASER)
        addTool("PTR", DrawingView.Tool.POINTER)
        addColor(Color.BLACK); addColor(Color.RED); addColor(Color.BLUE); addColor(Color.GREEN); addColor(Color.YELLOW)
        addBtn("UNDO") { canvas.undo() }
        addBtn("CLR") { canvas.clearAll() }
        addBtn("X") { stopSelf() }

        // intensity slider
        val sb = SeekBar(this).apply {
            max = 40; progress = 8
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(s: SeekBar?, p: Int, u: Boolean) { canvas.intensity = p.toFloat().coerceAtLeast(1f) }
                override fun onStartTrackingTouch(s: SeekBar?) {}
                override fun onStopTrackingTouch(s: SeekBar?) {}
            })
        }
        toolbar.addView(sb, LinearLayout.LayoutParams(dp(120), LinearLayout.LayoutParams.WRAP_CONTENT))

        // drag handler
        var dx = 0f; var dy = 0f; var ox = 0; var oy = 0
        toolbar.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> { dx = e.rawX; dy = e.rawY; ox = tParams.x; oy = tParams.y; true }
                MotionEvent.ACTION_MOVE -> { tParams.x = ox + (e.rawX - dx).toInt(); tParams.y = oy + (e.rawY - dy).toInt(); wm.updateViewLayout(toolbar, tParams); true }
                else -> false
            }
        }
        wm.addView(toolbar, tParams)
    }

    private fun addTool(label: String, t: DrawingView.Tool) = addBtn(label) { canvas.tool = t }
    private fun addColor(c: Int) = addBtn("●") { canvas.color = c }

    private fun addBtn(label: String, onClick: () -> Unit) {
        val b = Button(this).apply {
            text = label; textSize = 11f; setTextColor(Color.WHITE)
            setPadding(dp(6), 0, dp(6), 0)
            background = GradientDrawable().apply { setColor(Color.parseColor("#22FFFFFF")); cornerRadius = dp(14f).toFloat() }
            setOnClickListener { onClick() }
        }
        toolbar.addView(b, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, dp(34)).apply { marginEnd = dp(4) })
    }

    private fun dp(v: Int) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics).toInt()
    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics).toInt()

    private fun startForegroundNotif() {
        val ch = "overlay"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            (getSystemService(NotificationManager::class.java)).createNotificationChannel(
                NotificationChannel(ch, "TabOverlay", NotificationManager.IMPORTANCE_LOW))
        }
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        val n = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
            Notification.Builder(this, ch).setContentTitle("TabOverlay active").setSmallIcon(android.R.drawable.ic_menu_edit).setContentIntent(pi).build()
        else Notification.Builder(this).setContentTitle("TabOverlay active").setSmallIcon(android.R.drawable.ic_menu_edit).build()
        startForeground(1, n)
    }

    override fun onDestroy() {
        super.onDestroy()
        try { wm.removeView(canvas) } catch (e: Exception) {}
        try { wm.removeView(toolbar) } catch (e: Exception) {}
    }
}
