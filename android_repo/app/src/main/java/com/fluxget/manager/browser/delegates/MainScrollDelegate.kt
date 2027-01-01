package com.fluxget.manager.browser.delegates

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.animation.PathInterpolator
import android.webkit.WebView
import com.fluxget.manager.browser.MainActivity
import com.fluxget.manager.browser.toolbar.BarHidePlan
import com.fluxget.manager.browser.webview.FluxGetWebView
import com.fluxget.manager.browser.webview.loadJsAsset
import kotlin.math.abs

private const val SHOW_THRESHOLD_DP = 14
private const val HIDE_DELTA_THRESHOLD_DP = 12
private const val HIDE_TOP_BUFFER_DP = 8
private const val FALLBACK_BAR_HEIGHT_DP = 56
private const val BAR_ANIMATION_MS = 240L
private const val BAR_SETTLE_MS = 120L
private const val BAR_MIN_ANIMATION_MS = 110L
private val BAR_INTERPOLATOR = PathInterpolator(0.2f, 0f, 0f, 1f)

private fun MainActivity.barHidePlan(): BarHidePlan? = BarHidePlan.of(prefs)

private fun MainActivity.hiddenFraction(plan: BarHidePlan): Float =
    plan.leadFraction(uiState.topBarFraction, uiState.bottomBarFraction)

internal fun MainActivity.setupSwipeRefresh() {
    swipeRefreshView.canChildScrollUpCallback = {
        swipeGuardBlocked || uiState.shortcutOverrides?.pullToRefreshOff == true || isShortVideoFeed() || canvasTouchActive || run {
            val wv = tabManager.activeTab?.webView
            val barsHiddenByScrolling = !hasWebBottomNav && barHidePlan() != null && uiState.topBarFraction >= 1f
            wv != null && (barsHiddenByScrolling || wv.canScrollVertically(-1) || nestedScrollActive)
        }
    }
    swipeRefreshView.touchVerdictCallback = { downTime ->
        tabManager.activeTab?.webView?.pullToRefreshVerdict(downTime)
    }
    updateSwipeRefreshColors(uiState.isIncognito)
    swipeRefreshView.apply {
        setOnRefreshListener {
            nestedScrollActive = false
            canvasTouchActive = false
            tabManager.activeTab?.webView?.reload() ?: run { isRefreshing = false }
        }
    }
}

internal fun MainActivity.updateMainContentInsets() {
    if (uiState.isFullscreen) {
        uiState.contentPaddingTopPx = 0
        uiState.contentPaddingBottomPx = 0
        swipeRefreshView.setPadding(0, 0, 0, 0)
        webContainer.translationY = 0f
        swipeRefreshView.isEnabled = false
        return
    }
    val plan = barHidePlan()
    val hidesTop = plan?.hidesTop == true
    val hidesBottom = plan?.hidesBottom == true
    val contentBarHeight = (uiState.topBarFullHeightPx - uiState.statusBarInsetPx).coerceAtLeast(0)
    val topCollapsed = hidesTop || uiState.topBarFraction > 0f || uiState.topBarAnimating
    val bottomCollapsed = hidesBottom || uiState.bottomBarFraction > 0f || uiState.bottomBarAnimating
    val visibleTop = uiState.statusBarInsetPx + if (topCollapsed) 0 else contentBarHeight
    val visibleBottom = maxOf(if (bottomCollapsed) 0 else uiState.bottomBarFullHeightPx, uiState.systemNavInsetPx)
    uiState.contentPaddingTopPx = visibleTop
    uiState.contentPaddingBottomPx = visibleBottom
    val find = uiState.find
    val findTop = if (find.open && find.barAtTop) find.barHeightPx else 0
    val findBottom = if (find.open && !find.barAtTop) find.barHeightPx else 0
    val desiredTop = visibleTop + findTop
    val desiredBottom = maxOf(visibleBottom, uiState.imeInsetPx) + findBottom
    if (swipeRefreshView.paddingTop != desiredTop || swipeRefreshView.paddingBottom != desiredBottom) {
        swipeRefreshView.setPadding(0, desiredTop, 0, desiredBottom)
    }
    webContainer.translationY = if (topCollapsed) (1f - uiState.topBarFraction) * contentBarHeight else 0f
    swipeRefreshView.isEnabled = plan == null || hiddenFraction(plan) < 1f
}

