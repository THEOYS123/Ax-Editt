package com.ax.edit.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Gavel
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxLogo
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxSectionHeader
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily
import com.ax.edit.ui.theme.LocalAxColors
import com.example.BuildConfig
import com.example.R

@Composable
fun AboutScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val border = LocalAxColors.current.border
    val onBg = MaterialTheme.colorScheme.onBackground

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("about_screen"),
    ) {
        AxTopBar(
            title = "About Ax-Edit",
            subtitle = "Ultimate Edition • v${BuildConfig.VERSION_NAME}",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header Branding Card
            AxPanel(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, border, RoundedCornerShape(14.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AxLogo(width = 48.dp, height = 26.dp)
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Ax-Edit", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Advanced Android Code Editor untuk menulis, mengelola project, dan preview web lokal langsung dari smartphone.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // A. Application Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("A. Application Information")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AboutInfoRow("Nama Aplikasi", "Ax-Edit (Ultimate Edition)")
                        AboutInfoRow("Versi", BuildConfig.VERSION_NAME)
                        AboutInfoRow("Build Number", BuildConfig.VERSION_CODE.toString())
                        AboutInfoRow("Package Name", context.packageName)
                        AboutInfoRow("Application ID", BuildConfig.APPLICATION_ID)
                        AboutInfoRow("Platform", "Android Native (minSdk 24, targetSdk 37)")
                        AboutInfoRow("Edisi Pembaruan", "Ultimate Edition — Des 2026")
                    }
                }
            }

            // B. Developer Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("B. Developer Information")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AboutInfoRow("Developer / Owner", "THEOYS123")
                        AboutInfoRow("GitHub", "https://github.com/THEOYS123")
                        AboutInfoRow("Telegram", "https://t.me/flood12333")
                        HorizontalDivider(color = border)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { vm.openExternalUrl("https://github.com/THEOYS123") },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("about_github_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_github),
                                    contentDescription = stringResource(id = R.string.cd_github_icon),
                                    colorFilter = ColorFilter.tint(MaterialTheme.colorScheme.onPrimary),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("  GitHub")
                            }
                            Button(
                                onClick = { vm.openExternalUrl("https://t.me/flood12333") },
                                modifier = Modifier.weight(1f).height(48.dp).testTag("about_telegram_btn"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    contentColor = onBg,
                                ),
                                border = BorderStroke(1.dp, border),
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_telegram),
                                    contentDescription = stringResource(id = R.string.cd_telegram_icon),
                                    colorFilter = ColorFilter.tint(onBg),
                                    modifier = Modifier.size(16.dp),
                                )
                                Text("  Telegram")
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { vm.copyText("GitHub", "https://github.com/THEOYS123") },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, border),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("  Salin GitHub")
                            }
                            OutlinedButton(
                                onClick = { vm.copyText("Telegram", "https://t.me/flood12333") },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, border),
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text("  Salin Telegram")
                            }
                        }
                    }
                }
            }

            // C. Application Capabilities (strictly verified features)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("C. Application Capabilities")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "Advanced Code Editor (multi-tab, undo/redo, find/replace, outline jump)",
                            "Single-Pass Syntax Highlighting (27 bahasa + embedded HTML CSS/JS)",
                            "Large File Support (chunked engine, virtualized scrolling, segmentasi baris minified)",
                            "Auto High Performance (adaptive heap, RAM & thermal telemetry)",
                            "Localhost Preview Multi-File (127.0.0.1 loopback + isolasi project + SAF resolver)",
                            "Project Workspace & Template (HTML/CSS/JS, Web App, Portfolio, JSON, Python/Java/Kotlin edit-only)",
                            "File Manager (CRUD, copy/move/duplicate, recent, favorit, Preview HTML langsung)",
                            "Command Palette (fuzzy search perintah, tab, file, dan preferensi)",
                            "Smooth Mode (Subtle/Balanced + menghormati Reduce Motion Android)",
                            "Developer Tools & Snippet Manager (JSON, Regex, Base64, Hash, Color, URL)",
                            "Project Search (pencarian & replace lintas folder workspace)",
                        ).forEach { cap ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp).padding(top = 2.dp))
                                Text(cap, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }

            // D. Technology Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("D. Technology Information")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AxBadge("Kotlin")
                            AxBadge("Android SDK")
                            AxBadge("Jetpack Compose")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AxBadge("Material 3")
                            AxBadge("DataStore")
                            AxBadge("WebView")
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            AxBadge("SAF")
                            AxBadge("HTTP 127.0.0.1")
                            AxBadge("LargeDoc Engine")
                        }
                        Text(
                            "Catatan jujur: Ax-Edit tidak menyertakan compiler/runtime lokal untuk Python, PHP, Java, atau Kotlin. Bahasa tersebut didukung untuk editing, syntax highlighting, dan manajemen struktur project.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // E. Privacy & Security
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("E. Privacy & Security")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            "• Penyimpanan: File dan project disimpan lokal di internal workspace atau folder yang Anda pilih melalui Storage Access Framework.\n" +
                                "• Localhost: Server preview terikat strictly ke 127.0.0.1 (loopback lokal), tidak membuka port ke jaringan luar.\n" +
                                "• Keamanan WebView: Akses file:// dan content:// dinonaktifkan; navigasi keluar dicegah ke browser eksternal.\n" +
                                "• Telemetri & Akun: Tidak ada login, tidak ada analytics tersembunyi, dan tidak ada pengiriman kode sumber ke server eksternal.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }

            // F. Version History
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("F. Version History")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChangelogRow("Ultimate Edition", "Chunked Large File Engine, Virtualized Editor, Auto High Performance & Performance Monitor, pemisahan Project vs Localhost, Project Selector, About Ax-Edit lengkap, Settings terkategori, Dashboard bersih, coding toolbar (* dan %).");
                        HorizontalDivider(color = border)
                        ChangelogRow("Major Update", "Perbaikan Localhost Preview multi-file + SAF resolver, Single-Pass Syntax Highlighter (Vibrant/Soft/Monokrom), Smooth Mode, Command Palette, Outline Jump, dan Preview HTML langsung dari File Manager.")
                        HorizontalDivider(color = border)
                        ChangelogRow("v1.0.0", "Rilis awal Ax-Edit dengan editor multi-tab, 27 bahasa, file manager, project template, snippet manager, developer tools, dan preview localhost dasar.")
                    }
                }
            }

            // G. Acknowledgements & H. Additional Information
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader("G & H. Acknowledgements & Links")
                AxPanel(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            "Dibangun dengan teknologi open-source: AndroidX Compose & Material 3 (Apache 2.0), Navigation Compose, DataStore, Kotlin Coroutines, JetBrains Mono (SIL OFL 1.1), dan Inter (SIL OFL 1.1).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(color = border)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { showPrivacyDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, border),
                            ) {
                                Icon(Icons.Outlined.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("  Privacy")
                            }
                            OutlinedButton(
                                onClick = { showLicensesDialog = true },
                                modifier = Modifier.weight(1f).height(48.dp),
                                border = BorderStroke(1.dp, border),
                            ) {
                                Icon(Icons.Outlined.Gavel, contentDescription = null, modifier = Modifier.size(16.dp))
                                Text("  Licenses")
                            }
                        }
                        OutlinedButton(
                            onClick = { vm.openExternalUrl("https://github.com/THEOYS123/Ax-Edit/issues") },
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            border = BorderStroke(1.dp, border),
                        ) {
                            Icon(Icons.Outlined.BugReport, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("  Report an Issue (GitHub)")
                        }
                    }
                }
            }
        }
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = { Icon(Icons.Outlined.Description, contentDescription = null) },
            title = { Text("Privacy & Data Safety") },
            text = {
                Text(
                    "Seluruh kode, project, snippet, dan preferensi disimpan lokal di perangkat Anda. " +
                        "Koneksi keluar hanya terjadi saat Anda mengetuk tautan eksternal (GitHub/Telegram) atau tautan web dari dalam halaman preview.",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacyDialog = false }) { Text("Tutup") } },
        )
    }

    if (showLicensesDialog) {
        AlertDialog(
            onDismissRequest = { showLicensesDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Open Source Licenses") },
            text = {
                Text(
                    "• AndroidX Compose & Material 3 — Apache License 2.0\n" +
                        "• AndroidX DataStore Preferences — Apache License 2.0\n" +
                        "• AndroidX Navigation Compose — Apache License 2.0\n" +
                        "• Kotlin & Kotlin Coroutines — Apache License 2.0\n" +
                        "• JetBrains Mono Font — SIL OFL 1.1\n" +
                        "• Inter Font — SIL OFL 1.1",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showLicensesDialog = false }) { Text("Tutup") } },
        )
    }
}

@Composable
private fun AboutInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.9f),
        )
        Text(
            value,
            style = MaterialTheme.typography.labelMedium,
            fontFamily = JetBrainsMonoFontFamily,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1.3f),
        )
    }
}

@Composable
private fun ChangelogRow(version: String, summary: String) {
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        AxBadge(text = version, inverted = version == "Ultimate Edition")
        Text(summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
