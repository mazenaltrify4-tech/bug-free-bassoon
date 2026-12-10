package com.example.fitlock

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.TimePickerDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Calendar

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val spinnerExercise = findViewById<Spinner>(R.id.spinnerExercise)
        val etTargetReps = findViewById<EditText>(R.id.etTargetReps)
        val etStudyMinutes = findViewById<EditText>(R.id.etStudyMinutes)
        val tvBlockedCount = findViewById<TextView>(R.id.tvBlockedCount)
        val tvScheduleStatus = findViewById<TextView>(R.id.tvScheduleStatus)
        val tvStudyScheduleStatus = findViewById<TextView>(R.id.tvStudyScheduleStatus)
        val etApiKey = findViewById<EditText>(R.id.etApiKey)
        val etAiGoal = findViewById<EditText>(R.id.etAiGoal)
        val tvAiResponse = findViewById<TextView>(R.id.tvAiResponse)

        val etTikTokUrl = findViewById<EditText>(R.id.etTikTokUrl)
        val btnAnalyzeTikTok = findViewById<Button>(R.id.btnAnalyzeTikTok)
        val tvTikTokPlanResult = findViewById<TextView>(R.id.tvTikTokPlanResult)
        val btnApplyTikTokPlan = findViewById<Button>(R.id.btnApplyTikTokPlan)

        val exercises = listOf(
            "سكوات (Squats)",
            "ضغط (Push-ups)",
            "تمارين بطن (Sit-ups)",
            "بلانك بالثواني (Plank)",
            "قفز (Jumping Jacks)"
        )
        spinnerExercise.adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, exercises)

        tvBlockedCount.text = "التطبيقات المحددة: ${WorkoutPrefs.getBlockedApps(this).size}"
        etStudyMinutes.setText(WorkoutPrefs.getStudyMinutes(this).toString())
        etApiKey.setText(WorkoutPrefs.getApiKey(this))

        findViewById<Button>(R.id.btnGrantPermissions).setOnClickListener {
            val perms = mutableListOf(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 100)

            if (!Settings.canDrawOverlays(this)) {
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
            }
            startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            Toast.makeText(this, "فعّل صلاحية الوصول للاستخدام والظهور فوق التطبيقات", Toast.LENGTH_LONG).show()
        }

        findViewById<Button>(R.id.btnSelectApps).setOnClickListener {
            showAppSelectionDialog(tvBlockedCount)
        }

        findViewById<Button>(R.id.btnPickStudyTime).setOnClickListener {
            val cal = Calendar.getInstance()
            TimePickerDialog(this, { _, hour, minute ->
                saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
                scheduleDailySession(hour, minute, "STUDY", 201)
                tvStudyScheduleStatus.text = String.format("ميعاد القراية اليومي: %02d:%02d", hour, minute)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }

        findViewById<Button>(R.id.btnStartStudy).setOnClickListener {
            saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
            startActivity(Intent(this, StudyCameraActivity::class.java))
        }

        findViewById<Button>(R.id.btnPickTime).setOnClickListener {
            val cal = Calendar.getInstance()
            TimePickerDialog(this, { _, hour, minute ->
                saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
                scheduleDailySession(hour, minute, "WORKOUT", 200)
                tvScheduleStatus.text = String.format("ميعاد التمرين اليومي: %02d:%02d", hour, minute)
            }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
        }

        findViewById<Button>(R.id.btnStartWorkout).setOnClickListener {
            saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
            WorkoutPrefs.setLockMode(this, "WORKOUT")
            startActivity(Intent(this, WorkoutCameraActivity::class.java))
        }

        findViewById<Button>(R.id.btnTestLock).setOnClickListener {
            saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
            WorkoutPrefs.setLockMode(this, "WORKOUT")
            WorkoutPrefs.setWorkoutLocked(this, true)
            ContextCompat.startForegroundService(this, Intent(this, AppBlockerService::class.java))
            Toast.makeText(this, "تم تفعيل القفل! جرب فتح أي تطبيق اخترته.", Toast.LENGTH_SHORT).show()
        }

        var latestTikTokPlan: TikTokWorkoutPlan? = null

        btnAnalyzeTikTok.setOnClickListener {
            saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
            val link = etTikTokUrl.text.toString().trim()
            if (link.isEmpty()) {
                Toast.makeText(this, "الرجاء لصق رابط فيديو تيك توك أولاً", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            btnAnalyzeTikTok.isEnabled = false
            tvTikTokPlanResult.visibility = View.VISIBLE
            tvTikTokPlanResult.text = "جاري تحميل الفيديو وتحليل التمارين بالذكاء الاصطناعي..."
            btnApplyTikTokPlan.visibility = View.GONE

            lifecycleScope.launch {
                val result = AiCoachHelper.generatePlanFromTikTok(WorkoutPrefs.getApiKey(this@MainActivity), link)
                btnAnalyzeTikTok.isEnabled = true

                result.onSuccess { plan ->
                    latestTikTokPlan = plan
                    val exercisesSummary = plan.exercises.joinToString("\n") {
                        "• ${it.nameAr}: ${it.repsOrSeconds} (${it.sets} مجموعات)"
                    }
                    tvTikTokPlanResult.text = "${plan.planTitle}\n\n${plan.scheduleText}\n\nالتمارين المربوطة بالكاميرا:\n$exercisesSummary"
                    if (plan.exercises.isNotEmpty()) {
                        btnApplyTikTokPlan.visibility = View.VISIBLE
                    }
                }.onFailure { error ->
                    tvTikTokPlanResult.text = "تعذر تحليل الرابط: ${error.localizedMessage}"
                }
            }
        }

        btnApplyTikTokPlan.setOnClickListener {
            val firstExercise = latestTikTokPlan?.exercises?.firstOrNull() ?: return@setOnClickListener
            val spinnerIndex = when (firstExercise.engineType) {
                "SQUAT" -> 0
                "PUSHUP" -> 1
                "SITUP" -> 2
                "PLANK" -> 3
                "JUMPING_JACK" -> 4
                else -> 0
            }
            spinnerExercise.setSelection(spinnerIndex)
            etTargetReps.setText(firstExercise.repsOrSeconds.toString())
            WorkoutPrefs.setExerciseType(this, firstExercise.engineType)
            WorkoutPrefs.setTargetReps(this, firstExercise.repsOrSeconds)

            Toast.makeText(
                this,
                "تم ضبط الكاميرا والقفل على: ${firstExercise.nameAr} (${firstExercise.repsOrSeconds})",
                Toast.LENGTH_LONG
            ).show()
        }

        findViewById<Button>(R.id.btnAskAi).setOnClickListener {
            saveAllSettings(spinnerExercise, etTargetReps, etStudyMinutes, etApiKey)
            val goal = etAiGoal.text.toString().trim()
            if (goal.isNotEmpty()) {
                tvAiResponse.text = "جاري تجهيز خطتك..."
                lifecycleScope.launch {
                    tvAiResponse.text = AiCoachHelper.askCoach(WorkoutPrefs.getApiKey(this@MainActivity), goal)
                }
            }
        }
    }

    private fun saveAllSettings(spinner: Spinner, etReps: EditText, etStudyMins: EditText, etApiKey: EditText) {
        val type = when (spinner.selectedItemPosition) {
            0 -> "SQUAT"
            1 -> "PUSHUP"
            2 -> "SITUP"
            3 -> "PLANK"
            else -> "JUMPING_JACK"
        }
        val reps = etReps.text.toString().toIntOrNull() ?: 10
        val studyMins = etStudyMins.text.toString().toIntOrNull() ?: 25
        WorkoutPrefs.setExerciseType(this, type)
        WorkoutPrefs.setTargetReps(this, reps)
        WorkoutPrefs.setStudyMinutes(this, studyMins)
        WorkoutPrefs.setApiKey(this, etApiKey.text.toString())
    }

    private fun showAppSelectionDialog(tvCount: TextView) {
        val pm = packageManager
        val apps = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            .filter { pm.getLaunchIntentForPackage(it.packageName) != null && it.packageName != packageName }
            .sortedBy { pm.getApplicationLabel(it).toString() }

        val appNames = apps.map { pm.getApplicationLabel(it).toString() }.toTypedArray()
        val appPackages = apps.map { it.packageName }
        val saved = WorkoutPrefs.getBlockedApps(this).toMutableSet()
        val checkedItems = BooleanArray(apps.size) { saved.contains(appPackages[it]) }

        AlertDialog.Builder(this)
            .setTitle("اختر التطبيقات التي تُقفل وقت التمرين والقراية")
            .setMultiChoiceItems(appNames, checkedItems) { _, which, isChecked ->
                if (isChecked) saved.add(appPackages[which]) else saved.remove(appPackages[which])
            }
            .setPositiveButton("حفظ") { _, _ ->
                WorkoutPrefs.setBlockedApps(this, saved)
                tvCount.text = "التطبيقات المحددة: ${saved.size}"
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun scheduleDailySession(hour: Int, minute: Int, mode: String, requestCode: Int) {
        val alarmManager = getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(this, WorkoutAlarmReceiver::class.java).apply {
            putExtra("LOCK_MODE", mode)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            this, requestCode, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            if (before(Calendar.getInstance())) add(Calendar.DATE, 1)
        }

        alarmManager.setRepeating(
            AlarmManager.RTC_WAKEUP,
            calendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            pendingIntent
        )
    }
}
