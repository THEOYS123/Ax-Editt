package com.ax.edit.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ax.edit.data.FileRecord
import com.ax.edit.data.FileSortMode
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxConfirmDialog
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxLogo
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxSectionHeader
import com.ax.edit.ui.components.AxTextInputDialog
import com.ax.edit.ui.components.formatBytesCompact
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    vm: AxViewModel,
    onOpenFilePicker: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onNavigate: (String) -> Unit,
    onOpenCommandPalette: () -> Unit = {},
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val recents by vm.recents.collectAsState()
    val projects by vm.projects.collectAsState()
    val lastSave by vm.lastSaveStatus.collectAsState()
    val settings by vm.settings.collectAsState()

    var searchQuery by remember { mutableStateOf("") }
    var extFilter by remember { mutableStateOf("ALL") }
    var sortMode by remember { mutableStateOf(FileSortMode.DATE) }
    var showNewFileDialog by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileRecord?>(null) }
    var deleteTarget by remember { mutableStateOf<FileRecord?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val availableExts by remember(recents) {
        derivedStateOf {
            listOf("ALL") + recents.mapNotNull { it.extension.takeIf(String::isNotBlank) }.distinct().sorted()
        }
    }

    val filteredRecents by remember(recents, searchQuery, extFilter, sortMode) {
        derivedStateOf {
            val base = recents.filter { r ->
                val matchesQ = searchQuery.isBlank() || r.name.contains(searchQuery, ignoreCase = true) ||
                    r.extension.contains(searchQuery, ignoreCase = true)
                val matchesExt = extFilter == "ALL" || r.extension.equals(extFilter, ignoreCase = true)
                matchesQ && matchesExt
            }
            val sorted = when (sortMode) {
                FileSortMode.NAME -> base.sortedBy { it.name.lowercase() }
                FileSortMode.SIZE -> base.sortedByDescending { it.sizeBytes }
                FileSortMode.DATE -> base.sortedByDescending { it.lastModified }
            }
            sorted.sortedByDescending { it.isPinned }
        }
    }

    val favorites by remember(recents) {
        derivedStateOf { recents.filter { it.isFavorite } }
    }

    val lastEditedName = remember(recents) { recents.maxByOrNull { it.lastModified }?.name ?: "—" }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("dashboard_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, border, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AxLogo(width = 34.dp, height = 18.dp)
                    }
                    Column {
                        Text(
                            text = "Ax-Edit",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = s.greeting + " • " + s.offlineReady,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row {
                    IconButton(
                        onClick = { onNavigate("search") },
                        modifier = Modifier.testTag("dashboard_search_btn"),
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = s.search)
                    }
                    IconButton(
                        onClick = { onNavigate("settings") },
                        modifier = Modifier.testTag("dashboard_settings_btn"),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = s.settings)
                    }
                    Box {
                        IconButton(
                            onClick = { showMoreMenu = true },
                            modifier = Modifier.testTag("dashboard_more_menu"),
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More tools")
                        }
                        DropdownMenu(expanded = showMoreMenu, onDismissRequest = { showMoreMenu = false }) {
                            DropdownMenuItem(
                                text = { Text(s.commandPalette) },
                                leadingIcon = { Icon(Icons.Outlined.Terminal, null) },
                                onClick = { showMoreMenu = false; onOpenCommandPalette() },
                            )
                            DropdownMenuItem(
                                text = { Text("Performance Monitor") },
                                leadingIcon = { Icon(Icons.Outlined.Speed, null) },
                                onClick = { showMoreMenu = false; onNavigate("performance") },
                            )
                            DropdownMenuItem(
                                text = { Text(s.preview) },
                                leadingIcon = { Icon(Icons.Outlined.Public, null) },
                                onClick = {
                                    showMoreMenu = false
                                    vm.preparePreviewForActiveTabOrProject()
                                    onNavigate("preview")
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(s.fileManager) },
                                leadingIcon = { Icon(Icons.Outlined.Workspaces, null) },
                                onClick = { showMoreMenu = false; onNavigate("files") },
                            )
                            DropdownMenuItem(
                                text = { Text(s.snippets) },
                                leadingIcon = { Icon(Icons.Outlined.Description, null) },
                                onClick = { showMoreMenu = false; onNavigate("snippets") },
                            )
                            DropdownMenuItem(
                                text = { Text(s.devTools) },
                                leadingIcon = { Icon(Icons.Outlined.Build, null) },
                                onClick = { showMoreMenu = false; onNavigate("tools") },
                            )
                            DropdownMenuItem(
                                text = { Text("About Ax-Edit") },
                                leadingIcon = { Icon(Icons.Outlined.Info, null) },
                                onClick = { showMoreMenu = false; onNavigate("about") },
                            )
                        }
                    }
                }
            }
        }

        // Essential Primary Actions (New Project, Open Project, Open File)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryActionTile(
                        icon = Icons.Outlined.CreateNewFolder,
                        label = s.newProject,
                        inverted = true,
                        modifier = Modifier.weight(1f).testTag("action_new_project"),
                        onClick = { onNavigate("projects") },
                    )
                    PrimaryActionTile(
                        icon = Icons.Outlined.FolderOpen,
                        label = s.openFolder,
                        modifier = Modifier.weight(1f).testTag("action_open_folder"),
                        onClick = onOpenFolderPicker,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    PrimaryActionTile(
                        icon = Icons.Outlined.FileOpen,
                        label = s.openFile,
                        modifier = Modifier.weight(1f).testTag("action_open_file"),
                        onClick = onOpenFilePicker,
                    )
                    PrimaryActionTile(
                        icon = Icons.Outlined.Add,
                        label = s.newFile,
                        modifier = Modifier.weight(1f).testTag("action_new_file"),
                        onClick = { showNewFileDialog = true },
                    )
                }
            }
        }

        // Favorite Files
        if (favorites.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AxSectionHeader(title = s.favoriteFiles)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        favorites.forEach { fav ->
                            AxPanel(
                                onClick = { vm.openFileInTab(fav.path, fav.name, fav.source, fav.projectId) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Text(
                                        text = fav.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Projects
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader(
                    title = s.recentProjects,
                    trailing = {
                        TextButton(onClick = { onNavigate("projects") }) {
                            Text(s.newProject, style = MaterialTheme.typography.labelMedium)
                        }
                    },
                )
                if (projects.isEmpty()) {
                    AxEmptyState(
                        icon = Icons.Outlined.Workspaces,
                        message = s.noProjects,
                        actionLabel = s.newProject,
                        onAction = { onNavigate("projects") },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.take(3).forEach { proj ->
                            AxPanel(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { vm.openProjectInExplorer(proj) },
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(proj.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${proj.fileCount} files • ${proj.mainFile}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            vm.preparePreviewForActiveTabOrProject(proj.rootPath)
                                            onNavigate("preview")
                                        },
                                    ) {
                                        Icon(Icons.Outlined.Public, contentDescription = s.preview)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Files Header + Search + Filter + Sort
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AxSectionHeader(
                    title = s.recentFiles,
                    trailing = {
                        if (recents.isNotEmpty()) {
                            TextButton(onClick = { showClearConfirm = true }) {
                                Text(s.clearRecent, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    },
                )
                if (recents.isNotEmpty()) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(s.searchPlaceholder, style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        availableExts.forEach { ext ->
                            val selected = extFilter == ext
                            FilterChipMono(
                                label = if (ext == "ALL") s.allFiles else ".$ext",
                                selected = selected,
                                onClick = { extFilter = ext },
                            )
                        }
                        Spacer(Modifier.width(6.dp))
                        listOf(
                            FileSortMode.DATE to s.sortDate,
                            FileSortMode.NAME to s.sortName,
                            FileSortMode.SIZE to s.sortSize,
                        ).forEach { (mode, label) ->
                            FilterChipMono(
                                label = label,
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                            )
                        }
                    }
                }
            }
        }

        if (filteredRecents.isEmpty()) {
            item {
                AxEmptyState(
                    icon = Icons.Outlined.Description,
                    message = s.noRecentFiles,
                    actionLabel = s.newFile,
                    onAction = { showNewFileDialog = true },
                )
            }
        } else {
            items(filteredRecents, key = { it.path }) { rec ->
                RecentFileRow(
                    record = rec,
                    onOpen = { vm.openFileInTab(rec.path, rec.name, rec.source, rec.projectId) },
                    onTogglePin = { vm.togglePin(rec) },
                    onToggleFav = { vm.toggleFavorite(rec) },
                    onRename = { renameTarget = rec },
                    onDuplicate = { vm.duplicateFileRecord(rec) },
                    onDelete = {
                        if (settings.confirmBeforeDelete) deleteTarget = rec else vm.deleteFileRecord(rec)
                    },
                )
            }
        }

        // Bottom Footer with Owner Identity
        item {
            HorizontalDivider(color = border, modifier = Modifier.padding(top = 8.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onNavigate("developer") }
                    .padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "Ax-Edit v1.0.0 • THEOYS123",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    s.developerOwner,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }

    if (showNewFileDialog) {
        AxTextInputDialog(
            title = s.newFile,
            label = "index.html / app.js / main.py",
            initialValue = "script.js",
            confirmText = s.create,
            cancelText = s.cancel,
            onConfirm = { name ->
                showNewFileDialog = false
                vm.createNewFileInWorkspace(name)
            },
            onDismiss = { showNewFileDialog = false },
        )
    }

    renameTarget?.let { target ->
        AxTextInputDialog(
            title = s.rename,
            label = target.name,
            initialValue = target.name,
            confirmText = s.confirm,
            cancelText = s.cancel,
            onConfirm = { newName ->
                renameTarget = null
                vm.renameFileRecord(target, newName)
            },
            onDismiss = { renameTarget = null },
        )
    }

    deleteTarget?.let { target ->
        AxConfirmDialog(
            title = s.confirmDeleteTitle,
            message = "${target.name}\n${s.confirmDeleteMsg}",
            confirmText = s.delete,
            cancelText = s.cancel,
            onConfirm = {
                deleteTarget = null
                vm.deleteFileRecord(target)
            },
            onDismiss = { deleteTarget = null },
        )
    }

    if (showClearConfirm) {
        AxConfirmDialog(
            title = s.clearRecent,
            message = s.confirmDeleteMsg,
            confirmText = s.confirm,
            cancelText = s.cancel,
            onConfirm = {
                showClearConfirm = false
                vm.clearRecentHistory()
            },
            onDismiss = { showClearConfirm = false },
        )
    }
}

@Composable
private fun StatCell(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.padding(end = 6.dp)) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun PrimaryActionTile(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    inverted: Boolean = false,
    onClick: () -> Unit,
) {
    val border = LocalAxColors.current.border
    val bg = if (inverted) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (inverted) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onBackground
    Row(
        modifier = modifier
            .height(54.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .border(1.dp, if (inverted) bg else border, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        Text(label, style = MaterialTheme.typography.titleSmall, color = fg, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun QuickChip(
    icon: ImageVector,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val border = LocalAxColors.current.border
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onBackground)
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onBackground)
    }
}

@Composable
private fun FilterChipMono(label: String, selected: Boolean, onClick: () -> Unit) {
    val border = LocalAxColors.current.border
    val bg = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = Modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .background(bg)
                .border(1.dp, if (selected) bg else border, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = fg)
        }
    }
}

@Composable
private fun RecentFileRow(
    record: FileRecord,
    onOpen: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFav: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit,
) {
    val s = LocalAxStrings.current
    var menuExpanded by remember { mutableStateOf(false) }
    val dateStr = remember(record.lastModified) {
        SimpleDateFormat("dd MMM HH:mm", Locale.getDefault()).format(Date(record.lastModified))
    }

    AxPanel(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpen,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (record.isPinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = null, modifier = Modifier.size(13.dp))
                    }
                    if (record.isFavorite) {
                        Icon(Icons.Filled.Star, contentDescription = null, modifier = Modifier.size(13.dp))
                    }
                    Text(
                        text = record.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (record.extension.isNotBlank()) {
                        AxBadge(record.extension.uppercase())
                    }
                }
                Text(
                    text = "${formatBytesCompact(record.sizeBytes)} • $dateStr • ${record.source.name}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (record.isPinned) s.unpin else s.pin) },
                        leadingIcon = { Icon(if (record.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, null) },
                        onClick = { menuExpanded = false; onTogglePin() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (record.isFavorite) s.unfavorite else s.favorite) },
                        leadingIcon = { Icon(if (record.isFavorite) Icons.Filled.Star else Icons.Outlined.StarOutline, null) },
                        onClick = { menuExpanded = false; onToggleFav() },
                    )
                    DropdownMenuItem(
                        text = { Text(s.rename) },
                        leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) },
                        onClick = { menuExpanded = false; onRename() },
                    )
                    DropdownMenuItem(
                        text = { Text(s.duplicate) },
                        leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) },
                        onClick = { menuExpanded = false; onDuplicate() },
                    )
                    DropdownMenuItem(
                        text = { Text(s.delete) },
                        leadingIcon = { Icon(Icons.Outlined.Delete, null) },
                        onClick = { menuExpanded = false; onDelete() },
                    )
                }
            }
        }
    }
}
