package com.fakecall.phone

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/** The prepared voice played through the phone's earpiece after answering. */
object VoiceClip {
    private var player: MediaPlayer? = null
    private var out: OutputStream? = null

    private fun file(c: Context) = File(c.filesDir, "voice.clip")
    private fun tmp(c: Context) = File(c.filesDir, "voice.tmp")

    fun has(c: Context) = file(c).exists() && file(c).length() > 0

    fun begin(c: Context): Boolean = try {
        out?.close()
        out = FileOutputStream(tmp(c))
        true
    } catch (e: Exception) { false }

    fun chunk(b: ByteArray) {
        try { out?.write(b) } catch (e: Exception) { }
    }

    fun end(c: Context) {
        try {
            out?.flush(); out?.close(); out = null
            file(c).delete()
            tmp(c).renameTo(file(c))
        } catch (e: Exception) { }
    }

    fun clear(c: Context) {
        stop()
        file(c).delete()
    }

    fun play(c: Context) {
        if (!has(c)) return
        stop()
        try {
            val p = MediaPlayer()
            p.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            p.setDataSource(file(c).absolutePath)
            p.setVolume(1f, 1f)
            p.prepare()
            p.start()
            player = p
        } catch (e: Exception) { stop() }
    }

    fun pause(on: Boolean) {
        try { if (on) player?.pause() else player?.start() } catch (e: Exception) { }
    }

    fun stop() {
        try { player?.stop() } catch (e: Exception) { }
        try { player?.release() } catch (e: Exception) { }
        player = null
    }
}
