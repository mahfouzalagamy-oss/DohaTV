package qa.dohatv.app

import android.annotation.SuppressLint
import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.webkit.JavascriptInterface
import android.os.Bundle
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.webkit.WebViewAssetLoader

class MainActivity : Activity() {
    private lateinit var webView: WebView

    inner class TvBridge {
        @JavascriptInterface
        fun isWeakDevice(): Boolean {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            return am.isLowRamDevice || am.memoryClass <= 192 || info.totalMem < 2200L * 1024 * 1024
        }

        @JavascriptInterface
        fun cleanMemory(): String {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val before = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
            runOnUiThread { try { webView.clearCache(true) } catch (_: Exception) { } }
            try {
                am.runningAppProcesses?.forEach { p ->
                    if (p.processName != packageName && p.importance >= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED) {
                        p.pkgList?.forEach { pkg -> if (pkg != packageName) am.killBackgroundProcesses(pkg) }
                    }
                }
                am.getRunningServices(0)
            } catch (_: Exception) { }
            System.gc()
            Thread.sleep(600)
            val after = ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }.availMem
            val mb = { b: Long -> b / (1024 * 1024) }
            return "{\"before\":" + mb(before) + ",\"after\":" + mb(after) + "}"
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemUi()

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/assets/", WebViewAssetLoader.AssetsPathHandler(this))
            .build()

        webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.rgb(7, 19, 29))
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.mediaPlaybackRequiresUserGesture = true
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?) =
                    request?.let { assetLoader.shouldInterceptRequest(it.url) }
                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                    val host = request?.url?.host ?: return true
                    return host != "appassets.androidplatform.net" &&
                        host != "www.aljazeera.net" && host != "aljazeera.net" &&
                        host != "pixabay.com" && host != "www.pixabay.com"
                }
            }
            webChromeClient = WebChromeClient()
            addJavascriptInterface(TvBridge(), "AndroidTV")
        }
        setContentView(webView)
        webView.loadUrl("https://appassets.androidplatform.net/assets/index.html")
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_DPAD_LEFT -> { sendKey("ArrowLeft"); return true }
                KeyEvent.KEYCODE_DPAD_RIGHT -> { sendKey("ArrowRight"); return true }
                KeyEvent.KEYCODE_DPAD_UP -> { sendKey("ArrowUp"); return true }
                KeyEvent.KEYCODE_DPAD_DOWN -> { sendKey("ArrowDown"); return true }
                KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { sendKey("Enter"); return true }
                KeyEvent.KEYCODE_BACK -> {
                    if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else sendKey("Escape")
                    return true
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    private fun sendKey(key: String) {
        webView.evaluateJavascript("document.dispatchEvent(new KeyboardEvent('keydown',{key:'$key',bubbles:true}))", null)
    }

    @Suppress("DEPRECATION")
    private fun hideSystemUi() {
        window.decorView.systemUiVisibility = (View.SYSTEM_UI_FLAG_FULLSCREEN
            or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
            or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            or View.SYSTEM_UI_FLAG_LAYOUT_STABLE)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) hideSystemUi()
    }

    override fun onDestroy() {
        webView.destroy()
        super.onDestroy()
    }
}
