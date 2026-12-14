package com.maya.assistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

/**
 * Taps buttons for Maya: Send in WhatsApp, Video call in WhatsApp, Speaker in the phone app.
 * It only acts right after you give Maya a voice command.
 */
class MayaAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile var instance: MayaAccessibilityService? = null

        private enum class Pending { NONE, SEND, VIDEO }
        @Volatile private var pending = Pending.NONE
        @Volatile private var deadline = 0L

        fun expectSend() { pending = Pending.SEND; deadline = System.currentTimeMillis() + 20_000 }
        fun expectVideo() { pending = Pending.VIDEO; deadline = System.currentTimeMillis() + 20_000 }
    }

    override fun onServiceConnected() { instance = this }
    override fun onUnbind(intent: android.content.Intent?): Boolean { instance = null; return super.onUnbind(intent) }
    override fun onDestroy() { instance = null; super.onDestroy() }
    override fun onInterrupt() {}

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val p = pending
        if (p == Pending.NONE) return
        if (System.currentTimeMillis() > deadline) { pending = Pending.NONE; return }
        val pkg = event?.packageName?.toString() ?: return
        if (!pkg.startsWith("com.whatsapp")) return
        val root = rootInActiveWindow ?: return
        when (p) {
            Pending.SEND -> {
                val node = findNode(root, listOf("send"), exact = true)
                if (node != null && click(node)) {
                    pending = Pending.NONE
                    Voice.say("Message sent.")
                }
            }
            Pending.VIDEO -> {
                val node = findNode(root, listOf("video call"), exact = true)
                if (node != null && click(node)) {
                    pending = Pending.NONE
                    // WhatsApp may ask "Start video call?" - confirm it.
                    findNode(rootInActiveWindow ?: root, listOf("call"), exact = true)?.let { click(it) }
                }
            }
            else -> {}
        }
    }

    /** Presses the Speaker button of the call screen. Returns false if it cannot find it. */
    fun setSpeaker(on: Boolean): Boolean {
        val roots = mutableListOf<AccessibilityNodeInfo>()
        rootInActiveWindow?.let { roots.add(it) }
        windows?.forEach { w -> w.root?.let { roots.add(it) } }
        for (r in roots) {
            val node = findNode(r, listOf("speaker"), exact = false) ?: continue
            val isOn = node.isChecked || node.isSelected
            if (isOn == on) return true
            return click(node)
        }
        return false
    }

    private fun findNode(root: AccessibilityNodeInfo, keys: List<String>, exact: Boolean): AccessibilityNodeInfo? {
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty()) {
            val n = queue.removeFirst()
            if (!n.isEditable) {
                val d = (n.contentDescription?.toString() ?: n.text?.toString() ?: "").trim().lowercase()
                if (d.isNotEmpty() && keys.any { if (exact) d == it else d.contains(it) }) return n
            }
            for (i in 0 until n.childCount) n.getChild(i)?.let { queue.add(it) }
        }
        return null
    }

    private fun click(node: AccessibilityNodeInfo): Boolean {
        var n: AccessibilityNodeInfo? = node
        while (n != null) {
            if (n.isClickable && n.isEnabled) return n.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            n = n.parent
        }
        return false
    }
}
