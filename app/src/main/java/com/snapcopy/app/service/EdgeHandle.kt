package com.snapcopy.app.service

import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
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
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.res.ResourcesCompat
import com.snapcopy.app.CopyActivity
import com.snapcopy.app.MainActivity
import com.snapcopy.app.R
import kotlin.math.abs

// دکمهٔ جمع‌وجور لبهٔ صفحه: همیشه روی برنامه‌های دیگر می‌ماند،
// با کشیدن جابه‌جا می‌شود و با ضربه منوی سریع اسنپ‌کپی را باز می‌کند.
object EdgeHandle {

    // اندازهٔ تأییدشده: باریک و بلندتر، با کمی جا دور دکمه برای نبض.
    private const val HANDLE_BUTTON_WIDTH_DP = 28
    private const val HANDLE_BUTTON_HEIGHT_DP = 42
    private const val HANDLE_WINDOW_WIDTH_DP = 36
    private const val HANDLE_WINDOW_HEIGHT_DP = 50

    private val handler = Handler(Looper.getMainLooper())
    private var handleView: View? = null
    private var handleButton: View? = null
    private var handleFrame: View? = null
    private var handleInner: View? = null
    private var pulseAnimator: ObjectAnimator? = null
    private var handleParams: WindowManager.LayoutParams? = null
    private var scrimView: View? = null
    private var menuView: View? = null
    private var menuClosing = false
    // خاموش و روشن اصلی نگهبان فقط داخل برنامه است؛ منوی لبه فقط
    // توقف موقت و ادامه را به سرویس خبر می‌دهد و دکمه در هر دو حالت می‌ماند.
    private var onPauseChanged: ((Boolean) -> Unit)? = null

    fun show(context: Context, pauseChanged: (Boolean) -> Unit) {
        if (!Settings.canDrawOverlays(context)) return
        handler.post {
            // خبر توقف داخل همین صف ثبت می‌شود تا اگر بستن و باز شدن
            // سریع پشت سر هم بیایند، ترتیبشان به هم نریزد.
            onPauseChanged = pauseChanged
            val appContext = context.applicationContext
            val existingView = handleView
            val existingParams = handleParams
            if (existingView != null && existingParams != null) {
                // بعد از چرخش گوشی یا عوض شدن اندازهٔ صفحه، دکمه نباید
                // بیرون صفحه بماند؛ جایش داخل صفحه نگه داشته می‌شود.
                val maxY = (appContext.resources.displayMetrics.heightPixels -
                    dp(appContext, HANDLE_WINDOW_HEIGHT_DP)).coerceAtLeast(0)
                existingParams.y = existingParams.y.coerceIn(0, maxY)
                existingParams.width = dp(appContext, HANDLE_WINDOW_WIDTH_DP)
                existingParams.height = dp(appContext, HANDLE_WINDOW_HEIGHT_DP)
                existingParams.gravity = Gravity.TOP or
                    if (isLeftSide(appContext)) Gravity.LEFT else Gravity.RIGHT
                existingParams.x = 0
                try {
                    val windowManager = appContext.getSystemService(
                        Context.WINDOW_SERVICE
                    ) as WindowManager
                    // همیشه به‌روز می‌شود تا اگر سیستم پنجره را برداشته
                    // باشد (مثلاً دسترسی نمایش قطع و وصل شده)، معلوم شود
                    // و دکمه از نو ساخته شود، نه اینکه گم بماند.
                    windowManager.updateViewLayout(existingView, existingParams)
                    renderHandleState(appContext)
                    return@post
                } catch (e: Exception) {
                    stopPulse()
                    handleView = null
                    handleButton = null
                    handleFrame = null
                    handleInner = null
                    handleParams = null
                }
            }
            val windowManager =
                appContext.getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val view = buildHandle(appContext)
            val prefs = appContext.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            val screenHeight = appContext.resources.displayMetrics.heightPixels
            val savedY = prefs.getInt("edge_handle_y", screenHeight / 3)
            val leftSide = prefs.getBoolean("edge_handle_left", false)
            // پنجره کمی بزرگ‌تر از خود دکمه است تا نبض ملایم دکمه بریده نشود.
            val params = overlayParams(
                width = dp(appContext, HANDLE_WINDOW_WIDTH_DP),
                height = dp(appContext, HANDLE_WINDOW_HEIGHT_DP)
            ).apply {
                gravity = Gravity.TOP or if (leftSide) Gravity.LEFT else Gravity.RIGHT
                x = 0
                y = savedY.coerceIn(0, (screenHeight - dp(appContext, HANDLE_WINDOW_HEIGHT_DP)).coerceAtLeast(0))
            }
            try {
                windowManager.addView(view, params)
                handleView = view
                handleParams = params
                renderHandleState(appContext)
            } catch (e: Exception) {
                stopPulse()
                handleView = null
                handleButton = null
                handleFrame = null
                handleInner = null
                handleParams = null
            }
        }
    }

