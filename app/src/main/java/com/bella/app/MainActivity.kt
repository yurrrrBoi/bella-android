package com.bella.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel

private val Background = Color(0xFF07061A)
private val SurfaceColor = Color(0xFF12102E)
private val Accent = Color(0xFF9B8CFF)
private val TextColor = Color(0xFFECEBFF)
private val UserBubble = Color(0xFF2A2358)
private val BellaBubble = Color(0xFF181536)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Background,
                    surface = SurfaceColor,
                    primary = Accent,
                ),
            ) {
                Surface(color = Background, modifier = Modifier.fillMaxSize()) {
                    BellaScreen()
                }
            }
        }
    }
}

@Composable
fun BellaScreen(vm: BellaViewModel = viewModel()) {
    val context = LocalContext.current
    var input by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.startListening() else vm.note("I need microphone permission to listen.")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            BellaOrb(active = vm.listening)
            Column(modifier = Modifier.weight(1f)) {
                Text("Bella", color = TextColor, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (vm.listening) "Listening..." else "Ready for a command",
                    color = Accent,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(vm.messages) { message -> MessageBubble(message) }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text(
                        "Say something to Bella",
                        color = TextColor.copy(alpha = 0.5f),
                    )
                },
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = TextColor),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (input.isNotBlank()) {
                        vm.send(input)
                        input = ""
                    }
                }),
            )
            Button(
                onClick = {
                    when {
                        vm.listening -> vm.stopListening()
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED -> vm.startListening()
                        else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (vm.listening) Accent else UserBubble,
                ),
                shape = CircleShape,
            ) {
                Text(if (vm.listening) "Stop" else "Mic", color = TextColor)
            }
            Button(
                onClick = {
                    if (input.isNotBlank()) {
                        vm.send(input)
                        input = ""
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = Accent),
                shape = CircleShape,
            ) {
                Text("Send", color = Background)
            }
        }
    }
}

@Composable
private fun BellaOrb(active: Boolean) {
    val colors = if (active) {
        listOf(Color(0xFFB9AEFF), Color(0xFF6C5CE7), Background)
    } else {
        listOf(Color(0xFF7F72D9), Color(0xFF3B2A8C), Background)
    }
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .background(Brush.radialGradient(colors)),
    )
}

@Composable
private fun MessageBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Text(
            text = message.text,
            color = TextColor,
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(if (message.fromUser) UserBubble else BellaBubble)
                .padding(horizontal = 14.dp, vertical = 10.dp),
        )
    }
}
