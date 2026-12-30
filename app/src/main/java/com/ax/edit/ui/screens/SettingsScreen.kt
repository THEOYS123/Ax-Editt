package com.ax.edit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ax.edit.data.AnimationIntensity
import com.ax.edit.data.LivePreviewMode
import com.ax.edit.data.SyntaxTheme
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxConfirmDialog
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxSectionHeader
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily
import com.ax.edit.ui.theme.LocalAxColors
import com.example.BuildConfig

@Composable
fun SettingsScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onOpenDeveloper: () -> Unit,
    onOpenAbout: () -> Unit = {},
    onOpenPerformance: () -> Unit = {},
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val settings by vm.settings.collectAsState()

    var showPrivacy by remember { mutableStateOf(false) }
    var showLicenses by remember { mutableStateOf(false) }
    var showResetConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_screen"),
    ) {
        AxTopBar(
            title = s.settings,
            subtitle = "Ax-Edit v${BuildConfig.VERSION_NAME}",
            onBack = onBack,
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. GENERAL
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader(s.general)
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingLabelRow(s.language, if (settings.appLanguage == "en") "English" else "Bahasa Indonesia")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AxBadge(
                                    "Bahasa Indonesia",
                                    inverted = settings.appLanguage == "id",
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { vm.updateSettings { it.copy(appLanguage = "id") } },
                                )
                                AxBadge(
                                    "English",
                                    inverted = settings.appLanguage == "en",
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { vm.updateSettings { it.copy(appLanguage = "en") } },
                                )
                            }
                            SettingSwitchRow("Animasi Welcome Screen", settings.welcomeAnimationEnabled) { c ->
                                vm.updateSettings { it.copy(welcomeAnimationEnabled = c) }
                            }
                            SettingSwitchRow(s.restoreSession, settings.restorePreviousSession) { c ->
                                vm.updateSettings { it.copy(restorePreviousSession = c) }
                            }
                            SettingLabelRow("Startup Screen", settings.startupScreen.uppercase())
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("dashboard" to "Dashboard", "editor" to "Editor").forEach { (id, label) ->
                                    AxBadge(
                                        label,
                                        inverted = settings.startupScreen == id,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { vm.updateSettings { it.copy(startupScreen = id) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. EDITOR
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader(s.editor)
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingLabelRow(s.fontFamily, settings.fontFamily)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("JetBrains Mono", "Monospace", "Sans Serif", "Serif").forEach { f ->
                                    AxBadge(
                                        f,
                                        inverted = settings.fontFamily == f,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { vm.updateSettings { it.copy(fontFamily = f) } },
                                    )
                                }
                            }
                            SettingSliderRow("${s.fontSize}: ${settings.fontSizeSp}sp", settings.fontSizeSp.toFloat(), 10f..24f) { v ->
                                vm.updateSettings { it.copy(fontSizeSp = v.toInt()) }
                            }
                            SettingSliderRow("${s.lineSpacing}: ${"%.1f".format(settings.lineSpacingMultiplier)}x", settings.lineSpacingMultiplier, 1.1f..2.0f) { v ->
                                vm.updateSettings { it.copy(lineSpacingMultiplier = v) }
                            }
                            HorizontalDivider(color = border)
                            SettingLabelRow(s.syntaxTheme, if (s.code == "en") settings.syntaxTheme.labelEn else settings.syntaxTheme.labelId)
                            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SyntaxTheme.entries.forEach { st ->
                                    AxBadge(
                                        text = if (s.code == "en") st.labelEn else st.labelId,
                                        inverted = settings.syntaxTheme == st,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { vm.updateSettings { it.copy(syntaxTheme = st) } }
                                            .testTag("syntax_theme_${st.name.lowercase()}"),
                                    )
                                }
                            }
                            SettingSliderRow("${s.tabSize}: ${settings.tabSize}", settings.tabSize.toFloat(), 2f..8f) { v ->
                                vm.updateSettings { it.copy(tabSize = v.toInt()) }
                            }
                            SettingSwitchRow("Use Spaces for Tab", settings.useSpacesForTab) { c ->
                                vm.updateSettings { it.copy(useSpacesForTab = c) }
                            }
                            SettingSwitchRow(s.autoBrackets, settings.autoBracketsEnabled) { c ->
                                vm.updateSettings { it.copy(autoBracketsEnabled = c) }
                            }
                            SettingSwitchRow(s.autoIndent, settings.autoIndentEnabled) { c ->
                                vm.updateSettings { it.copy(autoIndentEnabled = c) }
                            }
                            SettingSwitchRow(s.wordWrap, settings.wordWrapEnabled) { c ->
                                vm.updateSettings { it.copy(wordWrapEnabled = c) }
                            }
                            SettingSwitchRow(s.lineNumbers, settings.lineNumbersEnabled) { c ->
                                vm.updateSettings { it.copy(lineNumbersEnabled = c) }
                            }
                            SettingSwitchRow(s.syntaxHighlight, settings.syntaxHighlightEnabled) { c ->
                                vm.updateSettings { it.copy(syntaxHighlightEnabled = c) }
                            }
                            SettingSwitchRow(s.showWhitespaces, settings.showWhitespaces) { c ->
                                vm.updateSettings { it.copy(showWhitespaces = c) }
                            }
                            SettingSwitchRow(s.showLineEndings, settings.showLineEndings) { c ->
                                vm.updateSettings { it.copy(showLineEndings = c) }
                            }
                            SettingSwitchRow(s.minimap, settings.showMinimap) { c ->
                                vm.updateSettings { it.copy(showMinimap = c) }
                            }
                        }
                    }
                }
            }

            // 3. PERFORMANCE
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader("PERFORMANCE")
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SettingSwitchRow("Auto High Performance", settings.autoHighPerformanceEnabled) { c ->
                                vm.updateSettings { it.copy(autoHighPerformanceEnabled = c) }
                            }
                            Text(
                                text = "Menyesuaikan anggaran syntax highlighting & tugas latar belakang secara adaptif berdasarkan memori heap dan status thermal Android. Tidak mengubah clock CPU/GPU.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SettingSliderRow(
                                "Ambang Mode File Besar: ${settings.largeFileThresholdKb} KB",
                                settings.largeFileThresholdKb.toFloat(),
                                128f..4096f,
                            ) { v ->
                                vm.updateSettings { it.copy(largeFileThresholdKb = ((v / 64f).toInt() * 64).coerceAtLeast(128)) }
                            }
                            SettingSwitchRow("Background Indexing", settings.backgroundIndexingEnabled) { c ->
                                vm.updateSettings { it.copy(backgroundIndexingEnabled = c) }
                            }
                            SettingSliderRow(
                                "Batas Cache Memori: ${settings.cacheLimitMb} MB",
                                settings.cacheLimitMb.toFloat(),
                                16f..128f,
                            ) { v ->
                                vm.updateSettings { it.copy(cacheLimitMb = v.toInt()) }
                            }
                            HorizontalDivider(color = border)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenPerformance() }
                                    .padding(vertical = 6.dp)
                                    .testTag("settings_open_performance"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Buka Performance Monitor", style = MaterialTheme.typography.titleSmall)
                                Text("→", style = MaterialTheme.typography.titleSmall)
                            }
                        }
                    }
                }
            }

            // 4. APPEARANCE
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader(s.appearance)
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                ThemeOptionCard(
                                    label = s.darkTheme,
                                    bg = Color(0xFF090909),
                                    fg = Color(0xFFFFFFFF),
                                    selected = settings.isDarkTheme,
                                    modifier = Modifier.weight(1f).testTag("theme_dark_btn"),
                                    onClick = { vm.updateSettings { it.copy(isDarkTheme = true) } },
                                )
                                ThemeOptionCard(
                                    label = s.lightTheme,
                                    bg = Color(0xFFFFFFFF),
                                    fg = Color(0xFF111111),
                                    selected = !settings.isDarkTheme,
                                    modifier = Modifier.weight(1f).testTag("theme_light_btn"),
                                    onClick = { vm.updateSettings { it.copy(isDarkTheme = false) } },
                                )
                            }
                            HorizontalDivider(color = border)
                            SettingSwitchRow(s.smoothMode, settings.smoothModeEnabled) { c ->
                                vm.updateSettings { it.copy(smoothModeEnabled = c) }
                            }
                            Text(
                                text = s.smoothModeDesc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            SettingLabelRow(
                                s.animationIntensity,
                                if (s.code == "en") settings.animationIntensity.labelEn else settings.animationIntensity.labelId,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AnimationIntensity.entries.forEach { inten ->
                                    AxBadge(
                                        text = if (s.code == "en") inten.labelEn else inten.labelId,
                                        inverted = settings.animationIntensity == inten,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable(enabled = settings.smoothModeEnabled) {
                                                vm.updateSettings { it.copy(animationIntensity = inten) }
                                            }
                                            .testTag("anim_intensity_${inten.name.lowercase()}"),
                                    )
                                }
                            }
                            SettingSwitchRow(s.hapticFeedback, settings.hapticFeedback) { c ->
                                vm.updateSettings { it.copy(hapticFeedback = c) }
                            }
                        }
                    }
                }
            }

            // 5. PREVIEW
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader(s.preview)
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                LivePreviewMode.entries.forEach { m ->
                                    AxBadge(
                                        text = if (s.code == "en") m.labelEn else m.labelId,
                                        inverted = settings.previewMode == m,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { vm.updateSettings { it.copy(previewMode = m) } },
                                    )
                                }
                            }
                            SettingSwitchRow(s.enableJs, settings.previewEnableJs) { c ->
                                vm.updateSettings { it.copy(previewEnableJs = c) }
                            }
                            SettingSwitchRow(s.fullscreen, settings.previewFullscreenDefault) { c ->
                                vm.updateSettings { it.copy(previewFullscreenDefault = c) }
                            }
                        }
                    }
                }
            }

            // 6. STORAGE
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader("STORAGE")
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SettingLabelRow(s.defaultEncoding, settings.defaultEncoding)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf("UTF-8", "ISO-8859-1", "US-ASCII", "UTF-16").forEach { enc ->
                                    AxBadge(
                                        enc,
                                        inverted = settings.defaultEncoding == enc,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clickable { vm.updateSettings { it.copy(defaultEncoding = enc) } },
                                    )
                                }
                            }
                            SettingSwitchRow(s.autosave, settings.autosaveEnabled) { c ->
                                vm.updateSettings { it.copy(autosaveEnabled = c) }
                            }
                            SettingSwitchRow(s.confirmBeforeDelete, settings.confirmBeforeDelete) { c ->
                                vm.updateSettings { it.copy(confirmBeforeDelete = c) }
                            }
                            SettingSliderRow("${s.recentLimit}: ${settings.recentFileLimit}", settings.recentFileLimit.toFloat(), 10f..100f) { v ->
                                vm.updateSettings { it.copy(recentFileLimit = v.toInt()) }
                            }
                            HorizontalDivider(color = border)
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                TextButton(onClick = { vm.clearCache() }) { Text(s.clearCache) }
                                TextButton(onClick = { showResetConfirm = true }) { Text(s.resetPrefs) }
                            }
                        }
                    }
                }
            }

            // 7. ABOUT
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader(s.about)
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SettingLabelRow("Application", "Ax-Edit")
                            SettingLabelRow("Version", BuildConfig.VERSION_NAME)
                            SettingLabelRow("Build", BuildConfig.VERSION_CODE.toString())
                            SettingLabelRow("Developer", "THEOYS123")
                            HorizontalDivider(color = border, modifier = Modifier.padding(vertical = 4.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenAbout() }
                                    .padding(vertical = 6.dp)
                                    .testTag("settings_open_about"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("About Ax-Edit", style = MaterialTheme.typography.titleSmall)
                                Text("→", style = MaterialTheme.typography.titleSmall)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { onOpenDeveloper() }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(s.developerOwner, style = MaterialTheme.typography.bodyMedium)
                                Text("→", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showPrivacy = true }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(s.privacyInfo, style = MaterialTheme.typography.bodyMedium)
                                Text("→", style = MaterialTheme.typography.bodyMedium)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clickable { showLicenses = true }
                                    .padding(vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(s.licenses, style = MaterialTheme.typography.bodyMedium)
                                Text("→", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPrivacy) {
        AlertDialog(
            onDismissRequest = { showPrivacy = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(s.privacyInfo) },
            text = {
                Text(
                    "Ax-Edit beroperasi secara offline dan lokal.\n\n" +
                        "• Tidak ada akun atau login.\n" +
                        "• Tidak ada pengiriman kode sumber ke server eksternal.\n" +
                        "• Tidak ada pelacakan atau analitik tersembunyi.\n" +
                        "• Akses file hanya melalui izin Storage Access Framework yang Anda berikan.\n" +
                        "• Server preview localhost hanya mendengarkan di 127.0.0.1 (loopback lokal perangkat).",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showPrivacy = false }) { Text(s.close) } },
        )
    }

    if (showLicenses) {
        AlertDialog(
            onDismissRequest = { showLicenses = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(s.licenses) },
            text = {
                Text(
                    "• AndroidX Compose & Material 3 (Apache 2.0)\n" +
                        "• AndroidX DataStore Preferences (Apache 2.0)\n" +
                        "• AndroidX Navigation Compose (Apache 2.0)\n" +
                        "• Kotlin Coroutines (Apache 2.0)\n" +
                        "• JetBrains Mono Font (SIL OFL 1.1)\n" +
                        "• Inter Font (SIL OFL 1.1)",
                    style = MaterialTheme.typography.bodySmall,
                )
            },
            confirmButton = { TextButton(onClick = { showLicenses = false }) { Text(s.close) } },
        )
    }

    if (showResetConfirm) {
        AxConfirmDialog(
            title = s.resetPrefs,
            message = "Kembalikan seluruh preferensi editor ke bawaan? Status opening screen tidak akan direset.",
            confirmText = s.confirm,
            cancelText = s.cancel,
            onConfirm = {
                showResetConfirm = false
                vm.resetPreferences()
            },
            onDismiss = { showResetConfirm = false },
        )
    }
}

@Composable
private fun ThemeOptionCard(
    label: String,
    bg: Color,
    fg: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.onBackground else LocalAxColors.current.border
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text("fun main()", fontFamily = JetBrainsMonoFontFamily, color = fg, style = MaterialTheme.typography.labelSmall)
        Text(label, color = fg, style = MaterialTheme.typography.labelMedium, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
}

@Composable
private fun SettingSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
    }
}

@Composable
private fun SettingSliderRow(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MaterialTheme.colorScheme.onBackground,
                activeTrackColor = MaterialTheme.colorScheme.onBackground,
                inactiveTrackColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
    }
}

@Composable
private fun SettingLabelRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}
