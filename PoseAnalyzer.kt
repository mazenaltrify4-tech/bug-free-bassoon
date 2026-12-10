package com.example.fitlock

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.pose.Pose
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import kotlin.math.abs
import kotlin.math.atan2

class PoseAnalyzer(
    private val exerciseType: String,
    private val onProgressUpdated: (count: Int, feedback: String) -> Unit
) : ImageAnalysis.Analyzer {

    private val detector = PoseDetection.getClient(
        PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.STREAM_MODE)
            .build()
    )

    private var count = 0
    private var isPhaseActive = false
    private var lastPlankTimestamp = 0L
    private var accumulatedPlankMs = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val mediaImage = imageProxy.image ?: run {
            imageProxy.close()
            return
        }

        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        detector.process(image)
            .addOnSuccessListener { pose ->
                when (exerciseType) {
                    "SQUAT" -> analyzeSquat(pose)
                    "PUSHUP" -> analyzePushup(pose)
                    "SITUP" -> analyzeSitup(pose)
                    "PLANK" -> analyzePlank(pose)
                    "JUMPING_JACK" -> analyzeJumpingJack(pose)
                }
            }
            .addOnCompleteListener {
                imageProxy.close()
            }
    }

    private fun analyzeSquat(pose: Pose) {
        val points = getBestSideLandmarks(
            pose,
            Triple(PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE, PoseLandmark.LEFT_ANKLE),
            Triple(PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE, PoseLandmark.RIGHT_ANKLE)
        ) ?: return notifyNotVisible()

        val kneeAngle = calculateAngle(points.first, points.second, points.third)
        if (kneeAngle < 95.0 && !isPhaseActive) {
            isPhaseActive = true
            onProgressUpdated(count, "نزول ممتاز! اصعد للأعلى")
        } else if (kneeAngle > 160.0 && isPhaseActive) {
            isPhaseActive = false
            count++
            onProgressUpdated(count, "عدّة سكوات صحيحة!")
        }
    }

    private fun analyzePushup(pose: Pose) {
        val points = getBestSideLandmarks(
            pose,
            Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_ELBOW, PoseLandmark.LEFT_WRIST),
            Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_ELBOW, PoseLandmark.RIGHT_WRIST)
        ) ?: return notifyNotVisible()

        val elbowAngle = calculateAngle(points.first, points.second, points.third)
        if (elbowAngle < 90.0 && !isPhaseActive) {
            isPhaseActive = true
            onProgressUpdated(count, "ممتاز! ادفع جسمك للأعلى")
        } else if (elbowAngle > 155.0 && isPhaseActive) {
            isPhaseActive = false
            count++
            onProgressUpdated(count, "عدّة ضغط صحيحة!")
        }
    }

    private fun analyzeSitup(pose: Pose) {
        val points = getBestSideLandmarks(
            pose,
            Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_KNEE),
            Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_KNEE)
        ) ?: return notifyNotVisible()

        val torsoAngle = calculateAngle(points.first, points.second, points.third)
        if (torsoAngle > 115.0 && !isPhaseActive) {
            isPhaseActive = true
            onProgressUpdated(count, "ارفع جذعك نحو ركبتيك")
        } else if (torsoAngle < 60.0 && isPhaseActive) {
            isPhaseActive = false
            count++
            onProgressUpdated(count, "عدّة بطن صحيحة! انزل ببطء")
        }
    }

    private fun analyzePlank(pose: Pose) {
        val points = getBestSideLandmarks(
            pose,
            Triple(PoseLandmark.LEFT_SHOULDER, PoseLandmark.LEFT_HIP, PoseLandmark.LEFT_ANKLE),
            Triple(PoseLandmark.RIGHT_SHOULDER, PoseLandmark.RIGHT_HIP, PoseLandmark.RIGHT_ANKLE)
        ) ?: run {
            lastPlankTimestamp = 0L
            return notifyNotVisible()
        }

        val (shoulder, hip, ankle) = points
        val bodyAlignmentAngle = calculateAngle(shoulder, hip, ankle)

        val horizontalSpan = abs(shoulder.position.x - ankle.position.x)
        val verticalSpan = abs(shoulder.position.y - ankle.position.y)
        val isHorizontal = horizontalSpan > verticalSpan * 1.2f
        val isStraight = bodyAlignmentAngle >= 155.0

        val now = System.currentTimeMillis()
        if (isHorizontal && isStraight) {
            if (lastPlankTimestamp != 0L) {
                accumulatedPlankMs += (now - lastPlankTimestamp)
            }
            lastPlankTimestamp = now
            count = (accumulatedPlankMs / 1000L).toInt()
            onProgressUpdated(count, "وضعية ممتازة! حافظ على ثباتك")
        } else {
            lastPlankTimestamp = 0L
            val hint = if (!isHorizontal) "اتخذ وضعية البلانك أفقياً" else "حافظ على استقامة ظهرك وخصرك"
            onProgressUpdated(count, hint)
        }
    }

    private fun analyzeJumpingJack(pose: Pose) {
        val lShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
        val rShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
        val lWrist = pose.getPoseLandmark(PoseLandmark.LEFT_WRIST)
        val rWrist = pose.getPoseLandmark(PoseLandmark.RIGHT_WRIST)
        val lHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
        val rHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
        val lAnkle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)
        val rAnkle = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)

        val allLandmarks = listOf(lShoulder, rShoulder, lWrist, rWrist, lHip, rHip, lAnkle, rAnkle)
        if (allLandmarks.any { it == null || it.inFrameLikelihood < 0.6f }) {
            return notifyNotVisible()
        }

        val shoulderWidth = abs(lShoulder!!.position.x - rShoulder!!.position.x).coerceAtLeast(1f)
        val ankleSpread = abs(lAnkle!!.position.x - rAnkle!!.position.x)

        val handsUp = lWrist!!.position.y < lShoulder.position.y && rWrist!!.position.y < rShoulder.position.y
        val feetWide = ankleSpread > shoulderWidth * 1.35f

        val handsDown = lWrist.position.y > lHip!!.position.y && rWrist!!.position.y > rHip!!.position.y
        val feetTogether = ankleSpread < shoulderWidth * 1.15f

        if (handsUp && feetWide && !isPhaseActive) {
            isPhaseActive = true
            onProgressUpdated(count, "ممتاز! ارجع لوضع البداية")
        } else if (handsDown && feetTogether && isPhaseActive) {
            isPhaseActive = false
            count++
            onProgressUpdated(count, "قفزة صحيحة! استمر")
        }
    }

    private fun getBestSideLandmarks(
        pose: Pose,
        leftIds: Triple<Int, Int, Int>,
        rightIds: Triple<Int, Int, Int>
    ): Triple<PoseLandmark, PoseLandmark, PoseLandmark>? {
        val l1 = pose.getPoseLandmark(leftIds.first)
        val l2 = pose.getPoseLandmark(leftIds.second)
        val l3 = pose.getPoseLandmark(leftIds.third)

        val r1 = pose.getPoseLandmark(rightIds.first)
        val r2 = pose.getPoseLandmark(rightIds.second)
        val r3 = pose.getPoseLandmark(rightIds.third)

        val leftScore = if (l1 != null && l2 != null && l3 != null)
            minOf(l1.inFrameLikelihood, l2.inFrameLikelihood, l3.inFrameLikelihood) else 0f
        val rightScore = if (r1 != null && r2 != null && r3 != null)
            minOf(r1.inFrameLikelihood, r2.inFrameLikelihood, r3.inFrameLikelihood) else 0f

        return when {
            leftScore >= rightScore && leftScore > 0.6f -> Triple(l1!!, l2!!, l3!!)
            rightScore > leftScore && rightScore > 0.6f -> Triple(r1!!, r2!!, r3!!)
            else -> null
        }
    }

    private fun notifyNotVisible() {
        onProgressUpdated(count, "تأكد أن جسمك ظاهر بالكامل أمام الكاميرا")
    }

    private fun calculateAngle(first: PoseLandmark, mid: PoseLandmark, last: PoseLandmark): Double {
        val result = Math.toDegrees(
            atan2((last.position.y - mid.position.y).toDouble(), (last.position.x - mid.position.x).toDouble()) -
            atan2((first.position.y - mid.position.y).toDouble(), (first.position.x - mid.position.x).toDouble())
        )
        var angle = abs(result)
        if (angle > 180.0) angle = 360.0 - angle
        return angle
    }
}
