package com.snapcopy.app.service

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.snapcopy.app.CopyActivity
import com.snapcopy.app.R
import com.snapcopy.app.brain.TextBrain

// پوپ‌آپ جمع‌وجور شکار: روی برنامه‌های دیگر می‌آید، می‌گوید چه چیزی پیدا شده و خودش بسته می‌شود.
object CatchPopup {

    private var currentView: View? = null
    private val handler = Handler(Looper.getMainLooper())
    private var dismissRunnable: Runnable? = null

    fun show(context: Context, found: TextBrain.Found, duplicate: Boolean = false) {
        if (!Settings.canDrawOverlays(context)) return
        handler.post {
            // اگر بین آماده شدن پاپ‌آپ و نمایشش نگهبان متوقف یا کامل
            // بسته شده باشد، پاپ‌آپ دیگر نشان داده نمی‌شود.
            val prefs = context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("watcher_enabled", true) ||
                prefs.getBoolean("watcher_paused", false)
            ) {
                return@post
            }
            dismiss(context)
            val windowManager =
                context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val view = buildView(context, found, duplicate)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                } else {
                    @Suppress("DEPRECATION")
                    WindowManager.LayoutParams.TYPE_PHONE
                },
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                    WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.BOTTOM or Gravity.RIGHT
                x = dp(context, 16)
                y = dp(context, 76)
                width = context.resources.displayMetrics.widthPixels - dp(context, 80)
            }
            try {
                windowManager.addView(view, params)
                currentView = view
                val runnable = Runnable { dismiss(context) }
                dismissRunnable = runnable
                handler.postDelayed(runnable, 6000)
            } catch (e: Exception) {
                currentView = null
            }
        }
    }

    // توقف موقت و بستن کامل، پاپ‌آپ در حال نمایش را هم می‌بندند.
    fun dismiss(context: Context) {
        dismissRunnable?.let { handler.removeCallbacks(it) }
        dismissRunnable = null
        val view = currentView ?: return
        currentView = null
        try {
            val windowManager =
                context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            windowManager.removeView(view)
        } catch (e: Exception) {
            // اگر قبلاً برداشته شده باشد، کاری لازم نیست.
        }
    }

    private fun buildView(context: Context, found: TextBrain.Found, duplicate: Boolean): View {
        val font = try {
            ResourcesCompat.getFont(context, R.font.estedad_variable)
        } catch (e: Exception) {
            Typeface.DEFAULT
        }

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#EB12263F"), Color.parseColor("#E00B1220"))
            ).apply {
                cornerRadius = dp(context, 22).toFloat()
                setStroke(dp(context, 1), Color.parseColor("#7367E8F9"))
            }
            setPadding(dp(context, 10), dp(context, 8), dp(context, 10), dp(context, 8))
            elevation = dp(context, 10).toFloat()
        }

        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val texts = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0,
                LinearLayout.LayoutParams.WRAP_CONTENT,
                1f
            )
        }
        texts.addView(TextView(context).apply {
            text = if (duplicate) {
                "تکراریه · " + shortTitle(found).removeSuffix(" پیدا شد")
            } else {
                shortTitle(found)
            }
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            typeface = Typeface.create(font, Typeface.BOLD)
            // متن بلند عقب‌جلو می‌رود تا کلش دیده شود.
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            setHorizontallyScrolling(true)
        })
        texts.addView(TextView(context).apply {
            text = if (duplicate) "قبلاً توی لیست ثبت شده" else found.display
            setTextColor(Color.parseColor("#D9E2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            typeface = font
            textDirection = if (found.kind == "چت" || found.kind == "رسید بانکی") {
                View.TEXT_DIRECTION_RTL
            } else {
                View.TEXT_DIRECTION_LTR
            }
            gravity = Gravity.RIGHT
            // متن بلند عقب‌جلو می‌رود تا کلش دیده شود.
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.MARQUEE
            marqueeRepeatLimit = -1
            isSelected = true
            setHorizontallyScrolling(true)
        })

        val copyButton = TextView(context).apply {
            text = "کپی"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = Typeface.create(font, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#0E7490"), Color.parseColor("#06B6D4"))
            ).apply { cornerRadius = dp(context, 99).toFloat() }
            setPadding(dp(context, 14), dp(context, 7), dp(context, 14), dp(context, 7))
            setOnClickListener {
                val intent = Intent(context, CopyActivity::class.java).apply {
                    putExtra(CopyActivity.EXTRA_TEXT, found.copyText)
                    putExtra(CopyActivity.EXTRA_LABEL, found.kind)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
                dismiss(context)
            }
        }

        val closeButton = TextView(context).apply {
            text = "✕"
            setTextColor(Color.parseColor("#BFE2E8F0"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2E94A3B8"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(context, 24), dp(context, 24))
                .apply { marginStart = dp(context, 8) }
            setOnClickListener { dismiss(context) }
        }

        row.addView(texts)
        row.addView(copyButton)
        row.addView(closeButton)
        root.addView(row)

        val timerTrack = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(context, 3)
            ).apply { topMargin = dp(context, 7) }
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 2).toFloat()
                setColor(Color.parseColor("#4094A3B8"))
            }
        }
        val timerBar = View(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(context, 3), 1f)
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 2).toFloat()
                setColor(Color.parseColor("#FBBF24"))
            }
            pivotX = 0f
        }
        timerTrack.addView(timerBar)
        root.addView(timerTrack)
        timerBar.animate()
            .scaleX(0f)
            .setDuration(6000)
            .start()

        return root
    }

    private fun shortTitle(found: TextBrain.Found): String {
        return when (found.kind) {
            "شماره کارت" -> {
                val bank = found.detail.removePrefix("بانک ").trim()
                if (bank.isNotEmpty() && bank != "کارت بانکی") {
                    "کارت $bank پیدا شد"
                } else {
                    "شماره کارت پیدا شد"
                }
            }
            "شماره شبا" -> "شبا پیدا شد"
            "شماره موبایل" -> "موبایل پیدا شد"
            "رسید بانکی" -> "رسید بانکی پیدا شد"
            "چت" -> if (found.detail.isNotEmpty()) {
                "چت ${found.detail} ثبت شد"
            } else {
                "چت ثبت شد"
            }
            else -> "${found.kind} پیدا شد"
        }
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
