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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.DriveFileRenameOutline
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.ax.edit.data.FileBrowserEntry
import com.ax.edit.data.FileSortMode
import com.ax.edit.data.FileSource
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxConfirmDialog
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxTextInputDialog
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.components.formatBytesCompact
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FileManagerScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onOpenFolderPicker: () -> Unit,
    onImportZipPicker: () -> Unit,
    onExportZipPicker: (String) -> Unit,
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val state by vm.fileBrowser.collectAsState()
    val favFolders by vm.favoriteFolders.collectAsState()
    val settings by vm.settings.collectAsState()

    var showNewFile by remember { mutableStateOf(false) }
    var showNewFolder by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileBrowserEntry?>(null) }
    var deleteTarget by remember { mutableStateOf<FileBrowserEntry?>(null) }
    var infoTarget by remember { mutableStateOf<FileBrowserEntry?>(null) }
    var clipboardPath by remember { mutableStateOf<Pair<String, Boolean>?>(null) } // path to isMove
    var showOverflow by remember { mutableStateOf(false) }

    val availableExts by remember(state.entries) {
        derivedStateOf {
            listOf("ALL") + state.entries.filter { !it.isDirectory && it.extension.isNotBlank() }
                .map { it.extension }.distinct().sorted()
        }
    }

    val displayed by remember(state) {
        derivedStateOf {
            val filtered = state.entries.filter { e ->
                val mq = state.searchQuery.isBlank() || e.name.contains(state.searchQuery, ignoreCase = true)
                val me = state.extensionFilter == "ALL" || e.isDirectory || e.extension.equals(state.extensionFilter, ignoreCase = true)
                mq && me
            }
            val dirs = filtered.filter { it.isDirectory }
            val files = filtered.filter { !it.isDirectory }
            val sortFn: (List<FileBrowserEntry>) -> List<FileBrowserEntry> = { list ->
                when (state.sortMode) {
                    FileSortMode.NAME -> list.sortedBy { it.name.lowercase() }
                    FileSortMode.DATE -> list.sortedByDescending { it.lastModified }
                    FileSortMode.SIZE -> list.sortedByDescending { it.sizeBytes }
                }
            }
            sortFn(dirs) + sortFn(files)
        }
    }

    val isCurrentFav = favFolders.any { it.path == state.currentPath }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("file_manager_screen"),
    ) {
        AxTopBar(
            title = s.fileManager,
            subtitle = if (state.source == FileSource.SAF) "SAF External" else "Internal Workspace",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showNewFile = true }) {
                    Icon(Icons.Outlined.NoteAdd, contentDescription = s.newFile)
                }
                IconButton(onClick = { showNewFolder = true }) {
                    Icon(Icons.Outlined.CreateNewFolder, contentDescription = s.newFolder)
                }
                IconButton(onClick = {
                    val name = state.breadcrumbs.lastOrNull()?.first ?: "Folder"
                    vm.toggleFavoriteFolder(name, state.currentPath, state.source)
                }) {
                    Icon(
                        if (isCurrentFav) Icons.Outlined.Star else Icons.Outlined.StarOutline,
                        contentDescription = s.favorite,
                    )
                }
                Box {
                    IconButton(onClick = { showOverflow = true }) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = "More")
                    }
                    DropdownMenu(expanded = showOverflow, onDismissRequest = { showOverflow = false }) {
                        DropdownMenuItem(text = { Text(s.importFile) }, leadingIcon = { Icon(Icons.Outlined.FileOpen, null) }, onClick = { showOverflow = false; onOpenFilePicker() })
                        DropdownMenuItem(text = { Text(s.openFolder + " (SAF)") }, leadingIcon = { Icon(Icons.Outlined.FolderOpen, null) }, onClick = { showOverflow = false; onOpenFolderPicker() })
                        DropdownMenuItem(text = { Text("Internal Workspace") }, leadingIcon = { Icon(Icons.Outlined.Folder, null) }, onClick = { showOverflow = false; vm.navigateToInternalRoot() })
                        DropdownMenuItem(text = { Text(s.importZip) }, leadingIcon = { Icon(Icons.Outlined.Unarchive, null) }, onClick = { showOverflow = false; onImportZipPicker() })
                        if (state.source == FileSource.INTERNAL) {
                            DropdownMenuItem(text = { Text(s.exportZip) }, leadingIcon = { Icon(Icons.Outlined.Archive, null) }, onClick = { showOverflow = false; onExportZipPicker(state.currentPath) })
                            DropdownMenuItem(text = { Text(s.share + " ZIP") }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = {
                                showOverflow = false
                                vm.shareProjectZip(state.currentPath, File(state.currentPath).name)
                            })
                        }
                        clipboardPath?.let { (src, isMove) ->
                            DropdownMenuItem(
                                text = { Text(if (isMove) "Move here" else "Paste copy here") },
                                leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) },
                                onClick = {
                                    showOverflow = false
                                    if (state.source == FileSource.INTERNAL) {
                                        vm.repo.copyOrMoveInternal(src, File(state.currentPath), isMove)
                                            .onSuccess {
                                                vm.refreshFileBrowser()
                                                vm.toast(if (isMove) "Dipindahkan" else "Disalin")
                                            }
                                            .onFailure { vm.toast("Gagal: ${it.message}") }
                                    }
                                    clipboardPath = null
                                },
                            )
                        }
                    }
                }
            },
        )

        // Breadcrumbs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            state.breadcrumbs.forEachIndexed { idx, (label, _) ->
                if (idx > 0) Text("/", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (idx == state.breadcrumbs.lastIndex) FontWeight.Bold else FontWeight.Normal,
                    modifier = Modifier
                        .clip(RoundedCornerShape(4.dp))
                        .clickable { vm.navigateBreadcrumb(idx) }
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                )
            }
        }
        HorizontalDivider(color = border)

        // Search & Filter
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = { vm.updateBrowserFilter(search = it) },
                placeholder = { Text(s.searchPlaceholder) },
                leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (favFolders.isNotEmpty()) {
                    favFolders.forEach { fav ->
                        AxBadge(
                            text = "★ ${fav.name}",
                            modifier = Modifier.clickable {
                                if (fav.source == FileSource.INTERNAL) {
                                    vm.navigateToFolder(
                                        FileBrowserEntry(fav.name, fav.path, true, 0, 0, "", FileSource.INTERNAL)
                                    )
                                }
                            },
                        )
                    }
                }
                availableExts.forEach { ext ->
                    AxBadge(
                        text = if (ext == "ALL") s.allFiles else ".$ext",
                        inverted = state.extensionFilter == ext,
                        modifier = Modifier.clickable { vm.updateBrowserFilter(ext = ext) },
                    )
                }
                listOf(FileSortMode.NAME to s.sortName, FileSortMode.DATE to s.sortDate, FileSortMode.SIZE to s.sortSize).forEach { (m, l) ->
                    AxBadge(
                        text = l,
                        inverted = state.sortMode == m,
                        modifier = Modifier.clickable { vm.updateBrowserFilter(sort = m) },
                    )
                }
            }
        }

        // Multi-select action bar
        if (state.isMultiSelect) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("${state.selectedPaths.size} selected", style = MaterialTheme.typography.labelMedium)
                Row {
                    TextButton(onClick = {
                        state.selectedPaths.forEach { p ->
                            val e = state.entries.firstOrNull { it.path == p }
                            if (e != null) vm.repo.deleteEntry(e.path, e.source)
                        }
                        vm.clearBrowserSelection()
                        vm.refreshFileBrowser()
                    }) { Text(s.delete) }
                    TextButton(onClick = { vm.clearBrowserSelection() }) { Text(s.cancel) }
                }
            }
        }

        // Entries List
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (displayed.isEmpty()) {
                item {
                    AxEmptyState(
                        icon = Icons.Outlined.FolderOpen,
                        message = "Folder kosong",
                        actionLabel = s.newFile,
                        onAction = { showNewFile = true },
                    )
                }
            } else {
                items(displayed, key = { it.path }) { entry ->
                    var menuOpen by remember { mutableStateOf(false) }
                    val isSelected = entry.path in state.selectedPaths
                    AxPanel(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (state.isMultiSelect) vm.toggleBrowserSelection(entry.path)
                            else vm.navigateToFolder(entry)
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 12.dp, end = 2.dp, top = 8.dp, bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.isMultiSelect) {
                                Icon(
                                    if (isSelected) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                    contentDescription = null,
                                    modifier = Modifier.size(20.dp),
                                )
                            } else {
                                Icon(
                                    if (entry.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description,
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                val meta = if (entry.isDirectory) "Folder" else "${formatBytesCompact(entry.sizeBytes)} • ${entry.extension.uppercase().ifBlank { "FILE" }}"
                                Text(meta, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Box {
                                IconButton(onClick = { menuOpen = true }) {
                                    Icon(Icons.Outlined.MoreVert, contentDescription = "Options")
                                }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    DropdownMenuItem(text = { Text("Select") }, onClick = { menuOpen = false; vm.toggleBrowserSelection(entry.path) })
                                    DropdownMenuItem(text = { Text(s.fileInfo) }, leadingIcon = { Icon(Icons.Outlined.Info, null) }, onClick = { menuOpen = false; infoTarget = entry })
                                    DropdownMenuItem(text = { Text(s.rename) }, leadingIcon = { Icon(Icons.Outlined.DriveFileRenameOutline, null) }, onClick = { menuOpen = false; renameTarget = entry })
                                    if (entry.source == FileSource.INTERNAL) {
                                        DropdownMenuItem(text = { Text("Copy") }, leadingIcon = { Icon(Icons.Outlined.ContentCopy, null) }, onClick = { menuOpen = false; clipboardPath = entry.path to false; vm.toast("Disalin — buka folder tujuan lalu Paste") })
                                        DropdownMenuItem(text = { Text("Move") }, leadingIcon = { Icon(Icons.Outlined.DriveFileMove, null) }, onClick = { menuOpen = false; clipboardPath = entry.path to true; vm.toast("Dipilih untuk dipindah — buka folder tujuan") })
                                        if (!entry.isDirectory) {
                                            DropdownMenuItem(text = { Text(s.duplicate) }, onClick = {
                                                menuOpen = false
                                                vm.repo.duplicateInternalFile(entry.path).onSuccess { vm.refreshFileBrowser(); vm.toast("Diduplikasi: ${it.name}") }
                                            })
                                        }
                                    }
                                    if (!entry.isDirectory) {
                                        DropdownMenuItem(text = { Text(s.share) }, leadingIcon = { Icon(Icons.Outlined.Share, null) }, onClick = {
                                            menuOpen = false
                                            val text = vm.repo.readFileText(entry.path, entry.source).getOrDefault("")
                                            vm.shareFileOrText(entry.name, text, entry.path, entry.source)
                                        })
                                    }
                                    DropdownMenuItem(text = { Text(s.delete) }, leadingIcon = { Icon(Icons.Outlined.Delete, null) }, onClick = {
                                        menuOpen = false
                                        if (settings.confirmBeforeDelete) deleteTarget = entry
                                        else {
                                            vm.repo.deleteEntry(entry.path, entry.source)
                                            vm.refreshFileBrowser()
                                        }
                                    })
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNewFile) {
        AxTextInputDialog(
            title = s.newFile,
            label = "file.html",
            initialValue = "new.html",
            confirmText = s.create,
            cancelText = s.cancel,
            onConfirm = { name ->
                showNewFile = false
                if (state.source == FileSource.INTERNAL) {
                    vm.createNewFileInWorkspace(name, "", File(state.currentPath))
                } else {
                    vm.createNewScratchTab(name)
                }
            },
            onDismiss = { showNewFile = false },
        )
    }

    if (showNewFolder) {
        AxTextInputDialog(
            title = s.newFolder,
            label = "assets / src",
            initialValue = "assets",
            confirmText = s.create,
            cancelText = s.cancel,
            onConfirm = { name ->
                showNewFolder = false
                vm.createFolderInCurrentDir(name)
            },
            onDismiss = { showNewFolder = false },
        )
    }

    renameTarget?.let { t ->
        AxTextInputDialog(
            title = s.rename,
            label = t.name,
            initialValue = t.name,
            confirmText = s.confirm,
            cancelText = s.cancel,
            onConfirm = { newName ->
                renameTarget = null
                vm.repo.renameEntry(t.path, t.source, newName)
                    .onSuccess { vm.refreshFileBrowser(); vm.toast("Diubah ke $newName") }
                    .onFailure { vm.toast("Gagal: ${it.message}") }
            },
            onDismiss = { renameTarget = null },
        )
    }

    deleteTarget?.let { t ->
        AxConfirmDialog(
            title = s.confirmDeleteTitle,
            message = "${t.name}\n${s.confirmDeleteMsg}",
            confirmText = s.delete,
            cancelText = s.cancel,
            onConfirm = {
                deleteTarget = null
                vm.repo.deleteEntry(t.path, t.source)
                vm.refreshFileBrowser()
            },
            onDismiss = { deleteTarget = null },
        )
    }

    infoTarget?.let { t ->
        val fmtDate = SimpleDateFormat("dd MMM yyyy HH:mm:ss", Locale.getDefault()).format(Date(t.lastModified))
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(s.fileInfo) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Name: ${t.name}", style = MaterialTheme.typography.bodySmall)
                    Text("Type: ${if (t.isDirectory) "Directory" else t.extension.uppercase().ifBlank { "File" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${formatBytesCompact(t.sizeBytes)} (${t.sizeBytes} bytes)", style = MaterialTheme.typography.bodySmall)
                    Text("Modified: $fmtDate", style = MaterialTheme.typography.bodySmall)
                    Text("Source: ${t.source.name}", style = MaterialTheme.typography.bodySmall)
                    Text("Path: ${t.path}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = {
                TextButton(onClick = { infoTarget = null }) { Text(s.close) }
            },
        )
    }
}
