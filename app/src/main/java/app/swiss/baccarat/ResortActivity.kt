package app.swiss.baccarat

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.FrameLayout
import app.swiss.baccarat.table.Palette as TablePalette
import kotlin.math.roundToInt

internal abstract class ResortActivity : ChipSessionActivity() {
    protected val ui by lazy { UiKit(this) }
    protected val preferences by lazy { ResortPreferences(this) }
    protected open val showsSettingsShortcut = true
    protected lateinit var root: FrameLayout
        private set
    protected var metrics = Metrics(0, 0, false)
        private set
    private var appliedOptions: ResortOptions? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appliedOptions = preferences.snapshot()
        val configuration = resources.configuration
        metrics = screenMetrics(configuration.screenWidthDp, configuration.screenHeightDp)
        root = resortRoot(::resize)
        setContentView(root)
        configureResortWindow()
        root.requestApplyInsets()
        root.post { if (root.childCount == 0) refresh() }
    }

    override fun onResume() {
        super.onResume()
        val next = preferences.snapshot()
        if (next != appliedOptions) {
            appliedOptions = next
            metrics = screenMetrics(metrics.width, metrics.height)
            refresh()
        }
    }

    protected fun openSettings() = startActivity(Intent(this, SettingsActivity::class.java))

    protected abstract fun createScreen(): View

    protected fun refresh() {
        if (isDestroyed || isFinishing) return
        val content = createScreen()
        root.removeAllViews()
        root.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    private fun resize() {
        val density = resources.displayMetrics.density
        val width = ((root.width - root.paddingLeft - root.paddingRight) / density).roundToInt()
        val height = ((root.height - root.paddingTop - root.paddingBottom) / density).roundToInt()
        if (width <= 0 || height <= 0) return
        val next = screenMetrics(width, height)
        if (next != metrics) {
            metrics = next
            refresh()
        }
    }

    private fun screenMetrics(width: Int, height: Int) =
        Metrics(width, height, preferences.twoPanes && width >= 590 && width > height * 1.18)

    protected val gameHeaderHeight get() = when {
        metrics.short -> 49
        metrics.compact -> 58
        else -> 65
    }

    protected fun gameHeader(title: String, english: String, help: (() -> Unit)? = null): View = with(ui) {
        row().apply {
            setBackgroundColor(TablePalette.paper)
            pad(metrics.gutter)
            put(iconButton(Glyph.BACK, "返回游戏选择", ::finish), 38, MATCH)
            gap(if (metrics.short) 8 else 10)
            val titleBlock = column().apply {
                gravity = Gravity.CENTER_VERTICAL
                val titleSize = when {
                    metrics.width < 345 && title.length > 4 -> 20f
                    metrics.short -> 23f
                    else -> 28f
                }
                put(text(title, titleSize, TablePalette.ink, bold = true), WRAP)
                gap(2)
                put(label(english, if (metrics.short) 8f else 10f, TablePalette.ink), WRAP)
            }
            val offlineWidth = if (title.length >= 6) 465 else 405
            if (metrics.width >= offlineWidth) {
                put(titleBlock, WRAP, MATCH)
                gap(14)
                put(View(context).apply { setBackgroundColor(TablePalette.ink) }, 1, 30)
                gap(12)
                put(column().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    put(text("单机模式", 12f, TablePalette.ink, bold = true), WRAP)
                    gap(2)
                    put(label("OFFLINE", 8f, TablePalette.muted), WRAP)
                }, 58, MATCH)
                flex(View(context))
            } else {
                flex(titleBlock)
            }
            help?.let { put(iconButton(Glyph.HELP, "查看${title}玩法", it), 40, MATCH) }
            put(iconButton(Glyph.DRINK, "桌边点单", ::openTableLounge), 39, MATCH)
            put(iconButton(Glyph.SETTINGS, "全局设置", ::openSettings), 42, MATCH)
        }
    }

    protected fun header(
        title: String,
        english: String,
        help: (() -> Unit)? = null,
        back: () -> Unit = ::finish,
    ): View = with(ui) {
        row().apply {
            setBackgroundColor(LobbyPalette.paper)
            put(backMark("返回", back), if (metrics.wide) 26 else 32, if (metrics.short) 31 else 35)
            gap(if (metrics.wide) 12 else 9)
            flex(wordmark(title, english, metrics))
            help?.let { action ->
                put(iconButton(Glyph.HELP, "查看${title}玩法", action), 44, MATCH)
            }
            if (showsSettingsShortcut) {
                put(iconButton(Glyph.SETTINGS, "全局设置", ::openSettings), 44, MATCH)
            }
            gap(if (metrics.wide) 9 else 4)
        }
    }
}

@Suppress("DEPRECATION")
internal fun Activity.resortRoot(onResize: () -> Unit): FrameLayout = FrameLayout(this).apply {
    setBackgroundColor(LobbyPalette.paper)
    layoutDirection = View.LAYOUT_DIRECTION_LTR
    setOnApplyWindowInsetsListener { view, insets ->
        if (Build.VERSION.SDK_INT >= 30) {
            val edges = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
            view.setPadding(edges.left, edges.top, edges.right, edges.bottom)
        } else {
            view.setPadding(insets.systemWindowInsetLeft, insets.systemWindowInsetTop,
                insets.systemWindowInsetRight, insets.systemWindowInsetBottom)
        }
        view.post(onResize)
        insets
    }
    addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ -> view.post(onResize) }
}

@Suppress("DEPRECATION")
internal fun Activity.configureResortWindow() {
    window.statusBarColor = LobbyPalette.paper
    window.navigationBarColor = LobbyPalette.paper
    val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    if (Build.VERSION.SDK_INT >= 28) {
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }
    if (Build.VERSION.SDK_INT >= 30) {
        window.setDecorFitsSystemWindows(false)
        window.isStatusBarContrastEnforced = false
        window.isNavigationBarContrastEnforced = false
        window.insetsController?.apply {
            val light = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS or
                WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS
            setSystemBarsAppearance(light, light)
            systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (landscape) hide(WindowInsets.Type.statusBars())
        }
    } else {
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        var flags = View.SYSTEM_UI_FLAG_LAYOUT_STABLE or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
        if (Build.VERSION.SDK_INT >= 26) flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        if (landscape) flags = flags or View.SYSTEM_UI_FLAG_FULLSCREEN
        window.decorView.systemUiVisibility = flags
        if (Build.VERSION.SDK_INT < 26) window.navigationBarColor = LobbyPalette.ink
    }
}
