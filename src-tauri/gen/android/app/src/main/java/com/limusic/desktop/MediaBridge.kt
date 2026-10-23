package com.limusic.desktop

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.webkit.WebView
import androidx.core.content.ContextCompat

/**
 * The Rust <-> Android seam for media.
 *
 * Rust calls the `@JvmStatic` methods here (through JNI) to publish what is playing and what the
 * transport state is. The other direction is [MediaBridgeNative.nativeCommand], implemented in
 * Rust: the notification, lock screen, headset and Bluetooth buttons land there and are forwarded
 * to the player.
 *
 * The service is started lazily on the first track, so launching the app without playing anything
 * never posts a foreground notification.
 */
object MediaBridge {
    @Volatile
    private var appContext: Context? = null

    /** The foreground activity, for starting the sign-in screen and backgrounding on Back. */
    @Volatile
    private var activity: Activity? = null

    /** The app's WebView, for platform settings the SPA cannot reach. */
    @Volatile
    internal var webView: WebView? = null

    /** Whether a Limusic activity is currently resumed. An FGS may only be started from here. */
    @Volatile
    internal var visible: Boolean = false

    /** The live service, if one is running. Set/cleared by [PlaybackService]. */
    @Volatile
    internal var service: PlaybackService? = null

    /** Latest state, so a service that starts late paints the right card immediately. */
    internal data class State(
        var title: String = "",
        var artist: String = "",
        var album: String = "",
        var cover: String = "",
        var playing: Boolean = false,
        var position: Double = 0.0,
        var duration: Double = 0.0,
        var volume: Int = 100,
    )

    internal val state = State()

    @JvmStatic
    fun attach(context: Context) {
        appContext = context.applicationContext
    }

    @JvmStatic
    fun attachActivity(activity: Activity) {
        this.activity = activity
    }

    internal fun onResume() {
        visible = true
        // A service that started while the app was in the background may not have been allowed to
        // call startForeground. Retry now that an activity is visible.
        service?.refresh()
    }

    internal fun onPause() {
        visible = false
    }

    internal fun attachWebView(webView: WebView) {
        this.webView = webView
    }

    /** Open the Google sign-in WebView (`LoginActivity`). */
    @JvmStatic
    fun openLogin() {
        val act = activity
        if (act != null) {
            // Rust calls this on a native thread. Starting an activity belongs on the UI thread;
            // doing it inline can block the JNI call and leave the sign-in sheet on "Waiting".
            act.runOnUiThread {
                try {
                    act.startActivity(Intent(act, LoginActivity::class.java))
                } catch (e: Exception) {
                    android.util.Log.w("Limusic", "could not open sign-in", e)
                    MediaBridgeNative.nativeLoginError("Couldn't open Google sign-in: ${e.message}")
                }
            }
            return
        }
        val context = appContext ?: return
        try {
            context.startActivity(
                Intent(context, LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        } catch (e: Exception) {
            android.util.Log.w("Limusic", "could not open sign-in", e)
            MediaBridgeNative.nativeLoginError("Couldn't open Google sign-in: ${e.message}")
        }
    }

    /** Back at the root of the SPA: leave the app running in the background, music included. */
    @JvmStatic
    fun background() {
        val activity = activity ?: return
        activity.runOnUiThread { activity.moveTaskToBack(true) }
    }

    @JvmStatic
    fun start() {}

    @JvmStatic
    fun metadata(title: String, artist: String, album: String, cover: String) {
        state.title = title
        state.artist = artist
        state.album = album
        if (cover != state.cover) {
            state.cover = cover
            service?.invalidateArtwork()
        }
        ensureService()
        service?.refresh()
    }

    @JvmStatic
    fun album(album: String) {
        state.album = album
        service?.refresh()
    }

    @JvmStatic
    fun duration(seconds: Double) {
        state.duration = seconds
        service?.refresh()
    }

    @JvmStatic
    fun playback(playing: Boolean, position: Double) {
        state.playing = playing
        state.position = position
        service?.refresh()
    }

    @JvmStatic
    fun volume(volume: Int) {
        state.volume = volume
    }

    @JvmStatic
    fun openUrl(url: String) {
        val context = appContext ?: return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        } catch (e: Exception) {
            android.util.Log.w("Limusic", "could not open $url", e)
        }
    }

    /** True while the service holds a foreground notification (used by the activity). */
    internal fun isRunning(): Boolean = service != null

    private fun ensureService() {
        val context = appContext ?: return
        if (service != null) return
        // Android 12+ refuses a foreground service started from the background. A restored queue
        // at launch must not try; the service starts on the first play while an activity is up.
        if (!visible) {
            android.util.Log.d("Limusic", "playback service deferred until the app is visible")
            return
        }
        val intent = Intent(context, PlaybackService::class.java)
            .setAction(PlaybackService.ACTION_REFRESH)
        try {
            ContextCompat.startForegroundService(context, intent)
        } catch (e: Exception) {
            android.util.Log.w("Limusic", "could not start playback service", e)
        }
    }
}
