package com.example.fitlock

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class WorkoutCameraActivity : AppCompatActivity() {

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private var isCompleted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_workout_camera)

        val previewView = findViewById<PreviewView>(R.id.previewView)
        val tvTitle = findViewById<TextView>(R.id.tvExerciseTitle)
        val tvCounter = findViewById<TextView>(R.id.tvRepCounter)
        val tvFeedback = findViewById<TextView>(R.id.tvFeedback)

        val exerciseType = WorkoutPrefs.getExerciseType(this)
        val targetReps = WorkoutPrefs.getTargetReps(this)

        tvTitle.text = when (exerciseType) {
            "SQUAT" -> "تمرين السكوات (Squats)"
            "PUSHUP" -> "تمرين الضغط (Push-ups)"
            "SITUP" -> "تمارين البطن (Sit-ups)"
            "PLANK" -> "تمرين البلانك (Plank)"
            else -> "تمرين القفز (Jumping Jacks)"
        }
        tvCounter.text = if (exerciseType == "PLANK") "0 ث / $targetReps ث" else "0 / $targetReps"

        findViewById<Button>(R.id.btnCancelWorkout).setOnClickListener { finish() }

        startCamera(previewView, exerciseType, targetReps, tvCounter, tvFeedback)
    }

    private fun startCamera(
        previewView: PreviewView,
        exerciseType: String,
        targetReps: Int,
        tvCounter: TextView,
        tvFeedback: TextView
    ) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
        cameraProviderFuture.addListener({
            val cameraProvider = cameraProviderFuture.get()
            val preview = Preview.Builder().build().also {
                it.setSurfaceProvider(previewView.surfaceProvider)
            }

            val analyzer = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also {
                    it.setAnalyzer(cameraExecutor, PoseAnalyzer(exerciseType) { reps, feedback ->
                        runOnUiThread {
                            tvCounter.text = if (exerciseType == "PLANK") "$reps ث / $targetReps ث" else "$reps / $targetReps"
                            tvFeedback.text = feedback
                            if (reps >= targetReps && !isCompleted) {
                                isCompleted = true
                                completeWorkoutAndUnlock()
                            }
                        }
                    })
                }

            cameraProvider.unbindAll()
            cameraProvider.bindToLifecycle(
                this,
                CameraSelector.DEFAULT_FRONT_CAMERA,
                preview,
                analyzer
            )
        }, ContextCompat.getMainExecutor(this))
    }

    private fun completeWorkoutAndUnlock() {
        WorkoutPrefs.setWorkoutLocked(this, false)
        stopService(Intent(this, AppBlockerService::class.java))
        Toast.makeText(this, "عاش! أكملت التمرين وتم فتح جميع التطبيقات.", Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        super.onDestroy()
        cameraExecutor.shutdown()
    }
}
