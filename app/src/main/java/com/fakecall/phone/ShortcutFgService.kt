package com.fakecall.phone

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.VolumeProvider
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.view.KeyEvent
import androidx.core.content.ContextCompat

/**
 * Keeps the app alive and, while the screen is off, holds a silent media session that receives the
 * volume buttons. Works on phones that do not hand key events to the accessibility service.
 */
class ShortcutFgService : Service() {
    private var session: MediaSession? = null
    private var track: AudioTrack? = null
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            when (i.action) {
                Intent.ACTION_SCREEN_OFF -> startSession()
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> stopSession()
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("shortcut", "Shortcut", NotificationManager.IMPORTANCE_LOW))
        val n = Notification.Builder(this, "shortcut")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("CamPhone")
            .setContentText("Shortcut is active")
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(1001, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(1001, n)
        }
        val f = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(this, screenReceiver, f, ContextCompat.RECEIVER_NOT_EXPORTED)
        if (!(getSystemService(POWER_SERVICE) as PowerManager).isInteractive) startSession()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    @Suppress("DEPRECATION")
    private fun startSession() {
        if (session != null || !ShortcutCore.prefs(this).getBoolean("on", true)) return
        try {
            val s = MediaSession(this, "camphone-shortcut")
            s.setFlags(MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS)
            s.setPlaybackState(
                PlaybackState.Builder()
                    .setState(PlaybackState.STATE_PLAYING, 0, 1f)
                    .setActions(PlaybackState.ACTION_PLAY_PAUSE)
                    .build()
            )
            s.setPlaybackToRemote(object : VolumeProvider(VolumeProvider.VOLUME_CONTROL_RELATIVE, 100, 50) {
                override fun onAdjustVolume(direction: Int) {
                    ShortcutCore.note(this@ShortcutFgService, "media session")
                    if (RingController.ringing) { RingController.silence(); return }
                    if (direction < 0) ShortcutCore.press(this@ShortcutFgService, KeyEvent.KEYCODE_VOLUME_DOWN)
                    else if (direction > 0) ShortcutCore.press(this@ShortcutFgService, KeyEvent.KEYCODE_VOLUME_UP)
                }
            })
            s.isActive = true
            session = s
            startSilence()
        } catch (e: Exception) {
            session = null
        }
    }

    private fun startSilence() {
        try {
            val rate = 8000
            val bytes = ByteArray(rate * 2)
            val t = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .build()
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(rate)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build()
                )
                .setBufferSizeInBytes(bytes.size)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()
            t.write(bytes, 0, bytes.size)
            t.setLoopPoints(0, rate, -1)
            t.play()
            track = t
        } catch (e: Exception) { }
    }

    private fun stopSession() {
        try { track?.stop(); track?.release() } catch (e: Exception) { }
        track = null
        try { session?.isActive = false; session?.release() } catch (e: Exception) { }
        session = null
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenReceiver) } catch (e: Exception) { }
        stopSession()
        super.onDestroy()
    }
}
