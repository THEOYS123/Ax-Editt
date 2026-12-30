package com.ax.edit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ax.edit.data.CodeLanguage
import com.ax.edit.data.SnippetItem
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SnippetsScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onInsertedNavigateEditor: () -> Unit,
) {
    val s = LocalAxStrings.current
    val snippets by vm.snippets.collectAsState()

    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("ALL") }
    var editingSnippet by remember { mutableStateOf<SnippetItem?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var importJsonInput by remember { mutableStateOf("") }

    val categories by remember(snippets) {
        derivedStateOf { listOf("ALL") + snippets.map { it.category }.distinct().sorted() }
    }

    val filtered by remember(snippets, search, selectedCategory) {
        derivedStateOf {
            snippets.filter { item ->
                val mc = selectedCategory == "ALL" || item.category == selectedCategory
                val mq = search.isBlank() ||
                    item.title.contains(search, true) ||
                    item.language.contains(search, true) ||
                    item.code.contains(search, true)
                mc && mq
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("snippets_screen"),
    ) {
        AxTopBar(
            title = s.snippets,
            subtitle = "${snippets.size} items",
            onBack = onBack,
            actions = {
                IconButton(onClick = { showImportDialog = true }) {
                    Icon(Icons.Outlined.Download, contentDescription = "Import JSON")
                }
                IconButton(onClick = { vm.copyText("Snippets JSON", vm.exportSnippetsText()) }) {
                    Icon(Icons.Outlined.Upload, contentDescription = "Export JSON")
                }
                IconButton(onClick = { showCreateDialog = true }) {
                    Icon(Icons.Outlined.Add, contentDescription = s.create)
                }
            },
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text(s.search) },
                leadingIcon = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(18.dp)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                categories.forEach { cat ->
                    AxBadge(
                        text = if (cat == "ALL") s.allFiles else cat,
                        inverted = selectedCategory == cat,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { selectedCategory = cat },
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            items(filtered, key = { it.id }) { item ->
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
                                Text(item.title, style = MaterialTheme.typography.titleSmall)
                                if (item.description.isNotBlank()) {
                                    Text(item.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                AxBadge(item.language)
                                AxBadge(item.category)
                            }
                        }
                        Text(
                            text = item.code.lines().take(5).joinToString("\n"),
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(8.dp),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = {
                                if (vm.activeTab == null) {
                                    val ext = CodeLanguage.fromName(item.language)?.extensions?.firstOrNull() ?: "txt"
                                    vm.createNewScratchTab("snippet.$ext", item.code)
                                } else {
                                    vm.insertAtCursor(item.code)
                                }
                                onInsertedNavigateEditor()
                            }) {
                                Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(16.dp))
                                Text(" ${s.insertToEditor}")
                            }
                            Row {
                                IconButton(onClick = { vm.copyText(item.title, item.code) }) {
                                    Icon(Icons.Outlined.ContentCopy, contentDescription = s.copy)
                                }
                                if (!item.isBuiltIn) {
                                    IconButton(onClick = { editingSnippet = item }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = { vm.deleteSnippet(item) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = s.delete)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateDialog || editingSnippet != null) {
        val base = editingSnippet
        var title by remember(base) { mutableStateOf(base?.title ?: "") }
        var category by remember(base) { mutableStateOf(base?.category ?: "Custom") }
        var language by remember(base) { mutableStateOf(base?.language ?: "JavaScript") }
        var code by remember(base) { mutableStateOf(base?.code ?: "") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false; editingSnippet = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text(if (base == null) s.create else "Edit Snippet") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(category, { category = it }, label = { Text("Category") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(language, { language = it }, label = { Text("Language") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(code, { code = it }, label = { Text("Code") }, minLines = 4, maxLines = 8, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (title.isNotBlank() && code.isNotBlank()) {
                            vm.addOrUpdateSnippet(
                                SnippetItem(
                                    id = base?.id ?: "",
                                    title = title.trim(),
                                    category = category.trim().ifBlank { "Custom" },
                                    language = language.trim().ifBlank { "Plain Text" },
                                    code = code,
                                )
                            )
                            showCreateDialog = false
                            editingSnippet = null
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) { Text(s.save) }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false; editingSnippet = null }) { Text(s.cancel) }
            },
        )
    }

    if (showImportDialog) {
        AlertDialog(
            onDismissRequest = { showImportDialog = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Import Snippets JSON") },
            text = {
                OutlinedTextField(
                    value = importJsonInput,
                    onValueChange = { importJsonInput = it },
                    label = { Text("[{\"title\":\"...\",\"code\":\"...\"}]") },
                    minLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    vm.importSnippetsFromJson(importJsonInput)
                    showImportDialog = false
                    importJsonInput = ""
                }) { Text("Import") }
            },
            dismissButton = {
                TextButton(onClick = { showImportDialog = false }) { Text(s.cancel) }
            },
        )
    }
}
