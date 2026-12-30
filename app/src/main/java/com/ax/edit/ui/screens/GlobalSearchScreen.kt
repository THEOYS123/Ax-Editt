package com.ax.edit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily

@Composable
fun GlobalSearchScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
) {
    val s = LocalAxStrings.current
    val results by vm.globalSearchResults.collectAsState()
    val searching by vm.isSearching.collectAsState()

    var query by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var caseSensitive by remember { mutableStateOf(false) }
    var wholeWord by remember { mutableStateOf(false) }
    var useRegex by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("global_search_screen"),
    ) {
        AxTopBar(
            title = s.search,
            subtitle = "${results.size} matches",
            onBack = onBack,
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text(s.searchInFiles) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = replaceText,
                onValueChange = { replaceText = it },
                label = { Text(s.replace) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                AxBadge(s.caseSensitive, inverted = caseSensitive, modifier = Modifier.minimumInteractiveComponentSize().clickable { caseSensitive = !caseSensitive })
                AxBadge(s.wholeWord, inverted = wholeWord, modifier = Modifier.minimumInteractiveComponentSize().clickable { wholeWord = !wholeWord })
                AxBadge(s.useRegex, inverted = useRegex, modifier = Modifier.minimumInteractiveComponentSize().clickable { useRegex = !useRegex })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { vm.runGlobalSearch(query, caseSensitive, wholeWord, useRegex) },
                    modifier = Modifier.weight(1f),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(Icons.Outlined.Search, null)
                    Text(" ${s.find}")
                }
                OutlinedButton(
                    onClick = { vm.replaceAcrossWorkspace(query, replaceText, caseSensitive, wholeWord, useRegex) },
                    enabled = query.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(s.replaceAll)
                }
            }
        }

        if (searching) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (results.isEmpty()) {
                item {
                    AxEmptyState(icon = Icons.Outlined.Search, message = s.noResults)
                }
            } else {
                items(results) { match ->
                    AxPanel(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            vm.openFileInTab(match.filePath, match.fileName, match.source, match.projectId, jumpLine = match.lineNumber)
                        },
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(match.fileName, style = MaterialTheme.typography.titleSmall)
                                AxBadge("Ln ${match.lineNumber}")
                            }
                            Text(
                                match.linePreview,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                            )
                        }
                    }
                }
            }
        }
    }
}
