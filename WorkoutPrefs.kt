package com.example.fitlock

import android.content.Context

object WorkoutPrefs {
    private const val PREF_NAME = "fitlock_prefs"
    private const val KEY_LOCKED = "is_workout_locked"
    private const val KEY_LOCK_MODE = "lock_mode"
    private const val KEY_TARGET_REPS = "target_reps"
    private const val KEY_EXERCISE = "exercise_type"
    private const val KEY_STUDY_MINUTES = "study_minutes"
    private const val KEY_BLOCKED_APPS = "blocked_apps"
    private const val KEY_API_KEY = "gemini_api_key"

    fun isWorkoutLocked(context: Context): Boolean =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_LOCKED, false)

    fun setWorkoutLocked(context: Context, locked: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_LOCKED, locked).apply()
    }

    fun getLockMode(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LOCK_MODE, "WORKOUT") ?: "WORKOUT"

    fun setLockMode(context: Context, mode: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_LOCK_MODE, mode).apply()
    }

    fun getTargetReps(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_TARGET_REPS, 10)

    fun setTargetReps(context: Context, reps: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_TARGET_REPS, reps).apply()
    }

    fun getExerciseType(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_EXERCISE, "SQUAT") ?: "SQUAT"

    fun setExerciseType(context: Context, type: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_EXERCISE, type).apply()
    }

    fun getStudyMinutes(context: Context): Int =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getInt(KEY_STUDY_MINUTES, 25)

    fun setStudyMinutes(context: Context, minutes: Int) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putInt(KEY_STUDY_MINUTES, minutes.coerceAtLeast(1)).apply()
    }

    fun getBlockedApps(context: Context): Set<String> =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getStringSet(KEY_BLOCKED_APPS, emptySet()) ?: emptySet()

    fun setBlockedApps(context: Context, packages: Set<String>) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_BLOCKED_APPS, packages).apply()
    }

    fun getApiKey(context: Context): String =
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .getString(KEY_API_KEY, "") ?: ""

    fun setApiKey(context: Context, key: String) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit().putString(KEY_API_KEY, key.trim()).apply()
    }
}