internal fun MainActivity.showBars(animated: Boolean) = animateBars(0f, top = true, bottom = true, animated = animated)

internal fun MainActivity.expandTopBar() = animateBars(0f, top = true, bottom = false, animated = true)

internal fun MainActivity.expandBottomBar() = animateBars(0f, top = false, bottom = true, animated = true)

internal fun MainActivity.resetBars() {
    nestedScrollActive = false
    canvasTouchActive = false
    hasWebBottomNav = false
    showBars(animated = false)
}

internal fun MainActivity.remeasureBars() {
    uiState.topBarFullHeightPx = 0
    uiState.bottomBarFullHeightPx = 0
    showBars(animated = false)
}

private fun MainActivity.animateBars(plan: BarHidePlan, target: Float) =
    animateBars(target, top = plan.hidesTop, bottom = plan.hidesBottom, animated = true)

private fun MainActivity.animateBars(target: Float, top: Boolean, bottom: Boolean, animated: Boolean) {
    barAnimator?.cancel()
    val measured = (top && uiState.topBarFullHeightPx > 0) || (bottom && uiState.bottomBarFullHeightPx > 0)
    if (!animated || !measured) {
        if (top) uiState.topBarFraction = target
        if (bottom) uiState.bottomBarFraction = target
        updateMainContentInsets()
        return
    }
    val moveTop = top && uiState.topBarFraction != target
    val moveBottom = bottom && uiState.bottomBarFraction != target
    if (!moveTop && !moveBottom) return
    val start = if (moveTop) uiState.topBarFraction else uiState.bottomBarFraction
    uiState.barsTargetHidden = target >= 1f
    uiState.topBarAnimating = moveTop
    uiState.bottomBarAnimating = moveBottom
    val animator = ValueAnimator.ofFloat(start, target).apply {
        duration = (BAR_ANIMATION_MS * abs(target - start)).toLong().coerceAtLeast(BAR_MIN_ANIMATION_MS)
        interpolator = BAR_INTERPOLATOR
        addUpdateListener { anim ->
            val f = anim.animatedValue as Float
            if (moveTop) uiState.topBarFraction = f
            if (moveBottom) uiState.bottomBarFraction = f
            updateMainContentInsets()
        }
        addListener(object : AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                uiState.topBarAnimating = false
                uiState.bottomBarAnimating = false
                updateMainContentInsets()
            }
        })
    }
    barAnimator = animator
    updateMainContentInsets()
    animator.start()
}

