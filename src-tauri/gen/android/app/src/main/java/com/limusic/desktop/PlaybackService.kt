package com.limusic.desktop

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.media.app.NotificationCompat.MediaStyle
import androidx.media.session.MediaButtonReceiver
import android.support.v4.media.MediaMetadataCompat
import android.support.v4.media.session.MediaSessionCompat
import android.support.v4.media.session.PlaybackStateCompat
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Keeps the playback process alive and publishes the media card.
 *
 * The audio itself is decoded by libmpv in Rust (the same engine as the desktop app). This service
 * exists because Android kills background processes without a foreground service, and because the
 * lock screen, headset buttons and Bluetooth controls all speak MediaSession.
 */
class PlaybackService : Service() {
    companion object {
        const val CHANNEL_ID = "limusic_playback"
        const val NOTIFICATION_ID = 41
        const val ACTION_REFRESH = "com.limusic.desktop.action.REFRESH"
        const val ACTION_TOGGLE = "com.limusic.desktop.action.TOGGLE"
        const val ACTION_PLAY = "com.limusic.desktop.action.PLAY"
        const val ACTION_PAUSE = "com.limusic.desktop.action.PAUSE"
        const val ACTION_NEXT = "com.limusic.desktop.action.NEXT"
        const val ACTION_PREV = "com.limusic.desktop.action.PREV"
        const val ACTION_STOP = "com.limusic.desktop.action.STOP"
    }

    private lateinit var session: MediaSessionCompat
    private lateinit var audioManager: AudioManager
    private var focusRequest: AudioFocusRequest? = null
    private var focusHeld = false
    private var wakeLock: PowerManager.WakeLock? = null
    private var noisyReceiver: BroadcastReceiver? = null
    private var resumeOnFocus = false
    private var ducked = false
    private val unduckRunnable = Runnable {
        if (ducked) {
            ducked = false
            command("unduck")
        }
    }
    private var artwork: Bitmap? = null
    private var artworkUrl: String = ""
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var foreground = false
    @Volatile
    private var destroyed = false

    override fun onCreate() {
        super.onCreate()
        MediaBridge.service = this
        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        createChannel()

        session = MediaSessionCompat(this, "Limusic").apply {
            setCallback(object : MediaSessionCompat.Callback() {
                override fun onPlay() = command("play")
                override fun onPause() = command("pause")
                override fun onStop() = command("pause")
                override fun onSkipToNext() = command("next")
                override fun onSkipToPrevious() = command("previous")
                override fun onSeekTo(pos: Long) = command("seek:${pos / 1000.0}")
                override fun onPlayFromMediaId(mediaId: String?, extras: android.os.Bundle?) {
                    command("play")
                }
            })
            setMediaButtonReceiver(
                MediaButtonReceiver.buildMediaButtonPendingIntent(
                    this@PlaybackService,
                    PlaybackStateCompat.ACTION_PLAY_PAUSE,
                ),
            )
            setFlags(
                MediaSessionCompat.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSessionCompat.FLAG_HANDLES_TRANSPORT_CONTROLS,
            )
            isActive = true
        }

        registerNoisyReceiver()
        downloadArtworkIfNeeded()
        refresh()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_TOGGLE -> command("toggle")
            ACTION_PLAY -> command("play")
            ACTION_PAUSE -> command("pause")
            ACTION_NEXT -> command("next")
            ACTION_PREV -> command("previous")
            ACTION_STOP -> {
                command("pause")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {}
        }
        downloadArtworkIfNeeded()
        refresh()
        // Not sticky: a restarted service would have no Rust playback engine (the native library is
        // loaded by the activity), so it could only show a dead notification.
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        destroyed = true
        MediaBridge.service = null
        unregisterNoisyReceiver()
        abandonFocus()
        releaseWakeLock()
        session.isActive = false
        session.release()
        io.shutdownNow()
        super.onDestroy()
    }

