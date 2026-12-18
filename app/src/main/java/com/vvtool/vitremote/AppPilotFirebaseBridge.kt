package com.vvtool.vitremote

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.google.firebase.database.*
import org.json.JSONObject
import java.util.UUID

class AppPilotFirebaseBridge(
    private val context: Context,
    private val onCommand: (command: String, argument: String, complete: (Boolean, String) -> Unit) -> Unit
) {
    companion object {
        private const val TAG = "AppPilotFirebase"
        private const val HEARTBEAT_INTERVAL_MS = 5_000L // ★★★ WAS 20_000, NOW 5_000 ★★★
        private const val GESTURE_EXPIRY_MS = 30 * 60 * 1000L // ★★★ WAS 5min, NOW 30min ★★★
        private const val GENERAL_EXPIRY_MS = 72 * 60 * 60 * 1000L // ★★★ WAS 24h, NOW 72h ★★★
        private const val MAX_RETENTION = 2000 // ★★★ WAS 250, NOW 2000 ★★★
    }

    private val main = Handler(Looper.getMainLooper())
    private var root: DatabaseReference = FirebaseDatabase.getInstance().reference
    private var commandListener: ChildEventListener? = null
    private var connectedRef: DatabaseReference? = null
    private var valueListener: ValueEventListener? = null
    private val id: String = AppPilotPrefs.getOrCreateDeviceId(context)
    private var started = false
    @Volatile private var firebaseConnected = false

    fun start() {
        if (started) return
        started = true
        Log.d(TAG, "Starting AppPilot bridge for device: $id")
        
        connectedRef = FirebaseDatabase.getInstance().getReference(".info/connected")
        valueListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                firebaseConnected = snapshot.getValue(Boolean::class.java) ?: false
                Log.d(TAG, "Firebase connected: $firebaseConnected")
                if (firebaseConnected) {
                    syncTargetsFromPhone()
                    startHeartbeat()
                }
            }
            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Firebase connection listener cancelled", error.toException())
            }
        }
        connectedRef?.addValueEventListener(valueListener!!)

        listenForCommands()
    }

    private fun listenForCommands() {
        commandListener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                processCommand(snapshot)
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                processCommand(snapshot)
            }
            override fun onChildRemoved(snapshot: DataSnapshot) {
                // No action needed
            }
            override fun onChildMoved(snapshot: DataSnapshot, previousChildName: String?) {
                // No action needed
            }
            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Command listener cancelled", error.toException())
            }
        }
        root.child("commands").child(id).addChildEventListener(commandListener!!)
    }
    fun stop() {
        started = false
        main.removeCallbacksAndMessages(null)
        commandListener?.let { root.child("commands").child(id).removeEventListener(it) }
        commandListener = null
        valueListener?.let { connectedRef?.removeEventListener(it) }
        valueListener = null
    }

    private fun listenForCommands() {
        commandListener = object : ChildEventListener {
            override fun onChildAdded(snapshot: DataSnapshot, previousChildName: String?) {
                processCommand(snapshot)
            }
            override fun onChildChanged(snapshot: DataSnapshot, previousChildName: String?) {
                processCommand(snapshot)
            }
            override fun onChildRemoved(snapshot: DataSnapshot?) {}
            override fun onChildMoved(snapshot: DataSnapshot?, previousChildName: String?) {}
            override fun onCancelled(error: DatabaseError) {
                Log.w(TAG, "Command listener cancelled", error.toException())
            }
        }
        root.child("commands").child(id).addChildEventListener(commandListener!!)
    }

    private fun processCommand(snapshot: DataSnapshot) {
        if (!started) return
        val command = snapshot.child("command").getValue(String::class.java) ?: return
        val argument = snapshot.child("argument").getValue(String::class.java) ?: ""
        val created = snapshot.child("createdAt").getValue(Long::class.java) ?: 0L
        val now = System.currentTimeMillis()
        val shortLived = command in setOf("REMOTE_TAP", "REMOTE_LONG_PRESS", "REMOTE_SWIPE", "SWIPE", "LONG_PRESS", "TAP")
        val expiry = snapshot.child("expiresAt").getValue(Long::class.java) ?: created.takeIf { it > 0 }
            ?.plus(if (shortLived) GESTURE_EXPIRY_MS else GENERAL_EXPIRY_MS) ?: return
        if (now > expiry) {
            snapshot.ref.removeValue()
            return
        }

        Log.d(TAG, "Processing command: $command with argument: $argument")
        
        snapshot.ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                if (s.child("processed").getValue(Boolean::class.java) == true) return
                s.ref.child("processed").setValue(true)
            }
            override fun onCancelled(e: DatabaseError) {}
        })

        onCommand(command, argument) { ok, message ->
            snapshot.ref.child("result").setValue(mapOf(
                "ok" to ok,
                "message" to message,
                "completedAt" to ServerValue.TIMESTAMP
            ))
        }
    }

    fun syncTargetsFromPhone() {
        if (!started || !firebaseConnected) return
        try {
            val apps = context.packageManager.getInstalledApplications(0)
            val targetList = apps.mapNotNull { app ->
                try {
                    val label = context.packageManager.getApplicationLabel(app).toString()
                    mapOf("package" to app.packageName, "label" to label)
                } catch (_: Exception) { null }
            }
            
            val ref = root.child("targets").child(id)
            ref.setValue(targetList.take(300))
            Log.d(TAG, "Synced ${targetList.size} targets to Firebase")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to sync targets", e)
        }
    }

    fun setFeatureEnabled(feature: Int, enabled: Boolean) {
        if (!started || !firebaseConnected) return
        root.child("features").child(id).child("feature$feature").setValue(enabled)
    }

    fun setPhysicalBlockEnabled(enabled: Boolean) {
        if (!started || !firebaseConnected) return
        root.child("physicalBlock").child(id).child("enabled").setValue(enabled)
    }

    fun reportPhysicalBlockStatus(status: String) {
        if (!started || !firebaseConnected) return
        root.child("physicalBlock").child(id).child("status").setValue(status)
        root.child("physicalBlock").child(id).child("lastUpdated").setValue(ServerValue.TIMESTAMP)
    }

    fun reportKioskStatus(enabled: Boolean, status: String) {
        if (!started || !firebaseConnected) return
        root.child("kiosk").child(id).child("enabled").setValue(enabled)
        root.child("kiosk").child(id).child("status").setValue(status)
        root.child("kiosk").child(id).child("lastUpdated").setValue(ServerValue.TIMESTAMP)
    }

    fun reportLauncherIconStatus(status: String) {
        if (!started || !firebaseConnected) return
        root.child("launcherIcon").child(id).setValue(mapOf(
            "status" to status,
            "lastUpdated" to ServerValue.TIMESTAMP
        ))
    }

    /** ★★★ SPEED BOOST: Removed pruning, higher limits ★★★ */
    fun reportFeature8Snapshot(packageName: String, labels: List<String>) {
        if (!started || !firebaseConnected || labels.isEmpty()) return
        val ref = root.child("feature8Data").child(id)
        ref.push().setValue(mapOf(
            "packageName" to packageName, 
            "labels" to labels.take(200), // ★★★ Increased from 40 to 200 ★★★
            "capturedAt" to ServerValue.TIMESTAMP
        ))
        // ★★★ Removed pruneHistory call — keeps everything ★★★
    }

    /** ★★★ SPEED BOOST: Higher retention ★★★ */
    fun reportFeature9Event(packageName: String, eventType: String, className: String) {
        if (!started || !firebaseConnected) return
        val ref = root.child("feature9Events").child(id)
        ref.push().setValue(mapOf(
            "packageName" to packageName, 
            "eventType" to eventType,
            "className" to className.take(500), // ★★★ Increased from 120 to 500 ★★★
            "occurredAt" to ServerValue.TIMESTAMP
        ))
        // ★★★ Removed pruneHistory call ★★★
    }

    /** ★★★ SPEED BOOST: Increased retention from 250 to 2000 ★★★ */
    private fun pruneHistory(ref: DatabaseReference, timestampKey: String) {
        ref.get().addOnSuccessListener { snapshot ->
            if (snapshot.childrenCount <= MAX_RETENTION) return@addOnSuccessListener
            val ordered = ref.orderByChild(timestampKey).limitToLast(MAX_RETENTION)
            ordered.get().addOnSuccessListener { retained ->
                val keep = retained.children.mapNotNull { it.key }.toSet()
                snapshot.children.forEach { child ->
                    val key = child.key ?: return@forEach
                    if (key !in keep) ref.child(key).removeValue()
                }
            }
        }
    }
}