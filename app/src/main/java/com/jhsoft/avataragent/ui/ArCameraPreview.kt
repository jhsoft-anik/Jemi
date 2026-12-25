package com.jhsoft.avataragent.ui

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.SurfaceTexture
import android.hardware.camera2.*
import android.hardware.camera2.params.StreamConfigurationMap
import android.util.Base64
import android.util.Log
import android.util.Size
import android.view.Surface
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min

/**
 * Camera2 preview for AR background / video-call PiP.
 * Picks a real preview size from the device, compensates the sensor
 * orientation so the image is upright in portrait, enables continuous
 * autofocus/auto-exposure, and reports failures instead of a black screen.
 */
@SuppressLint("MissingPermission")
@Composable
fun ArCameraPreview(
    modifier: Modifier = Modifier,
    useFrontCamera: Boolean = true,
    onTextureViewReady: (TextureView) -> Unit = {},
    onCameraError: (String) -> Unit = {}
) {
    key(useFrontCamera) {
        val cameraHolder = remember {
            object {
                var device: CameraDevice? = null
                var session: CameraCaptureSession? = null
                var previewSize: Size? = null
                var totalRotation: Int = 90
            }
        }

        DisposableEffect(Unit) {
            onDispose {
                try { cameraHolder.session?.close() } catch (_: Exception) {}
                try { cameraHolder.device?.close() } catch (_: Exception) {}
                cameraHolder.session = null
                cameraHolder.device = null
            }
        }

        AndroidView(
            modifier = modifier,
            factory = { ctx ->
                TextureView(ctx).apply {
                    onTextureViewReady(this)
                    surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                        override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                            val textureView = this@apply
                            try {
                                val manager = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                                val desiredFacing = if (useFrontCamera) {
                                    CameraCharacteristics.LENS_FACING_FRONT
                                } else {
                                    CameraCharacteristics.LENS_FACING_BACK
                                }
                                val cameraId = manager.cameraIdList.firstOrNull { id ->
                                    manager.getCameraCharacteristics(id)
                                        .get(CameraCharacteristics.LENS_FACING) == desiredFacing
                                } ?: manager.cameraIdList.firstOrNull()
                                if (cameraId == null) {
                                    onCameraError("এই ডিভাইসে ক্যামেরা পাওয়া যায়নি")
                                    return
                                }
                                val chars = manager.getCameraCharacteristics(cameraId)
                                val sensorOrientation =
                                    chars.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 90
                                val displayRotation = (textureView.display?.rotation ?: Surface.ROTATION_0) * 90
                                val totalRotation = (sensorOrientation - displayRotation + 360) % 360
                                cameraHolder.totalRotation = totalRotation

                                val previewSize = choosePreviewSize(
                                    chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP),
                                    width, height
                                )
                                cameraHolder.previewSize = previewSize
                                st.setDefaultBufferSize(previewSize.width, previewSize.height)
                                configureTransform(textureView, width, height, previewSize, totalRotation)

                                manager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                                    override fun onOpened(cam: CameraDevice) {
                                        cameraHolder.device = cam
                                        try {
                                            val surface = Surface(st)
                                            val req = cam.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                                addTarget(surface)
                                                set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE)
                                                set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                                                set(CaptureRequest.CONTROL_AWB_MODE, CaptureRequest.CONTROL_AWB_MODE_AUTO)
                                            }
                                            @Suppress("DEPRECATION")
                                            cam.createCaptureSession(
                                                listOf(surface),
                                                object : CameraCaptureSession.StateCallback() {
                                                    override fun onConfigured(session: CameraCaptureSession) {
                                                        cameraHolder.session = session
                                                        try {
                                                            session.setRepeatingRequest(req.build(), null, null)
                                                        } catch (e: Exception) {
                                                            Log.e("ArCamera", "setRepeatingRequest failed", e)
                                                            onCameraError("ক্যামেরা preview শুরু হয়নি")
                                                        }
                                                    }

                                                    override fun onConfigureFailed(session: CameraCaptureSession) {
                                                        Log.e("ArCamera", "session configure failed")
                                                        onCameraError("ক্যামেরা preview শুরু হয়নি")
                                                    }
                                                },
                                                null
                                            )
                                        } catch (e: Exception) {
                                            Log.e("ArCamera", "create session failed", e)
                                            onCameraError("ক্যামেরা preview শুরু হয়নি")
                                            try { cam.close() } catch (_: Exception) {}
                                        }
                                    }

                                    override fun onDisconnected(cam: CameraDevice) {
                                        try { cam.close() } catch (_: Exception) {}
                                    }

                                    override fun onError(cam: CameraDevice, error: Int) {
                                        Log.e("ArCamera", "camera error $error")
                                        onCameraError("ক্যামেরা ত্রুটি ($error)")
                                        try { cam.close() } catch (_: Exception) {}
                                    }
                                }, null)
                            } catch (e: SecurityException) {
                                Log.e("ArCamera", "camera permission denied", e)
                                onCameraError("ক্যামেরা পারমিশন নেই")
                            } catch (e: Exception) {
                                Log.e("ArCamera", "open camera failed", e)
                                onCameraError("ক্যামেরা খুলতে ব্যর্থ হয়েছে")
                            }
                        }

                        override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
                            val preview = cameraHolder.previewSize ?: return
                            configureTransform(this@apply, w, h, preview, cameraHolder.totalRotation)
                        }

                        override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                            try { cameraHolder.session?.close() } catch (_: Exception) {}
                            try { cameraHolder.device?.close() } catch (_: Exception) {}
                            cameraHolder.session = null
                            cameraHolder.device = null
                            return true
                        }

                        override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                    }
                }
            }
        )
    }
}

