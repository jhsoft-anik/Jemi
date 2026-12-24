package com.jhsoft.avataragent.agent

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.graphics.Path
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class JivaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        if (instance === this) instance = null
    }

    fun readScreenText(): String {
        val root = rootInActiveWindow ?: return "স্ক্রিন রিড করা যাচ্ছে না।"
        val sb = StringBuilder()
        collectText(root, sb, 0)
        return sb.toString().trim().take(2500).ifBlank { "স্ক্রিনে কোনো টেক্সট পাওয়া যায়নি।" }
    }

    private fun collectText(node: AccessibilityNodeInfo?, sb: StringBuilder, depth: Int) {
        if (node == null || depth > 12 || sb.length > 2500) return
        val txt = node.text?.toString()?.trim()
        val desc = node.contentDescription?.toString()?.trim()
        if (!txt.isNullOrBlank()) sb.append(txt).append(" | ")
        else if (!desc.isNullOrBlank()) sb.append(desc).append(" | ")
        for (i in 0 until node.childCount) {
            collectText(node.getChild(i), sb, depth + 1)
        }
    }

    fun clickByText(query: String): Boolean {
        val root = rootInActiveWindow ?: return false
        val matches = root.findAccessibilityNodeInfosByText(query)
        for (node in matches) {
            var target: AccessibilityNodeInfo? = node
            while (target != null) {
                if (target.isClickable) {
                    return target.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
                target = target.parent
            }
        }
        return false
    }

    fun scrollDown(): Boolean {
        val path = Path().apply {
            moveTo(540f, 1500f)
            lineTo(540f, 600f)
        }
        val stroke = GestureDescription.StrokeDescription(path, 0, 300)
        return dispatchGesture(GestureDescription.Builder().addStroke(stroke).build(), null, null)
    }

    fun goHome(): Boolean = performGlobalAction(GLOBAL_ACTION_HOME)
    fun goBack(): Boolean = performGlobalAction(GLOBAL_ACTION_BACK)

    companion object {
        @Volatile
        var instance: JivaAccessibilityService? = null
            private set
    }
}
