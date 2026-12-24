package com.jhsoft.avataragent.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.util.Base64
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream

@SuppressLint("MissingPermission")
@Composable
fun ArCameraPreview(
    modifier: Modifier = Modifier,
    useFrontCamera: Boolean = true,
    onTextureViewReady: (TextureView) -> Unit = {}
) {
    key(useFrontCamera) {
        val cameraHolder = remember {
            object {
                var device: CameraDevice? = null
                var session: CameraCaptureSession? = null
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                try { cameraHolder.session?.close() } catch (_: Exception) {}
                try { cameraHolder.device?.close() } catch (_: Exception) {}
            }
        }

        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                TextureView(ctx).apply {
                    onTextureViewReady(this)
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            val manager = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                            val desiredFacing = if (useFrontCamera) {
                                CameraCharacteristics.LENS_FACING_FRONT
                            } else {
                                CameraCharacteristics.LENS_FACING_BACK
                            }
                            val cameraId = manager.cameraIdList.firstOrNull { id ->
                                manager.getCameraCharacteristics(id).get(CameraCharacteristics.LENS_FACING) == desiredFacing
                            } ?: manager.cameraIdList.firstOrNull() ?: return

                            manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                                override fun onOpened(cam: CameraDevice) {
                                    cameraHolder.device = cam
                                    val surface = Surface(st)
                                    val req = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                        addTarget(surface)
                                    }
                                    cam.createCaptureSession(
                                        listOf(surface),
                                        object : CameraCaptureSession.StateCallback() {
                                            override fun onConfigured(session: CameraCaptureSession) {
                                                cameraHolder.session = session
                                                session.setRepeatingRequest(req.build(), null, null)
                                            }
                                            override fun onConfigureFailed(session: CameraCaptureSession) {}
                                        },
                                        null
                                    )
                                }
                                override fun onDisconnected(cam: CameraDevice) { cam.close() }
                                override fun onError(cam: CameraDevice, error: Int) { cam.close() }
                            }, null)
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            }
        )
    }
}

fun captureTextureViewBase64(textureView: TextureView?): String? {
    val bmp = textureView?.bitmap ?: return null
    val scaled = Bitmap.createScaledBitmap(bmp, 640, (640f * bmp.height / bmp.width.coerceAtLeast(1)).toInt().coerceAtLeast(360), true)
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
