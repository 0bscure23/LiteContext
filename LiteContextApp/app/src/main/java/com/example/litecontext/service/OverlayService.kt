package com.example.litecontext.service

import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.content.Context.WINDOW_SERVICE
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.litecontext.data.ContextDatabase
import com.google.ai.client.generativeai.GenerativeModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class OverlayService : LifecycleService(), SavedStateRegistryOwner, ViewModelStoreOwner {

    private lateinit var windowManager: WindowManager
    private lateinit var overlayView: ComposeView
    private lateinit var params: WindowManager.LayoutParams
    
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()
    
    private fun updateWindowFlags(focusable: Boolean) {
        if (!::params.isInitialized) return
        params.flags = if (focusable) {
            // When expanded: allow focus and touch
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or 
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
        } else {
            // When collapsed: don't intercept touches
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
        }
        // Update width/height when expanding/collapsing
        if (focusable) {
            params.width = WindowManager.LayoutParams.MATCH_PARENT
            params.height = WindowManager.LayoutParams.MATCH_PARENT
        } else {
            params.width = WindowManager.LayoutParams.WRAP_CONTENT
            params.height = WindowManager.LayoutParams.WRAP_CONTENT
        }
        if (::overlayView.isInitialized) {
            windowManager.updateViewLayout(overlayView, params)
        }
    }
    
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry
        
    override val viewModelStore: ViewModelStore
        get() = store

    // Initialize Gemini Model dynamically with user-provided API key
    private fun getGenerativeModel(): GenerativeModel {
        val apiKey = com.example.litecontext.utils.ApiKeyManager.getApiKey(this)
        return GenerativeModel(
            modelName = "gemini-1.5-flash",
            apiKey = apiKey
        )
    }

    private val database by lazy { ContextDatabase.getDatabase(this) }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager

        overlayView = ComposeView(this).apply {
            // Essential for Compose in a Service
            setViewTreeLifecycleOwner(this@OverlayService)
            setViewTreeSavedStateRegistryOwner(this@OverlayService)
            
            setContent {
                var expanded by remember { mutableStateOf(false) }
                var prompt by remember { mutableStateOf("") }
                var aiResponse by remember { mutableStateOf("") }
                var isLoading by remember { mutableStateOf(false) }
                var currentJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
                val scope = rememberCoroutineScope()
                
                androidx.compose.runtime.LaunchedEffect(expanded) {
                    updateWindowFlags(focusable = expanded)
                }

                if (expanded) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f))
                            .pointerInput(Unit) {
                                detectTapGestures(onTap = { expanded = false })
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .padding(32.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.White)
                                .padding(16.dp),
                        ) {
                            Text("LiteContext AI", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = prompt,
                                onValueChange = { prompt = it },
                                label = { Text("Ask about your screen...") },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            androidx.compose.foundation.layout.Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val currentApiKey = com.example.litecontext.utils.ApiKeyManager.getApiKey(this@OverlayService)
                                        if (currentApiKey.isEmpty()) {
                                            aiResponse = "Please set your API Key in the main app settings first"
                                            return@Button
                                        }
                                        if (isLoading) return@Button
                                        isLoading = true
                                        aiResponse = "" // Clear previous response
                                        currentJob = scope.launch {
                                            try {
                                                val logs = withContext(Dispatchers.IO) {
                                                    database.contextDao().getRecentLogs().first()
                                                }
                                                val contextText = logs.take(5).joinToString("\n") {
                                                    "[App: ${it.packageName}]: ${it.textContent.take(200)}"
                                                }
                                                val model = getGenerativeModel()
                                                val response = model.generateContent(
                                                    "Context:\n$contextText\nQuestion:\n$prompt"
                                                )
                                                if (isActive) {
                                                    aiResponse = response.text ?: "No response."
                                                }
                                            } catch (e: kotlinx.coroutines.CancellationException) {
                                                aiResponse = "Request cancelled."
                                                return@launch // Don't throw, just return
                                            } catch (e: Exception) {
                                                if (isActive) {
                                                    aiResponse = "AI error: ${e.message}"
                                                }
                                            } finally {
                                                isLoading = false
                                                currentJob = null
                                            }
                                        }
                                    },
                                    enabled = !isLoading,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    if (isLoading) {
                                        androidx.compose.foundation.layout.Row(
                                            horizontalArrangement = Arrangement.Center,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(16.dp),
                                                strokeWidth = 2.dp,
                                                color = Color.White
                                            )
                                            Spacer(modifier = Modifier.padding(4.dp))
                                            Text("Thinking...")
                                        }
                                    } else {
                                        Text("Ask AI")
                                    }
                                }
                                
                                Button(
                                    onClick = {
                                        currentJob?.cancel(kotlinx.coroutines.CancellationException("User stopped"))
                                    },
                                    enabled = isLoading,
                                    modifier = Modifier.weight(1f),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.Red
                                    )
                                ) {
                                    Text("⏸ Stop")
                                }
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            
                            if (isLoading && aiResponse.isEmpty()) {
                                androidx.compose.foundation.layout.Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    CircularProgressIndicator()
                                }
                            } else if (aiResponse.isNotEmpty()) {
                                Text(
                                    text = aiResponse,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
                                        .padding(12.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Button(onClick = { expanded = false }) {
                                Text("Close")
                            }
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF7B5ED7))
                            .clickable { 
                                expanded = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("AI", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        )
        params.gravity = Gravity.TOP or Gravity.START
        params.x = 0
        params.y = 100

        windowManager.addView(overlayView, params)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::overlayView.isInitialized) {
            windowManager.removeView(overlayView)
        }
        store.clear()
    }
}