internal fun MainActivity.attachScrollListener(webView: FluxGetWebView) {
    val density = resources.displayMetrics.density
    val showThresholdPx = (SHOW_THRESHOLD_DP * density).toInt()
    val hideDeltaThresholdPx = (HIDE_DELTA_THRESHOLD_DP * density).toInt()
    val hideTopBufferPx = (HIDE_TOP_BUFFER_DP * density).toInt()
    val fallbackBarHeightPx = (FALLBACK_BAR_HEIGHT_DP * density).toInt()
    var touchDown = false
    var gestureDelta = 0
    var lastReportedScrollY = 0
    var settleUntil = 0L

    fun activePlan(): BarHidePlan? =
        barHidePlan()?.takeIf { !uiState.isFullscreen && webView === tabManager.activeTab?.webView }

    fun isTargetHidden(plan: BarHidePlan): Boolean =
        if (uiState.topBarAnimating || uiState.bottomBarAnimating) uiState.barsTargetHidden else hiddenFraction(plan) >= 0.5f

    fun hideThresholdPx(plan: BarHidePlan): Int {
        val measured = if (plan.hidesTop) {
            (uiState.topBarFullHeightPx - uiState.statusBarInsetPx).coerceAtLeast(0)
        } else {
            uiState.bottomBarFullHeightPx.coerceAtLeast(0)
        }
        return if (measured > 0) measured else fallbackBarHeightPx
    }

    fun handleScroll(scrollY: Int, oldScrollY: Int) {
        val delta = scrollY - oldScrollY
        lastReportedScrollY = scrollY
        val plan = activePlan() ?: return
        if (touchDown) {
            gestureDelta += delta
            return
        }
        val hidden = isTargetHidden(plan)
        val cannotScroll = !webView.canScrollVertically(1) && !webView.canScrollVertically(-1)
        if (scrollY <= 0 || cannotScroll) {
            if (hidden || hiddenFraction(plan) > 0f) {
                settleUntil = SystemClock.uptimeMillis() + BAR_ANIMATION_MS + BAR_SETTLE_MS
                animateBars(plan, 0f)
            }
        }
    }

    webView.touchObserver = { ev ->
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                touchDown = true
                gestureDelta = 0
                lastReportedScrollY = webView.scrollY
                0f
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                touchDown = false
                val plan = activePlan()
                if (plan != null) {
                    val hidden = isTargetHidden(plan)
                    val f = hiddenFraction(plan)
                    val now = SystemClock.uptimeMillis()
                    val atTop = !webView.canScrollVertically(-1) && lastReportedScrollY <= 0
                    val cannotScroll = !webView.canScrollVertically(-1) && !webView.canScrollVertically(1)
                    val barHeight = hideThresholdPx(plan)
                    val effectiveScrollY = maxOf(lastReportedScrollY, webView.scrollY)

                    val shouldShow = atTop || cannotScroll || (hidden && gestureDelta <= -showThresholdPx)
                    val shouldHide = !atTop && !cannotScroll && !hidden &&
                        gestureDelta >= hideDeltaThresholdPx &&
                        effectiveScrollY >= barHeight + hideTopBufferPx &&
                        webView.canScrollVertically(1)

                    if (shouldShow && (hidden || f > 0f)) {
                        settleUntil = now + BAR_ANIMATION_MS + BAR_SETTLE_MS
                        animateBars(plan, 0f)
                    } else if (shouldHide && now >= settleUntil) {
                        settleUntil = now + BAR_ANIMATION_MS + BAR_SETTLE_MS
                        animateBars(plan, 1f)
                    } else if (!uiState.topBarAnimating && !uiState.bottomBarAnimating && f > 0f && f < 1f) {
                        animateBars(plan, if (f >= 0.5f) 1f else 0f)
                    }
                }
                gestureDelta = 0
                0f
            }
            else -> 0f
        }
    }
    webView.scrollListener = { scrollY, oldScrollY -> handleScroll(scrollY, oldScrollY) }
}

internal fun MainActivity.injectScrollTracker(webView: WebView) {
    webView.evaluateJavascript(loadJsAsset("scroll_tracker.js"), null)
}

internal fun MainActivity.injectBottomNavDetector(webView: WebView) {
    webView.evaluateJavascript(loadJsAsset("bottom_nav_detector.js"), null)
}

internal fun MainActivity.injectCanvasTouchDetector(webView: WebView) {
    webView.evaluateJavascript(loadJsAsset("canvas_touch_detector.js"), null)
}

private val TIKTOK_FEED_PATH = Regex("^/?$|^/(foryou|following|friends|explore|live)(/|$)|/(video|photo)/", RegexOption.IGNORE_CASE)

internal fun MainActivity.isShortVideoFeed(): Boolean {
    val url = tabManager.activeTab?.webView?.url ?: return false
    val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return false
    val host = uri.host?.lowercase() ?: return false
    val path = uri.path.orEmpty()
    fun onHost(domain: String) = host == domain || host.endsWith(".$domain")
    return when {
        onHost("youtube.com") -> path.startsWith("/shorts", ignoreCase = true)
        onHost("instagram.com") || onHost("facebook.com") -> path.startsWith("/reel", ignoreCase = true)
        onHost("tiktok.com") -> TIKTOK_FEED_PATH.containsMatchIn(path)
        else -> false
    }
}
