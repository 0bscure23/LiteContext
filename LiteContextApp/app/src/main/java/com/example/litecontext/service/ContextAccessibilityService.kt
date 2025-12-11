package com.example.litecontext.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.litecontext.data.ContextDatabase
import com.example.litecontext.data.ContextLog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class ContextAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(Dispatchers.IO)
    private var processJob: Job? = null
    private val database by lazy { ContextDatabase.getDatabase(this) }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        // Debounce to avoid processing every single UI update (Battery Saver)
        processJob?.cancel()
        processJob = serviceScope.launch {
            try {
                delay(2000) // Wait for 2 seconds of inactivity before processing
                val rootNode = rootInActiveWindow ?: return@launch
                val textContent = StringBuilder()
                extractText(rootNode, textContent)
                rootNode.recycle() // Important: recycle to avoid memory leak
                
                if (textContent.isNotEmpty()) {
                    val log = ContextLog(
                        timestamp = System.currentTimeMillis(),
                        packageName = event.packageName?.toString() ?: "unknown",
                        textContent = textContent.toString().take(5000)
                    )
                    database.contextDao().insert(log)
                    
                    // Cleanup old logs occasionally
                    if (Math.random() < 0.05) {
                        val oneDayAgo = System.currentTimeMillis() - 24 * 60 * 60 * 1000
                        database.contextDao().deleteOldLogs(oneDayAgo)
                    }
                }
            } catch (e: Exception) {
                // Catch all exceptions to prevent service crash
                e.printStackTrace()
            }
        }
    }

    private fun extractText(node: AccessibilityNodeInfo?, sb: StringBuilder) {
        if (node == null) return
        
        try {
            // Basic privacy filter: Don't record passwords
            if (node.isPassword) {
                return
            }
            
            if (node.text != null && node.text.isNotEmpty()) {
                sb.append(node.text).append("\n")
            }

            for (i in 0 until node.childCount) {
                val child = node.getChild(i)
                if (child != null) {
                    extractText(child, sb)
                    child.recycle() // Recycle child nodes
                }
            }
        } catch (e: Exception) {
            // Ignore individual node errors
        }
    }

    override fun onInterrupt() {
        // Service interrupted
        processJob?.cancel()
    }
    
    override fun onDestroy() {
        super.onDestroy()
        processJob?.cancel()
    }
}
