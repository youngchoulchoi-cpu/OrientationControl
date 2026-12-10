package com.example.orientationcontrol

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val dark = isSystemInDarkTheme()
            MaterialTheme(colorScheme = if (dark) darkColorScheme() else lightColorScheme()) {
                SettingsScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    // Re-read prefs whenever the notification/tile changes them.
    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }
        prefs.sp.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var canOverlay by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var canNotify by remember { mutableStateOf(hasNotificationPermission(context)) }
    LifecycleResumeEffect(Unit) {
        canOverlay = Settings.canDrawOverlays(context)
        canNotify = hasNotificationPermission(context)
        onPauseOrDispose { }
    }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { canNotify = it }

    val mode = remember(version) { prefs.mode }
    val enabled = remember(version) { prefs.serviceEnabled }
    val buttons = remember(version) { prefs.buttons }
    val boot = remember(version) { prefs.startOnBoot }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(padding).fillMaxSize()
        ) {
            if (!canOverlay || !canNotify) item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.titleMedium)
                        if (!canOverlay) Button(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                )
                            )
                        }) { Text(stringResource(R.string.perm_overlay)) }
                        if (!canNotify && Build.VERSION.SDK_INT >= 33) Button(onClick = {
                            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }) { Text(stringResource(R.string.perm_notification)) }
                    }
                }
            }

            item {
                SwitchRow(
                    title = stringResource(R.string.service_title),
                    subtitle = stringResource(R.string.service_desc),
                    checked = enabled,
                    enabled = canOverlay,
                ) { on ->
                    if (on) OrientationService.start(context) else OrientationService.stop(context)
                    prefs.serviceEnabled = on
                }
            }
            item {
                SwitchRow(
                    title = stringResource(R.string.boot_title),
                    subtitle = null,
                    checked = boot,
                ) { prefs.startOnBoot = it }
            }

            item { SectionTitle(stringResource(R.string.section_mode)) }
            items(OrientationMode.entries) { m ->
                ModeRow(m, selected = m == mode, enabled = canOverlay) {
                    prefs.mode = m
                    if (prefs.serviceEnabled) OrientationService.setMode(context, m)
                }
            }

            item { SectionTitle(stringResource(R.string.section_buttons)) }
            items(OrientationMode.entries) { m ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        val next = if (m in buttons) buttons - m else buttons + m
                        if (next.isNotEmpty()) {
                            prefs.buttons = next
                            if (prefs.serviceEnabled) OrientationService.start(context)
                        }
                    }
                ) {
                    Checkbox(checked = m in buttons, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Icon(painterResource(m.icon), contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(m.label))
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) = Text(
    text, style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(top = 12.dp)
)

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    enabled: Boolean = true,
    onChange: (Boolean) -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        Switch(checked = checked, onCheckedChange = onChange, enabled = enabled)
    }
}

@Composable
private fun ModeRow(mode: OrientationMode, selected: Boolean, enabled: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick)
    ) {
        RadioButton(selected = selected, onClick = null, enabled = enabled, modifier = Modifier.padding(12.dp))
        Icon(painterResource(mode.icon), contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(mode.label))
    }
}

private fun hasNotificationPermission(context: android.content.Context) =
    Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
