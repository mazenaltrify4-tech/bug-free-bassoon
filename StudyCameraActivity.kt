package com.example.fitlock

import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

class StudyCameraActivity : AppCompatActivity() {

    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val timerHandler = Handler(Looper.getMainLooper())
    private var remainingSeconds = 25 * 60
    private var isUserFocused = false
    private var isCompleted = false

    private lateinit var tvStudyTimer: TextView
    private lateinit var tvStudyStatusFeedback: TextView

    private val timerRunnable = object : Runnable {
        override fun run() {
            if (isCompleted) return
            if (isUserFocused && remainingSeconds > 0) {
                remainingSeconds--
                updateTimerText()
                if (remainingSeconds <= 0) {
                    isCompleted = true
                    completeStudyAndUnlock()
                    return
                }
            }
            timerHandler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_study_camera)

        val previewView = findViewById<PreviewView>(R.id.studyPreviewView)
        tvStudyTimer = findViewById(R.id.tvStudyTimer)
        tvStudyStatusFeedback = findViewById(R.id.tvStudyStatusFeedback)

        remainingSeconds = WorkoutPrefs.getStudyMinutes(this) * 60
        updateTimerText()

        WorkoutPrefs.setLockMode(this, "STUDY")
        WorkoutPrefs.setWorkoutLocked(this, true)
        ContextCompat.startForegroundService(this, Intent(this, AppBlockerService::class.java))

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                Toast.makeText(this@StudyCameraActivity, "أكمل وقت القراية أولاً لفتح الجوال!", Toast.LENGTH_SHORT).show()
            }
        })

        startCamera(previewView)
        timerHandler.postDelayed(timerRunnable, 1000)
    }

    private fun updateTimerText() {
        val mins = remainingSeconds / 60
        val secs = remainingSeconds % 60
        tvStudyTimer.text = String.format("%02d:%02d", mins, secs)
    }

    private fun startCamera(previewView: PreviewView) {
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
                    it.setAnalyzer(cameraExecutor, StudyFocusAnalyzer { focused, message ->
                        runOnUiThread {
                            isUserFocused = focused
                            tvStudyStatusFeedback.text = message
                            tvStudyStatusFeedback.setTextColor(
                                if (focused) 0xFF00E676.toInt() else 0xFFFF5252.toInt()
                            )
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

    private fun completeStudyAndUnlock() {
        WorkoutPrefs.setWorkoutLocked(this, false)
        stopService(Intent(this, AppBlockerService::class.java))
        Toast.makeText(this, "ما شاء الله! أكملت جلسة القراية وتم فتح التطبيقات.", Toast.LENGTH_LONG).show()
        finish()
    }

    override fun onDestroy() {
        timerHandler.removeCallbacks(timerRunnable)
        cameraExecutor.shutdown()
        super.onDestroy()
    }
}
