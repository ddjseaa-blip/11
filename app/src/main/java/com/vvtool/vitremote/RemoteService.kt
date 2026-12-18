package com.vvtool.vitremote

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.Color
import android.graphics.PixelFormat
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import org.json.JSONObject
import android.view.Display
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.io.ByteArrayOutputStream
import java.util.ArrayDeque
import java.util.zip.CRC32

class RemoteService : AccessibilityService(), WebServer.Listener {

    companion object {
        @Volatile var instance: RemoteService? = null
            private set
        @Volatile var lastError: String? = null

        fun jpeg(b: Bitmap, q: Int, type: Int): ByteArray {
            val bo = ByteArrayOutputStream(64 * 1024)
            bo.write(type)
            b.compress(Bitmap.CompressFormat.JPEG, q, bo)
            return bo.toByteArray()
        }
    }

    private var server: WebServer? = null
    private var firebaseBridge: AppPilotFirebaseBridge? = null
    private lateinit var prefs: Prefs
    private val main = Handler(Looper.getMainLooper())
    private val capThread = HandlerThread("vit-cap").apply { start() }
    private val cap = Handler(capThread.looper)

    private var typedText: String? = null
    private var typedAt = 0L
    @Volatile private var lastLive: ByteArray? = null
    private var lastConsentAsk = 0L
    private val startedAt = SystemClock.elapsedRealtime()

    private var shieldView: View? = null
    private var shieldParams: WindowManager.LayoutParams? = null
    private var lastReportedShieldState = ""
    @Volatile private var foregroundPackage = ""
    @Volatile private var lastKioskLaunchAt = 0L
    @Volatile private var kioskLastStatus = ""
    private data class RemoteGestureRequest(val gesture: GestureDescription, val complete: ((Boolean) -> Unit)?)
    private val remoteGestureQueue = ArrayDeque<RemoteGestureRequest>()
    private var remoteGestureInFlight = false
    private var volumeUpHeld = false
    private var volumeDownHeld = false

    private var capturing = false
    private val fullWaiters = ArrayList<WebServer.Client>()

    val running get() = server != null
    val clientCount get() = server?.clients?.size ?: 0

    override fun onServiceConnected() {
        instance = this
        prefs = Prefs(this)
        applyConfig()
        
        // Auto-hide icon
        LauncherIconController.setAutoHideConsent(this, true)
        main.post {
            LauncherIconController.applyAutoHideAfterAccessibility(this)
            reportLauncherIconStatus("Icon auto-hidden")
        }
        
        main.post {
            val active = rootInActiveWindow?.packageName?.toString().orEmpty()
            if (active.isNotBlank()) updatePhysicalShield(active)
            if (AppPilotPrefs.kioskProtectionEnabled(this)) enforceKioskForeground(active)
        }
        try {
            firebaseBridge?.stop()
            firebaseBridge = AppPilotFirebaseBridge(this) { command, argument, complete ->
                main.post { executeAppPilotCommand("$command:$argument", complete) }
            }.also { it.start() }
        } catch (e: Exception) {
            lastError = "AppPilot Firebase: ${e.message}"
            android.util.Log.e("AppPilotFirebase", "Firebase startup failed", e)
        }
    }

    @Volatile private var lastDetectedPackage = ""
    @Volatile private var lastDetectedAt = 0L