    /** A new cover: forget the decoded bitmap so the downloader fetches it. */
    fun invalidateArtwork() {
        artwork = null
        artworkUrl = ""
        downloadArtworkIfNeeded()
    }

    /** Push the latest [MediaBridge.state] to the session and the notification. */
    fun refresh() {
        if (destroyed) return
        // Called from Rust's JNI thread as well as the main thread. A notification or session
        // failure must never surface as a Java exception on that native frame; playback is the
        // part that matters.
        try {
            refreshInner()
        } catch (e: Throwable) {
            android.util.Log.e("Limusic", "media notification refresh failed", e)
        }
    }

    private fun refreshInner() {
        val state = MediaBridge.state
        val playing = state.playing

        val metadata = MediaMetadataCompat.Builder()
            .putString(MediaMetadataCompat.METADATA_KEY_TITLE, state.title.ifEmpty { "Limusic" })
            .putString(MediaMetadataCompat.METADATA_KEY_ARTIST, state.artist)
            .putString(MediaMetadataCompat.METADATA_KEY_ALBUM, state.album)
            .putLong(MediaMetadataCompat.METADATA_KEY_DURATION, (state.duration * 1000).toLong())
            .apply { artwork?.let { putBitmap(MediaMetadataCompat.METADATA_KEY_ALBUM_ART, it) } }
            .build()
        session.setMetadata(metadata)

        val actions = PlaybackStateCompat.ACTION_PLAY or
            PlaybackStateCompat.ACTION_PAUSE or
            PlaybackStateCompat.ACTION_PLAY_PAUSE or
            PlaybackStateCompat.ACTION_SKIP_TO_NEXT or
            PlaybackStateCompat.ACTION_SKIP_TO_PREVIOUS or
            PlaybackStateCompat.ACTION_SEEK_TO or
            PlaybackStateCompat.ACTION_STOP
        val playbackState = PlaybackStateCompat.Builder()
            .setActions(actions)
            .setState(
                if (playing) PlaybackStateCompat.STATE_PLAYING else PlaybackStateCompat.STATE_PAUSED,
                (state.position * 1000).toLong(),
                if (playing) 1f else 0f,
            )
            .build()
        session.setPlaybackState(playbackState)

        val notification = buildNotification(playing)
        if (!foreground) {
            try {
                startForeground(NOTIFICATION_ID, notification)
                foreground = true
            } catch (e: Exception) {
                // Android 12+ refuses this if the service was started from the background. Stop
                // rather than leave a zombie service; the next foreground play starts a fresh one.
                android.util.Log.w("Limusic", "startForeground refused; stopping service", e)
                stopSelf()
                return
            }
        } else {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        }

        if (playing) {
            requestFocus()
            acquireWakeLock()
        } else {
            releaseWakeLock()
            abandonFocus()
        }
    }

    private fun buildNotification(playing: Boolean): Notification {
        val state = MediaBridge.state
        val contentIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        fun pending(action: String, code: Int): PendingIntent {
            val intent = Intent(this, PlaybackService::class.java).setAction(action)
            return PendingIntent.getService(
                this,
                code,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        }

        fun action(icon: Int, title: String, action: String, code: Int): NotificationCompat.Action {
            return NotificationCompat.Action(icon, title, pending(action, code))
        }

        val builder = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_music)
            .setContentTitle(state.title.ifEmpty { "Limusic" })
            .setContentText(state.artist)
            .setSubText(state.album.takeIf { it.isNotEmpty() })
            .setContentIntent(contentIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_TRANSPORT)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setDeleteIntent(pending(ACTION_STOP, 4))
            .addAction(
                action(
                    android.R.drawable.ic_media_previous,
                    "Previous",
                    ACTION_PREV,
                    1,
                ),
            )
            .addAction(
                if (playing) {
                    action(android.R.drawable.ic_media_pause, "Pause", ACTION_TOGGLE, 2)
                } else {
                    action(android.R.drawable.ic_media_play, "Play", ACTION_TOGGLE, 2)
                },
            )
            .addAction(action(android.R.drawable.ic_media_next, "Next", ACTION_NEXT, 3))
            .setStyle(
                MediaStyle()
                    .setMediaSession(session.sessionToken)
                    .setShowActionsInCompactView(0, 1, 2),
            )

        artwork?.let { builder.setLargeIcon(it) }
        // The seek bar on Android 13+ comes from the session; the notification itself stays
        // compact. A paused card is not ongoing, so it can be swiped away.
        builder.setOngoing(playing)
        return builder.build()
    }