    fun hide(context: Context) {
        handler.post {
            val appContext = context.applicationContext
            closeMenu(appContext)
            stopPulse()
            // سرویس بسته‌شده دیگر نگه داشته نمی‌شود.
            onPauseChanged = null
            val view = handleView ?: return@post
            handleView = null
            handleButton = null
            handleFrame = null
            handleInner = null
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
            if (menuView != null) {
                val appContext = context.applicationContext
                closeMenu(appContext)
                openMenu(appContext)
            }
        }
    }

    // ظاهر دکمه با وضعیت توقف موقت هماهنگ می‌شود؛ خود دکمه حذف نمی‌شود.
    fun syncHandleState(context: Context) {
        handler.post { renderHandleState(context.applicationContext) }
    }

    private fun isLeftSide(context: Context): Boolean =
        context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            .getBoolean("edge_handle_left", false)

    private fun renderHandleState(context: Context) {
        val button = handleButton ?: return
        val frame = handleFrame ?: return
        val inner = handleInner ?: return
        val paused = context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
            .getBoolean("watcher_paused", false)
        val leftSide = isLeftSide(context)
        (button.layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            lp.gravity = Gravity.CENTER_VERTICAL or
                if (leftSide) Gravity.LEFT else Gravity.RIGHT
            button.layoutParams = lp
        }
        button.pivotX = if (leftSide) 0f else dp(context, HANDLE_BUTTON_WIDTH_DP).toFloat()
        button.background = GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            if (paused) {
                intArrayOf(
                    Color.parseColor("#475569"),
                    Color.parseColor("#334155"),
                    Color.parseColor("#1E293B")
                )
            } else {
                intArrayOf(
                    Color.parseColor("#0891B2"),
                    Color.parseColor("#22D3EE"),
                    Color.parseColor("#22C55E")
                )
            }
        ).apply {
            // سمت چسبیده به لبه صاف و سمت رو به داخل صفحه گرد است.
            val r = dp(context, 11).toFloat()
            cornerRadii = if (leftSide) floatArrayOf(
                0f, 0f, r, r, r, r, 0f, 0f
            ) else floatArrayOf(
                r, r, 0f, 0f, 0f, 0f, r, r
            )
            setStroke(
                dp(context, 2),
                Color.parseColor(if (paused) "#FACC15" else "#4ADE80")
            )
        }
        val iconColor = Color.parseColor(if (paused) "#FDE68A" else "#FFFFFF")
        frame.background = GradientDrawable().apply {
            cornerRadius = dp(context, 5).toFloat()
            setColor(Color.TRANSPARENT)
            setStroke(dp(context, 2), iconColor)
        }
        inner.background = GradientDrawable().apply {
            cornerRadius = dp(context, 2).toFloat()
            setColor(iconColor)
        }
        button.contentDescription =
            if (paused) "نگهبان متوقفه، منوی اسنپ‌کپی" else "منوی اسنپ‌کپی"
        if (paused) {
            stopPulse()
            button.alpha = 0.94f
        } else {
            button.alpha = 1f
            startPulse(button)
        }
    }

    private fun startPulse(button: View) {
        if (pulseAnimator?.isRunning == true) return
        pulseAnimator = ObjectAnimator.ofPropertyValuesHolder(
            button,
            PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f),
            PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f)
        ).apply {
            duration = 900L
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            start()
        }
    }

    private fun stopPulse() {
        pulseAnimator?.cancel()
        pulseAnimator = null
        handleButton?.scaleX = 1f
        handleButton?.scaleY = 1f
    }

    private fun buildHandle(context: Context): View {
        val root = FrameLayout(context)
        val button = FrameLayout(context).apply {
            elevation = dp(context, 12).toFloat()
            contentDescription = "منوی اسنپ‌کپی"
            // نبض از لبهٔ راست بزرگ می‌شود تا دکمه از صفحه جدا نشود.
            pivotX = dp(context, HANDLE_BUTTON_WIDTH_DP).toFloat()
            pivotY = dp(context, HANDLE_BUTTON_HEIGHT_DP / 2).toFloat()
            layoutParams = FrameLayout.LayoutParams(
                dp(context, HANDLE_BUTTON_WIDTH_DP),
                dp(context, HANDLE_BUTTON_HEIGHT_DP)
            ).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.RIGHT
            }
        }

        val frame = FrameLayout(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(context, 16), dp(context, 16)).apply {
                gravity = Gravity.CENTER
            }
        }
        val inner = View(context).apply {
            layoutParams = FrameLayout.LayoutParams(dp(context, 6), dp(context, 6)).apply {
                gravity = Gravity.CENTER
            }
        }
        frame.addView(inner)
        button.addView(frame)
        root.addView(button)
        handleButton = button
        handleFrame = frame
        handleInner = inner

        var downRawX = 0f
        var downRawY = 0f
        var startX = 0
        var startY = 0
        var dragging = false
        root.setOnTouchListener { view, event ->
            val params = handleParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawX = event.rawX
                    downRawY = event.rawY
                    startX = if (isLeftSide(context)) 0 else
                        (context.resources.displayMetrics.widthPixels - dp(context, HANDLE_WINDOW_WIDTH_DP))
                            .coerceAtLeast(0)
                    startY = params.y
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downRawX
                    val dy = event.rawY - downRawY
                    if (abs(dx) > dp(context, 8) || abs(dy) > dp(context, 8)) dragging = true
                    if (dragging) {
                        val maxX = (context.resources.displayMetrics.widthPixels -
                            dp(context, HANDLE_WINDOW_WIDTH_DP)).coerceAtLeast(0)
                        val maxY = (context.resources.displayMetrics.heightPixels -
                            dp(context, HANDLE_WINDOW_HEIGHT_DP)).coerceAtLeast(0)
                        params.gravity = Gravity.TOP or Gravity.LEFT
                        params.x = (startX + dx.toInt()).coerceIn(0, maxX)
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
                        val screenWidth = context.resources.displayMetrics.widthPixels
                        val leftSide = params.x + dp(context, HANDLE_WINDOW_WIDTH_DP / 2) < screenWidth / 2
                        context.getSharedPreferences("snapcopy", Context.MODE_PRIVATE)
                            .edit()
                            .putInt("edge_handle_y", params.y)
                            .putBoolean("edge_handle_left", leftSide)
                            .apply()
                        params.gravity = Gravity.TOP or
                            if (leftSide) Gravity.LEFT else Gravity.RIGHT
                        params.x = 0
                        try {
                            val windowManager = context.getSystemService(
                                Context.WINDOW_SERVICE
                            ) as WindowManager
                            windowManager.updateViewLayout(view, params)
                        } catch (e: Exception) {
                        }
                        renderHandleState(context)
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
        if (menuView == null) openMenu(context) else closeMenuAnimated(context)
    }

    private fun openMenu(context: Context) {
        if (!Settings.canDrawOverlays(context)) return
        val windowManager =
            context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

        val scrim = View(context).apply {
            setBackgroundColor(Color.TRANSPARENT)
            setOnClickListener { closeMenuAnimated(context) }
        }
        val scrimParams = overlayParams(
            width = WindowManager.LayoutParams.MATCH_PARENT,
            height = WindowManager.LayoutParams.MATCH_PARENT
        ).apply {
            gravity = Gravity.TOP or
                if (isLeftSide(context)) Gravity.LEFT else Gravity.RIGHT
        }

        val menu = buildMenu(context)
        val handleY = handleParams?.y ?: context.resources.displayMetrics.heightPixels / 3
        // در صفحهٔ باریک منو باریک‌تر می‌شود تا سمت چپش از صفحه بیرون نزند.
        val menuWidth = minOf(
            dp(context, 232),
            (context.resources.displayMetrics.widthPixels - dp(context, 56))
                .coerceAtLeast(dp(context, 180))
        )
        // ارتفاع واقعی منو اندازه گرفته می‌شود تا با فونت بزرگ یا صفحهٔ
        // کوتاه، پایین منو از صفحه بیرون نزند و دکمه‌هایش بریده نشوند.
        menu.measure(
            View.MeasureSpec.makeMeasureSpec(menuWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        val maxY = (context.resources.displayMetrics.heightPixels -
            menu.measuredHeight - dp(context, 12)).coerceAtLeast(dp(context, 12))
        val menuParams = overlayParams(
            width = menuWidth,
            height = WindowManager.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.TOP or
                if (isLeftSide(context)) Gravity.LEFT else Gravity.RIGHT
            x = dp(context, 44)
            y = handleY.coerceIn(dp(context, 12), maxY)
        }

        try {
            windowManager.addView(scrim, scrimParams)
            scrimView = scrim
            windowManager.addView(menu, menuParams)
            menuView = menu
            menuClosing = false
            // منو از سمت دکمه نرم وارد می‌شود و کمی جا می‌افتد.
            val fromX = dp(context, 42).toFloat() * if (isLeftSide(context)) -1f else 1f
            menu.alpha = 0f
            menu.translationX = fromX
            menu.scaleX = 0.94f
            menu.scaleY = 0.94f
            menu.pivotX = if (isLeftSide(context)) 0f else menuWidth.toFloat()
            menu.pivotY = menu.measuredHeight / 2f
            menu.animate()
                .alpha(1f)
                .translationX(0f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(420L)
                .setInterpolator(OvershootInterpolator(0.65f))
                .start()
        } catch (e: Exception) {
            closeMenu(context)
        }
    }

    private fun closeMenuAnimated(context: Context) {
        val menu = menuView ?: return
        if (menuClosing) return
        menuClosing = true
        val toX = dp(context, 36).toFloat() * if (isLeftSide(context)) -1f else 1f
        menu.animate().cancel()
        menu.animate()
            .alpha(0f)
            .translationX(toX)
            .scaleX(0.95f)
            .scaleY(0.95f)
            .setDuration(240L)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                if (menuView === menu) closeMenu(context)
            }
            .start()
    }

    private fun closeMenu(context: Context) {
        menuClosing = false
        menuView?.animate()?.cancel()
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
                cornerRadius = dp(context, 26).toFloat()
                setStroke(dp(context, 1), Color.parseColor("#5922D3EE"))
            }
            setPadding(dp(context, 12), dp(context, 12), dp(context, 12), dp(context, 14))
            elevation = dp(context, 16).toFloat()
        }

        var watcherPaused = prefs.getBoolean("watcher_paused", false)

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
            context, font, "نگهبان روشنه", 15f, Color.parseColor("#4ADE80"), true
        ).apply {
            isSingleLine = true
            // اگر فونت گوشی بزرگ بود، عنوان کمی کوچک می‌شود تا ناقص نشود.
            setAutoSizeTextTypeUniformWithConfiguration(
                12, 15, 1, TypedValue.COMPLEX_UNIT_SP
            )
        }
        val watcherStatus = text(
            context, font, "آماده شکارم", 11f, Color.parseColor("#CBD5E1"), false
        )
        titles.addView(watcherTitle)
        titles.addView(watcherStatus)
        header.addView(titles)

        val pauseButton = TextView(context).apply {
            gravity = Gravity.CENTER
            isSingleLine = true
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            typeface = Typeface.create(font, Typeface.BOLD)
            fontVariationSettings = "'wght' 800"
            paint.isFakeBoldText = true
            background = GradientDrawable(
                GradientDrawable.Orientation.LEFT_RIGHT,
                intArrayOf(Color.parseColor("#0891B2"), Color.parseColor("#22C55E"))
            ).apply { cornerRadius = dp(context, 99).toFloat() }
            elevation = dp(context, 6).toFloat()
            setPadding(dp(context, 10), dp(context, 10), dp(context, 10), dp(context, 10))
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { marginStart = dp(context, 6) }
        }

        fun renderPauseState() {
            watcherTitle.text = if (watcherPaused) "نگهبان متوقفه" else "نگهبان روشنه"
            watcherTitle.setTextColor(
                Color.parseColor(if (watcherPaused) "#FACC15" else "#4ADE80")
            )
            watcherStatus.text = if (watcherPaused) "شکار نمی‌کنه" else "آماده شکارم"
            pauseButton.text = if (watcherPaused) "ادامه" else "توقف موقت"
            pauseButton.contentDescription =
                if (watcherPaused) "ادامه دادن نگهبان" else "توقف موقت نگهبان"
        }

        pauseButton.setOnClickListener {
            watcherPaused = !watcherPaused
            prefs.edit().putBoolean("watcher_paused", watcherPaused).apply()
            renderPauseState()
            renderHandleState(context)
            // سرویس اعلان و ویجت را هماهنگ می‌کند و هنگام ادامه،
            // اسکرین‌شات‌های زمان توقف را شکار نمی‌کند.
            onPauseChanged?.invoke(watcherPaused)
        }
        renderPauseState()
        header.addView(pauseButton)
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
            ).apply { topMargin = dp(context, 12) }
        })
        root.addView(
            menuButton(context, font, "جستجو", primary = false, prominent = true) {
            closeMenu(context)
            openApp(context, search = true)
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(context, 7) }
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
                ).apply { topMargin = dp(context, 7) }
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
            val verticalPadding = if (prominent) 11 else 10
            setPadding(
                dp(context, 10), dp(context, verticalPadding),
                dp(context, 10), dp(context, verticalPadding)
            )
            layoutParams = LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f
            )
            setOnClickListener { onClick() }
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
