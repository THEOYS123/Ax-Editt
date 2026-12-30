package com.ax.edit.ui.screens

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.ax.edit.engine.DevToolId
import com.ax.edit.engine.DeveloperToolsEngine
import com.ax.edit.engine.EditorOperations
import com.ax.edit.engine.JsonLite
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxPanel
import com.ax.edit.ui.components.AxTopBar
import com.ax.edit.ui.components.formatBytesCompact
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.JetBrainsMonoFontFamily
import com.ax.edit.ui.theme.LocalAxColors

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DevToolsScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
    onInsertedEditor: () -> Unit,
) {
    val s = LocalAxStrings.current
    var activeTool by remember { mutableStateOf<DevToolId?>(null) }
    var selectedCategory by remember { mutableStateOf("ALL") }

    BackHandler(enabled = activeTool != null) {
        activeTool = null
    }

    if (activeTool == null) {
        val categories = remember { listOf("ALL") + DevToolId.entries.map { it.category }.distinct() }
        val tools = remember(selectedCategory) {
            if (selectedCategory == "ALL") DevToolId.entries else DevToolId.entries.filter { it.category == selectedCategory }
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .testTag("devtools_screen"),
        ) {
            AxTopBar(
                title = s.devTools,
                subtitle = "${DevToolId.entries.size} offline utilities",
                onBack = onBack,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 8.dp),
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
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(tools, key = { it.name }) { tool ->
                    AxPanel(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { activeTool = tool },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(Icons.Outlined.Build, contentDescription = null, modifier = Modifier.size(20.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(tool.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    if (s.code == "en") tool.descriptionEn else tool.descriptionId,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            AxBadge(tool.category)
                        }
                    }
                }
            }
        }
    } else {
        val tool = activeTool!!
        var inputA by remember(tool) { mutableStateOf(vm.activeTab?.content ?: sampleForTool(tool)) }
        var inputB by remember(tool) { mutableStateOf("") }
        var output by remember(tool) { mutableStateOf("") }
        var modeOption by remember(tool) {
            mutableStateOf(
                when (tool) {
                    DevToolId.CASE_CONVERTER -> "UPPER"
                    DevToolId.LINE_SORTER -> "ASC"
                    DevToolId.ENCODING_CONVERTER -> "ISO-8859-1"
                    else -> ""
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            AxTopBar(
                title = tool.title,
                subtitle = if (s.code == "en") tool.descriptionEn else tool.descriptionId,
                onBack = { activeTool = null },
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { inputA = vm.activeTab?.content ?: "" }) {
                        Text(s.loadFromEditor)
                    }
                    if (output.isNotEmpty() && tool != DevToolId.HTML_PREVIEW) {
                        OutlinedButton(onClick = { vm.copyText(tool.title, output) }) {
                            Icon(Icons.Outlined.ContentCopy, null, modifier = Modifier.size(16.dp))
                            Text(" ${s.copy}")
                        }
                    }
                }

                // Mode chips for multi-option tools
                when (tool) {
                    DevToolId.CASE_CONVERTER -> {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("UPPER", "lower", "Title Case", "camelCase", "snake_case", "kebab-case").forEach { m ->
                                AxBadge(m, inverted = modeOption == m, modifier = Modifier.minimumInteractiveComponentSize().clickable { modeOption = m })
                            }
                        }
                    }
                    DevToolId.LINE_SORTER -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ASC", "DESC").forEach { m ->
                                AxBadge(m, inverted = modeOption == m, modifier = Modifier.minimumInteractiveComponentSize().clickable { modeOption = m })
                            }
                        }
                    }
                    DevToolId.ENCODING_CONVERTER -> {
                        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("UTF-8", "ISO-8859-1", "US-ASCII", "UTF-16").forEach { m ->
                                AxBadge(m, inverted = modeOption == m, modifier = Modifier.minimumInteractiveComponentSize().clickable { modeOption = m })
                            }
                        }
                    }
                    else -> {}
                }

                OutlinedTextField(
                    value = inputA,
                    onValueChange = { inputA = it },
                    label = { Text(if (tool == DevToolId.DIFF_CHECKER) "Original" else s.input) },
                    minLines = 5,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )

                if (tool == DevToolId.DIFF_CHECKER) {
                    OutlinedTextField(
                        value = inputB,
                        onValueChange = { inputB = it },
                        label = { Text("Modified") },
                        minLines = 5,
                        maxLines = 10,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                Button(
                    onClick = {
                        output = runTool(tool, inputA, inputB, modeOption, vm)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("devtool_run_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Icon(Icons.Outlined.PlayArrow, null)
                    Text(" ${s.run}")
                }

                if (tool == DevToolId.HTML_PREVIEW) {
                    val htmlBorder = LocalAxColors.current.border
                    var previewCrashed by remember(tool) { mutableStateOf(false) }
                    var useSwLayer by remember(tool) { mutableStateOf(false) }
                    var previewGen by remember(tool) { mutableIntStateOf(0) }
                    val htmlToRender = output.ifEmpty { inputA }
                    var lastHtml by remember(tool, previewGen) { mutableStateOf(htmlToRender) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(320.dp)
                            .background(MaterialTheme.colorScheme.surface)
                            .border(1.dp, htmlBorder),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (previewCrashed) {
                            OutlinedButton(onClick = {
                                previewCrashed = false
                                previewGen++
                            }) {
                                Text("Reload HTML Preview")
                            }
                        } else {
                            key(previewGen) {
                                AndroidView(
                                    modifier = Modifier.fillMaxSize(),
                                    factory = { ctx ->
                                        WebView(ctx).apply {
                                            if (useSwLayer) {
                                                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                            }
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                                            }
                                            this.settings.javaScriptEnabled = true
                                            this.settings.allowFileAccess = false
                                            this.settings.allowContentAccess = false
                                            webViewClient = object : WebViewClient() {
                                                override fun onRenderProcessGone(
                                                    view: WebView?,
                                                    detail: RenderProcessGoneDetail?,
                                                ): Boolean {
                                                    useSwLayer = true
                                                    previewCrashed = true
                                                    view?.let { dead ->
                                                        runCatching {
                                                            dead.stopLoading()
                                                            (dead.parent as? android.view.ViewGroup)?.removeView(dead)
                                                            dead.destroy()
                                                        }
                                                    }
                                                    return true
                                                }
                                            }
                                            lastHtml = htmlToRender
                                            loadDataWithBaseURL(null, htmlToRender, "text/html", "UTF-8", null)
                                        }
                                    },
                                    update = { wv ->
                                        if (htmlToRender != lastHtml) {
                                            lastHtml = htmlToRender
                                            wv.loadDataWithBaseURL(null, htmlToRender, "text/html", "UTF-8", null)
                                        }
                                    },
                                    onRelease = { wv ->
                                        runCatching {
                                            wv.stopLoading()
                                            wv.webViewClient = WebViewClient()
                                            wv.loadUrl("about:blank")
                                            wv.removeAllViews()
                                            wv.destroy()
                                        }
                                    },
                                )
                            }
                        }
                    }
                } else if (output.isNotEmpty()) {
                    AxPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(s.output, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(
                                text = output,
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = JetBrainsMonoFontFamily,
                            )
                            OutlinedButton(onClick = {
                                if (vm.activeTab == null) vm.createNewScratchTab("output.txt", output)
                                else vm.insertAtCursor(output)
                                onInsertedEditor()
                            }) {
                                Text(s.insertToEditor)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun runTool(tool: DevToolId, inputA: String, inputB: String, mode: String, vm: AxViewModel): String = when (tool) {
    DevToolId.JSON_FORMATTER -> JsonLite.format(inputA, 2).getOrElse { "Error: ${it.message}" }
    DevToolId.JSON_VALIDATOR -> JsonLite.validate(inputA).let { if (it.isValid) "VALID: ${it.message}" else "INVALID: ${it.message}" }
    DevToolId.HTML_FORMATTER -> DeveloperToolsEngine.formatHtml(inputA)
    DevToolId.HTML_PREVIEW -> inputA
    DevToolId.CSS_FORMATTER -> DeveloperToolsEngine.formatCss(inputA)
    DevToolId.CSS_MINIFIER -> DeveloperToolsEngine.minifyCss(inputA)
    DevToolId.JS_MINIFIER -> DeveloperToolsEngine.minifyJs(inputA)
    DevToolId.BASE64_ENCODE -> DeveloperToolsEngine.base64Encode(inputA)
    DevToolId.BASE64_DECODE -> DeveloperToolsEngine.base64Decode(inputA).getOrElse { "Invalid Base64: ${it.message}" }
    DevToolId.URL_ENCODE -> DeveloperToolsEngine.urlEncode(inputA)
    DevToolId.URL_DECODE -> DeveloperToolsEngine.urlDecode(inputA).getOrElse { "Invalid URL: ${it.message}" }
    DevToolId.TEXT_FORMATTER -> DeveloperToolsEngine.formatText(inputA)
    DevToolId.LINE_SORTER -> DeveloperToolsEngine.sortLines(inputA, descending = mode == "DESC")
    DevToolId.DUPLICATE_REMOVER -> {
        val (out, removed) = DeveloperToolsEngine.removeDuplicateLines(inputA)
        "Removed $removed duplicate line(s)\n---\n$out"
    }
    DevToolId.WHITESPACE_CLEANER -> DeveloperToolsEngine.cleanWhitespace(inputA)
    DevToolId.CASE_CONVERTER -> DeveloperToolsEngine.convertCase(inputA, mode)
    DevToolId.CHAR_COUNTER -> DeveloperToolsEngine.characterReport(inputA)
    DevToolId.WORD_COUNTER -> DeveloperToolsEngine.wordReport(inputA)
    DevToolId.DIFF_CHECKER -> DeveloperToolsEngine.computeDiff(inputA, inputB)
    DevToolId.HASH_CALCULATOR -> DeveloperToolsEngine.hashAll(inputA)
    DevToolId.FILE_INFO -> {
        val t = vm.activeTab
        val stats = EditorOperations.computeStats(inputA, 0)
        buildString {
            appendLine("File       : ${t?.fileName ?: "(input buffer)"}")
            appendLine("Extension  : ${t?.extension?.uppercase()?.ifBlank { "NONE" } ?: "—"}")
            appendLine("Language   : ${t?.activeLanguage?.displayName ?: "—"}")
            appendLine("Encoding   : ${t?.encoding ?: "UTF-8"}")
            appendLine("Line ending: ${stats.lineEnding}")
            appendLine("Size       : ${formatBytesCompact(inputA.toByteArray().size.toLong())} (${inputA.toByteArray().size} bytes)")
            appendLine("Lines      : ${stats.lines}")
            appendLine("Words      : ${stats.words}")
            appendLine("Chars      : ${stats.characters}")
        }.trimEnd()
    }
    DevToolId.ENCODING_CONVERTER -> DeveloperToolsEngine.convertEncodingPreview(
        input = inputA,
        fromCharset = vm.activeTab?.encoding ?: "UTF-8",
        toCharset = mode.ifBlank { "ISO-8859-1" },
    )
}

private fun sampleForTool(tool: DevToolId): String = when (tool) {
    DevToolId.JSON_FORMATTER, DevToolId.JSON_VALIDATOR -> """{"app":"Ax-Edit","version":"1.0.0","offline":true}"""
    DevToolId.HTML_FORMATTER, DevToolId.HTML_PREVIEW -> "<div><h1>Ax-Edit</h1><p>Preview snippet</p></div>"
    DevToolId.CSS_FORMATTER, DevToolId.CSS_MINIFIER -> "body { background: #090909; color: #fff; }"
    DevToolId.JS_MINIFIER -> "// comment\nfunction greet(name) {\n  return 'Hi ' + name;\n}"
    else -> ""
}
