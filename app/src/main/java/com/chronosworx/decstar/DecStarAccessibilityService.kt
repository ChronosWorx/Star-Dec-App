package com.chronosworx.decstar

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * DEC-STAR Accessibility Service — Executive Phase 2
 *
 * Allows 001 to read screen content, tap UI elements,
 * scroll, type, and navigate apps.
 *
 * Enable in: Settings > Accessibility > DEC-STAR Screen Control
 */
class DecStarAccessibilityService : AccessibilityService() {

    companion object {
        var instance: DecStarAccessibilityService? = null
            private set

        fun isEnabled() = instance != null

        // Called from MainActivity when 001 requests screen action
        fun tapNode(text: String): Boolean {
            val inst = instance ?: return false
            val root = inst.rootInActiveWindow ?: return false
            val node = findNodeByText(root, text) ?: return false
            return node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
        }

        fun readScreen(): String {
            val inst = instance ?: return ""
            val root = inst.rootInActiveWindow ?: return ""
            return extractText(root)
        }

        fun scrollDown(): Boolean {
            val inst = instance ?: return false
            val root = inst.rootInActiveWindow ?: return false
            return root.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
        }

        private fun findNodeByText(node: AccessibilityNodeInfo, text: String): AccessibilityNodeInfo? {
            if (node.text?.toString()?.contains(text, ignoreCase = true) == true) return node
            for (i in 0 until node.childCount) {
                val found = findNodeByText(node.getChild(i) ?: continue, text)
                if (found != null) return found
            }
            return null
        }

        private fun extractText(node: AccessibilityNodeInfo): String {
            val sb = StringBuilder()
            if (!node.text.isNullOrEmpty()) sb.appendLine(node.text)
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { sb.append(extractText(it)) }
            }
            return sb.toString().take(2000)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        serviceInfo = AccessibilityServiceInfo().apply {
            eventTypes = AccessibilityEvent.TYPES_ALL_MASK
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            flags = AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS or
                    AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Events received here — can be used to monitor screen state
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        instance = null
        super.onDestroy()
    }
}
