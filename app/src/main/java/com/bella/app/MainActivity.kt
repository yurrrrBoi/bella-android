package com.bella.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.bella.app.orb.OrbView
import com.bella.app.update.AppVersion
import com.bella.app.update.UpdateChecker
import com.bella.app.update.UpdateInfo
import com.bella.app.update.UpdateInstaller
import kotlinx.coroutines.launch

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

    override fun onStart() {
        super.onStart()
        notifyService(BellaService.ACTION_PAUSE)
    }

    override fun onStop() {
        super.onStop()
        notifyService(BellaService.ACTION_RESUME)
    }

    private fun notifyService(action: String) {
        if (!BellaService.isRunning) return
        startService(Intent(this, BellaService::class.java).setAction(action))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BellaScreen(vm: BellaViewModel = viewModel()) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var input by remember { mutableStateOf("") }
    var serviceRunning by remember { mutableStateOf(false) }

    val currentVersion = remember { AppVersion.name(context) }
    var update by remember { mutableStateOf<UpdateInfo?>(null) }
    var checking by remember { mutableStateOf(false) }
    var downloading by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        update = UpdateChecker.check(currentVersion)
    }

    val checkForUpdates: () -> Unit = {
        if (!checking) {
            checking = true
            scope.launch {
                update = UpdateChecker.check(currentVersion)
                checking = false
                if (update == null) status = "Bella is up to date ($currentVersion)."
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) vm.startListening() else vm.note("I need microphone permission to listen.")
    }

    val startService: () -> Unit = {
        ContextCompat.startForegroundService(context, Intent(context, BellaService::class.java))
        serviceRunning = true
    }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { startService() }
    val recordLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (!granted) {
            vm.note("I need microphone permission to listen in the background.")
        } else if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            startService()
        }
    }

    val startBackground: () -> Unit = {
        when {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) != PackageManager.PERMISSION_GRANTED ->
                recordLauncher.launch(Manifest.permission.RECORD_AUDIO)

            Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) != PackageManager.PERMISSION_GRANTED ->
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)

            else -> startService()
        }
    }

    val micAction: () -> Unit = {
        when {
            vm.listening -> vm.stopListening()
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED -> vm.startListening()

            else -> permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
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
            AndroidView(
                factory = { ctx -> OrbView(ctx, interactive = false) },
                update = { it.setListening(vm.listening) },
                modifier = Modifier.size(56.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text("Bella", color = TextColor, style = MaterialTheme.typography.titleLarge)
                Text(
                    if (vm.listening) "Listening..." else "Ready for a command",
                    color = Accent,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ControlChip(if (serviceRunning) "Restart" else "Background", startBackground)
            ControlChip("Stop") {
                context.stopService(Intent(context, BellaService::class.java))
                serviceRunning = false
            }
            ControlChip("Orb") {
                if (Settings.canDrawOverlays(context)) {
                    vm.note("Floating orb permission is already granted.")
                } else {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                }
            }
            ControlChip("Chat access") {
                context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
            ControlChip("Bubble access") {
                context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            ControlChip(if (checking) "Checking..." else "Updates", checkForUpdates)
        }

        status?.let {
            Text(it, color = Accent, style = MaterialTheme.typography.bodySmall)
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
            IconButton(
                onClick = micAction,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(if (vm.listening) Accent else UserBubble),
            ) {
                Icon(
                    painter = painterResource(
                        if (vm.listening) R.drawable.ic_stop else R.drawable.ic_mic,
                    ),
                    contentDescription = if (vm.listening) "Stop listening" else "Talk to Bella",
                    tint = TextColor,
                )
            }
            IconButton(
                onClick = {
                    if (input.isNotBlank()) {
                        vm.send(input)
                        input = ""
                    }
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Accent),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_send),
                    contentDescription = "Send",
                    tint = Background,
                )
            }
        }
    }

    update?.let { info ->
        AlertDialog(
            onDismissRequest = { if (!downloading) update = null },
            title = { Text("Update available") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Bella ${info.version} is available. You have $currentVersion.")
                    if (info.notes.isNotBlank()) {
                        Text(
                            info.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextColor.copy(alpha = 0.7f),
                        )
                    }
                    if (downloading) Text("Downloading the update...")
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (!downloading) {
                            if (!UpdateInstaller.canInstall(context)) {
                                UpdateInstaller.openInstallSettings(context)
                            } else {
                                downloading = true
                                scope.launch {
                                    val file = UpdateInstaller.download(context, info)
                                    downloading = false
                                    if (file != null) {
                                        update = null
                                        UpdateInstaller.install(context, file)
                                    } else {
                                        status = "Couldn't download the update."
                                        UpdateInstaller.openPage(context, info.pageUrl)
                                    }
                                }
                            }
                        }
                    },
                ) {
                    Text(if (downloading) "Downloading..." else "Download & install")
                }
            },
            dismissButton = {
                TextButton(onClick = { update = null }) { Text("Later") }
            },
        )
    }
}

@Composable
private fun ControlChip(label: String, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier.height(36.dp),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = SurfaceColor,
            contentColor = TextColor,
        ),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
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
