package ai.antigem.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ai.antigem.data.agent.parallaxaire.ParallaxAiReEndpoint
import ai.antigem.data.agent.parallaxaire.ParallaxAiRePreferences
import ai.antigem.ui.components.OpenCodeAccent
import ai.antigem.ui.components.bouncyVerticalScroll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

/** ParallaxAGM connection settings: base URL, API key, and model for the OpenAI-compatible endpoint. */
@Composable
fun ParallaxAiReSettingsScreen(
    cardBg: androidx.compose.ui.graphics.Color,
    cardBorder: androidx.compose.foundation.BorderStroke
) {
    val context = LocalContext.current
    val prefs = remember { ParallaxAiRePreferences(context) }
    val scope = rememberCoroutineScope()
    val base by prefs.baseUrl.collectAsState()
    val key by prefs.apiKey.collectAsState()
    val model by prefs.model.collectAsState()

    var baseInput by remember(base) { mutableStateOf(base) }
    var keyInput by remember(key) { mutableStateOf(key) }
    var modelInput by remember(model) { mutableStateOf(model) }
    var showKey by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }
    var fetching by remember { mutableStateOf(false) }
    var fetchStatus by remember { mutableStateOf<String?>(null) }
    var fetchedModels by remember { mutableStateOf<List<String>>(emptyList()) }

    val http = remember {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }

    Column(
        Modifier.fillMaxSize().bouncyVerticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("ParallaxAGM", style = MaterialTheme.typography.titleLarge, color = OpenCodeAccent)
        Text(
            "OpenAI-compatible server se connect karo. Base URL manually daalo, model select/fetch karo, phir Save karo.",
            style = MaterialTheme.typography.bodyMedium
        )

        Column(
            Modifier
                .fillMaxWidth()
                .background(cardBg, RoundedCornerShape(12.dp))
                .border(cardBorder, RoundedCornerShape(12.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = baseInput,
                onValueChange = { baseInput = it; saved = false },
                label = { Text("Base URL") },
                placeholder = { Text("http://192.168.29.194:8080/") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri, imeAction = ImeAction.Next)
            )
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it; saved = false },
                label = { Text("API key (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (showKey) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Next),
                trailingIcon = {
                    Text(
                        if (showKey) "Hide" else "Show",
                        Modifier.clickable { showKey = !showKey }.padding(horizontal = 8.dp, vertical = 4.dp),
                        color = OpenCodeAccent
                    )
                }
            )
            OutlinedTextField(
                value = modelInput,
                onValueChange = { modelInput = it; saved = false },
                label = { Text("Model") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done)
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = {
                        fetching = true
                        fetchStatus = null
                        scope.launch {
                            val result = withContext(Dispatchers.IO) {
                                ParallaxAiReEndpoint.discover(baseInput, keyInput, http)
                            }
                            fetching = false
                            result.onSuccess { info ->
                                val ids = info.models.map { it.id }
                                fetchedModels = ids
                                fetchStatus = "Detected ${info.detail}; ${ids.size} model(s)"
                                if (ids.isNotEmpty() && (modelInput.isBlank() || ids.none { it == modelInput.trim() })) {
                                    modelInput = ids.first()
                                    saved = false
                                }
                            }.onFailure { e ->
                                fetchStatus = e.message ?: "Model fetch failed"
                            }
                        }
                    },
                    enabled = !fetching && baseInput.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) { Text(if (fetching) "Fetching..." else "Fetch models") }

                Button(
                    onClick = {
                        prefs.setConnection(baseInput, keyInput, modelInput)
                        saved = true
                        fetchStatus = "Saved. New chats/requests will use this endpoint and model."
                    },
                    modifier = Modifier.weight(1f)
                ) { Text(if (saved) "Saved" else "Save settings") }
            }

            if (fetchStatus != null) {
                Text(fetchStatus!!, style = MaterialTheme.typography.bodySmall, color = OpenCodeAccent)
            }

            if (fetchedModels.isNotEmpty()) {
                Text("Available models:", style = MaterialTheme.typography.bodySmall)
                fetchedModels.take(20).forEach { id ->
                    Text(
                        id,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                modelInput = id
                                saved = false
                            }
                            .padding(vertical = 4.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (modelInput.trim() == id) OpenCodeAccent else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Text(
                "Current saved: ${base.ifBlank { "(empty)" }} | model: ${model.ifBlank { "(empty)" }}",
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "Default: http://192.168.29.194:8080/ with model qwen-defiant-q4. " +
                    "Fetch models auto-detects Ollama-style /api/chat or OpenAI-compatible servers. " +
                    "Server same network par reachable hona chahiye.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
