package com.mohamed.dynamicisland

import android.content.Context
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.graphics.Rect
import android.os.Build
import android.util.DisplayMetrics
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * نافذة الجزيرة. بتتعمل بنوعين:
 *  - TYPE_ACCESSIBILITY_OVERLAY (من خدمة إمكانية الوصول): فوق شريط الحالة ولوحة الإشعارات — مفيش حاجة قدامها.
 *  - TYPE_APPLICATION_OVERLAY (احتياطي من خدمة الإشعارات): تحت شريط الحالة.
 *
 * النافذة = حجم الجزيرة بالظبط، فاللمس برّاها بيعدّي للتطبيق اللي تحتها.
 */
class IslandWindow(
    private val ctx: Context,
    private val type: Int,
    private val ctl: IslandController,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val wm: WindowManager = ctx.getSystemService(WindowManager::class.java)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var owner: OverlayLifecycleOwner? = null
    private var composeView: ComposeView? = null
    private var tracker: View? = null
    private var lp: WindowManager.LayoutParams? = null
    private var shrinkTask: Runnable? = null
    private var geo by mutableStateOf(Geometry())
    private var statusBarVisible = true
    private var sawStatusBar = false

    val attached: Boolean get() = composeView != null

    fun attach() {
        if (composeView != null) {
            updateGeometry()
            return
        }
        val o = OverlayLifecycleOwner().also { it.start() }
        owner = o

        val params = WindowManager.LayoutParams(
            1,
            1,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS or
                WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            // نرسم داخل منطقة فتحة الكاميرا
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) fitInsetsTypes = 0
            softInputMode = WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
            title = "DynamicIsland"
            disableMoveAnimation()
        }
        lp = params

        val v = ComposeView(ctx).apply {
            setViewTreeLifecycleOwner(o)
            setViewTreeViewModelStoreOwner(o)
            setViewTreeSavedStateRegistryOwner(o)
            setContent {
                IslandRoot(ctl, geo) { w, h -> onTarget(w, h) }
            }
        }
        composeView = v
        runCatching { wm.addView(v, params) }.onFailure {
            composeView = null
            lp = null
            o.destroy()
            owner = null
            return
        }
        addTracker()
        updateGeometry()

        // أي تعديل في الإعدادات (موضع/حجم) يتطبّق فورًا
        scope.launch {
            snapshotFlow {
                listOf<Any>(
                    IslandSettings.autoDetect,
                    IslandSettings.offsetX,
                    IslandSettings.offsetY,
                    IslandSettings.pillW,
                    IslandSettings.pillH,
                    IslandSettings.padW,
                    IslandSettings.padH,
                    IslandSettings.wing,
                    IslandSettings.hideFullscreen,
                )
            }.collect { updateGeometry() }
        }
        // خانة الرد السريع محتاجة النافذة تقبل الكيبورد
        scope.launch {
            snapshotFlow { ctl.replying }.collect { setFocusable(it) }
        }
    }

    /**
     * The window is centred, so growing it also moves its left edge. By default WindowManager
     * animates that move, sliding the whole island in from the right while Compose is expanding it.
     */
    private fun WindowManager.LayoutParams.disableMoveAnimation() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            setCanPlayMoveAnimation(false)
        } else {
            // No public API before Android 14: PRIVATE_FLAG_NO_MOVE_ANIMATION = 0x40 (best effort)
            runCatching {
                val f = WindowManager.LayoutParams::class.java.getField("privateFlags")
                f.setInt(this, f.getInt(this) or 0x40)
            }
        }
    }

    fun detach() {
        scope.coroutineContext.cancelChildren()
        shrinkTask?.let { handler.removeCallbacks(it) }
        shrinkTask = null
        composeView?.let { runCatching { wm.removeView(it) } }
        tracker?.let { runCatching { wm.removeView(it) } }
        composeView = null
        tracker = null
        lp = null
        owner?.destroy()
        owner = null
    }

    /** نافذة شفافة بعرض 1px نعرف منها لو شريط الحالة مخفي (فيديو/لعبة بملء الشاشة). */
    private fun addTracker() {
        val t = View(ctx)
        val p = WindowManager.LayoutParams(
            1,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            } else {
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        t.setOnApplyWindowInsetsListener { _, insets ->
            // نافذة إمكانية الوصول بتبقى فوق شريط الحالة، فبعض الأجهزة عمرها ما بتبلّغها إنه ظاهر.
            // فمنعتبرش الشاشة "ملء شاشة" غير لو شفنا الشريط ظاهر مرة على الأقل (يعني الكشف شغال فعلًا).
            val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                insets.isVisible(WindowInsets.Type.statusBars())
            } else {
                // أندرويد 10: لو شريط الحالة مخفي، المساحة اللي فوق بتبقى صفر
                @Suppress("DEPRECATION")
                insets.systemWindowInsetTop > 0
            }
            if (raw) sawStatusBar = true
            val visible = raw || !sawStatusBar
            if (visible != statusBarVisible) {
                statusBarVisible = visible
                updateGeometry()
            }
            insets
        }
        runCatching { wm.addView(t, p) }.onSuccess { tracker = t }
    }

    fun pokeInsets() {
        tracker?.requestApplyInsets()
    }

    private fun setFocusable(focusable: Boolean) {
        val p = lp ?: return
        val v = composeView ?: return
        p.flags = if (focusable) {
            p.flags and WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE.inv()
        } else {
            p.flags or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        }
        runCatching { wm.updateViewLayout(v, p) }
    }

    /** بيحسب مكان وحجم الكبسولة من فتحة الكاميرا (أو من الإعدادات اليدوية). */
    fun updateGeometry() {
        val d = ctx.resources.displayMetrics.density
        val screenW: Int
        val cut: Rect?
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val metrics = wm.currentWindowMetrics
            screenW = metrics.bounds.width()
            cut = metrics.windowInsets.displayCutout?.boundingRectTop
                ?: runCatching { ctx.display?.cutout?.boundingRectTop }.getOrNull()
        } else {
            @Suppress("DEPRECATION")
            val display = wm.defaultDisplay
            val dm = DisplayMetrics()
            @Suppress("DEPRECATION")
            display.getRealMetrics(dm)
            screenW = dm.widthPixels
            cut = runCatching { display.cutout?.boundingRectTop }.getOrNull()
        }
        val landscape = ctx.resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        val idleW: Float
        val idleH: Float
        var top: Float
        var offX: Float
        if (IslandSettings.autoDetect && cut != null && !cut.isEmpty) {
            // حجم الكاميرا + الزيادة اللي المستخدم اختارها من كل جنب
            val padX = (4f + IslandSettings.padW) * d
            val padY = (4f + IslandSettings.padH) * d
            idleW = (cut.width() + 2 * padX).coerceAtLeast(16 * d)
            idleH = (cut.height() + 2 * padY).coerceAtLeast(16 * d)
            top = (cut.exactCenterY() - idleH / 2f).coerceAtLeast(0f)
            offX = cut.exactCenterX() - screenW / 2f
        } else {
            idleW = IslandSettings.pillW * d
            idleH = IslandSettings.pillH * d
            top = 0f
            offX = 0f
        }
        top += IslandSettings.offsetY * d
        offX += IslandSettings.offsetX * d

        val screenWdp = screenW / d
        val offDp = abs(offX) / d
        val maxW = minOf(380f, 2f * (screenWdp / 2f - offDp - 8f)).coerceAtLeast(160f)

        geo = Geometry(
            idleW = (idleW / d).dp,
            idleH = (idleH / d).dp,
            wing = IslandSettings.wing.dp,
            maxExpandedW = maxW.dp,
            topPx = top.roundToInt(),
            offsetXpx = offX.roundToInt(),
            hidden = landscape || (IslandSettings.hideFullscreen && !statusBarVisible),
        )

        val p = lp ?: return
        val v = composeView ?: return
        p.x = geo.offsetXpx
        p.y = geo.topPx
        runCatching { wm.updateViewLayout(v, p) }
    }

    /**
     * الواجهة بتبلّغنا بالحجم المستهدف. لما الحجم يكبر نكبّر النافذة فورًا،
     * ولما يصغر نستنى الأنيميشن يخلص (450ms).
     */
    private fun onTarget(w: Int, h: Int) {
        val p = lp ?: return
        shrinkTask?.let { handler.removeCallbacks(it) }
        shrinkTask = null

        val needW = maxOf(p.width, w)
        val needH = maxOf(p.height, h)
        applySize(needW, needH, touchable = w > 1)

        if (needW != w || needH != h) {
            val t = Runnable { applySize(w, h, touchable = w > 1) }
            shrinkTask = t
            handler.postDelayed(t, 450)
        }
    }

    private fun applySize(w: Int, h: Int, touchable: Boolean) {
        val p = lp ?: return
        val v = composeView ?: return
        p.width = w.coerceAtLeast(1)
        p.height = h.coerceAtLeast(1)
        p.flags = if (touchable) {
            p.flags and WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE.inv()
        } else {
            p.flags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
        }
        runCatching { wm.updateViewLayout(v, p) }
    }
}
