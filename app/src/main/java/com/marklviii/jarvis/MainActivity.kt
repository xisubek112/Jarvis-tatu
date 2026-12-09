package com.marklviii.jarvis

import android.Manifest
import android.content.Context
import android.net.Uri
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private val bg = Color(0xFF030B16)
private val cyan = Color(0xFF35DDF5)
private val blue = Color(0xFF168BFF)
private val muted = Color(0xFF7FA8BA)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { JarvisApp() }
    }
}

data class ChatLine(val fromUser: Boolean, val text: String)

@Composable
fun JarvisApp() {
    val context = androidx.compose.ui.platform.LocalContext.current
    var apiKey by remember { mutableStateOf(SecureSettings.load(context, "gemini_api_key")) }
    var model by remember { mutableStateOf(SecureSettings.load(context, "gemini_model").ifBlank { "gemini-2.5-flash" }) }
    var backendUrl by remember { mutableStateOf(SecureSettings.load(context, "backend_url")) }
    var agentToken by remember { mutableStateOf(SecureSettings.load(context, "agent_token")) }
    var syncStatus by remember { mutableStateOf("OBSIDIAN NOT SYNCED") }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var showApiKey by remember { mutableStateOf(false) }
    var settingsStatus by remember { mutableStateOf("SETTINGS LOADED") }
    val messages = remember { mutableStateListOf(ChatLine(false, "Good day. MARK LVIII systems are online. How may I assist you?")) }
    val scope = rememberCoroutineScope()

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) input = spoken
        listening = false
    }
    val obsidianFolderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            syncStatus = "SYNCING OBSIDIAN..."
            scope.launch {
                syncStatus = withContext(Dispatchers.IO) { AgentBackend.uploadObsidian(context, backendUrl, agentToken, uri) }
            }
        }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to MARK LVIII")
            }
            listening = true
            speechLauncher.launch(intent)
        }
    }

    MaterialTheme(colorScheme = darkColorScheme(
        background = bg, surface = Color(0xFF091827), primary = cyan,
        onBackground = Color(0xFFE5FAFF), onSurface = Color(0xFFE5FAFF)
    )) {
        Column(Modifier.fillMaxSize().background(bg).padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("MARK LVIII", color = cyan, fontSize = 23.sp, fontWeight = FontWeight.Black, letterSpacing = 3.sp)
                    Text("PERSONAL AI SYSTEM  •  MOBILE", color = muted, fontSize = 9.sp, letterSpacing = 2.sp)
                }
                Text("● ONLINE", color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Box(Modifier.fillMaxWidth().weight(0.40f), contentAlignment = Alignment.Center) {
                ArcReactor(listening)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                HudMetric("AI CORE", if (busy) "PROCESSING" else "STANDBY")
                HudMetric("VOICE", if (listening) "LISTENING" else "READY")
                HudMetric("LINK", "GEMINI API")
            }
            Spacer(Modifier.height(12.dp))
            Text("COMMUNICATION CHANNEL", color = cyan, fontSize = 10.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
            LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(messages) { line ->
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (line.fromUser) Alignment.End else Alignment.Start) {
                        Text(if (line.fromUser) "YOU" else "MARK LVIII", color = muted, fontSize = 9.sp, letterSpacing = 1.sp)
                        Text(line.text, color = Color(0xFFE2F7FF), fontSize = 14.sp,
                            modifier = Modifier.clip(RoundedCornerShape(12.dp))
                                .background(if (line.fromUser) Color(0xFF10344A) else Color(0xFF0A1D2B))
                                .padding(12.dp))
                    }
                }
            }
            OutlinedTextField(
                value = apiKey,
                onValueChange = { apiKey = it; settingsStatus = "UNSAVED CHANGES" },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Gemini API key") },
                singleLine = true,
                visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    TextButton(onClick = { showApiKey = !showApiKey }) {
                        Text(if (showApiKey) "HIDE" else "SHOW", color = cyan)
                    }
                }
            )
            OutlinedTextField(
                value = model,
                onValueChange = { model = it; settingsStatus = "UNSAVED CHANGES" },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("Gemini model") },
                singleLine = true
            )
            OutlinedTextField(
                value = backendUrl,
                onValueChange = { backendUrl = it; settingsStatus = "UNSAVED CHANGES" },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("TUIT Agent Backend URL") },
                singleLine = true,
                placeholder = { Text("https://your-service.onrender.com") }
            )
            OutlinedTextField(
                value = agentToken,
                onValueChange = { agentToken = it; settingsStatus = "UNSAVED CHANGES" },
                modifier = Modifier.fillMaxWidth(),
                label = { Text("TUIT Agent access token") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(settingsStatus, color = muted, fontSize = 9.sp)
                Button(
                    onClick = {
                        val saved = SecureSettings.save(context, apiKey.trim(), model.trim(), backendUrl.trim(), agentToken.trim())
                        settingsStatus = if (saved) "SETTINGS SAVED SECURELY" else "SAVE FAILED — CHECK DEVICE"
                    },
                    enabled = apiKey.isNotBlank() && model.isNotBlank()
                ) {
                    Text("💾 SAVE SETTINGS")
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { obsidianFolderPicker.launch(null) },
                    enabled = backendUrl.isNotBlank() && agentToken.isNotBlank()
                ) { Text("SYNC OBSIDIAN") }
                Text(syncStatus, color = muted, fontSize = 9.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                BasicTextField(value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f)
                    .clip(RoundedCornerShape(14.dp)).background(Color(0xFF0B1D2A)).padding(14.dp),
                    textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                    decorationBox = { inner -> if (input.isEmpty()) Text("Ask MARK LVIII...", color = muted); inner() })
                Spacer(Modifier.width(6.dp))
                Button(onClick = {
                    if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                        }; listening = true; speechLauncher.launch(intent)
                    } else permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }, contentPadding = PaddingValues(12.dp)) { Text("🎙") }
                Spacer(Modifier.width(4.dp))
                Button(enabled = !busy && input.isNotBlank(), onClick = {
                    val prompt = input.trim(); input = ""; messages.add(ChatLine(true, prompt)); busy = true
                    scope.launch {
                        val answer = withContext(Dispatchers.IO) {
                            if (backendUrl.isNotBlank() && agentToken.isNotBlank()) AgentBackend.ask(backendUrl, agentToken, prompt)
                            else GeminiClient.ask(apiKey, model, prompt)
                        }
                        messages.add(ChatLine(false, answer)); busy = false
                    }
                }, contentPadding = PaddingValues(12.dp)) { Text("SEND") }
            }
            Text("API key and model are encrypted with Android Keystore-backed storage on this device.", color = muted, fontSize = 9.sp, modifier = Modifier.padding(top = 6.dp))
        }
    }
}

