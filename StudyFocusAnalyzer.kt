package com.example.fitlock

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlin.math.abs

class StudyFocusAnalyzer(
    private val onFocusStateChanged: (isFocused: Boolean, message: String) -> Unit
) : ImageAnalysis.Analyzer {

    private val detector = FaceDetection.getClient(
        FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_FAST)
            .build()
    )

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image ?: run {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(image)
            .addOnSuccessListener { faces ->
                val face = faces.firstOrNull()
                if (face == null) {
                    onFocusStateChanged(false, "متوقف! ارجع لمكانك قدام الكاميرا عشان العداد يكمل")
                } else {
                    val lookingAway = abs(face.headEulerAngleY) > 40f
                    if (lookingAway) {
                        onFocusStateChanged(false, "ركّز في القراية ولا تلتفت بعيد!")
                    } else {
                        onFocusStateChanged(true, "ممتاز! وضع التركيز شغال والوقت ماشي")
                    }
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }
}
