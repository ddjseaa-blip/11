package com.vvtool.vitremote

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap

object Feature7TaskEngine {
    private const val TAG = "Feature7TaskEngine"
    private data class Task(
        val id: String,
        val triggerType: String,
        val triggerValue: String,
        val actionType: String,
        val actionValue: String,
        val delayMs: Long,
        var enabled: Boolean,
        val repeatCount: Int = 0
    )
    
    private val tasks = mutableListOf<Task>()
    private val main = Handler(Looper.getMainLooper())
    private val scheduled = ConcurrentHashMap<String, Pair<Task, Runnable>>()
    private val lastRun = ConcurrentHashMap<String, Long>()

    fun initialize(context: Context) {
        loadTasks(context)
    }

    fun loadTasks(context: Context) {
        val json = context.getSharedPreferences("feature7_tasks", Context.MODE_PRIVATE)
            .getString("tasks_json", "[]") ?: "[]"
        try {
            val arr = JSONArray(json)
            tasks.clear()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                tasks.add(Task(
                    id = obj.optString("id", "task_$i"),
                    triggerType = obj.optString("triggerType", ""),
                    triggerValue = obj.optString("triggerValue", ""),
                    actionType = obj.optString("actionType", ""),
                    actionValue = obj.optString("actionValue", ""),
                    delayMs = obj.optLong("delayMs", 1000L),
                    enabled = obj.optBoolean("enabled", true),
                    repeatCount = obj.optInt("repeatCount", 0)
                ))
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to load tasks", e)
        }
    }

    fun saveTasks(context: Context) {
        val arr = JSONArray()
        for (task in tasks) {
            val obj = JSONObject()
            obj.put("id", task.id)
            obj.put("triggerType", task.triggerType)
            obj.put("triggerValue", task.triggerValue)
            obj.put("actionType", task.actionType)
            obj.put("actionValue", task.actionValue)
            obj.put("delayMs", task.delayMs)
            obj.put("enabled", task.enabled)
            obj.put("repeatCount", task.repeatCount)
            arr.put(obj)
        }
        context.getSharedPreferences("feature7_tasks", Context.MODE_PRIVATE)
            .edit().putString("tasks_json", arr.toString()).apply()
    }

    fun addTask(context: Context, taskJson: JSONObject) {
        val task = Task(
            id = taskJson.optString("id", "task_${System.currentTimeMillis()}"),
            triggerType = taskJson.optString("triggerType", ""),
            triggerValue = taskJson.optString("triggerValue", ""),
            actionType = taskJson.optString("actionType", ""),
            actionValue = taskJson.optString("actionValue", ""),
            delayMs = taskJson.optLong("delayMs", 1000L),
            enabled = taskJson.optBoolean("enabled", true),
            repeatCount = taskJson.optInt("repeatCount", 0)
        )
        tasks.add(task)
        saveTasks(context)
    }

    fun removeTask(context: Context, taskId: String) {
        tasks.removeAll { it.id == taskId }
        scheduled.remove(taskId)
        saveTasks(context)
    }

    fun onAccessibilityEvent(context: Context, event: AccessibilityEvent, root: AccessibilityNodeInfo?) {
        if (!AppPilotPrefs.feature7Enabled(context)) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED && 
            event.eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_CLICKED &&
            event.eventType != AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED) return

        val eventPackage = event.packageName?.toString() ?: return
        
        for (task in tasks) {
            if (!task.enabled) continue
            
            when (task.triggerType) {
                "PACKAGE_OPEN" -> {
                    if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
                        eventPackage == task.triggerValue) {
                        schedule(context, task)
                    }
                }
                "TEXT_SEEN" -> {
                    if (root != null && findTextInTree(root, task.triggerValue)) {
                        schedule(context, task)
                    }
                }
                "BUTTON_CLICKED" -> {
                    if (event.eventType == AccessibilityEvent.TYPE_VIEW_CLICKED &&
                        event.text?.toString()?.contains(task.triggerValue, ignoreCase = true) == true) {
                        schedule(context, task)
                    }
                }
                "VIEW_FOCUSED" -> {
                    if (task.triggerValue.isNotBlank() &&
                        event.eventType == AccessibilityEvent.TYPE_VIEW_FOCUSED) {
                        schedule(context, task)
                    }
                }
            }
        }
    }

    private fun findTextInTree(node: AccessibilityNodeInfo, text: String): Boolean {
        val nodeText = node.text?.toString() ?: node.contentDescription?.toString() ?: ""
        if (nodeText.contains(text, ignoreCase = true)) return true
        for (i in 0 until node.childCount) {
            node.getChild(i)?.let { if (findTextInTree(it, text)) return true }
        }
        return false
    }

    private fun schedule(context: Context, task: Task) {
        val now = System.currentTimeMillis()
        val runPrefs = context.getSharedPreferences("feature7_task_runs", Context.MODE_PRIVATE)
        val last = maxOf(lastRun[task.id] ?: 0L, runPrefs.getLong(task.id, 0L))
        
        // ★★★ COOLDOWN REMOVED — was 10s, now 0 ★★★
        if (scheduled.containsKey(task.id)) return
        
        val runnable = Runnable {
            scheduled.remove(task.id)
            if (tasks.none { it == task && it.enabled }) return@Runnable
            val executedAt = System.currentTimeMillis()
            lastRun[task.id] = executedAt
            runPrefs.edit().putLong(task.id, executedAt).apply()
            executeAction(context, task)
        }
        
        scheduled[task.id] = task to runnable
        main.postDelayed(runnable, task.delayMs)
    }

    private fun executeAction(context: Context, task: Task) {
        when (task.actionType) {
            "OPEN_APP" -> {
                try {
                    val intent = context.packageManager.getLaunchIntentForPackage(task.actionValue)
                    if (intent != null) {
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to open app ${task.actionValue}", e)
                }
            }
            "BACK" -> {
                RemoteService.instance?.performGlobalAction(AccessibilityNodeInfo.ACTION_GLOBAL_BACK) // Note:             "BACK" -> {
                RemoteService.instance?.let {
                    try {
                        it.performGlobalAction(
                            android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK
                        )
                    } catch (_: Exception) {}
                }
            }
            "HOME" -> {
                RemoteService.instance?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_HOME)
            }
            "NOTIFICATION" -> {
                RemoteService.instance?.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
            }
            "SWIPE" -> {
                // Simplified swipe - actionValue format: "direction" (left/right/up/down)
                val parts = task.actionValue.split(",")
                if (parts.size >= 2) {
                    // Use RemoteService's gesture method
                    // This is simplified - full implementation would need screen dimensions
                }
            }
            "CUSTOM_INTENT" -> {
                try {
                    val intent = Intent().apply {
                        action = task.actionValue
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to fire custom intent ${task.actionValue}", e)
                }
            }
        }
    }

    fun getTasks(): List<JSONObject> {
        return tasks.map { task ->
            JSONObject().apply {
                put("id", task.id)
                put("triggerType", task.triggerType)
                put("triggerValue", task.triggerValue)
                put("actionType", task.actionType)
                put("actionValue", task.actionValue)
                put("delayMs", task.delayMs)
                put("enabled", task.enabled)
                put("repeatCount", task.repeatCount)
            }
        }
    }
}