private object SecureSettings {
    private const val PREFS = "mark_lviii_secure_settings"

    private fun preferences(context: Context) = EncryptedSharedPreferences.create(
        context,
        PREFS,
        MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
    )

    fun load(context: Context, key: String): String =
        runCatching { preferences(context).getString(key, "").orEmpty() }.getOrDefault("")

    fun save(context: Context, apiKey: String, model: String, backendUrl: String, agentToken: String): Boolean =
        runCatching {
            preferences(context).edit()
                .putString("gemini_api_key", apiKey)
                .putString("gemini_model", model)
                .putString("backend_url", backendUrl)
                .putString("agent_token", agentToken)
                .commit()
        }.getOrDefault(false)
}

private object AgentBackend {
    private val client = OkHttpClient()
    fun ask(baseUrl: String, token: String, prompt: String): String {
        return try {
            val json = JSONObject().put("message", prompt).put("history", JSONArray()).toString()
            val request = Request.Builder()
                .url(baseUrl.trimEnd('/') + "/api/v1/agent/chat")
                .header("Authorization", "Bearer " + token)
                .post(json.toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) "TUIT Agent error " + response.code + ": " + raw.take(350)
                else JSONObject(raw).optString("reply", "Agent javobi bo'sh.")
            }
        } catch (e: Exception) {
            "Backend connection error: " + (e.localizedMessage ?: "unknown")
        }
    }

    fun uploadObsidian(context: Context, baseUrl: String, token: String, treeUri: Uri): String {
        if (baseUrl.isBlank() || token.isBlank()) return "BACKEND URL/TOKEN REQUIRED"
        return try {
            val root = DocumentFile.fromTreeUri(context, treeUri) ?: return "VAULT FOLDER NOT ACCESSIBLE"
            val builder = MultipartBody.Builder().setType(MultipartBody.FORM)
            var count = 0
            fun walk(folder: DocumentFile) {
                folder.listFiles().forEach { item ->
                    if (item.isDirectory && item.name != ".obsidian") {
                        walk(item)
                    } else if (item.isFile && item.name?.endsWith(".md", ignoreCase = true) == true && count < 50) {
                        val bytes = context.contentResolver.openInputStream(item.uri)?.use { it.readBytes() }
                        if (bytes != null && bytes.size <= 1_000_000) {
                            builder.addFormDataPart(
                                "files",
                                item.name ?: "obsidian-note.md",
                                bytes.toRequestBody("text/markdown".toMediaType())
                            )
                            count++
                        }
                    }
                }
            }
            walk(root)
            if (count == 0) return "NO MARKDOWN NOTES FOUND"
            val request = Request.Builder()
                .url(baseUrl.trimEnd('/') + "/api/v1/knowledge/upload")
                .header("Authorization", "Bearer " + token)
                .post(builder.build())
                .build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) "OBSIDIAN SYNC ERROR " + response.code
                else "SYNCED " + JSONObject(raw).optInt("uploaded") + " NOTES"
            }
        } catch (e: Exception) {
            "OBSIDIAN SYNC FAILED: " + (e.localizedMessage ?: "unknown")
        }
    }
}

