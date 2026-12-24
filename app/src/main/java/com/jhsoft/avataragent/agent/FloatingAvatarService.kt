package com.jhsoft.avataragent.agent

import android.app.Service
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.ImageView
import android.widget.Toast
import com.jhsoft.avataragent.MainActivity
import com.jhsoft.avataragent.R
import kotlin.math.abs

class FloatingAvatarService : Service() {
    private var windowManager: WindowManager? = null
    private var avatarView: ImageView? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        val sizePx = (72 * resources.displayMetrics.density).toInt()
        val img = ImageView(this).apply {
            setImageResource(R.drawable.splash_character)
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0F172A"))
                setStroke((3 * resources.displayMetrics.density).toInt(), Color.parseColor("#38BDF8"))
            }
            clipToOutline = true
        }

        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 40
            y = 260
        }

        var initialX = 0
        var initialY = 0
        var touchX = 0f
        var touchY = 0f

        img.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    initialX = params.x
                    initialY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = initialX + (event.rawX - touchX).toInt()
                    params.y = initialY + (event.rawY - touchY).toInt()
                    windowManager?.updateViewLayout(img, params)
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (abs(event.rawX - touchX) < 12 && abs(event.rawY - touchY) < 12) {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                            putExtra("from_floating", true)
                        }
                        startActivity(openIntent)
                    }
                    true
                }
                else -> false
            }
        }

        img.setOnLongClickListener {
            Toast.makeText(this, "Floating Avatar বন্ধ করা হয়েছে", Toast.LENGTH_SHORT).show()
            stopSelf()
            true
        }

        avatarView = img
        windowManager?.addView(img, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        avatarView?.let { windowManager?.removeView(it) }
        avatarView = null
    }
}