    private fun downloadArtworkIfNeeded() {
        val url = MediaBridge.state.cover
        if (url.isEmpty() || url == artworkUrl) return
        artworkUrl = url
        io.execute {
            val bitmap = try {
                val parsed = if (url.startsWith("http")) URL(url) else null
                if (parsed == null) null else {
                    val conn = parsed.openConnection() as HttpURLConnection
                    conn.connectTimeout = 8000
                    conn.readTimeout = 8000
                    conn.instanceFollowRedirects = true
                    conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Limusic")
                    conn.inputStream.use { BitmapFactory.decodeStream(it) }
                }
            } catch (e: Exception) {
                android.util.Log.d("Limusic", "artwork fetch failed", e)
                null
            }
            if (bitmap != null) {
                main.post {
                    if (destroyed) return@post
                    artwork = bitmap
                    refresh()
                }
            }
        }
    }

    private fun command(command: String) {
        try {
            MediaBridgeNative.nativeCommand(command)
        } catch (e: Throwable) {
            android.util.Log.w("Limusic", "native media command failed", e)
        }
    }

    private fun createChannel() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Playback",
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            description = "Now playing controls"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        nm.createNotificationChannel(channel)
    }

    private fun requestFocus() {
        if (focusHeld) return
        if (focusRequest == null) {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build()
            focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
                .setAudioAttributes(attrs)
                .setOnAudioFocusChangeListener { change ->
                    when (change) {
                        AudioManager.AUDIOFOCUS_LOSS -> {
                            if (MediaBridge.state.playing) {
                                resumeOnFocus = false
                                command("pause")
                            }
                        }
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                            if (MediaBridge.state.playing) {
                                resumeOnFocus = true
                                command("pause")
                            }
                        }
                        // Notification sounds and other short interruptions: duck for three
                        // seconds instead of stopping the music. The Rust side remembers and
                        // restores the exact mpv volume; the UI slider never moves.
                        AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                            if (MediaBridge.state.playing) {
                                ducked = true
                                command("duck")
                                main.removeCallbacks(unduckRunnable)
                                main.postDelayed(unduckRunnable, 3000)
                            }
                        }
                        AudioManager.AUDIOFOCUS_GAIN -> {
                            main.removeCallbacks(unduckRunnable)
                            if (ducked) {
                                ducked = false
                                command("unduck")
                            }
                            if (resumeOnFocus) {
                                resumeOnFocus = false
                                command("play")
                            }
                        }
                    }
                }
                .build()
        }
        audioManager.requestAudioFocus(focusRequest!!)
        focusHeld = true
    }

    private fun abandonFocus() {
        if (!focusHeld) return
        main.removeCallbacks(unduckRunnable)
        if (ducked) {
            ducked = false
            command("unduck")
        }
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusHeld = false
    }

    @Suppress("DEPRECATION")
    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Limusic::Playback").apply {
            setReferenceCounted(false)
            acquire(6 * 60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { if (it.isHeld) it.release() }
        wakeLock = null
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiver != null) return
        noisyReceiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                    command("pause")
                }
            }
        }
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        val receiver = noisyReceiver ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(receiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            registerReceiver(receiver, filter)
        }
    }

    private fun unregisterNoisyReceiver() {
        noisyReceiver?.let {
            try {
                unregisterReceiver(it)
            } catch (_: IllegalArgumentException) {
            }
        }
        noisyReceiver = null
    }
}