@Composable
fun HudMetric(label: String, value: String) {
    Column(Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFF091B29)).padding(horizontal = 10.dp, vertical = 8.dp)) {
        Text(label, color = muted, fontSize = 8.sp, letterSpacing = 1.sp)
        Text(value, color = cyan, fontSize = 10.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ArcReactor(listening: Boolean) {
    val infinite = rememberInfiniteTransition(label = "reactor")
    val rotation by infinite.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "rotation")
    val pulse by infinite.animateFloat(0.82f, 1.08f, infiniteRepeatable(tween(1400), RepeatMode.Reverse), label = "pulse")
    Canvas(Modifier.size(220.dp)) {
        val c = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension * 0.38f
        drawCircle(Brush.radialGradient(listOf(cyan.copy(alpha = 0.24f), Color.Transparent), c, radius * 1.6f), radius * 1.6f)
        for (i in 0..2) drawCircle(cyan.copy(alpha = 0.25f + i * 0.12f), radius * (1.0f - i * 0.17f), style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
        rotate(rotation, c) {
            for (i in 0 until 12) {
                rotate(i * 30f, c) {
                    drawLine(cyan, Offset(c.x, c.y - radius * 1.15f), Offset(c.x, c.y - radius * 0.88f), 3.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
        drawCircle(Brush.radialGradient(listOf(Color.White, cyan, blue.copy(alpha = 0.25f)), c, radius * 0.58f * pulse), radius * 0.48f * pulse)
        drawCircle(cyan.copy(alpha = if (listening) 0.95f else 0.5f), radius * 0.64f, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
    }
}

object GeminiClient {
    private val client = OkHttpClient()
    fun ask(key: String, model: String, prompt: String): String {
        if (key.isBlank()) return "Please enter your Gemini API key to activate the AI connection."
        return try {
            val body = JSONObject().put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(JSONObject().put("text",
                    "You are MARK LVIII, a helpful personal AI assistant. Reply naturally in the user's language.\n\n$prompt")))
            )).toString()
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/${model.trim()}:generateContent")
                .addHeader("x-goog-api-key", key.trim())
                .post(body.toRequestBody("application/json".toMediaType())).build()
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) "Gemini API error ${response.code}: ${raw.take(500)}"
                else JSONObject(raw).optJSONArray("candidates")?.optJSONObject(0)
                    ?.optJSONObject("content")?.optJSONArray("parts")?.optJSONObject(0)?.optString("text")
                    ?: "I received an empty response."
            }
        } catch (e: Exception) { "Connection error: ${e.localizedMessage ?: "unknown error"}" }
    }
}
