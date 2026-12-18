package com.overwater.deepseekwidget.ui

import android.annotation.SuppressLint
import android.content.Context
import android.net.Uri
import android.os.Message
import android.view.Gravity
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button as AndroidButton
import android.widget.FrameLayout
import com.overwater.deepseekwidget.core.extractTokenCandidates
import com.overwater.deepseekwidget.core.isDeepSeekHost
import org.json.JSONObject
import java.util.Timer
import java.util.TimerTask

/**
 * Embedded official DeepSeek login page. Polls localStorage on official
 * domains only, extracts likely userToken values (userToken first, then
 * token-like keys, then long values) and hands each candidate to [onToken] for
 * native validation. A candidate is saved only when the caller reports success.
 *
 * Adapted from DeepSeekMeter (MIT, Copyright (c) 2026 pppolf), with an added
 * main-frame load error message and idempotent shutdown.
 */
@SuppressLint("SetJavaScriptEnabled")
class TokenLoginWebView(
    context: Context,
    private val container: FrameLayout,
    private val onToken: (String, (Boolean, String) -> Unit) -> Unit,
    private val onStatus: (String) -> Unit,
) : WebView(context) {

    private var popupWebView: WebView? = null
    private var popupCloseButton: AndroidButton? = null

    // These must be initialized before init {} because init starts polling.
    private val pollTimer = Timer()
    private var isChecking = false
    private var isValidating = false
    private var tokenReceived = false
    private var lastSignature = ""
    private var polling = true
    private var destroyed = false
    // Generation counters let stale evaluateJavascript / validation callbacks be ignored.
    private var checkGeneration = 0
    private var validateGeneration = 0

    init {
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        // Needed for window.open / OAuth popups to reach onCreateWindow.
        settings.setSupportMultipleWindows(true)
        settings.userAgentString = USER_AGENT
        webViewClient = object : WebViewClient() {
            override fun onPageFinished(view: WebView, url: String) {
                checkToken()
            }

            override fun onReceivedError(
                view: WebView,
                request: WebResourceRequest,
                error: WebResourceError,
            ) {
                if (request.isForMainFrame) {
                    onStatus("登录页加载失败，请检查网络，或改用手动 Token。")
                }
            }
        }
        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message,
            ): Boolean = handleCreateWindow(resultMsg)
        }
        loadUrl(LOGIN_URL)
        startPolling()
    }

    private fun startPolling() {
        pollTimer.schedule(object : TimerTask() {
            override fun run() {
                if (polling && !destroyed) post { checkToken() }
            }
        }, 1500, 1500)
    }

    /** Pause polling while the page is not visible. */
    fun pausePolling() {
        polling = false
    }

    /** Resume polling when the page is visible again. */
    fun resumePolling() {
        if (!destroyed) polling = true
    }

    /** Stops polling, closes any popup and destroys the WebView. Safe to call twice. */
    fun stopPolling() {
        if (destroyed) return
        destroyed = true
        pollTimer.cancel()
        closePopup()
        (parent as? ViewGroup)?.removeView(this)
        stopLoading()
        destroy()
    }

    private fun checkToken() {
        if (destroyed || isChecking || isValidating || tokenReceived) return
        val host = url?.let { Uri.parse(it).host } ?: return
        // Only read localStorage on DeepSeek official domains.
        if (!isDeepSeekHost(host)) {
            onStatus("请在官方登录页登录…")
            return
        }
        val gen = ++checkGeneration
        isChecking = true
        // Watchdog: callbacks can be lost while navigating; retry on a later tick.
        postDelayed({ if (gen == checkGeneration) isChecking = false }, 5000)
        // Return an object directly: evaluateJavascript serializes it as JSON.
        val js = "(function() { try { var pairs = {}; for (var i = 0; i < localStorage.length; i++) { var k = localStorage.key(i); pairs[k] = localStorage.getItem(k); } return { ok: true, data: pairs }; } catch (e) { return { ok: false, error: String(e) }; } })()"
        evaluateJavascript(js) { result ->
            if (gen != checkGeneration) return@evaluateJavascript
            isChecking = false
            if (destroyed || tokenReceived || isValidating) return@evaluateJavascript
            if (result == null || result == "null") {
                onStatus("尚未就绪，等待登录完成…")
                return@evaluateJavascript
            }
            try {
                val json = JSONObject(result)
                if (!json.optBoolean("ok")) {
                    onStatus("尚未就绪，等待登录完成…")
                    return@evaluateJavascript
                }
                val pairs = json.optJSONObject("data") ?: JSONObject()
                val signature = storageSignature(pairs)
                if (signature == lastSignature) {
                    onStatus("等待登录完成…")
                    return@evaluateJavascript
                }
                lastSignature = signature
                val entries = LinkedHashMap<String, String>()
                val keys = pairs.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    entries[key] = pairs.optString(key, "")
                }
                val candidates = extractTokenCandidates(entries)
                if (candidates.isEmpty()) {
                    onStatus("等待登录完成…")
                    return@evaluateJavascript
                }
                onStatus("检测到登录信息，校验中…")
                validate(candidates, 0)
            } catch (_: Exception) {
                onStatus("尚未就绪，等待登录完成…")
            }
        }
    }

    private fun validate(candidates: List<String>, index: Int) {
        if (destroyed || tokenReceived || index >= candidates.size) return
        val gen = ++validateGeneration
        isValidating = true
        // Watchdog: if native validation never calls back, forget this attempt
        // and allow polling to retry. Invalidates late callbacks from this attempt.
        postDelayed({
            if (!tokenReceived && gen == validateGeneration) {
                validateGeneration++
                isValidating = false
                lastSignature = ""
                onStatus("校验超时，正在重试…")
            }
        }, 90_000)
        onToken(candidates[index]) { ok, _ ->
            if (destroyed || gen != validateGeneration) return@onToken
            isValidating = false
            if (ok) {
                tokenReceived = true
                onStatus("已获取 Token ✓")
                stopPolling()
            } else {
                onStatus("Token 校验未通过，尝试下一个候选…")
                validate(candidates, index + 1)
            }
        }
    }

    // ----- window.open / OAuth popup handling -----

    private fun handleCreateWindow(resultMsg: Message): Boolean {
        return try {
            val popup = createPopupWebView()
            popupWebView = popup
            val transport = popup.WebViewTransport()
            transport.webView = popup
            resultMsg.obj = transport
            resultMsg.sendToTarget()
            onStatus("检测到登录弹窗，请在弹窗内完成登录；无法完成时可点 ✕ 关闭")
            true
        } catch (_: Exception) {
            // Fall back to WebView's default handling instead of leaving the popup stuck.
            false
        }
    }

    private fun createPopupWebView(): WebView {
        closePopup()
        var sawThirdPartyHost = false
        val child = WebView(context).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.setSupportMultipleWindows(true)
            settings.userAgentString = USER_AGENT
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView, url: String) {
                    val host = Uri.parse(url).host ?: return
                    if (!isDeepSeekHost(host)) {
                        sawThirdPartyHost = true
                        return
                    }
                    // A third-party IdP redirected back to DeepSeek: close the popup
                    // and let the main WebView read the fresh login state.
                    if (sawThirdPartyHost) {
                        closePopup()
                        onStatus("登录弹窗已返回 DeepSeek，正在读取登录态…")
                        checkToken()
                    }
                }

                override fun onReceivedError(
                    view: WebView,
                    request: WebResourceRequest,
                    error: WebResourceError,
                ) {
                    if (request.isForMainFrame) {
                        onStatus("登录弹窗加载失败，可点右上角 ✕ 关闭，改用其他登录方式或手动粘贴 Token")
                    }
                }
            }
            webChromeClient = object : WebChromeClient() {
                override fun onCreateWindow(
                    view: WebView,
                    isDialog: Boolean,
                    isUserGesture: Boolean,
                    resultMsg: Message,
                ): Boolean {
                    // Do not nest popups: closing the current popup while it is
                    // creating another window can crash.
                    onStatus("弹窗内弹出新窗口已忽略，可关闭弹窗后重试或手动粘贴 Token")
                    return false
                }
            }
        }
        container.addView(
            child,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            ),
        )
        child.bringToFront()

        // Close button so users are never trapped in a popup that an identity
        // provider refuses to load inside an embedded WebView.
        val density = resources.displayMetrics.density
        val button = AndroidButton(context).apply {
            text = "✕"
            textSize = 16f
            contentDescription = "关闭登录弹窗"
            setBackgroundColor(0x99000000.toInt())
            setTextColor(0xFFFFFFFF.toInt())
            setOnClickListener { closePopup() }
        }
        container.addView(
            button,
            FrameLayout.LayoutParams(
                (36 * density).toInt(),
                (36 * density).toInt(),
                Gravity.TOP or Gravity.END,
            ).apply {
                topMargin = (8 * density).toInt()
                marginEnd = (8 * density).toInt()
            },
        )
        popupCloseButton = button
        return child
    }

    private fun closePopup() {
        popupCloseButton?.let { container.removeView(it) }
        popupCloseButton = null
        popupWebView?.let { view ->
            container.removeView(view)
            view.stopLoading()
            view.destroy()
        }
        popupWebView = null
    }

    private fun storageSignature(pairs: JSONObject): String {
        val keys = ArrayList<String>()
        val it = pairs.keys()
        while (it.hasNext()) keys.add(it.next())
        keys.sort()
        val sb = StringBuilder()
        for (key in keys) {
            val value = pairs.optString(key, "")
            sb.append(key).append("=").append(value.length).append(":")
                .append(if (value.length > 16) value.take(16) else value).append("|")
        }
        return sb.toString()
    }

    companion object {
        private const val LOGIN_URL = "https://platform.deepseek.com/"

        // Mobile Chrome UA for correct rendering. We deliberately do not spoof a
        // desktop UA to bypass third-party identity providers blocking embedded WebViews.
        private const val USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    }
}
