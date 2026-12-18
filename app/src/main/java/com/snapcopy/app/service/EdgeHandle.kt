package com.snapcopy.app.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import com.snapcopy.app.CopyActivity
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R
import kotlin.math.abs

// دکمهٔ جمع‌وجور لبهٔ صفحه: همیشه روی برنامه‌های دیگر می‌ماند،
// با کشیدن جابه‌جا می‌شود و با ضربه منوی سریع اسنپ‌کپی را باز می‌کند.
object EdgeHandle {

    private val handler = Handler(Looper.getMainLooper())
    private var handleView: View? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var scrimView: View? = null
    private var menuView: View? = null
    private var onStopWatcher: (() -> Unit)? = null
    // حین خاموش/روشن شدن نگهبان از منو، دکمه‌های دیگر و تازه‌سازی منو
    // نباید وسط کار بیایند؛ وگرنه برنامه با سوییچ روشن باز می‌شود ولی
    // نگهبان همان لحظه خاموش می‌شود و سوییچ دروغ می‌گوید.
    private var menuTogglePending = false

    fun show(context: Context, stopWatcher: () -> Unit) {
        onStopWatcher = stopWatcher
        if (!Settings.canDrawOverlays(context)) return
        handler.post {
            val appContext = context.applicationContext
            val existingView = handleView
            val existingParams = handleParams
            if (existingView != null && existingParams != null) {
                // بعد از چرخش گوشی یا عوض شدن اندازهٔ صفحه، دکمه نباید
                // بیرون صفحه بماند؛ جایش داخل صفحه نگه داشته می‌شود.
                val maxY = (appContext.resources.displayMetrics.heightPixels -
                    dp(appContext, 50)).coerceAtLeast(0)
                val clampedY = existingParams.y.coerceIn(0, maxY)
                if (clampedY != existingParams.y) {
                    existingParams.y = clampedY
                    try {
                        val windowManager = appContext.getSystemService(
                            Context.WINDOW_SERVICE
                        ) as WindowManager
                        windowManager.updateViewLayout(existingView, existingParams)
                    } catch (e: Exception) {
                        // اگر پنجره هم‌زمان بسته شده باشد، کاری لازم نیست.
                    }
                }
                return@post
            }
            val windowManager =
                appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val view = buildHandle(appContext)
            val prefs = appContext.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            val screenHeight = appContext.resources.displayMetrics.heightPixels
            val savedY = prefs.getInt("edge_handle_y", screenHeight / 3)
            val params = overlayParams(
                width = dp(appContext, 50),
                height = dp(appContext, 50)
            ).apply {
                gravity = Gravity.TOP or Gravity.RIGHT
                x = 0
                y = savedY.coerceIn(0, (screenHeight - dp(appContext, 50)).coerceAtLeast(0))
            }
            try {
                windowManager.addView(view, params)
                handleView = view
                handleParams = params
            } catch (e: Exception) {
                handleView = null
                handleParams = null
            }
        }
    }

    fun hide(context: Context) {
        handler.post {
            val appContext = context.applicationContext
            closeMenu(appContext)
            val view = handleView ?: return@post
            handleView = null
            handleParams = null
            try {
                val windowManager =
                    appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
                windowManager.removeView(view)
            } catch (e: Exception) {
                // اگر قبلاً برداشته شده باشد، کاری لازم نیست.
            }
        }
    }

    // اگر منو باز است، آخرین شکارش تازه می‌شود.
    fun refresh(context: Context) {
        handler.post {
            if (menuView != null && !menuTogglePending) {
                val appContext = context.applicationContext
                closeMenu(appContext)
                openMenu(appContext)
            }
        }
    }

