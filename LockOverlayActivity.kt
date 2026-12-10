package com.example.fitlock

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity

class LockOverlayActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock_overlay)

        val isStudy = WorkoutPrefs.getLockMode(this) == "STUDY"
        val tvMsg = findViewById<TextView>(R.id.tvLockMessage)
        val btnGo = findViewById<Button>(R.id.btnGoToExercise)

        if (isStudy) {
            val mins = WorkoutPrefs.getStudyMinutes(this)
            tvMsg.text = "حان ميعاد القراية! مطلوب منك $mins دقيقة تركيز قدام الكاميرا لفتح التطبيقات."
            btnGo.text = "افتح كاميرا القراية وابدأ"
        } else {
            val reps = WorkoutPrefs.getTargetReps(this)
            val type = when (WorkoutPrefs.getExerciseType(this)) {
                "SQUAT" -> "سكوات"
                "PUSHUP" -> "ضغط"
                "SITUP" -> "تمارين بطن"
                "PLANK" -> "بلانك (ثواني)"
                else -> "قفز"
            }
            tvMsg.text = "حان ميعاد تمرينك! مطلوب منك $reps ($type) لفتح التطبيقات."
            btnGo.text = "افتح كاميرا التمرين وابدأ"
        }

        btnGo.setOnClickListener {
            val nextActivity = if (isStudy) StudyCameraActivity::class.java else WorkoutCameraActivity::class.java
            startActivity(Intent(this, nextActivity))
            finish()
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
            }
        })
    }
}
