package com.fakecall.phone

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.TextureOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import com.google.common.collect.ImmutableList
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Saves a recording to the gallery or shares it, optionally burning the tag into the video. */
object Exporter {
    const val TAG = "\u0648\u0627\u062d\u062f \u06a9\u0634\u0641 \u0648 \u0631\u0635\u062f \u067e.\u0634.\u0645"

    @androidx.annotation.OptIn(markerClass = [UnstableApi::class])
    private fun addTag(c: Context, src: File, out: File, done: (Boolean) -> Unit) {
        try {
            var w = 1280
            var h = 720
            try {
                val r = MediaMetadataRetriever()
                r.setDataSource(src.absolutePath)
                w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toInt() ?: 1280
                h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toInt() ?: 720
                val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toInt() ?: 0
                r.release()
                if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            } catch (e: Exception) { }
            val scale = min(1f, 1280f / max(w, h))
            val bw = max(2, (w * scale).toInt())
            val bh = max(2, (h * scale).toInt())
            val bmp = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_8888)
            val cv = Canvas(bmp)
            val p = Paint(Paint.ANTI_ALIAS_FLAG)
            p.color = Color.argb(150, 255, 255, 255)
            p.textSize = 0.034f * min(bw, bh)
            p.textAlign = Paint.Align.RIGHT
            p.setShadowLayer(3f, 0f, 0f, Color.argb(110, 0, 0, 0))
            cv.drawText(TAG, bw - 0.03f * bw, bh - 0.03f * bh, p)
            val overlay = BitmapOverlay.createStaticBitmapOverlay(bmp)
            val fx = Effects(emptyList(), listOf(OverlayEffect(ImmutableList.of<TextureOverlay>(overlay))))
            val item = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(src))).setEffects(fx).build()
            val tr = Transformer.Builder(c)
                .setVideoMimeType(MimeTypes.VIDEO_H264)
                .addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, exportResult: ExportResult) { done(true) }
                    override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { done(false) }
                })
                .build()
            tr.start(item, out.absolutePath)
        } catch (e: Throwable) {
            done(false)
        }
    }

    private fun toGallery(c: Context, f: File, name: String): String? {
        if (Build.VERSION.SDK_INT < 29) return null
        return try {
            val safe = name.replace(Regex("[\\\\/:*?\"<>|]+"), "_")
            val cv = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, safe + "_" + System.currentTimeMillis() % 100000 + ".mp4")
                put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_MOVIES + "/CamPhone")
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }
            val uri = c.contentResolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, cv) ?: return null
            c.contentResolver.openOutputStream(uri)?.use { o -> f.inputStream().use { it.copyTo(o) } }
            val done = ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }
            c.contentResolver.update(uri, done, null, null)
            uri.toString()
        } catch (e: Exception) {
            null
        }
    }

    /** action = "save" or "share" */
    fun run(c: Context, src: File, id: String, name: String, tag: Boolean, action: String, cb: (Boolean, String) -> Unit) {
        if (!src.exists()) { cb(false, ""); return }
        val finish = { out: File ->
            if (action == "share") {
                try {
                    val u = FileProvider.getUriForFile(c, c.packageName + ".fileprovider", out)
                    val i = Intent(Intent.ACTION_SEND).setType("video/mp4")
                        .putExtra(Intent.EXTRA_STREAM, u)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    c.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    cb(true, "")
                } catch (e: Exception) { cb(false, "") }
            } else {
                val u = toGallery(c, out, name)
                cb(u != null, u ?: "")
            }
        }
        if (!tag) {
            finish(src)
            return
        }
        val dir = File(c.cacheDir, "tag").also { it.mkdirs() }
        val out = File(dir, "t$id.mp4")
        out.delete()
        addTag(c, src, out) { ok -> if (ok) finish(out) else cb(false, "") }
    }
}
