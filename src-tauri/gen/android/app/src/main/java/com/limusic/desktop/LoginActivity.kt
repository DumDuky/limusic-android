package com.limusic.desktop

import android.annotation.SuppressLint
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

/**
 * Google sign-in in a real WebView, with the resulting YouTube cookies handed to Rust.
 *
 * Google refuses its OAuth flow in a plain embedded WebView (a UA containing "wv", plus WebView
 * client hints), so this loads the desktop page with a desktop Chrome UA and extracts the
 * `.youtube.com` cookies through `CookieManager` once the redirect lands on music.youtube.com.
 * The app's main WebView and this one share the app-wide cookie jar.
 *
 * If Google still refuses, the account sheet keeps the paste-a-cookie path as a fallback.
 */
class LoginActivity : AppCompatActivity() {
    private lateinit var web: WebView
    private lateinit var progress: ProgressBar
    private var finished = false
    private var attempts = 0

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP,
        value.toFloat(),
        resources.displayMetrics,
    ).toInt()

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(6), dp(6), dp(6))
            setBackgroundColor(Color.WHITE)
        }
        val title = TextView(this).apply {
            text = "Sign in to YouTube Music"
            setTextColor(Color.parseColor("#111111"))
            textSize = 16f
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val close = Button(this).apply {
            text = "Close"
            setOnClickListener { finish() }
        }
        bar.addView(title)
        bar.addView(close)

        progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            isIndeterminate = false
            max = 100
            visibility = View.VISIBLE
        }

        web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.javaScriptCanOpenWindowsAutomatically = true
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.setSupportZoom(false)
            settings.builtInZoomControls = false
            settings.displayZoomControls = false
            settings.userAgentString = DESKTOP_UA
            isVerticalScrollBarEnabled = false
        }
        CookieManager.getInstance().setAcceptCookie(true)
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true)

        web.webViewClient = object : WebViewClient() {
            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                view?.let { injectBrowserSpoof(it) }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view != null) injectBrowserSpoof(view)
                progress.visibility = View.INVISIBLE
                if (url != null && isYouTubeMusic(url)) {
                    attempts = 0
                    view?.postDelayed({ captureCookies() }, 1200)
                }
            }
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) this@LoginActivity.title = title
            }
        }

        root.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(progress, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(3)))
        root.addView(web, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finish()
                }
            },
        )

        web.loadUrl(
            "https://accounts.google.com/ServiceLogin?service=youtube&continue=https%3A%2F%2Fmusic.youtube.com%2F",
        )
    }

    private fun isYouTubeMusic(url: String): Boolean = try {
        Uri.parse(url).host?.endsWith("music.youtube.com") == true
    } catch (_: Exception) {
        false
    }

    /**
     * Google's "This browser or app may not be secure" page is triggered by WebView fingerprints:
     * the `wv` user agent, `navigator.webdriver`, and the `Android WebView` brand in
     * `navigator.userAgentData`. The UA is already a desktop Chrome string; this patches the JS
     * surface to match it. If Google's server-side checks still win, the account sheet keeps the
     * cookie path.
     */
    private fun injectBrowserSpoof(view: WebView) {
        view.evaluateJavascript(SPOOF_JS, null)
    }

    private fun captureCookies() {
        if (finished) return
        val manager = CookieManager.getInstance()
        val youtube = manager.getCookie("https://www.youtube.com") ?: ""
        val music = manager.getCookie("https://music.youtube.com") ?: ""
        val cookie = if (youtube.isNotBlank()) youtube else music
        if (cookie.contains("SAPISID") || cookie.contains("__Secure-3PASID")) {
            finished = true
            manager.flush()
            MediaBridgeNative.nativeLoginCookie(cookie)
            runOnUiThread { finish() }
        } else if (attempts++ < 8) {
            web.postDelayed({ captureCookies() }, 750)
        } else {
            Toast.makeText(
                this,
                "Google did not complete the sign-in. Try again, or use the cookie option in Account.",
                Toast.LENGTH_LONG,
            ).show()
        }
    }

    override fun onDestroy() {
        try {
            web.destroy()
        } catch (_: Throwable) {
        }
        super.onDestroy()
    }

    companion object {
        private const val DESKTOP_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
                "(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36"

        private const val SPOOF_JS = """
            (function () {
              try {
                Object.defineProperty(navigator, 'webdriver', { get: () => false, configurable: true });
                Object.defineProperty(navigator, 'platform', { get: () => 'Win32', configurable: true });
                Object.defineProperty(navigator, 'vendor', { get: () => 'Google Inc.', configurable: true });
                const brands = [
                  { brand: 'Chromium', version: '140' },
                  { brand: 'Google Chrome', version: '140' },
                  { brand: 'Not?A_Brand', version: '24' }
                ];
                const uaData = {
                  brands: brands,
                  mobile: false,
                  platform: 'Windows',
                  getHighEntropyValues: () => Promise.resolve({
                    brands: brands, mobile: false, platform: 'Windows', platformVersion: '10.0.0',
                    architecture: 'x86', bitness: '64', model: '', uaFullVersion: '140.0.0.0',
                    fullVersionList: brands
                  })
                };
                Object.defineProperty(navigator, 'userAgentData', { get: () => uaData, configurable: true });
                window.chrome = window.chrome || {};
                window.chrome.runtime = window.chrome.runtime || {};
                window.chrome.app = window.chrome.app || { isInstalled: false };
              } catch (e) {}
            })();
        """
    }
}
