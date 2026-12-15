package cn.promptfloat

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import android.widget.Toast

class PasteAccessibilityService : AccessibilityService() {
    override fun onAccessibilityEvent(event: android.view.accessibility.AccessibilityEvent?) = Unit
    override fun onInterrupt() = Unit

    override fun onServiceConnected() { active = this }
    override fun onDestroy() { if (active === this) active = null; super.onDestroy() }

    fun pasteToFocusedInput(): Boolean {
        val targetRoot = windows.asSequence()
            .filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION && it.root?.packageName?.toString() != packageName }
            .mapNotNull { it.root }.firstOrNull()
            ?: rootInActiveWindow?.takeIf { it.packageName?.toString() != packageName }
        val focus = targetRoot?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        val pasted = focus?.performAction(AccessibilityNodeInfo.ACTION_PASTE) == true
        if (!pasted) Toast.makeText(this, "已复制，请点按输入框后粘贴", Toast.LENGTH_SHORT).show()
        return pasted
    }

    companion object { @Volatile var active: PasteAccessibilityService? = null }
}
