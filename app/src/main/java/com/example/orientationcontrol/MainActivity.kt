package com.example.orientationcontrol

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(colorScheme = if (isSystemInDarkTheme()) darkColorScheme() else lightColorScheme()) {
                MainScreen()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainScreen() {
    val context = LocalContext.current
    val prefs = remember { Prefs(context) }

    var version by remember { mutableIntStateOf(0) }
    DisposableEffect(prefs) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> version++ }
        prefs.sp.registerOnSharedPreferenceChangeListener(listener)
        onDispose { prefs.sp.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    var canOverlay by remember { mutableStateOf(Controller.canOverlay(context)) }
    var canNotify by remember { mutableStateOf(hasNotificationPermission(context)) }
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { canNotify = it }

    LifecycleResumeEffect(Unit) {
        canOverlay = Controller.canOverlay(context)
        canNotify = hasNotificationPermission(context)
        // Coming back from the permission screen: start the panel right away.
        if (canOverlay && prefs.serviceEnabled) OrientationService.start(context)
        onPauseOrDispose { }
    }
    LaunchedEffect(Unit) {
        if (!canNotify && Build.VERSION.SDK_INT >= 33) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val mode = remember(version) { prefs.mode }
    val running = remember(version) { prefs.serviceEnabled }
    val buttons = remember(version) { prefs.buttons }
    val boot = remember(version) { prefs.startOnBoot }

    fun select(m: OrientationMode) {
        prefs.serviceEnabled = true
        if (!Controller.apply(context, m)) context.startActivity(Controller.overlaySettingsIntent(context))
    }

    Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.app_name)) }) }) { padding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            if (!canOverlay) PermissionCard(
                title = stringResource(R.string.perm_overlay_title),
                desc = stringResource(R.string.perm_overlay_desc),
                button = stringResource(R.string.perm_overlay),
            ) { context.startActivity(Controller.overlaySettingsIntent(context)) }

            if (!canNotify && Build.VERSION.SDK_INT >= 33) PermissionCard(
                title = stringResource(R.string.perm_notification_title),
                desc = stringResource(R.string.perm_notification_desc),
                button = stringResource(R.string.perm_notification),
            ) { notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) }

            Text(
                if (running) stringResource(R.string.status_on, stringResource(mode.label))
                else stringResource(R.string.status_off),
                style = MaterialTheme.typography.titleMedium,
            )

            OrientationMode.entries.chunked(2).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    row.forEach { m ->
                        ModeCard(m, selected = running && m == mode, modifier = Modifier.weight(1f)) { select(m) }
                    }
                }
            }

            if (running) OutlinedButton(
                onClick = { OrientationService.stop(context) },
                modifier = Modifier.fillMaxWidth()
            ) { Text(stringResource(R.string.stop)) }

            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.boot_title), Modifier.weight(1f))
                Switch(checked = boot, onCheckedChange = { prefs.startOnBoot = it })
            }

            Text(
                stringResource(R.string.section_buttons),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            OrientationMode.entries.forEach { m ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable {
                        val next = if (m in buttons) buttons - m else buttons + m
                        if (next.isNotEmpty()) {
                            prefs.buttons = next
                            if (prefs.serviceEnabled && canOverlay) OrientationService.start(context)
                        }
                    }
                ) {
                    Checkbox(checked = m in buttons, onCheckedChange = null, modifier = Modifier.padding(12.dp))
                    Icon(painterResource(m.icon), contentDescription = null)
                    Spacer(Modifier.width(12.dp))
                    Text(stringResource(m.label))
                }
            }
            Text(stringResource(R.string.tip_tile), style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun PermissionCard(title: String, desc: String, button: String, onClick: () -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
        Column(Modifier.padding(16.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(desc, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = onClick) { Text(button) }
        }
    }
}

@Composable
private fun ModeCard(mode: OrientationMode, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = if (selected) CardDefaults.cardColors(
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
    ) else CardDefaults.cardColors()
    Card(onClick = onClick, colors = colors, modifier = modifier.height(96.dp)) {
        Column(
            Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(painterResource(mode.icon), contentDescription = null, modifier = Modifier.size(32.dp))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(mode.label), textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

private fun hasNotificationPermission(context: Context) =
    Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
        context, Manifest.permission.POST_NOTIFICATIONS
    ) == PackageManager.PERMISSION_GRANTED
