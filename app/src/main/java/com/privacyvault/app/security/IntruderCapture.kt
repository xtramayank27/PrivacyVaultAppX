package com.privacyvault.app.security

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.privacyvault.app.di.AppContainer
import kotlinx.coroutines.launch
import java.io.File

/** Silently takes a front-camera photo (no preview is ever shown) and stores it encrypted in the vault. */
class IntruderCapture(private val c: AppContainer) {

    fun capture(activity: FragmentActivity) {
        if (!c.prefs.intruder.value) return
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) return
        val future = ProcessCameraProvider.getInstance(activity)
        future.addListener({
            try {
                val provider = future.get()
                if (!provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) return@addListener
                val imageCapture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .build()
                provider.unbindAll()
                provider.bindToLifecycle(activity, CameraSelector.DEFAULT_FRONT_CAMERA, imageCapture)
                val tmp = File(c.crypto.tempDir.apply { mkdirs() }, "intruder_${System.currentTimeMillis()}.jpg")
                // Short delay so auto-exposure can settle before the shot.
                Handler(Looper.getMainLooper()).postDelayed({
                    imageCapture.takePicture(
                        ImageCapture.OutputFileOptions.Builder(tmp).build(),
                        ContextCompat.getMainExecutor(activity),
                        object : ImageCapture.OnImageSavedCallback {
                            override fun onImageSaved(output: ImageCapture.OutputFileResults) {
                                provider.unbindAll()
                                c.appScope.launch { c.repo.saveIntruder(tmp) }
                            }

                            override fun onError(exception: ImageCaptureException) {
                                provider.unbindAll()
                                tmp.delete()
                            }
                        }
                    )
                }, 600)
            } catch (e: Exception) {
                // best effort only
            }
        }, ContextCompat.getMainExecutor(activity))
    }
}
