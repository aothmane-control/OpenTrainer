/*
 * Copyright (c) 2026 Amine Othmane
 * All rights reserved.
 */

package com.kickr.trainer.utils

import android.content.Context
import android.util.JsonReader
import android.util.JsonToken
import android.util.Log
import com.kickr.trainer.model.WorkoutDataPoint
import com.kickr.trainer.model.WorkoutHistory
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class WorkoutStorageManager(private val context: Context) {
    
    companion object {
        private const val TAG = "WorkoutStorage"
        private const val HISTORY_DIR = "workout_history"
    }
    
    // Locale.US keeps the digits ASCII regardless of the device language
    private fun fileNameFor(startTime: Long): String {
        val sdf = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)
        return "workout_${sdf.format(Date(startTime))}.json"
    }
    
    private fun getHistoryDirectory(): File {
        val dir = File(context.filesDir, HISTORY_DIR)
        if (!dir.exists()) {
            dir.mkdirs()
        }
        return dir
    }
    
    fun saveWorkoutHistory(history: WorkoutHistory): File? {
        try {
            val json = JSONObject().apply {
                put("startTime", history.startTime)
                put("endTime", history.endTime)
                put("workoutType", history.workoutType)
                put("workoutName", history.workoutName)
                put("totalDistance", history.totalDistance)
                put("averagePower", history.averagePower)
                put("maxPower", history.maxPower)
                put("averageSpeed", history.averageSpeed)
                put("maxSpeed", history.maxSpeed)
                put("averageCadence", history.averageCadence)
                put("averageHeartRate", history.averageHeartRate)
                history.activeDurationSeconds?.let { put("activeDurationSeconds", it) }
                
                val dataPointsArray = JSONArray()
                for (point in history.dataPoints) {
                    val pointJson = JSONObject().apply {
                        put("timestamp", point.timestamp)
                        put("elapsedSeconds", point.elapsedSeconds)
                        put("power", point.power)
                        put("speed", point.speed)
                        put("cadence", point.cadence)
                        put("heartRate", point.heartRate)
                        put("resistance", point.resistance)
                        put("distance", point.distance)
                        put("targetPower", point.targetPower)
                        point.grade?.let { put("grade", it) }
                    }
                    dataPointsArray.put(pointJson)
                }
                put("dataPoints", dataPointsArray)
            }
            
            // Create filename with timestamp
            val file = File(getHistoryDirectory(), fileNameFor(history.startTime))
            
            file.writeText(json.toString())
            Log.d(TAG, "Saved workout history to: ${file.absolutePath}")
            
            return file
        } catch (e: Exception) {
            Log.e(TAG, "Error saving workout history", e)
            return null
        }
    }
    
    fun loadWorkoutHistory(file: File): WorkoutHistory? {
        try {
            val json = JSONObject(file.readText())
            
            val dataPointsArray = json.getJSONArray("dataPoints")
            val dataPoints = mutableListOf<WorkoutDataPoint>()
            
            for (i in 0 until dataPointsArray.length()) {
                val pointJson = dataPointsArray.getJSONObject(i)
                dataPoints.add(WorkoutDataPoint(
                    timestamp = pointJson.getLong("timestamp"),
                    elapsedSeconds = pointJson.getInt("elapsedSeconds"),
                    power = pointJson.getInt("power"),
                    speed = pointJson.getDouble("speed").toFloat(),
                    cadence = pointJson.getInt("cadence"),
                    heartRate = pointJson.getInt("heartRate"),
                    resistance = pointJson.getInt("resistance"),
                    distance = pointJson.getDouble("distance"),
                    targetPower = pointJson.optInt("targetPower", 0), // Absent in older files
                    // Only GPX rides record a grade, and only since it was added
                    grade = if (pointJson.has("grade")) pointJson.getDouble("grade") else null
                ))
            }
            
            return WorkoutHistory(
                startTime = json.getLong("startTime"),
                endTime = json.getLong("endTime"),
                workoutType = json.getString("workoutType"),
                workoutName = json.getString("workoutName"),
                dataPoints = dataPoints,
                totalDistance = json.getDouble("totalDistance"),
                averagePower = json.getDouble("averagePower"),
                maxPower = json.getInt("maxPower"),
                averageSpeed = json.getDouble("averageSpeed"),
                maxSpeed = json.getDouble("maxSpeed").toFloat(),
                averageCadence = json.getDouble("averageCadence"),
                averageHeartRate = json.getDouble("averageHeartRate"),
                activeDurationSeconds = if (json.has("activeDurationSeconds")) json.getInt("activeDurationSeconds") else null,
                file = file
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading workout history from ${file.name}", e)
            return null
        }
    }
    
    private fun loadWorkoutSummary(file: File): WorkoutHistory? {
        try {
            var startTime: Long? = null
            var endTime: Long? = null
            var workoutType: String? = null
            var workoutName: String? = null
            var totalDistance: Double? = null
            var averagePower: Double? = null
            var activeDurationSeconds: Int? = null

            JsonReader(file.bufferedReader()).use { reader ->
                reader.beginObject()
                while (reader.hasNext()) {
                    when (reader.nextName()) {
                        "startTime" -> startTime = reader.nextLong()
                        "endTime" -> endTime = reader.nextLong()
                        "workoutType" -> workoutType = reader.nextString()
                        "workoutName" -> workoutName = reader.nextString()
                        "totalDistance" -> totalDistance = reader.nextDouble()
                        "averagePower" -> averagePower = reader.nextDouble()
                        "activeDurationSeconds" -> {
                            activeDurationSeconds = if (reader.peek() == JsonToken.NULL) {
                                reader.nextNull()
                                null
                            } else {
                                reader.nextInt()
                            }
                        }
                        else -> reader.skipValue()
                    }
                }
                reader.endObject()
            }

            return WorkoutHistory(
                startTime = startTime ?: return null,
                endTime = endTime ?: return null,
                workoutType = workoutType ?: return null,
                workoutName = workoutName ?: return null,
                dataPoints = emptyList(),
                totalDistance = totalDistance ?: return null,
                averagePower = averagePower ?: return null,
                maxPower = 0,
                averageSpeed = 0.0,
                maxSpeed = 0f,
                averageCadence = 0.0,
                averageHeartRate = 0.0,
                activeDurationSeconds = activeDurationSeconds,
                file = file
            )
        } catch (e: Exception) {
            Log.e(TAG, "Error loading workout summary from ${file.name}", e)
            return null
        }
    }

    // Loads only the summary fields needed by the history list (dataPoints and unused stats stay empty/zero).
    // Use loadWorkoutHistory(file) for the full workout record.
    fun getAllWorkoutHistories(): List<WorkoutHistory> {
        val histories = mutableListOf<WorkoutHistory>()
        val dir = getHistoryDirectory()
        
        dir.listFiles()?.filter { it.extension == "json" }?.forEach { file ->
            loadWorkoutSummary(file)?.let { histories.add(it) }
        }
        
        return histories.sortedByDescending { it.startTime }
    }
    
    // The file name depends on the timezone at save time, so prefer the file the
    // history was actually loaded from over rebuilding its name
    fun getWorkoutFile(history: WorkoutHistory): File {
        return history.file ?: File(getHistoryDirectory(), fileNameFor(history.startTime))
    }
    
    fun deleteWorkoutHistory(history: WorkoutHistory): Boolean {
        val file = getWorkoutFile(history)
        
        return if (file.exists()) {
            file.delete()
        } else {
            false
        }
    }
}
