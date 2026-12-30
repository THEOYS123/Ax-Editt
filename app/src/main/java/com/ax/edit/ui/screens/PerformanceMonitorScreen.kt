package com.ax.edit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxSectionHeader
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily
import com.ax.edit.ui.theme.LocalAxColors

@Composable
fun PerformanceMonitorScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
) {
    val border = LocalAxColors.current.border
    val settings by vm.settings.collectAsState()
    val snap by vm.performanceSnapshot.collectAsState()

    LaunchedEffect(Unit) {
        vm.refreshPerformanceTelemetry()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("performance_monitor_screen"),
    ) {
        AxTopBar(
            title = "Performance Monitor",
            subtitle = "Auto High Performance • ${snap.modeState.labelId}",
            onBack = onBack,
            actions = {
                IconButton(onClick = { vm.refreshPerformanceTelemetry() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh metrics")
                }
            },
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Auto High Performance Toggle
            AxPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto High Performance", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Otomatis mengaktifkan mode hemat memori, throttling background, dan virtualisasi file besar saat dibutuhkan.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = settings.autoHighPerformanceEnabled,
                            onCheckedChange = { c ->
                                vm.updateSettings { it.copy(autoHighPerformanceEnabled = c) }
                                vm.refreshPerformanceTelemetry()
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary,
                            ),
                            modifier = Modifier.testTag("perf_auto_toggle"),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        AxBadge(
                            text = if (settings.autoHighPerformanceEnabled) "PERF: ON" else "PERF: OFF",
                            inverted = settings.autoHighPerformanceEnabled,
                        )
                        AxBadge(
                            text = if (snap.largeFileModeActive) "LARGE FILE: ACTIVE" else "LARGE FILE: INACTIVE",
                            inverted = snap.largeFileModeActive,
                        )
                    }
                }
            }

            // Memory Status
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("Memory Status")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        PerfRow("App Heap Terpakai", "${snap.heapUsedMb} MB / ${snap.heapMaxMb} MB (${snap.heapPercent}%)")
                        LinearProgressIndicator(
                            progress = { (snap.heapPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = MaterialTheme.colorScheme.onBackground,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        )
                        if (snap.systemAvailRamMb > 0) {
                            PerfRow("RAM Sistem Tersedia", "${snap.systemAvailRamMb} MB")
                        }
                        PerfRow("Status Memori", if (snap.isLowMemory) "Rendah (Penghematan aktif)" else "Aman")
                        PerfRow("Batas Highlight Karakter", "${snap.highlightCharBudget / 1000}K char")
                    }
                }
            }

            // Runtime Telemetry
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("Runtime & Rendering")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PerfRow("Mode Adaptif", snap.modeState.labelId)
                        HorizontalDivider(color = border)
                        PerfRow("Status Termal", snap.thermalStatusLabel)
                        HorizontalDivider(color = border)
                        PerfRow("Background Task Aktif", snap.activeBackgroundTasks.toString())
                        HorizontalDivider(color = border)
                        PerfRow("Tab Terbuka", snap.openTabCount.toString())
                        HorizontalDivider(color = border)
                        PerfRow("Editor Rendering", snap.renderingStatus)
                    }
                }
            }

            // Honest Disclosure & Maintenance
            AxPanel(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Catatan: Auto High Performance mengoptimalkan penggunaan memori JVM, caching, dan tugas latar belakang milik Ax-Edit. Aplikasi tidak mengubah frekuensi CPU atau GPU perangkat.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedButton(
                        onClick = {
                            vm.clearCache()
                            vm.refreshPerformanceTelemetry()
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        border = BorderStroke(1.dp, border),
                    ) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = null)
                        Text("  Bersihkan Cache Sementara")
                    }
                }
            }
        }
    }
}

@Composable
private fun PerfRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, fontFamily = JetBrainsMonoFontFamily)
    }
}
