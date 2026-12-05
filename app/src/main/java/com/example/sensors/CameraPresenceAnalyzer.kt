package com.example.sensors

import android.content.Context
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.CameraPresenceMetrics
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors
import kotlin.math.abs

private const val TAG = "CameraPresence"

class CameraPresenceAnalyzer(private val context: Context) {

    private val executor = Executors.newSingleThreadExecutor()
    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_ALL)
            .build()
    )

    private var cameraProvider: ProcessCameraProvider? = null
    private var totalFrames = 0
    private var faceFrames = 0
    private var gazeAlignedFrames = 0
    private var lastYaw = 0f
    private var movementSpikes = 0

    private val _metrics = MutableStateFlow(CameraPresenceMetrics())
    val metrics: StateFlow<CameraPresenceMetrics> = _metrics.asStateFlow()

    fun resetMetrics() {
        totalFrames = 0
        faceFrames = 0
        gazeAlignedFrames = 0
        movementSpikes = 0
        _metrics.value = _metrics.value.copy(
            faceVisibilityRatio = 0.0,
            eyeContactRatio = 0.0,
            headStabilityLabel = if (_metrics.value.active) "Calibrating..." else "Camera off"
        )
    }

    @OptIn(ExperimentalGetImage::class)
    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            try {
                val provider = future.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()

                analysis.setAnalyzer(executor) { imageProxy ->
                    val mediaImage = imageProxy.image
                    if (mediaImage == null) {
                        imageProxy.close()
                        return@setAnalyzer
                    }
                    val inputImage = InputImage.fromMediaImage(
                        mediaImage,
                        imageProxy.imageInfo.rotationDegrees
                    )
                    detector.process(inputImage)
                        .addOnSuccessListener { faces ->
                            totalFrames++
                            val primary = faces.firstOrNull()
                            val facePresent = primary != null
                            if (facePresent && primary != null) {
                                faceFrames++
                                val yaw = primary.headEulerAngleY
                                val pitch = primary.headEulerAngleX
                                val leftEye = primary.leftEyeOpenProbability ?: 0.7f
                                val rightEye = primary.rightEyeOpenProbability ?: 0.7f
                                val lookingForward = abs(yaw) <= 18f && abs(pitch) <= 18f &&
                                    leftEye > 0.45f && rightEye > 0.45f
                                if (lookingForward) {
                                    gazeAlignedFrames++
                                }
                                if (abs(yaw - lastYaw) > 12f) {
                                    movementSpikes++
                                }
                                lastYaw = yaw
                            }

                            val visibility = if (totalFrames > 0) faceFrames.toDouble() / totalFrames else 0.0
                            val gazeRatio = if (faceFrames > 0) gazeAlignedFrames.toDouble() / faceFrames else 0.0
                            val stability = when {
                                !facePresent -> "Face out of frame"
                                abs(lastYaw) > 20f -> "Look toward camera"
                                movementSpikes > (totalFrames / 8).coerceAtLeast(3) -> "Frequent head movement"
                                else -> "Steady framing"
                            }

                            _metrics.value = CameraPresenceMetrics(
                                active = true,
                                faceDetected = facePresent,
                                faceVisibilityRatio = visibility,
                                eyeContactRatio = gazeRatio,
                                headStabilityLabel = stability
                            )
                        }
                        .addOnFailureListener { e ->
                            Log.w(TAG, "ML Kit face detection frame skipped: ${e.message}")
                        }
                        .addOnCompleteListener {
                            imageProxy.close()
                        }
                }

                provider.unbindAll()
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA)) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.bindToLifecycle(lifecycleOwner, selector, preview, analysis)
                _metrics.value = _metrics.value.copy(active = true)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to bind CameraX preview: ${e.message}")
                _metrics.value = CameraPresenceMetrics(
                    active = false,
                    headStabilityLabel = "Camera unavailable"
                )
            }
        }, ContextCompat.getMainExecutor(context))
    }

    fun unbind() {
        try {
            cameraProvider?.unbindAll()
        } catch (_: Exception) {
        }
        _metrics.value = _metrics.value.copy(active = false, faceDetected = false)
    }

    fun release() {
        unbind()
        try {
            detector.close()
            executor.shutdown()
        } catch (_: Exception) {
        }
    }
}
