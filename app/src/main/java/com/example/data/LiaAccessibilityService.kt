package com.example.data

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.ComponentName
import android.content.Context
import android.graphics.Path
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

private const val TAG = "LiaAccessibility"

class LiaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        _isConnectedFlow.value = true
        Log.i(TAG, "LIA Accessibility Service connected")
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Active inspection happens on demand via rootInActiveWindow.
    }

    override fun onInterrupt() {
        Log.w(TAG, "LIA Accessibility Service interrupted")
    }

    override fun onDestroy() {
        if (instance === this) {
            instance = null
            _isConnectedFlow.value = false
        }
        super.onDestroy()
    }

    fun performGlobalNavigation(action: String): Boolean {
        val globalId = when (action.lowercase().trim()) {
            "back" -> GLOBAL_ACTION_BACK
            "home" -> GLOBAL_ACTION_HOME
            "recents", "recent", "recent_apps" -> GLOBAL_ACTION_RECENTS
            "notifications", "notification" -> GLOBAL_ACTION_NOTIFICATIONS
            "quick_settings", "control_center" -> GLOBAL_ACTION_QUICK_SETTINGS
            "power", "power_dialog" -> GLOBAL_ACTION_POWER_DIALOG
            "screenshot", "take_screenshot" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_TAKE_SCREENSHOT
                else return false
            }
            "lock", "lock_screen" -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) GLOBAL_ACTION_LOCK_SCREEN
                else return false
            }
            else -> return false
        }
        return performGlobalAction(globalId)
    }

    fun scrollScreen(direction: String): Boolean {
        val metrics = resources.displayMetrics
        val w = metrics.widthPixels.toFloat().coerceAtLeast(300f)
        val h = metrics.heightPixels.toFloat().coerceAtLeast(600f)
        val dir = direction.lowercase().trim()

        val (startX, startY, endX, endY) = when (dir) {
            "up" -> listOf(w * 0.5f, h * 0.30f, w * 0.5f, h * 0.78f)
            "left" -> listOf(w * 0.80f, h * 0.5f, w * 0.20f, h * 0.5f)
            "right" -> listOf(w * 0.20f, h * 0.5f, w * 0.80f, h * 0.5f)
            else -> listOf(w * 0.5f, h * 0.76f, w * 0.5f, h * 0.26f) // "down" scrolls content down
        }

        val path = Path().apply {
            moveTo(startX, startY)
            lineTo(endX, endY)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0L, 280L)
        val dispatched = dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        if (dispatched) return true

        val root = rootInActiveWindow ?: return false
        val scrollAction = if (dir == "up" || dir == "right") {
            AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD
        } else {
            AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
        }
        return findFirstNode(root) { it.isScrollable }?.performAction(scrollAction) ?: false
    }

    fun tapByTextOrDescription(target: String): Boolean {
        val cleanTarget = target.trim().lowercase()
        if (cleanTarget.isBlank()) return false
        val root = rootInActiveWindow ?: return false

        val exactMatch = findFirstNode(root) { node ->
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            text == cleanTarget || desc == cleanTarget
        }
        val partialMatch = exactMatch ?: findFirstNode(root) { node ->
            val text = node.text?.toString()?.trim()?.lowercase().orEmpty()
            val desc = node.contentDescription?.toString()?.trim()?.lowercase().orEmpty()
            (text.isNotEmpty() && text.contains(cleanTarget)) ||
                (desc.isNotEmpty() && desc.contains(cleanTarget))
        } ?: return false

        var clickable: AccessibilityNodeInfo? = partialMatch
        while (clickable != null && !clickable.isClickable) {
            clickable = clickable.parent
        }
        if (clickable != null && clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
            return true
        }

        val rect = Rect()
        partialMatch.getBoundsInScreen(rect)
        if (!rect.isEmpty) {
            val tapX = rect.exactCenterX().coerceAtLeast(1f)
            val tapY = rect.exactCenterY().coerceAtLeast(1f)
            val path = Path().apply { moveTo(tapX, tapY) }
            val stroke = GestureDescription.StrokeDescription(path, 0L, 60L)
            return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
        }
        return false
    }

    fun typeTextIntoField(text: String, fieldHint: String? = null): Boolean {
        val root = rootInActiveWindow ?: return false
        val cleanHint = fieldHint?.trim()?.lowercase().orEmpty()

        val targetNode = if (cleanHint.isNotBlank()) {
            findFirstNode(root) { node ->
                node.isEditable && (
                    node.hintText?.toString()?.lowercase()?.contains(cleanHint) == true ||
                        node.text?.toString()?.lowercase()?.contains(cleanHint) == true ||
                        node.contentDescription?.toString()?.lowercase()?.contains(cleanHint) == true
                    )
            }
        } else {
            null
        } ?: findFirstNode(root) { it.isEditable && it.isFocused }
            ?: findFirstNode(root) { it.isEditable }
            ?: return false

        targetNode.performAction(AccessibilityNodeInfo.ACTION_FOCUS)
        targetNode.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return targetNode.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    fun readScreenSummary(maxItems: Int = 18): String {
        val root = rootInActiveWindow ?: return "No active screen window detected."
        val items = linkedSetOf<String>()
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && items.size < maxItems) {
            val node = queue.removeFirst()
            val text = node.text?.toString()?.trim().orEmpty()
            val desc = node.contentDescription?.toString()?.trim().orEmpty()
            if (text.isNotBlank() && text.length <= 80) {
                items.add(text)
            } else if (desc.isNotBlank() && desc.length <= 80) {
                items.add(desc)
            }
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return if (items.isEmpty()) {
            "Current screen has no readable text labels."
        } else {
            items.joinToString(" | ")
        }
    }

    private fun findFirstNode(
        root: AccessibilityNodeInfo,
        predicate: (AccessibilityNodeInfo) -> Boolean
    ): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val node = queue.removeFirst()
            if (predicate(node)) return node
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: LiaAccessibilityService? = null
            private set

        private val _isConnectedFlow = MutableStateFlow(false)
        val isConnectedFlow: StateFlow<Boolean> = _isConnectedFlow.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            if (instance != null) {
                _isConnectedFlow.value = true
                return true
            }
            val expected = ComponentName(context, LiaAccessibilityService::class.java).flattenToString()
            val enabledServices = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            ).orEmpty()
            val enabled = enabledServices.split(':').any {
                it.equals(expected, ignoreCase = true)
            }
            _isConnectedFlow.value = enabled
            return enabled
        }
    }
}
