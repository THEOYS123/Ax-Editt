package com.ax.edit.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Animation
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FormatAlignLeft
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Redo
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SnippetFolder
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Undo
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.outlined.WrapText
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.ax.edit.engine.EditorOperations
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors

private data class PaletteAction(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: String,
    val icon: ImageVector,
    val run: () -> Unit,
)

@Composable
fun CommandPaletteDialog(
    vm: AxViewModel,
    onNavigate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val tabs by vm.tabs.collectAsState()
    val settings by vm.settings.collectAsState()
    val activeTabId by vm.activeTabId.collectAsState()
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.firstOrNull()
    val paletteFiles = remember(tabs) { vm.getPaletteFiles() }

    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val actions = remember(tabs, activeTab, settings, paletteFiles, s) {
        buildList {
            // Core navigation
            add(PaletteAction("nav_preview", "Run Localhost Preview", "Jalankan server preview multi-file", "NAV", Icons.Outlined.Public) {
                vm.preparePreviewForActiveTabOrProject()
                onNavigate("preview")
            })
            add(PaletteAction("nav_dashboard", s.dashboard, "Ringkasan workspace & file terbaru", "NAV", Icons.Outlined.Home) { onNavigate("dashboard") })
            add(PaletteAction("nav_editor", s.editor, "Kembali ke editor kode", "NAV", Icons.Outlined.Code) { onNavigate("editor") })
            add(PaletteAction("nav_files", s.fileManager, "Jelajahi file & folder SAF/lokal", "NAV", Icons.Outlined.Folder) { onNavigate("files") })
            add(PaletteAction("nav_projects", s.projects, "Kelola & buat proyek baru", "NAV", Icons.Outlined.Workspaces) { onNavigate("projects") })
            add(PaletteAction("nav_search", s.search, "Cari teks di seluruh proyek", "NAV", Icons.Outlined.Search) { onNavigate("search") })
            add(PaletteAction("nav_snippets", s.snippets, "Pustaka snippet kode", "NAV", Icons.Outlined.SnippetFolder) { onNavigate("snippets") })
            add(PaletteAction("nav_tools", s.tools, "JSON, Regex, Base64 & Dev Tools", "NAV", Icons.Outlined.Build) { onNavigate("tools") })
            add(PaletteAction("nav_performance", "Performance Monitor", "Heap, RAM, thermal & mode file besar", "NAV", Icons.Outlined.Speed) { onNavigate("performance") })
            add(PaletteAction("nav_about", "About Ax-Edit", "Developer, lisensi, privasi & riwayat versi", "NAV", Icons.Outlined.Info) { onNavigate("about") })
            add(PaletteAction("nav_settings", s.settings, "Tema, editor, syntax & Smooth Mode", "NAV", Icons.Outlined.Settings) { onNavigate("settings") })

            // Editor commands
            add(PaletteAction("cmd_new", s.newFile, "Buat tab scratch HTML baru", "CMD", Icons.Outlined.NoteAdd) {
                vm.createNewScratchTab("untitled.html")
                onNavigate("editor")
            })
            if (activeTab != null) {
                add(PaletteAction("cmd_save", s.save, activeTab.fileName, "CMD", Icons.Outlined.Save) {
                    vm.saveActiveTab()
                })
                add(PaletteAction("cmd_format", s.formatDoc, "Rapikan indentasi (${activeTab.activeLanguage.displayName})", "CMD", Icons.Outlined.FormatAlignLeft) {
                    vm.applyTransformOnActiveTab { t ->
                        EditorOperations.formatDocument(t.content, t.activeLanguage, settings.tabSize) to 0
                    }
                    onNavigate("editor")
                })
                add(PaletteAction("cmd_undo", s.undo, activeTab.fileName, "CMD", Icons.Outlined.Undo) {
                    vm.undo(activeTab.id)
                })
                add(PaletteAction("cmd_redo", s.redo, activeTab.fileName, "CMD", Icons.Outlined.Redo) {
                    vm.redo(activeTab.id)
                })
            }
            add(PaletteAction(
                "cmd_wrap",
                "${s.wordWrap}: ${if (settings.wordWrapEnabled) "ON → OFF" else "OFF → ON"}",
                "Toggle pembungkusan baris",
                "PREF",
                Icons.Outlined.WrapText,
            ) {
                vm.updateSettings { it.copy(wordWrapEnabled = !it.wordWrapEnabled) }
            })
            add(PaletteAction(
                "cmd_theme",
                "Theme: ${if (settings.isDarkTheme) "Dark → Light" else "Light → Dark"}",
                "Ganti tampilan monokrom",
                "PREF",
                Icons.Outlined.Contrast,
            ) {
                vm.updateSettings { it.copy(isDarkTheme = !it.isDarkTheme) }
            })
            add(PaletteAction(
                "cmd_smooth",
                "${s.smoothMode}: ${if (settings.smoothModeEnabled) "ON → OFF" else "OFF → ON"}",
                "Transisi antarmuka halus",
                "PREF",
                Icons.Outlined.Animation,
            ) {
                vm.updateSettings { it.copy(smoothModeEnabled = !it.smoothModeEnabled) }
            })

            // Open tabs
            tabs.forEach { t ->
                add(PaletteAction(
                    "tab_${t.id}",
                    t.fileName,
                    "${t.activeLanguage.displayName} • ${if (t.isDirty) s.unsaved else s.saved}",
                    "TAB",
                    Icons.Outlined.Code,
                ) {
                    vm.selectTab(t.id)
                    onNavigate("editor")
                })
            }

            // Recent / workspace files
            paletteFiles.forEach { f ->
                add(PaletteAction(
                    "file_${f.path}",
                    f.name,
                    f.path,
                    "FILE",
                    Icons.Outlined.Description,
                ) {
                    vm.openFileInTab(f.path, f.name, f.source)
                })
            }
        }
    }

    val filtered by remember(actions, query) {
        derivedStateOf {
            val q = query.trim()
            if (q.isEmpty()) actions.take(24)
            else actions.mapNotNull { act ->
                val score = fuzzyScore(q, act.title) * 2 + fuzzyScore(q, act.subtitle) + fuzzyScore(q, act.category)
                if (score > 0) act to score else null
            }.sortedByDescending { it.second }.map { it.first }.take(24)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(14.dp))
                .border(1.dp, border, RoundedCornerShape(14.dp))
                .testTag("command_palette_dialog"),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        placeholder = { Text("Cari perintah, tab, file, atau fitur...") },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag("command_palette_input"),
                    )
                }
                HorizontalDivider(color = border)
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 380.dp),
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    "Tidak ada hasil untuk \"$query\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.id }) { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onDismiss()
                                        item.run()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Icon(
                                    item.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                    tint = MaterialTheme.colorScheme.onBackground,
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = item.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                ) {
                                    Text(
                                        text = item.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            HorizontalDivider(color = border.copy(alpha = 0.45f))
                        }
                    }
                }
            }
        }
    }
}

private fun fuzzyScore(query: String, target: String): Int {
    val q = query.lowercase()
    val t = target.lowercase()
    if (t == q) return 100
    if (t.startsWith(q)) return 60
    if (t.contains(q)) return 35
    var qi = 0
    var ti = 0
    var streak = 0
    var score = 0
    while (qi < q.length && ti < t.length) {
        if (q[qi] == t[ti]) {
            qi++
            streak++
            score += 3 + streak
        } else {
            streak = 0
        }
        ti++
    }
    return if (qi == q.length) score else 0
}
