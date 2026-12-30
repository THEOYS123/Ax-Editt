package com.ax.edit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Unarchive
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ax.edit.data.ProjectRecord
import com.ax.edit.data.ProjectTemplate
import com.ax.edit.data.ProjectTemplates
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxConfirmDialog
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxSectionHeader
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors

@Composable
fun ProjectsScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onOpenPreview: () -> Unit,
    onImportZipPicker: () -> Unit,
    onExportZipPicker: (String) -> Unit,
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val projects by vm.projects.collectAsState()
    val settings by vm.settings.collectAsState()

    var selectedTemplate by remember { mutableStateOf<ProjectTemplate?>(null) }
    var projectNameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ProjectRecord?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("projects_screen"),
    ) {
        AxTopBar(
            title = s.projects,
            subtitle = "${projects.size} workspace projects",
            onBack = onBack,
            actions = {
                IconButton(onClick = onImportZipPicker) {
                    Icon(Icons.Outlined.Unarchive, contentDescription = s.importZip)
                }
            },
        )

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { AxSectionHeader(title = s.selectTemplate) }
            items(ProjectTemplates.all, key = { it.id }) { tpl ->
                AxPanel(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = {
                        projectNameInput = tpl.name
                        selectedTemplate = tpl
                    },
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(tpl.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                if (s.code == "en") tpl.descriptionEn else tpl.descriptionId,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "${tpl.files.size} files • main: ${tpl.mainFile}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.Outlined.Add, contentDescription = s.create)
                    }
                }
            }

            item {
                Spacer(Modifier.height(6.dp))
                AxSectionHeader(title = s.recentProjects)
            }

            if (projects.isEmpty()) {
                item {
                    AxEmptyState(
                        icon = Icons.Outlined.Workspaces,
                        message = s.noProjects,
                    )
                }
            } else {
                items(projects, key = { it.id }) { proj ->
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    val stats = androidx.compose.runtime.remember(proj.id, proj.rootPath, proj.fileCount) {
                                        vm.computeProjectStats(proj)
                                    }
                                    Text(proj.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${stats.fileCount} files • ${stats.folderCount} folders • " +
                                            "${com.ax.edit.engine.LargeDocument.formatBytes(stats.totalBytes)} • ${proj.mainFile}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                AxBadge(proj.templateId.uppercase())
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                IconButton(onClick = { vm.openProjectInExplorer(proj) }) {
                                    Icon(Icons.Outlined.FolderOpen, contentDescription = "Browse")
                                }
                                IconButton(onClick = {
                                    vm.preparePreviewForActiveTabOrProject(proj.rootPath)
                                    onOpenPreview()
                                }) {
                                    Icon(Icons.Outlined.Public, contentDescription = s.preview)
                                }
                                IconButton(onClick = { onExportZipPicker(proj.rootPath) }) {
                                    Icon(Icons.Outlined.Archive, contentDescription = s.exportZip)
                                }
                                IconButton(onClick = { vm.shareProjectZip(proj.rootPath, proj.name) }) {
                                    Icon(Icons.Outlined.Share, contentDescription = s.share)
                                }
                                IconButton(onClick = {
                                    if (settings.confirmBeforeDelete) deleteTarget = proj
                                    else vm.deleteProject(proj)
                                }) {
                                    Icon(Icons.Outlined.Delete, contentDescription = s.delete)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedTemplate?.let { tpl ->
        AlertDialog(
            onDismissRequest = { selectedTemplate = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(s.createProject) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tpl.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(
                        value = projectNameInput,
                        onValueChange = { projectNameInput = it },
                        label = { Text(s.projectName) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val name = projectNameInput.ifBlank { tpl.name }
                        selectedTemplate = null
                        vm.createProject(name, tpl)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) { Text(s.create) }
            },
            dismissButton = {
                TextButton(onClick = { selectedTemplate = null }) { Text(s.cancel) }
            },
        )
    }

    deleteTarget?.let { p ->
        AxConfirmDialog(
            title = s.confirmDeleteTitle,
            message = "${p.name}\n${s.confirmDeleteMsg}",
            confirmText = s.delete,
            cancelText = s.cancel,
            onConfirm = {
                deleteTarget = null
                vm.deleteProject(p)
            },
            onDismiss = { deleteTarget = null },
        )
    }
}
