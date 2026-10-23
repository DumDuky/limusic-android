package com.limusic.desktop

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.webkit.WebView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge

class MainActivity : TauriActivity() {
  // We route Back through the SPA (close settings/player/dialog, then history). Leaving Wry's
  // own callback enabled would make it run first and walk the WebView history behind a modal.
  override val handleBackNavigation: Boolean = false

  override fun onCreate(savedInstanceState: Bundle?) {
    // The Kotlin side of the media bridge needs an application context; Rust only has the JVM.
    MediaBridge.attach(applicationContext)
    enableEdgeToEdge()
    super.onCreate(savedInstanceState)
    MediaBridge.attachActivity(this)
    try {
      MediaBridgeNative.nativeInit()
    } catch (e: Throwable) {
      android.util.Log.w("Limusic", "media bridge init failed", e)
    }
    // Media-session notifications are exempt from this on stock Android, but One UI can hide the
    // channel without it. Asking once at launch is what keeps the lock-screen controls visible.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
      checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) {
      requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 41)
    }

    // Hand every Back press to the SPA: it closes settings / the player / a dialog first, then
    // walks the SvelteKit history, and only backgrounds at the root. Without this the WebView's
    // own callback would navigate the page behind an open modal.
    onBackPressedDispatcher.addCallback(
      this,
      object : OnBackPressedCallback(true) {
        override fun handleOnBackPressed() {
          val view = MediaBridge.webView
          if (view == null) {
            moveTaskToBack(true)
            return
          }
          // Direct JS, not a Tauri event: one press gets an immediate handled/exit answer. This
          // is what makes Back close the player/sheet on the first tap instead of several.
          view.evaluateJavascript("window.__limusicBack ? window.__limusicBack() : 'exit'") { result ->
            if (result == null || !result.contains("handled")) {
              moveTaskToBack(true)
            }
          }
        }
      },
    )
  }

  override fun onResume() {
    super.onResume()
    MediaBridge.onResume()
  }

  override fun onPause() {
    MediaBridge.onPause()
    super.onPause()
  }

  /**
   * Configure the app WebView once Tauri has created it.
   *
   * Pinch zoom in a native app feels like a browser bug, and Android's scrollbars are drawn even
   * when the page has its own scroll containers. Both are turned off at the platform level;
   * `app.html`'s viewport meta covers the rest.
   */
  override fun onWebViewCreate(webView: WebView) {
    super.onWebViewCreate(webView)
    webView.settings.apply {
      setSupportZoom(false)
      builtInZoomControls = false
      displayZoomControls = false
    }
    webView.isVerticalScrollBarEnabled = false
    webView.isHorizontalScrollBarEnabled = false
    webView.overScrollMode = View.OVER_SCROLL_NEVER
    MediaBridge.attachWebView(webView)
  }
}