    private fun buildHandle(context: Context): View {
        val root = FrameLayout(context).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.parseColor("#0891B2"),
                    Color.parseColor("#22D3EE"),
                    Color.parseColor("#22C55E")
                )
            ).apply {
                // سمت راست به لبهٔ صفحه چسبیده و سمت چپ گرد است.
                cornerRadii = floatArrayOf(
                    dp(context, 18).toFloat(), dp(context, 18).toFloat(),
                    0f, 0f,
                    0f, 0f,
                    dp(context, 18).toFloat(), dp(context, 18).toFloat()
                )
                setStroke(dp(context, 2), Color.parseColor("#4ADE80"))
            }
            elevation = dp(context, 12).toFloat()
            contentDescription = "منوی اسنپ‌کپی"
        }

        val frame = FrameLayout(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 9).toFloat()
                setColor(Color.TRANSPARENT)
                setStroke(dp(context, 3), Color.WHITE)
            }
            layoutParams = FrameLayout.LayoutParams(dp(context, 28), dp(context, 28)).apply {
                gravity = Gravity.CENTER
            }
        }
        frame.addView(View(context).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(context, 4).toFloat()
                setColor(Color.WHITE)
            }
            layoutParams = FrameLayout.LayoutParams(dp(context, 12), dp(context, 12)).apply {
                gravity = Gravity.CENTER
            }
        })
        root.addView(frame)

        var downRawY = 0f
        var startY = 0
        var dragging = false
        root.setOnTouchListener { view, event ->
            val params = handleParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = event.rawY
                    startY = params.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - downRawY
                    if (abs(dy) > dp(context, 8)) dragging = true
                    if (dragging) {
                        val maxY = (context.resources.displayMetrics.heightPixels -
                            dp(context, 50)).coerceAtLeast(0)
                        params.y = (startY + dy.toInt()).coerceIn(0, maxY)
                        try {
                            val windowManager = context.getSystemService(
                                Context.WINDOW_SERVICE
                            ) as WindowManager
                            windowManager.updateViewLayout(view, params)
                        } catch (e: Exception) {
                            // اگر پنجره هم‌زمان بسته شده باشد، کشیدن بی‌اثر می‌شود.
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
                            .edit().putInt("edge_handle_y", params.y).apply()
                    } else {
                        toggleMenu(context)
                    }
                    true
                }
                MotionEvent.ACTION_CANCEL -> true
                else -> false
            }
        }
        return root
    }

    private fun toggleMenu(context: Context) {
        if (menuView == null) openMenu(context) else closeMenu(context)
    }

    private fun openMenu(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val scrim = View(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { closeMenu(context) }
        }
        val scrimParams = overlayParams(
            width = WindowManager.LayoutParams.MATCH_PARENT,
            height = WindowManager.LayoutParams.MATCH_PARENT
        ).apply { gravity = Gravity.TOP or Gravity.RIGHT }

        val menu = buildMenu(context)
        val handleY = handleParams?.y ?: context.resources.displayMetrics.heightPixels / 3
        // ارتفاع واقعی منو اندازه گرفته می‌شود تا با فونت بزرگ یا صفحهٔ
        // کوتاه، پایین منو از صفحه بیرون نزند و دکمه‌هایش بریده نشوند.
        menu.measure(
            View.MeasureSpec.makeMeasureSpec(dp(context, 240), View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val maxY = (context.resources.displayMetrics.heightPixels -
            menu.measuredHeight - dp(context, 12)).coerceAtLeast(dp(context, 12))
        val menuParams = overlayParams(
            width = dp(context, 240),
            height = WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or Gravity.RIGHT
            x = dp(context, 58)
            y = handleY.coerceIn(dp(context, 12), maxY)
        }

        try {
            windowManager.addView(scrim, scrimParams)
            scrimView = scrim
            windowManager.addView(menu, menuParams)
            menuView = menu
        } catch (e: Exception) {
            closeMenu(context)
        }
    }

    private fun closeMenu(context: Context) {
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        menuView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                // اگر قبلاً برداشته شده باشد، کاری لازم نیست.
            }
        }
        scrimView?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (e: Exception) {
                // اگر قبلاً برداشته شده باشد، کاری لازم نیست.
            }
        }
        menuView = null
        scrimView = null
    }

    private fun buildMenu(context: Context): View {
        val font = try {
            ResourcesCompat.getFont(context, R.font.estedad_variable)
        } catch (e: Exception) {
            Typeface.DEFAULT
        }
        val prefs = context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
        val lastResult = prefs.getString("last_result", "") ?: ""
        val lastCopy = prefs.getString("last_copy_text", "") ?: ""

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_RTL
            // پس‌زمینه فقط کمی آبی دارد تا منو قشنگ بماند و آبی‌اش زیاد نشود.
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor("#F2162433"), Color.parseColor("#F20B1220"))
            ).apply {
                cornerRadius = dp(context, 24).toFloat()
                setStroke(dp(context, 1), Color.parseColor("#5922D3EE"))
            }
            setPadding(dp(context, 16), dp(context, 14), dp(context, 16), dp(context, 16))
            elevation = dp(context, 16).toFloat()
        }

        var watcherOn = prefs.getBoolean("watcher_enabled", true)

        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val titles = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        val watcherTitle = text(
            context, font, "نگهبان", 17f, Color.parseColor("#4ADE80"), true
        )
        val watcherStatus = text(
            context, font, "● روشنه", 11f, Color.parseColor("#86EFAC"), false
        )
        titles.addView(watcherTitle)
        titles.addView(watcherStatus)
        header.addView(titles)

        val switchThumb = TextView(context).apply {
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            typeface = Typeface.create(font, Typeface.BOLD)
        }
        val switchTrack = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(context, 68), dp(context, 38))
            elevation = dp(context, 6).toFloat()
            addView(switchThumb)
        }

        fun renderWatcherSwitch() {
            watcherTitle.setTextColor(
                Color.parseColor(if (watcherOn) "#4ADE80" else "#E5E7EB")
            )
            watcherStatus.text = if (watcherOn) "● روشنه" else "○ خاموشه"
            watcherStatus.setTextColor(
                Color.parseColor(if (watcherOn) "#86EFAC" else "#A3A3A3")
            )
            switchTrack.background = if (watcherOn) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#0F766E"), Color.parseColor("#22C55E"))
                ).apply {
                    cornerRadius = dp(context, 99).toFloat()
                    setStroke(dp(context, 2), Color.parseColor("#4ADE80"))
                }
            } else {
                GradientDrawable().apply {
                    cornerRadius = dp(context, 99).toFloat()
                    setColor(Color.parseColor("#262626"))
                    setStroke(dp(context, 1), Color.parseColor("#525252"))
                }
            }
            switchThumb.text = if (watcherOn) "✓" else "×"
            switchThumb.setTextColor(
                Color.parseColor(if (watcherOn) "#15803D" else "#111827")
            )
            switchThumb.background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(
                    Color.parseColor(if (watcherOn) "#FFFFFF" else "#9CA3AF")
                )
            }
            switchThumb.layoutParams = FrameLayout.LayoutParams(
                dp(context, 32), dp(context, 32)
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or
                    if (watcherOn) Gravity.END else Gravity.START
                marginStart = dp(context, 3)
                marginEnd = dp(context, 3)
            }
            switchTrack.contentDescription =
                if (watcherOn) "خاموش کردن نگهبان" else "روشن کردن نگهبان"
        }

        switchTrack.setOnClickListener {
            if (menuTogglePending) return@setOnClickListener
            if (watcherOn) {
                watcherOn = false
                menuTogglePending = true
                renderWatcherSwitch()
                // اول سوییچ خاموش دیده می‌شود، بعد نگهبان و دکمهٔ لبه بسته می‌شوند.
                handler.postDelayed({
                    menuTogglePending = false
                    onStopWatcher?.invoke()
                }, 280L)
            } else if (!hasEssentialPermissions(context)) {
                closeMenu(context)
                openApp(context, search = false)
            } else {
                watcherOn = true
                menuTogglePending = true
                renderWatcherSwitch()
                prefs.edit()
                    .putBoolean("watcher_enabled", true)
                    .putBoolean("watcher_ready", false)
                    .apply()
                try {
                    ContextCompat.startForegroundService(
                        context,
                        Intent(context, ScreenshotService::class.java)
                    )
                    handler.postDelayed({ menuTogglePending = false }, 600L)
                } catch (e: Exception) {
                    watcherOn = false
                    menuTogglePending = false
                    prefs.edit().putBoolean("watcher_enabled", false).apply()
                    renderWatcherSwitch()
                    closeMenu(context)
                    openApp(context, search = false)
                }
            }
        }
        renderWatcherSwitch()
        header.addView(switchTrack)
        root.addView(header)

        root.addView(TextView(context).apply {
            text = if (lastResult.isBlank()) {
                "منتظر اولین شکارم"
            } else {
                lastResult.replace("\n", " · ")
            }
            setTextColor(Color.parseColor("#D9D1D5DB"))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            typeface = font
            isSingleLine = true
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 10) }
        })

        root.addView(
            menuButton(context, font, "باز کردن اسنپ‌کپی", primary = true, prominent = true) {
            closeMenu(context)
            openApp(context, search = false)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 14) }
        })
        root.addView(
            menuButton(context, font, "جستجو", primary = false, prominent = true) {
            closeMenu(context)
            openApp(context, search = true)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 8) }
        })
        if (lastCopy.isNotBlank()) {
            root.addView(menuButton(context, font, "کپی آخرین شکار", primary = false) {
                closeMenu(context)
                val intent = Intent(context, CopyActivity::class.java).apply {
                    putExtra(CopyActivity.EXTRA_TEXT, lastCopy)
                    putExtra(CopyActivity.EXTRA_LABEL, "آخرین شکار")
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(intent)
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(context, 8) }
            })
        }

        return root
    }

    private fun menuButton(
        context: Context,
        font: Typeface?,
        label: String,
        primary: Boolean,
        prominent: Boolean = false,
        onClick: () -> Unit
    ): TextView {
        return TextView(context).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, if (prominent) 14.5f else 12.5f)
            typeface = Typeface.create(font, Typeface.BOLD)
            if (prominent) {
                // فونت استعداد متغیر است؛ وزن ۸۰۰ متن دو دکمهٔ اصلی را بولدتر می‌کند.
                fontVariationSettings = "'wght' 800"
                paint.isFakeBoldText = true
            }
            gravity = Gravity.CENTER
            isSingleLine = true
            background = if (primary) {
                GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(Color.parseColor("#0E7490"), Color.parseColor("#22C55E"))
                ).apply { cornerRadius = dp(context, 99).toFloat() }
            } else {
                GradientDrawable().apply {
                    cornerRadius = dp(context, 99).toFloat()
                    setColor(Color.parseColor("#1E293B"))
                    setStroke(dp(context, 1), Color.parseColor("#475569"))
                }
            }
            val verticalPadding = if (prominent) 12 else 11
            setPadding(
                dp(context, 10), dp(context, verticalPadding),
                dp(context, 10), dp(context, verticalPadding)
            )
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
            setOnClickListener { if (!menuTogglePending) onClick() }
        }
    }

    private fun text(
        context: Context,
        font: Typeface?,
        value: String,
        size: Float,
        color: Int,
        bold: Boolean
    ): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(color)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
            typeface = if (bold) Typeface.create(font, Typeface.BOLD) else font
        }
    }

    private fun hasEssentialPermissions(context: Context): Boolean {
        val galleryPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_IMAGES
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        val galleryGranted = ContextCompat.checkSelfPermission(
            context, galleryPermission
        ) == PackageManager.PERMISSION_GRANTED
        val notificationsGranted =
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
        return galleryGranted && notificationsGranted && Settings.canDrawOverlays(context)
    }

    private fun openApp(context: Context, search: Boolean) {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (search) putExtra(MainActivity.EXTRA_OPEN_SEARCH, true)
        }
        context.startActivity(intent)
    }

    private fun overlayParams(width: Int, height: Int): WindowManager.LayoutParams {
        return WindowManager.LayoutParams(
            width,
            height,
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            } else {
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE
            },
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        )
    }

    private fun dp(context: Context, value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }
}