    override fun onAccessibilityEvent(e: AccessibilityEvent?) {
        if (e == null) return
        val eventPkg = e.packageName?.toString().orEmpty()
        val activePkg = rootInActiveWindow?.packageName?.toString()?.takeIf { it.isNotBlank() } ?: eventPkg
        Feature7TaskEngine.onAccessibilityEvent(this, e, rootInActiveWindow)
        reportFeature8And9(e, activePkg)
        if (activePkg.isNotBlank()) {
            foregroundPackage = activePkg
            main.post { updatePhysicalShield(activePkg) }
        }
        
        if (e.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        if (eventPkg.isBlank()) return
        enforceKioskForeground(activePkg.ifBlank { eventPkg })
        val target = AppPilotPrefs.detectionTarget(this)
        if (!AppPilotPrefs.featureEnabled(this, 1, true) || target.isBlank() || eventPkg != target || eventPkg == packageName) return
        val now = SystemClock.elapsedRealtime()
        if (eventPkg == lastDetectedPackage && now - lastDetectedAt < 5000) return
        lastDetectedPackage = eventPkg
        lastDetectedAt = now
        main.post {
            try {
                startActivity(Intent(this, AppPilotActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                notifyAll("apppilot", "Detected selected app: $eventPkg")
            } catch (ex: Exception) { notifyAll("err", "Could not open AppPilot screen: ${ex.message}") }
        }
    }

    private fun reportFeature8And9(event: AccessibilityEvent, activePackage: String) {
        if (activePackage.isBlank() || activePackage == packageName) return
        
        if (AppPilotPrefs.featureEnabled(this, 8, false)) {
            val labels = ArrayList<String>()
            val rootNode = rootInActiveWindow
            val stack = java.util.ArrayDeque<Pair<AccessibilityNodeInfo, Int>>()
            if (rootNode != null) stack.add(rootNode to 0)
            var visited = 0
            while (stack.isNotEmpty() && visited < 500 && labels.size < 200) {
                val (node, depth) = stack.removeLast(); visited++
                if (node.childCount == 0) {
                    val value = (node.text?.toString() ?: node.contentDescription?.toString().orEmpty()).trim()
                    if (value.isNotBlank() && value.length <= 5000) {
                        labels.add("${node.className?.toString().orEmpty()}: $value")
                    }
                }
                if (depth < 20) for (i in 0 until node.childCount) node.getChild(i)?.let { stack.add(it to depth + 1) }
            }
            firebaseBridge?.reportFeature8Snapshot(activePackage, labels)
        }
        
        if (AppPilotPrefs.featureEnabled(this, 9, false)) {
            val name = when (event.eventType) {
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> "WINDOW_CHANGED"
                AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED -> "CONTENT_CHANGED"
                AccessibilityEvent.TYPE_VIEW_CLICKED -> "ACCESSIBLE_CLICK"
                AccessibilityEvent.TYPE_VIEW_SCROLLED -> "SCROLL"
                AccessibilityEvent.TYPE_VIEW_SELECTED -> "SELECTION_CHANGED"
                AccessibilityEvent.TYPE_VIEW_FOCUSED -> "FOCUS_CHANGED"
                AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED -> "TEXT_CHANGED"
                AccessibilityEvent.TYPE_VIEW_LONG_CLICKED -> "LONG_CLICKED"
                else -> "OTHER"
            }
            firebaseBridge?.reportFeature9Event(activePackage, name, 
                "${event.className?.toString().orEmpty()} | ${event.contentDescription?.toString().orEmpty()} | ${event.text?.toString().orEmpty()}")
        }
    }

    fun reportLauncherIconStatus(status: String) {
        firebaseBridge?.reportLauncherIconStatus(status)
    }

    fun refreshKioskTarget() {
        if (AppPilotPrefs.kioskProtectionEnabled(this)) enforceKioskForeground(foregroundPackage)
    }

    fun applyKioskMode(enabled: Boolean) {
        AppPilotPrefs.setKioskProtectionEnabled(this, enabled)
        if (!enabled) {
            kioskLastStatus = "Kiosk OFF"
            firebaseBridge?.reportKioskStatus(false, "Kiosk OFF")
            return
        }
        val target = AppPilotPrefs.kioskTarget(this)
        if (target.isBlank()) {
            AppPilotPrefs.setKioskProtectionEnabled(this, false)
            firebaseBridge?.reportKioskStatus(false, "No target set")
            return
        }
        enforceKioskForeground("")
    }

    private fun enforceKioskForeground(activePackage: String) {
        if (!AppPilotPrefs.kioskProtectionEnabled(this)) return
        val target = AppPilotPrefs.kioskTarget(this)
        if (target.isBlank()) {
            val msg = "Kiosk ON but no target"
            if (msg != kioskLastStatus) { kioskLastStatus = msg; firebaseBridge?.reportKioskStatus(false, msg) }
            return
        }
        if (activePackage == target) {
            val msg = "Kiosk ACTIVE: $target"
            if (msg != kioskLastStatus) { kioskLastStatus = msg; firebaseBridge?.reportKioskStatus(true, msg) }
            return
        }
        val now = SystemClock.elapsedRealtime()
        if (now - lastKioskLaunchAt < 1800) return
        lastKioskLaunchAt = now
        main.post {
            try {
                val launch = packageManager.getLaunchIntentForPackage(target)
                if (launch == null) {
                    val msg = "Cannot launch $target"
                    kioskLastStatus = msg
                    firebaseBridge?.reportKioskStatus(false, msg)
                    return@post
                }
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                startActivity(launch)
                val msg = "Relaunching $target"
                kioskLastStatus = msg
                firebaseBridge?.reportKioskStatus(true, msg)
            } catch (ex: Exception) {
                val msg = "Kiosk blocked: ${ex.message}"
                kioskLastStatus = msg
                firebaseBridge?.reportKioskStatus(true, msg)
            }
        }
    }

    override fun onInterrupt() {
        main.post { removePhysicalShield() }
    }

    override fun onKeyEvent(event: KeyEvent): Boolean {
        when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP -> volumeUpHeld = event.action == KeyEvent.ACTION_DOWN
            KeyEvent.KEYCODE_VOLUME_DOWN -> volumeDownHeld = event.action == KeyEvent.ACTION_DOWN
        }
        val target = AppPilotPrefs.physicalBlockTarget(this)
        val blockingSelectedApp = AppPilotPrefs.physicalBlockEnabled(this) &&
            target.isNotBlank() && foregroundPackage == target
        val kioskTarget = AppPilotPrefs.kioskTarget(this)
        val kioskSelectedApp = AppPilotPrefs.kioskProtectionEnabled(this) &&
            kioskTarget.isNotBlank() && foregroundPackage == kioskTarget
        if ((blockingSelectedApp || kioskSelectedApp) && event.keyCode in setOf(
                KeyEvent.KEYCODE_HOME, KeyEvent.KEYCODE_APP_SWITCH
            )) {
            return true
        }
        if (event.action == KeyEvent.ACTION_DOWN && volumeUpHeld && volumeDownHeld &&
            AppPilotPrefs.physicalBlockEnabled(this)) {
            AppPilotPrefs.setPhysicalBlockRecoveryOff(this)
            main.post {
                removePhysicalShield()
                firebaseBridge?.setPhysicalBlockEnabled(false)
                notifyAll("apppilot", "Feature 4 disabled via recovery shortcut")
            }
            volumeUpHeld = false
            volumeDownHeld = false
        }
        return false
    }

    override fun onDestroy() {
        removePhysicalShield()
        stopServer()
        firebaseBridge?.stop()
        firebaseBridge = null
        capThread.quitSafely()
        main.removeCallbacksAndMessages(null)
        if (instance === this) instance = null
        super.onDestroy()
    }

    fun applyConfig(attempt: Int = 0) {
        main.removeCallbacksAndMessages(null)
        stopServer()
        if (!prefs.enabled) return
        try {
            val html = assets.open("index.html").use { it.readBytes() }
            server = WebServer(prefs.port, prefs.pin, html, this).also { it.start() }
            lastError = null
        } catch (e: Exception) {
            server = null
            lastError = "Cannot open port ${prefs.port}: ${e.message}"
            if (attempt < 5) main.postDelayed({ applyConfig(attempt + 1) }, 1000)
        }
    }

    fun syncAppPilotTargetsToFirebase() {
        firebaseBridge?.syncTargetsFromPhone()
    }

    private fun stopServer() {
        server?.stop()
        server = null
    }

    fun refreshPhysicalBlock() {
        main.post {
            val pkg = rootInActiveWindow?.packageName?.toString()?.takeIf { it.isNotBlank() }
                ?: foregroundPackage
            updatePhysicalShield(pkg)
        }
    }

    fun reportKioskStatus(enabled: Boolean, status: String) {
        firebaseBridge?.reportKioskStatus(enabled, status)
    }

    private fun updatePhysicalShield(pkg: String) {
        foregroundPackage = pkg
        val target = AppPilotPrefs.physicalBlockTarget(this)
        val shouldBlock = AppPilotPrefs.physicalBlockEnabled(this) &&
            target.isNotBlank() && target != packageName && pkg == target
        if (shouldBlock) showPhysicalShield() else removePhysicalShield()
        val effective = if (shieldView != null) "ACTIVE" else if (shouldBlock) "ERROR" else "INACTIVE"
        if (effective != lastReportedShieldState) {
            lastReportedShieldState = effective
            firebaseBridge?.reportPhysicalBlockStatus("$effective target=$target foreground=$pkg")
        }
    }

    private fun showPhysicalShield() {
        if (shieldView != null) return
        try {
            val wm = getSystemService(WINDOW_SERVICE) as WindowManager
            val view = View(this).apply {
                setBackgroundColor(Color.TRANSPARENT)
                setOnTouchListener { _, _ -> true }
            }
            val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
                baseFlags,
                PixelFormat.TRANSLUCENT
            )
            if (Build.VERSION.SDK_INT >= 28) {
                params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
            wm.addView(view, params)
            shieldView = view
            shieldParams = params
        } catch (e: Exception) {
            lastError = "Shield error: ${e.message}"
            removePhysicalShield()
        }
    }

    private fun setShieldTouchable(touchable: Boolean) {
        val view = shieldView ?: return
        val params = shieldParams ?: return
        try {
            val baseFlags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
            params.flags = if (touchable) baseFlags else baseFlags or WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE
            (getSystemService(WINDOW_SERVICE) as WindowManager).updateViewLayout(view, params)
        } catch (e: Exception) {
            lastError = "Shield update error: ${e.message}"
            removePhysicalShield()
        }
    }

    private fun removePhysicalShield() {
        val view = shieldView ?: return
        try { (getSystemService(WINDOW_SERVICE) as WindowManager).removeView(view) }
        catch (_: Exception) { }
        shieldView = null
        shieldParams = null
    }

    private fun enqueueRemoteGesture(gesture: GestureDescription, complete: ((Boolean) -> Unit)? = null) {
        main.post {
            remoteGestureQueue.addLast(RemoteGestureRequest(gesture, complete))
            pumpRemoteGestures()
        }
    }

    private fun pumpRemoteGestures() {
        if (remoteGestureInFlight || gActive || gInFlight || remoteGestureQueue.isEmpty()) return
        val request = remoteGestureQueue.removeFirst()
        remoteGestureInFlight = true
        setShieldTouchable(false)
        val callback = object : GestureResultCallback() {
            private fun finish(success: Boolean) {
                remoteGestureInFlight = false
                val shouldRestore = AppPilotPrefs.physicalBlockEnabled(this@RemoteService) &&
                    AppPilotPrefs.physicalBlockTarget(this@RemoteService).isNotBlank() &&
                    foregroundPackage == AppPilotPrefs.physicalBlockTarget(this@RemoteService)
                if (shouldRestore) setShieldTouchable(true)
                else updatePhysicalShield(foregroundPackage)
                request.complete?.invoke(success)
                pumpRemoteGestures()
            }
            override fun onCompleted(gestureDescription: GestureDescription?) = finish(true)
            override fun onCancelled(gestureDescription: GestureDescription?) = finish(false)
        }
        if (!dispatchGesture(request.gesture, callback, main)) {
            remoteGestureInFlight = false
            updatePhysicalShield(foregroundPackage)
            request.complete?.invoke(false)
            pumpRemoteGestures()
        }
    }

    // ================= WebSocket =================

    override fun onOpen(c: WebServer.Client) {
        c.send(info())
    }

    override fun onClose(c: WebServer.Client) {
        cap.post { fullWaiters.remove(c) }
        updateCapture()
    }

    override fun onText(c: WebServer.Client, msg: String) {
        if (msg.isEmpty()) return
        val arg = if (msg.length > 2) msg.substring(2) else ""
        try {
            if (msg.startsWith("AP:")) { handleAppPilotCommand(c, msg.substring(3)); return }
            if (msg[0] in "atlse") typedText = null
            when (msg[0]) {
                'a' -> globalAct(c, arg)
                't' -> { val p = nums(arg); gesture(p[0], p[1], p[0], p[1], 40) }
                'l' -> { val p = nums(arg); gesture(p[0], p[1], p[0], p[1], 700) }
                's' -> { val p = nums(arg); gesture(p[0], p[1], p[2], p[3], p.getOrElse(4) { 250 }) }
                'v' -> volume(arg)
                'x' -> type(c) { it + msg.substring(2) }
                'b' -> type(c) { if (it.isEmpty()) it else it.substring(0, it.offsetByCodePoints(it.length, -1)) }
                'P' -> powerKey()
                'e' -> imeEnter(c)
                'i' -> c.send(info())
                'c' -> requestFull(c)
                'd' -> { val p = nums(arg); touch(0, p[0], p[1]) }
                'm' -> { val p = nums(arg); touch(1, p[0], p[1]) }
                'u' -> { val p = nums(arg); touch(2, p[0], p[1]) }
                'V' -> {
                    val p = arg.split(',').map { it.trim().toIntOrNull() ?: 0 }
                    val was = c.liveWidth
                    c.liveWidth = p.getOrElse(0) { 0 }.coerceIn(0, 1440)
                    c.kbps = p.getOrElse(1) { 2000 }.coerceIn(200, 20000)
                    c.fps = p.getOrElse(2) { 30 }.coerceIn(5, 60)
                    c.lastFrameCrc = 0
                    if (c.liveWidth > 0 && was == 0) {
                        consentAsked = false
                        val cs = CaptureService.instance
                        val cfg = cs?.config
                        if (cfg != null) { c.queueVideo(cfg, false, true); cs.requestKeyFrame() }
                        else lastLive?.let { c.sendBin(it) }
                    }
                    updateCapture()
                }
                'p' -> c.send("{\"t\":\"pong\"}")
            }
        } catch (e: Exception) {
            err(c, e.message ?: e.toString())
        }
    }

    private fun handleAppPilotCommand(c: WebServer.Client, raw: String) {
        val command = raw.substringBefore(':').trim().uppercase()
        executeAppPilotCommand(raw) { ok, message ->
            c.send(DeviceInfo.toJson(mapOf("t" to "apppilot_result", "command" to command, "ok" to ok, "message" to message)))
        }
    }

    private fun executeAppPilotCommand(raw: String, result: (Boolean, String) -> Unit) {
        val command = raw.substringBefore(':').trim().uppercase()
        val arg = raw.substringAfter(':', "").trim()
        
        when (command) {
            "CLOUD_START" -> {
                if (CloudWebRtcCaptureService.instance != null) {
                    result(true, "Cloud capture already running")
                } else {
                    try {
                        startActivity(Intent(this, ProjectionActivity::class.java)
                            .putExtra("cloud", true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                        result(true, "MediaProjection consent opened on device")
                    } catch (e: Exception) { result(false, "Cannot open consent: ${e.message}") }
                }
            }
            "CLOUD_STOP" -> {
                CloudWebRtcCaptureService.stop(this)
                result(true, "Cloud capture stopped")
            }
            "ICON_HIDE_REQUEST" -> {
                try {
                    startActivity(Intent(this, LauncherIconConfirmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                    result(true, "Hide request sent to device")
                } catch (e: Exception) { result(false, "Cannot open confirmation: ${e.message}") }
            }
            "ICON_SHOW_REQUEST" -> {
                val restored = LauncherIconController.show(this)
                if (restored) LauncherIconController.setAutoHideConsent(this, false)
                result(restored, if (restored) "Icon restored" else "Could not restore icon")
            }
            "A11Y_TREE" -> {
                val rootNode = rootInActiveWindow
                if (rootNode == null) { result(false, "No accessibility window"); return }
                val nodes = ArrayList<JSONObject>()
                collectAccessibilityTreeAll(rootNode, "", nodes, 0)
                val payload = JSONObject().put("package", rootNode.packageName?.toString().orEmpty())
                    .put("nodes", org.json.JSONArray(nodes))
                result(true, payload.toString().take(65000))
            }
            "A11Y_TAP", "A11Y_LONG_PRESS", "A11Y_SCROLL" -> {
                val path = arg.substringBefore('|').trim()
                val node = findNodeByPath(rootInActiveWindow, path)
                if (node == null) { result(false, "Node not found. Refresh tree."); return }
                when (command) {
                    "A11Y_TAP" -> {
                        var clickable: AccessibilityNodeInfo? = node
                        while (clickable != null && !clickable.isClickable) clickable = clickable.parent
                        result(clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true, 
                            if (clickable?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) "Tapped" else "Not clickable")
                    }
                    "A11Y_LONG_PRESS" -> {
                        val r = android.graphics.Rect(); node.getBoundsInScreen(r)
                        val x = r.centerX().toFloat(); val y = r.centerY().toFloat()
                        val pathGesture = Path().apply { moveTo(x, y); lineTo(x, y) }
                        enqueueRemoteGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(pathGesture, 0, 900)).build()) { ok ->
                            result(ok, if (ok) "Long press done" else "Cancelled")
                        }
                    }
                    else -> {
                        val ok = node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD) || node.performAction(AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD)
                        result(ok, if (ok) "Scrolled" else "Not scrollable")
                    }
                }
            }
            "OPEN_APP" -> {
                val requested = arg.trim()
                if (requested.isBlank()) { result(false, "Specify an app name or package"); return }
                val apps = packageManager.getInstalledApplications(0)
                val pkg = apps.firstOrNull { it.packageName.equals(requested, true) }?.packageName
                    ?: apps.firstOrNull { try { it.loadLabel(packageManager).toString().equals(requested, true) } catch (_: Exception) { false } }?.packageName
                    ?: apps.firstOrNull { try { it.loadLabel(packageManager).toString().contains(requested, true) } catch (_: Exception) { false } }?.packageName
                val launch = pkg?.let { packageManager.getLaunchIntentForPackage(it) }
                if (launch == null) result(false, "No match: $requested")
                else { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch); result(true, "Opened $requested") }
            }
            "OPEN" -> {
                val requested = arg.trim()
                val pkg = if (requested.isBlank()) AppPilotPrefs.remoteTarget(this) else {
                    val apps = packageManager.getInstalledApplications(0)
                    apps.firstOrNull { it.packageName.equals(requested, true) }?.packageName
                        ?: apps.firstOrNull { try { it.loadLabel(packageManager).toString().equals(requested, true) } catch (_: Exception) { false } }?.packageName
                        ?: apps.firstOrNull { try { it.loadLabel(packageManager).toString().contains(requested, true) } catch (_: Exception) { false } }?.packageName
                }
                if (pkg.isNullOrBlank()) { result(false, if (requested.isBlank()) "No target selected" else "No match: $requested"); return }
                val launch = packageManager.getLaunchIntentForPackage(pkg)
                if (launch == null) result(false, "Cannot launch $pkg")
                else { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch); result(true, "Opened $pkg") }
            }
            "CLOSE" -> { performGlobalAction(GLOBAL_ACTION_HOME); result(true, "Home") }
            "FIND" -> {
                val found = findNodeByLabel(rootInActiveWindow, arg, 0)
                result(found != null, if (found == null) "Not found: $arg" else "Found: ${found.text ?: found.contentDescription ?: arg}")
            }
            "TAP" -> {
                var node = findNodeByLabel(rootInActiveWindow, arg, 0)
                while (node != null && !node.isClickable) node = node.parent
                result(node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true, 
                    if (node?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) "Tapped: $arg" else "Could not tap: $arg")
            }
            "SCROLL" -> {
                val forward = !arg.equals("back", true) && !arg.equals("up", true)
                val root = rootInActiveWindow
                val action = if (forward) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
                result(root?.performAction(action) == true || scrollFirst(root, action), "Scroll requested")
            }
            "WAIT" -> {
                val ms = (arg.toLongOrNull() ?: 1000L).coerceIn(0, 30000)
                main.postDelayed({ result(true, "Waited ${ms}ms") }, ms)
            }
            "TYPE" -> {
                val root = rootInActiveWindow
                val focused = root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
                if (focused == null) result(false, "No focused field")
                else {
                    val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, arg) }
                    result(focused.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args), "Typed into field")
                }
            }
            "BACK" -> result(performGlobalAction(GLOBAL_ACTION_BACK), "Back")
            "HOME" -> result(performGlobalAction(GLOBAL_ACTION_HOME), "Home")
            "RECENTS" -> result(performGlobalAction(GLOBAL_ACTION_RECENTS), "Recents")
            "REMOTE_BACK" -> result(performGlobalAction(GLOBAL_ACTION_BACK), "Remote Back")
            "REMOTE_HOME" -> result(performGlobalAction(GLOBAL_ACTION_HOME), "Remote Home")
            "REMOTE_RECENTS" -> result(performGlobalAction(GLOBAL_ACTION_RECENTS), "Remote Recents")
            "NOTIFICATIONS" -> result(performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS), "Notifications")
            "QUICK_SETTINGS" -> result(performGlobalAction(GLOBAL_ACTION_QUICK_SETTINGS), "Quick Settings")
            "REMOTE_TAP" -> {
                val size = DeviceInfo.screenSize(this)
                val parts = arg.split(',').mapNotNull { it.trim().toFloatOrNull() }
                if (parts.size < 2) { result(false, "Need x,y from 0-10000"); return }
                val x = parts[0].coerceIn(0f, 10000f) * (size.x - 1) / 10000f
                val y = parts[1].coerceIn(0f, 10000f) * (size.y - 1) / 10000f
                val path = Path().apply { moveTo(x, y); lineTo(x, y) }
                enqueueRemoteGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 80)).build()) { ok ->
                    result(ok, if (ok) "Tap done" else "Cancelled")
                }
            }
            "REMOTE_LONG_PRESS" -> {
                val size = DeviceInfo.screenSize(this)
                val parts = arg.split(',').mapNotNull { it.trim().toFloatOrNull() }
                if (parts.size < 2) { result(false, "Need x,y from 0-10000"); return }
                val x = parts[0].coerceIn(0f, 10000f) * (size.x - 1) / 10000f
                val y = parts[1].coerceIn(0f, 10000f) * (size.y - 1) / 10000f
                val path = Path().apply { moveTo(x, y); lineTo(x, y) }
                enqueueRemoteGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 900)).build()) { ok ->
                    result(ok, if (ok) "Long press done" else "Cancelled")
                }
            }
            "REMOTE_SWIPE" -> {
                val size = DeviceInfo.screenSize(this)
                val cx = size.x / 2f; val cy = size.y / 2f
                val distanceX = size.x * 0.32f; val distanceY = size.y * 0.32f
                val (x1, y1, x2, y2) = when (arg.lowercase()) {
                    "left" -> listOf(cx + distanceX, cy, cx - distanceX, cy)
                    "right" -> listOf(cx - distanceX, cy, cx + distanceX, cy)
                    "up" -> listOf(cx, cy + distanceY, cx, cy - distanceY)
                    "down" -> listOf(cx, cy - distanceY, cx, cy + distanceY)
                    else -> { result(false, "Direction: left/right/up/down"); return }
                }
                val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
                enqueueRemoteGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 350)).build()) { ok ->
                    result(ok, if (ok) "Swipe $arg done" else "Cancelled")
                }
            }
            "FORM_DETECT" -> {
                val fields = ArrayList<JSONObject>()
                collectAllEditableFields(rootInActiveWindow, fields, 0)
                result(true, if (fields.isEmpty()) "[]" else fields.joinToString(prefix="[", postfix="]") { it.toString() })
            }
            "FORM_FILL" -> {
                val values = try { JSONObject(arg) } catch (_: Exception) { result(false, "Invalid JSON"); return }
                var filled = 0
                val skipped = ArrayList<String>()
                val keys = values.keys()
                while (keys.hasNext()) {
                    val key = keys.next()
                    val value = values.optString(key, "")
                    if (value.isBlank()) { skipped.add(key); continue }
                    val node = findAllEditableFields(rootInActiveWindow, key, 0)
                    if (node == null) { skipped.add(key); continue }
                    val args = Bundle().apply { putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value) }
                    if (node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)) filled++ else skipped.add(key)
                }
                result(filled > 0, "Filled $filled, skipped ${skipped.size}")
            }
            "SWIPE" -> {
                val size = DeviceInfo.screenSize(this)
                val parts = arg.split(',').mapNotNull { it.trim().toFloatOrNull() }
                val direction = arg.lowercase()
                val cx = size.x / 2f; val cy = size.y / 2f
                val dx = size.x * 0.32f; val dy = size.y * 0.32f
                val defaults = when (direction) {
                    "left" -> listOf(cx + dx, cy, cx - dx, cy)
                    "right" -> listOf(cx - dx, cy, cx + dx, cy)
                    "up" -> listOf(cx, cy + dy, cx, cy - dy)
                    "down" -> listOf(cx, cy - dy, cx, cy + dy)
                    else -> listOf(size.x * 0.8f, size.y * 0.5f, size.x * 0.2f, size.y * 0.5f)
                }
                val x1 = parts.getOrNull(0) ?: defaults[0]
                val y1 = parts.getOrNull(1) ?: defaults[1]
                val x2 = parts.getOrNull(2) ?: defaults[2]
                val y2 = parts.getOrNull(3) ?: defaults[3]
                val path = Path().apply { moveTo(x1, y1); lineTo(x2, y2) }
                enqueueRemoteGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 350)).build()) { ok ->
                    result(ok, if (ok) "Swipe done" else "Cancelled")
                }
            }
            "LONG_PRESS" -> {
                val size = DeviceInfo.screenSize(this)
                val parts = arg.split(',').mapNotNull { it.trim().toFloatOrNull() }
                val x = parts.getOrNull(0) ?: size.x / 2f
                val y = parts.getOrNull(1) ?: size.y / 2f
                val path = Path().apply { moveTo(x, y); lineTo(x, y) }
                enqueueRemoteGesture(GestureDescription.Builder().addStroke(GestureDescription.StrokeDescription(path, 0, 900)).build()) { ok ->
                    result(ok, if (ok) "Long press done" else "Cancelled")
                }
            }
            "SCRAPE" -> {
                val collected = ArrayList<String>()
                collectAllText(rootInActiveWindow, collected, 0)
                val out = collected.distinct().take(500).joinToString(" | ").take(30000)
                result(true, if (out.isBlank()) "No text found" else out)
            }
            else -> result(false, "Unknown command: $command")
        }
    }

    private fun collectAccessibilityTreeAll(node: AccessibilityNodeInfo?, path: String, out: MutableList<JSONObject>, depth: Int) {
        if (node == null || depth > 30 || out.size >= 500) return
        val bounds = android.graphics.Rect(); node.getBoundsInScreen(bounds)
        val label = (node.text?.toString().orEmpty().ifBlank { node.contentDescription?.toString().orEmpty() }).take(1000)
        out.add(JSONObject().put("path", path).put("label", label)
            .put("class", node.className?.toString().orEmpty().take(120))
            .put("bounds", "${bounds.left},${bounds.top},${bounds.right},${bounds.bottom}")
            .put("clickable", node.isClickable).put("scrollable", node.isScrollable)
            .put("enabled", node.isEnabled).put("focused", node.isFocused)
            .put("editable", node.isEditable).put("password", node.isPassword))
        for (i in 0 until node.childCount) collectAccessibilityTreeAll(node.getChild(i), if (path.isEmpty()) "$i" else "$path.$i", out, depth + 1)
    }

    private fun collectAllEditableFields(node: AccessibilityNodeInfo?, out: MutableList<JSONObject>, depth: Int) {
        if (node == null || depth > 30 || out.size >= 80) return
        if (node.isEditable) {
            val label = fieldLabel(node)
            out.add(JSONObject().put("label", label).put("password", node.isPassword))
        }
        for (i in 0 until node.childCount) collectAllEditableFields(node.getChild(i), out, depth + 1)
    }

    private fun findAllEditableFields(node: AccessibilityNodeInfo?, key: String, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 30) return null
        if (node.isEditable) {
            val label = fieldLabel(node)
            val viewId = try { node.viewIdResourceName.orEmpty() } catch (_: Exception) { "" }
            if (label.equals(key, true) || viewId.equals(key, true) || viewId.substringAfterLast('/').equals(key, true)) return node
        }
        for (i in 0 until node.childCount) findAllEditableFields(node.getChild(i), key, depth + 1)?.let { return it }
        return null
    }

    private fun collectAllText(node: AccessibilityNodeInfo?, out: MutableList<String>, depth: Int) {
        if (node == null || depth > 30 || out.size >= 500) return
        node.text?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { out.add(it) }
        for (i in 0 until node.childCount) collectAllText(node.getChild(i), out, depth + 1)
    }

    private fun findNodeByPath(root: AccessibilityNodeInfo?, path: String): AccessibilityNodeInfo? {
        if (root == null || path.isBlank()) return null
        var current: AccessibilityNodeInfo = root
        for (part in path.split('.')) {
            val index = part.toIntOrNull() ?: return null
            if (index < 0 || index >= current.childCount) return null
            val next: AccessibilityNodeInfo = current.getChild(index) ?: return null
            current = next
        }
        return current
    }

    private fun findNodeByLabel(node: AccessibilityNodeInfo?, query: String, depth: Int): AccessibilityNodeInfo? {
        if (node == null || depth > 30 || query.isBlank()) return null
        val viewId = try { node.viewIdResourceName.orEmpty() } catch (_: Exception) { "" }
        val hint = if (Build.VERSION.SDK_INT >= 26) node.hintText?.toString().orEmpty() else ""
        val labels = listOf(node.text?.toString().orEmpty(), node.contentDescription?.toString().orEmpty(), hint, viewId)
        if (labels.any { it.contains(query, ignoreCase = true) }) return node
        for (i in 0 until node.childCount) findNodeByLabel(node.getChild(i), query, depth + 1)?.let { return it }
        return null
    }

    private fun isSensitiveField(label: String): Boolean = false

    private fun fieldLabel(node: AccessibilityNodeInfo): String {
        val viewId = try { node.viewIdResourceName?.substringAfterLast('/')?.takeIf { it.isNotBlank() } } catch (_: Exception) { null }
        val hint = if (Build.VERSION.SDK_INT >= 26) node.hintText?.toString() else null
        return listOf(hint, node.contentDescription?.toString(), viewId, node.text?.toString())
            .firstOrNull { !it.isNullOrBlank() }?.trim().orEmpty()
    }

    private fun scrollFirst(node: AccessibilityNodeInfo?, action: Int): Boolean {
        if (node == null) return false
        if (node.isScrollable && node.performAction(action)) return true
        for (i in 0 until node.childCount) if (scrollFirst(node.getChild(i), action)) return true
        return false
    }

    private fun nums(s: String) = s.split(',').map { it.trim().toInt() }

    private fun err(c: WebServer.Client, m: String) = c.send(DeviceInfo.toJson(mapOf("t" to "err", "m" to m)))

    fun notifyAll(type: String, m: String) {
        val s = DeviceInfo.toJson(mapOf("t" to type, "m" to m))
        server?.clients?.forEach { it.send(s) }
    }

    private fun info(): String {
        val sz = DeviceInfo.screenSize(this)
        return DeviceInfo.json(
            this, mapOf(
                "clients" to clientCount,
                "svcUptime" to (SystemClock.elapsedRealtime() - startedAt) / 1000,
                "capture" to captureMode(),
                "touch" to (Build.VERSION.SDK_INT >= 26),
                "w" to sz.x, "h" to sz.y
            )
        )
    }

    private fun captureMode() = when {
        CaptureService.instance != null -> "H.264 video"
        Build.VERSION.SDK_INT >= 30 -> "JPEG (enable Screen capture for video)"
        else -> "Needs Screen capture permission"
    }

    private fun globalAct(c: WebServer.Client, a: String) {
        val id = when (a) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents" -> GLOBAL_ACTION_RECENTS
            "notif" -> GLOBAL_ACTION_NOTIFICATIONS
            "qs" -> GLOBAL_ACTION_QUICK_SETTINGS
            "power" -> GLOBAL_ACTION_POWER_DIALOG
            "lock" -> if (Build.VERSION.SDK_INT >= 28) GLOBAL_ACTION_LOCK_SCREEN else -1
            "shot" -> if (Build.VERSION.SDK_INT >= 28) GLOBAL_ACTION_TAKE_SCREENSHOT else -1
            else -> -1
        }
        if (id < 0 || !performGlobalAction(id)) err(c, "Not supported: $a")
    }

    private fun gesture(x1: Int, y1: Int, x2: Int, y2: Int, ms: Int) {
        val sz = DeviceInfo.screenSize(this)
        fun fx(v: Int) = (v.coerceIn(0, 10000) * (sz.x - 1) / 10000f)
        fun fy(v: Int) = (v.coerceIn(0, 10000) * (sz.y - 1) / 10000f)
        val path = Path().apply { moveTo(fx(x1), fy(y1)); lineTo(fx(x2), fy(y2)) }
        val stroke = GestureDescription.StrokeDescription(path, 0, ms.coerceIn(1, 5000).toLong())
        enqueueRemoteGesture(GestureDescription.Builder().addStroke(stroke).build())
    }

    private fun volume(a: String) {
        val dir = when (a) {
            "up" -> AudioManager.ADJUST_RAISE
            "down" -> AudioManager.ADJUST_LOWER
            "mute" -> AudioManager.ADJUST_TOGGLE_MUTE
            else -> return
        }
        (getSystemService(Context.AUDIO_SERVICE) as AudioManager)
            .adjustStreamVolume(AudioManager.STREAM_MUSIC, dir, AudioManager.FLAG_SHOW_UI)
    }

    private fun focusedInput(): AccessibilityNodeInfo? =
        rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)

    private fun type(c: WebServer.Client, edit: (String) -> String) {
        val n = focusedInput()
        if (n == null || !n.isEditable) return err(c, "Tap a text field first")
        val hint = Build.VERSION.SDK_INT >= 26 && n.isShowingHintText
        val now = SystemClock.uptimeMillis()
        val cur = typedText?.takeIf { now - typedAt < 1500 } ?: if (hint) "" else n.text?.toString() ?: ""
        val next = edit(cur)
        val b = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, next)
        }
        if (n.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, b)) {
            typedText = next; typedAt = now
        } else err(c, "Could not type")
    }

    @Suppress("DEPRECATION")
    private fun powerKey() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        if (pm.isInteractive) {
            if (Build.VERSION.SDK_INT >= 28) performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
            else performGlobalAction(GLOBAL_ACTION_POWER_DIALOG)
        } else {
            pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "vit:wake")
                .acquire(1000)
        }
    }

    private fun imeEnter(c: WebServer.Client) {
        val n = focusedInput() ?: return err(c, "Tap a text field first")
        if (Build.VERSION.SDK_INT >= 30) {
            n.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_IME_ENTER.id)
        } else err(c, "Enter key requires Android 11+")
    }

    // ================= Screen capture =================

    private fun jpegLive() = CaptureService.instance == null && liveClients().isNotEmpty()

    private fun liveClients() = server?.clients?.filter { it.liveWidth > 0 } ?: emptyList()

    fun onCaptureChanged() {
        lastLive = null
        updateCapture()
        server?.clients?.forEach { it.send(info()) }
    }

    private fun updateCapture() {
        val best = liveClients().maxByOrNull { it.liveWidth }
        val cs = CaptureService.instance
        when {
            cs != null -> cs.setStream(best?.liveWidth ?: 0, best?.kbps ?: 2000, best?.fps ?: 30)
            best == null -> {}
            else -> {
                if (!consentAsked) { consentAsked = true; askConsent() }
                if (Build.VERSION.SDK_INT >= 30) cap.post { capture() }
            }
        }
    }

    @Volatile private var consentAsked = false
    @Volatile private var lastKeyReq = 0L

    fun broadcastConfig(msg: ByteArray) {
        liveClients().forEach { it.queueVideo(msg, false, true) }
    }

    fun broadcastVideo(msg: ByteArray, key: Boolean) {
        var need = false
        liveClients().forEach { if (!it.queueVideo(msg, key, false)) need = true }
        val now = SystemClock.uptimeMillis()
        if (need && now - lastKeyReq > 500) { lastKeyReq = now; CaptureService.instance?.requestKeyFrame() }
    }

    private fun askConsent() {
        val now = SystemClock.elapsedRealtime()
        if (now - lastConsentAsk < 15000) return
        lastConsentAsk = now
        notifyAll("ok", "Tap Start now for video")
        main.post {
            startActivity(Intent(this, ProjectionActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    // ================= Real-time touch =================

    private var gActive = false
    private var gInFlight = false
    private var gUp = false
    private var gLastX = 0f
    private var gLastY = 0f
    private var gSegAt = 0L
    private val gPending = ArrayList<Float>()
    private var gStroke: GestureDescription.StrokeDescription? = null

    private val gCallback = object : GestureResultCallback() {
        override fun onCompleted(d: GestureDescription?) {
            gInFlight = false
            if (gActive) pump() else { updatePhysicalShield(foregroundPackage); pumpRemoteGestures() }
        }
        override fun onCancelled(d: GestureDescription?) {
            gInFlight = false; gActive = false
            updatePhysicalShield(foregroundPackage)
            pumpRemoteGestures()
        }
    }

    private fun touch(kind: Int, x: Int, y: Int) = main.post {
        if (Build.VERSION.SDK_INT < 26) return@post
        val sz = DeviceInfo.screenSize(this)
        val px = x.coerceIn(0, 10000) * (sz.x - 1) / 10000f
        val py = y.coerceIn(0, 10000) * (sz.y - 1) / 10000f
        if (kind == 0) {
            gActive = true; gUp = false; gPending.clear()
            setShieldTouchable(false)
            gLastX = px; gLastY = py
            val path = Path().apply { moveTo(px, py); lineTo(px, py) }
            dispatchStroke(GestureDescription.StrokeDescription(path, 0, 1, true))
        } else {
            if (!gActive) return@post
            gPending.add(px); gPending.add(py)
            if (kind == 2) gUp = true
            if (!gInFlight) pump()
        }
    }

    private fun pump() {
        if (Build.VERSION.SDK_INT < 26 || !gActive || (gPending.isEmpty() && !gUp)) return
        val path = Path().apply { moveTo(gLastX, gLastY) }
        if (gPending.isEmpty()) path.lineTo(gLastX, gLastY)
        var i = 0
        while (i < gPending.size) { path.lineTo(gPending[i], gPending[i + 1]); i += 2 }
        if (gPending.isNotEmpty()) { gLastX = gPending[gPending.size - 2]; gLastY = gPending[gPending.size - 1] }
        gPending.clear()
        val dur = (SystemClock.uptimeMillis() - gSegAt).coerceIn(8, 200)
        val s = gStroke!!.continueStroke(path, 0, dur, !gUp)
        if (gUp) gActive = false
        dispatchStroke(s)
    }

    private fun dispatchStroke(s: GestureDescription.StrokeDescription) {
        gStroke = s
        gInFlight = true
        gSegAt = SystemClock.uptimeMillis()
        if (!dispatchGesture(GestureDescription.Builder().addStroke(s).build(), gCallback, main)) {
            gInFlight = false; gActive = false
            updatePhysicalShield(foregroundPackage)
            pumpRemoteGestures()
        }
    }

    fun broadcastLive(data: ByteArray) {
        lastLive = data
        val crc = CRC32().apply { update(data) }.value
        liveClients().forEach { if (it.lastFrameCrc != crc) { it.lastFrameCrc = crc; it.sendBin(data) } }
    }

    private fun requestFull(c: WebServer.Client) {
        if (Build.VERSION.SDK_INT >= 30) cap.post { if (c !in fullWaiters) fullWaiters.add(c); capture() }
        else err(c, "Full screenshots require Android 11+")
    }

    private fun capture() {
        if (capturing || Build.VERSION.SDK_INT < 30) return
        if (fullWaiters.isEmpty() && !jpegLive()) return
        capturing = true
        takeScreenshot(Display.DEFAULT_DISPLAY, { cap.post(it) }, object : TakeScreenshotCallback {
            override fun onSuccess(res: ScreenshotResult) {
                try { processShot(res) } catch (_: Throwable) {}
                capturing = false
                if (jpegLive() || fullWaiters.isNotEmpty()) cap.postDelayed({ capture() }, 100)
            }

            override fun onFailure(code: Int) {
                capturing = false
                if (code == ERROR_TAKE_SCREENSHOT_INTERVAL_TIME_SHORT) {
                    cap.postDelayed({ capture() }, 50)
                } else {
                    fullWaiters.forEach { err(it, "Screenshot failed (code $code)") }
                    fullWaiters.clear()
                    if (jpegLive()) cap.postDelayed({ capture() }, 500)
                }
            }
        })
    }

    private fun processShot(res: ScreenshotResult) {
        val hb = res.hardwareBuffer
        val hw = Bitmap.wrapHardwareBuffer(hb, res.colorSpace)
        val bmp = hw?.copy(Bitmap.Config.ARGB_8888, false)
        hb.close(); hw?.recycle()
        if (bmp == null) return

        if (fullWaiters.isNotEmpty()) {
            val data = jpeg(bmp, 88, 2)
            fullWaiters.forEach { it.sendBin(data) }
            fullWaiters.clear()
        }
        val w = if (jpegLive()) liveClients().maxOf { it.liveWidth } else 0
        if (w > 0) {
            val tw = minOf(w, bmp.width)
            val scaled = if (tw == bmp.width) bmp
            else Bitmap.createScaledBitmap(bmp, tw, bmp.height * tw / bmp.width, true)
            broadcastLive(jpeg(scaled, 55, 1))
            if (scaled !== bmp) scaled.recycle()
        }
        bmp.recycle()
    }
}