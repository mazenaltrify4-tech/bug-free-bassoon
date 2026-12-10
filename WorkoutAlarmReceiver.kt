package com.example.fitlock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat

class WorkoutAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val mode = intent?.getStringExtra("LOCK_MODE") ?: "WORKOUT"
        WorkoutPrefs.setLockMode(context, mode)
        WorkoutPrefs.setWorkoutLocked(context, true)
        ContextCompat.startForegroundService(context, Intent(context, AppBlockerService::class.java))
    }
}
