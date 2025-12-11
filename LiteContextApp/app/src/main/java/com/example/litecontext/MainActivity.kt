package com.example.litecontext

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.litecontext.data.ContextDatabase
import com.example.litecontext.service.OverlayService
import com.example.litecontext.utils.ApiKeyManager
import kotlinx.coroutines.flow.map

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        var logsFlow: kotlinx.coroutines.flow.Flow<List<com.example.litecontext.data.ContextLog>>? = null
        try {
            val database = com.example.litecontext.data.ContextDatabase.getDatabase(this)
            logsFlow = database.contextDao().getRecentLogs()
        } catch (e: Exception) {
            android.widget.Toast.makeText(
                this,
                "数据库异常，建议卸载后重装或清理数据。",
                android.widget.Toast.LENGTH_LONG
            ).show()
        }
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    if (logsFlow != null) {
                        MainScreen(logsFlow = logsFlow)
                    } else {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("LiteContext Control Panel", style = MaterialTheme.typography.headlineMedium)
                            Spacer(modifier = Modifier.height(16.dp))
                            Text("数据库异常，建议卸载后重装或清理数据。", style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MainScreen(logsFlow: kotlinx.coroutines.flow.Flow<List<com.example.litecontext.data.ContextLog>>) {
    val context = LocalContext.current
    val logs by logsFlow.collectAsState(initial = emptyList())
    
    var apiKey by remember { mutableStateOf(ApiKeyManager.getApiKey(context)) }
    var showSuccess by remember { mutableStateOf(false) }

    Column(modifier = Modifier.padding(16.dp)) {
        Text("LiteContext Control Panel", style = MaterialTheme.typography.headlineMedium)
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text("API Key 设置", style = MaterialTheme.typography.titleMedium)
        Text("请输入您的 Gemini API Key (从 https://aistudio.google.com/ 获取)", 
            style = MaterialTheme.typography.bodySmall)
        
        Spacer(modifier = Modifier.height(8.dp))
        
        OutlinedTextField(
            value = apiKey,
            onValueChange = { apiKey = it; showSuccess = false },
            label = { Text("API Key") },
            modifier = Modifier.fillMaxWidth(),
            visualTransformation = PasswordVisualTransformation(),
            singleLine = true
        )
        
        Spacer(modifier = Modifier.height(8.dp))
        
        Button(
            onClick = {
                ApiKeyManager.saveApiKey(context, apiKey)
                showSuccess = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("保存 API Key")
        }
        
        if (showSuccess) {
            Text("✓ API Key 已保存", 
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary)
        }
        
        Spacer(modifier = Modifier.height(24.dp))

        Button(onClick = {
            if (!Settings.canDrawOverlays(context)) {
                val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                context.startActivity(intent)
            } else {
                context.startService(Intent(context, OverlayService::class.java))
            }
        }) {
            Text("Start Overlay / Grant Permission")
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(onClick = {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            context.startActivity(intent)
        }) {
            Text("Enable Accessibility Service")
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("Recent Context Logs:", style = MaterialTheme.typography.titleMedium)
        
        LazyColumn {
            items(logs) { log ->
                Text(
                    text = "[${log.packageName}] ${log.textContent.take(50)}...",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
            }
        }
    }
}
