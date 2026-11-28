package ai.antigem.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import ai.antigem.data.agent.parallaxaire.ParallaxAiRePreferences
import ai.antigem.ui.components.OpenCodeAccent
import ai.antigem.ui.components.bouncyVerticalScroll

/** Parallax AI RE connection settings: base URL, API key, and model for the OpenAI-compatible endpoint. */
@Composable
fun ParallaxAiReSettingsScreen(
    cardBg: androidx.compose.ui.graphics.Color,
    cardBorder: androidx.compose.foundation.BorderStroke
) {
    val context = LocalContext.current
    val prefs = remember { ParallaxAiRePreferences(context) }
    val base by prefs.baseUrl.collectAsState()
    val key by prefs.apiKey.collectAsState()
    val model by prefs.model.collectAsState()

    var baseInput by remember(base) { mutableStateOf(base) }
    var keyInput by remember(key) { mutableStateOf(key) }
    var modelInput by remember(model) { mutableStateOf(model) }
    var showKey by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    Column(
        Modifier.fillMaxSize().bouncyVerticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Parallax AI RE", style = MaterialTheme.typography.titleLarge, color = OpenCodeAccent)
        Text(
            "Connect to an OpenAI-compatible server (for example llama-server on your LAN). " +
                "Enter the base URL manually, including /v1 if your server expects it.",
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
                placeholder = { Text("http://192.168.29.194:8080/v1") },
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
            Button(
                onClick = {
                    prefs.setConnection(baseInput, keyInput, modelInput)
                    saved = true
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (saved) "Saved" else "Save settings")
            }
            Text(
                "Example: http://192.168.29.194:8080/v1 . " +
                    "Use your phone/LAN server address and port. Leave API key empty if your server does not require it.",
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
