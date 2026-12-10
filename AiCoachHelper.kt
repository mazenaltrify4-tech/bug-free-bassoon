package com.example.fitlock

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class ExtractedExercise(
    val nameAr: String,
    val engineType: String,
    val repsOrSeconds: Int,
    val sets: Int
)

data class TikTokWorkoutPlan(
    val planTitle: String,
    val scheduleText: String,
    val exercises: List<ExtractedExercise>
)

object AiCoachHelper {

    suspend fun askCoach(apiKey: String, userGoal: String): String = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext "الرجاء إدخال مفتاح Gemini API أولاً في الخانة أعلاه."
        }
        try {
            val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }

            val prompt = "أنت مدرب رياضي ومساعد دراسي ذكي. أعطني خطة مختصرة وعملية باللغة العربية بناءً على هذا الطلب: $userGoal"
            val body = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().apply {
                    put("parts", JSONArray().put(JSONObject().put("text", prompt)))
                }))
            }

            conn.outputStream.use { it.write(body.toString().toByteArray()) }

            if (conn.responseCode == 200) {
                val json = JSONObject(conn.inputStream.bufferedReader().readText())
                json.getJSONArray("candidates")
                    .getJSONObject(0)
                    .getJSONObject("content")
                    .getJSONArray("parts")
                    .getJSONObject(0)
                    .getString("text")
            } else {
                "تعذر الاتصال بالمساعد الذكي (رمز الخطأ: ${conn.responseCode})"
            }
        } catch (e: Exception) {
            "حدث خطأ في الشبكة: ${e.localizedMessage}"
        }
    }

    suspend fun generatePlanFromTikTok(apiKey: String, tiktokUrl: String): Result<TikTokWorkoutPlan> = withContext(Dispatchers.IO) {
        if (apiKey.isBlank()) {
            return@withContext Result.failure(Exception("الرجاء إدخال مفتاح Gemini API أولاً"))
        }
        try {
            val encodedUrl = URLEncoder.encode(tiktokUrl.trim(), "UTF-8")
            val metaConn = (URL("https://www.tikwm.com/api/?url=$encodedUrl").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15000
                readTimeout = 15000
            }

            val metaJson = JSONObject(metaConn.inputStream.bufferedReader().readText())
            if (metaJson.optInt("code", -1) != 0) {
                return@withContext Result.failure(Exception("تأكد أن رابط تيك توك عام وصحيح"))
            }

            val dataObj = metaJson.getJSONObject("data")
            val videoCaption = dataObj.optString("title", "")
            val directPlayUrl = dataObj.optString("play", "")

            val videoBase64: String? = if (directPlayUrl.isNotEmpty()) {
                try {
                    val videoBytes = URL(directPlayUrl).openStream().use { input ->
                        val bytes = input.readBytes()
                        if (bytes.size <= 14 * 1024 * 1024) bytes else null
                    }
                    videoBytes?.let { Base64.encodeToString(it, Base64.NO_WRAP) }
                } catch (_: Exception) {
                    null
                }
            } else null

            val geminiUrl = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent?key=$apiKey")
            val conn = (geminiUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                setRequestProperty("Content-Type", "application/json")
                doOutput = true
            }

            val partsArray = JSONArray()
            if (videoBase64 != null) {
                partsArray.put(JSONObject().apply {
                    put("inline_data", JSONObject().apply {
                        put("mime_type", "video/mp4")
                        put("data", videoBase64)
                    })
                })
            }

            val instruction = """
                حلل فيديو التمارين هذا (ووصفه: "$videoCaption") وأنشئ جدول تمارين كامل ومنظم باللغة العربية.
                أعد النتيجة بصيغة JSON فقط بالشكل التالي:
                {
                  "plan_title": "عنوان الجدول",
                  "schedule_text": "نص منسق يعرض الجدول الأسبوعي، التمارين، التكرارات، المجموعات، ووقت الراحة",
                  "exercises": [
                    {
                      "name_ar": "اسم التمرين بالعربي",
                      "engine_type": "اختر الأقرب من: SQUAT, PUSHUP, SITUP, PLANK, JUMPING_JACK",
                      "reps_or_seconds": 15,
                      "sets": 3
                    }
                  ]
                }
            """.trimIndent()

            partsArray.put(JSONObject().put("text", instruction))

            val requestBody = JSONObject().apply {
                put("contents", JSONArray().put(JSONObject().put("parts", partsArray)))
                put("generationConfig", JSONObject().apply {
                    put("responseMimeType", "application/json")
                })
            }

            conn.outputStream.use { it.write(requestBody.toString().toByteArray()) }

            if (conn.responseCode != 200) {
                return@withContext Result.failure(Exception("خطأ من Gemini API: ${conn.responseCode}"))
            }

            val responseJson = JSONObject(conn.inputStream.bufferedReader().readText())
            val rawText = responseJson.getJSONArray("candidates")
                .getJSONObject(0)
                .getJSONObject("content")
                .getJSONArray("parts")
                .getJSONObject(0)
                .getString("text")

            val planJson = JSONObject(rawText)
            val exercisesJson = planJson.getJSONArray("exercises")
            val exercisesList = mutableListOf<ExtractedExercise>()

            for (i in 0 until exercisesJson.length()) {
                val item = exercisesJson.getJSONObject(i)
                exercisesList.add(
                    ExtractedExercise(
                        nameAr = item.optString("name_ar", "تمرين"),
                        engineType = item.optString("engine_type", "SQUAT"),
                        repsOrSeconds = item.optInt("reps_or_seconds", 10),
                        sets = item.optInt("sets", 3)
                    )
                )
            }

            Result.success(
                TikTokWorkoutPlan(
                    planTitle = planJson.optString("plan_title", "جدول تمارين تيك توك"),
                    scheduleText = planJson.optString("schedule_text", ""),
                    exercises = exercisesList
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
