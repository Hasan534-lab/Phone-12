package com.fakecall.phone

import android.content.Context
import android.util.Range
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Records the camera with sound into normal MP4 files (H.264 + AAC) using CameraX. */
object NativeRecorder {
    private var provider: ProcessCameraProvider? = null
    private var recording: Recording? = null

    fun dir(c: Context): File = File(c.filesDir, "rec").also { it.mkdirs() }

    fun start(
        act: AppCompatActivity, lens: String, height: Int, fps: Int,
        onErr: (String) -> Unit, onDone: (String, String, Long, Long) -> Unit
    ) {
        stop()
        val fut = ProcessCameraProvider.getInstance(act)
        fut.addListener({
            try {
                val p = fut.get()
                provider = p
                val q = when {
                    height >= 2160 -> Quality.UHD
                    height >= 1080 -> Quality.FHD
                    height >= 720 -> Quality.HD
                    else -> Quality.SD
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(q, FallbackStrategy.lowerQualityOrHigherThan(Quality.SD))
                    )
                    .build()
                val vc = VideoCapture.Builder(recorder).setTargetFrameRate(Range(fps, fps)).build()
                val sel = if (lens == "user") CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
                p.unbindAll()
                p.bindToLifecycle(act, sel, vc)
                val startMs = System.currentTimeMillis()
                val id = "r$startMs"
                val f = File(dir(act), "$id.mp4")
                recording = recorder.prepareRecording(act, FileOutputOptions.Builder(f).build())
                    .withAudioEnabled()
                    .start(ContextCompat.getMainExecutor(act)) { ev ->
                        if (ev is VideoRecordEvent.Finalize) {
                            recording = null
                            try { provider?.unbindAll() } catch (e: Exception) { }
                            if (f.exists() && f.length() > 2000) {
                                onDone(id, f.name, startMs, (System.currentTimeMillis() - startMs) / 1000)
                            } else {
                                f.delete()
                                onErr("Recording failed")
                            }
                        }
                    }
            } catch (e: Exception) {
                onErr("Recording failed")
            }
        }, ContextCompat.getMainExecutor(act))
    }

    fun stop() {
        try { recording?.stop() } catch (e: Exception) { }
        recording = null
    }

    /** Qualities and frame rates this camera really supports, as JSON. */
    fun caps(act: AppCompatActivity, lens: String, cb: (String) -> Unit) {
        val fut = ProcessCameraProvider.getInstance(act)
        fut.addListener({
            try {
                val p = fut.get()
                val sel = if (lens == "user") CameraSelector.DEFAULT_FRONT_CAMERA
                else CameraSelector.DEFAULT_BACK_CAMERA
                val infos = sel.filter(p.availableCameraInfos)
                if (infos.isEmpty()) { cb("{}"); return@addListener }
                val info = infos[0]
                val hs = ArrayList<Int>()
                for (qq in QualitySelector.getSupportedQualities(info)) {
                    when (qq) {
                        Quality.SD -> hs.add(480)
                        Quality.HD -> hs.add(720)
                        Quality.FHD -> hs.add(1080)
                        Quality.UHD -> hs.add(2160)
                        else -> { }
                    }
                }
                hs.sort()
                val fl = ArrayList<Int>()
                try {
                    val ranges = info.supportedFrameRateRanges
                    for (v in intArrayOf(24, 30, 60)) {
                        if (ranges.isEmpty() || ranges.any { r -> v >= r.lower && v <= r.upper }) fl.add(v)
                    }
                } catch (e: Throwable) {
                    fl.add(30)
                }
                if (fl.isEmpty()) fl.add(30)
                cb(JSONObject().put("q", JSONArray(hs)).put("f", JSONArray(fl)).toString())
            } catch (e: Throwable) {
                cb("{}")
            }
        }, ContextCompat.getMainExecutor(act))
    }
}
