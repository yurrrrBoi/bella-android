package com.bella.app.messaging

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Lets Bella reach into the open Messenger chat bubbles so requests like
 * "switch to chat bubble 2" can focus the matching conversation.
 *
 * The bubble targets are collected from Messenger's own windows, plus the
 * system bubble stack, ordered top-to-bottom / left-to-right.
 */
class BellaAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        MessengerBridge.accessibility = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (MessengerBridge.accessibility === this) MessengerBridge.accessibility = null
        super.onDestroy()
    }

    fun bubbleCount(): Int = bubbleTargets().size

    fun clickBubble(index: Int): Boolean {
        val target = bubbleTargets().getOrNull(index - 1) ?: return false
        if (target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) return true
        return firstClickable(target)?.performAction(AccessibilityNodeInfo.ACTION_CLICK) ?: false
    }

    private fun bubbleTargets(): List<AccessibilityNodeInfo> {
        val targets = mutableListOf<AccessibilityNodeInfo>()
        val currentWindows = windows ?: return targets

        for (window in currentWindows) {
            val root = window.root ?: continue
            when (root.packageName?.toString()) {
                MESSENGER -> firstClickable(root)?.let { targets.add(it) }
                SYSTEM_UI -> collectBubbleNodes(root, targets)
            }
        }

        return targets.sortedWith(
            compareBy({ topOf(it) }, { leftOf(it) }),
        )
    }

    private fun collectBubbleNodes(
        node: AccessibilityNodeInfo,
        out: MutableList<AccessibilityNodeInfo>,
    ) {
        val label = listOfNotNull(
            node.contentDescription?.toString(),
            node.text?.toString(),
        ).joinToString(" ")

        if (node.isClickable && BUBBLE_LABEL.containsMatchIn(label)) {
            out.add(node)
            return
        }

        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            collectBubbleNodes(child, out)
        }
    }

    private fun firstClickable(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        if (node.isClickable) return node
        for (index in 0 until node.childCount) {
            val child = node.getChild(index) ?: continue
            firstClickable(child)?.let { return it }
        }
        return null
    }

    private fun topOf(node: AccessibilityNodeInfo): Int {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        return bounds.top
    }

    private fun leftOf(node: AccessibilityNodeInfo): Int {
        val bounds = Rect()
        node.getBoundsInScreen(bounds)
        return bounds.left
    }

    companion object {
        private const val MESSENGER = "com.facebook.orca"
        private const val SYSTEM_UI = "com.android.systemui"
        private val BUBBLE_LABEL = Regex("(?i)chat|bubble|message")
    }
}