private fun choosePreviewSize(map: StreamConfigurationMap?, viewW: Int, viewH: Int): Size {
    val sizes = map?.getOutputSizes(SurfaceTexture::class.java)
        ?.filter { it.width >= 320 && it.height >= 240 }
        .orEmpty()
    if (sizes.isEmpty()) return Size(1280, 720)
    val viewAspect = max(viewW, viewH).toFloat() / max(1, min(viewW, viewH))
    val targetArea = 1280.0 * 720.0
    return sizes.minByOrNull { size ->
        val aspect = max(size.width, size.height).toFloat() / min(size.width, size.height)
        abs(aspect - viewAspect).toDouble() * 4.0 +
            abs(ln(size.width.toDouble() * size.height / targetArea))
    } ?: Size(1280, 720)
}

private fun configureTransform(
    view: TextureView,
    viewWidth: Int,
    viewHeight: Int,
    previewSize: Size,
    rotation: Int
) {
    if (viewWidth == 0 || viewHeight == 0) return
    val matrix = Matrix()
    val viewRect = RectF(0f, 0f, viewWidth.toFloat(), viewHeight.toFloat())
    val centerX = viewRect.centerX()
    val centerY = viewRect.centerY()
    if (rotation == 90 || rotation == 270) {
        val bufferRect = RectF(0f, 0f, previewSize.height.toFloat(), previewSize.width.toFloat())
        bufferRect.offset(centerX - bufferRect.centerX(), centerY - bufferRect.centerY())
        matrix.setRectToRect(viewRect, bufferRect, Matrix.ScaleToFit.FILL)
        val scale = max(
            viewHeight.toFloat() / previewSize.height,
            viewWidth.toFloat() / previewSize.width
        )
        matrix.postScale(scale, scale, centerX, centerY)
        view.setTransform(matrix)
    } else if (rotation == 180) {
        matrix.postRotate(180f, centerX, centerY)
        view.setTransform(matrix)
    } else {
        view.setTransform(null)
    }
}

fun captureTextureViewBase64(textureView: TextureView?): String? {
    val bmp = textureView?.bitmap ?: return null
    val scaled = Bitmap.createScaledBitmap(bmp, 640, (640f * bmp.height / bmp.width.coerceAtLeast(1)).toInt().coerceAtLeast(360), true)
    val out = ByteArrayOutputStream()
    scaled.compress(Bitmap.CompressFormat.JPEG, 75, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}
