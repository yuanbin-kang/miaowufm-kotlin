package com.miaowufm.player.ui.comic

import android.annotation.SuppressLint
import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.miaowufm.player.data.comic.ComicSourceManager

/** Generic Web login/challenge page. Cookies are shared with comic source HTTP clients. */
class ComicSourceLoginActivity : Activity() {
    companion object {
        const val EXTRA_SOURCE_ID = "comic_source_id"
        const val EXTRA_LOGIN_COOKIES = "comic_source_login_cookies"
        const val EXTRA_LOGIN_URL = "comic_source_login_url"
    }

    private lateinit var webView: WebView

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val sourceId = intent.getStringExtra(EXTRA_SOURCE_ID)
            ?: ComicSourceManager.selectedSourceId()
        val source = ComicSourceManager.source(sourceId)
        if (source == null || !source.supportsWebLogin) {
            finish()
            return
        }
        title = "${source.displayName} 登录"

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
        }

        webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            settings.userAgentString =
                "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
            webViewClient = WebViewClient()
            webChromeClient = WebChromeClient()
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)

        val done = Button(this).apply { // MIAOWU_UI_STANDARD_ALLOW_DIRECT: native WebView Activity
            text = "完成"
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(93, 63, 211))
            setOnClickListener {
                val currentUrl = webView.url.orEmpty()
                val cookies = CookieManager.getInstance().getCookie(currentUrl).orEmpty()
                CookieManager.getInstance().flush()
                setResult(
                    RESULT_OK,
                    android.content.Intent()
                        .putExtra(EXTRA_LOGIN_COOKIES, cookies)
                        .putExtra(EXTRA_LOGIN_URL, currentUrl)
                )
                finish()
            }
        }
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(webView)
            addView(done, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 144))
        }
        ViewCompat.setOnApplyWindowInsetsListener(layout) { view, windowInsets ->
            val safeInsets = windowInsets.getInsets(
                WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
            )
            view.setPadding(safeInsets.left, safeInsets.top, safeInsets.right, safeInsets.bottom)
            windowInsets
        }
        setContentView(layout)
        ViewCompat.requestApplyInsets(layout)
        webView.loadUrl(ComicSourceManager.effectiveMirror(source.id))
    }

    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }

    override fun onDestroy() {
        if (::webView.isInitialized) {
            webView.stopLoading()
            webView.destroy()
        }
        super.onDestroy()
    }
}
