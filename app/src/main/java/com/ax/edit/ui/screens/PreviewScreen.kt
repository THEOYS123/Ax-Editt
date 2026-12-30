package com.ax.edit.ui.screens

import android.annotation.SuppressLint
import android.os.Build
import android.view.View
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.viewinterop.AndroidView
import com.ax.edit.data.LivePreviewMode
import com.ax.edit.data.PreviewServerState
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.AxBadge
import com.ax.edit.ui.components.AxEmptyState
import com.ax.edit.ui.components.AxTopBar
import kotlinx.coroutines.delay
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.theme.LocalAxColors
import com.ax.edit.ui.theme.LocalAxMotion

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PreviewScreen(
    vm: AxViewModel,
    onBack: () -> Unit,
) {
    val s = LocalAxStrings.current
    val border = LocalAxColors.current.border
    val motion = LocalAxMotion.current
    val serverState by vm.serverState.collectAsState()
    val settings by vm.settings.collectAsState()
    val projects by vm.projects.collectAsState()
    val htmlFiles by vm.previewHtmlFiles.collectAsState()
    val projectRoot by vm.previewProjectRoot.collectAsState()
    val previewSource by vm.previewSource.collectAsState()
    val previewRootName by vm.previewRootName.collectAsState()
    val reloadSignal by vm.previewReloadSignal.collectAsState()

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var rendererCrashed by remember { mutableStateOf(false) }
    var useSoftwareLayer by remember { mutableStateOf(false) }
    var webViewGeneration by remember { mutableIntStateOf(0) }
    var lastLoadedUrl by remember { mutableStateOf<String?>(null) }
    var lastHandledReload by remember { mutableLongStateOf(reloadSignal) }
    var isFullscreen by remember { mutableStateOf(settings.previewFullscreenDefault) }
    var showFilePicker by remember { mutableStateOf(false) }
    var showModeMenu by remember { mutableStateOf(false) }
    var showConsole by remember { mutableStateOf(false) }
    var showServerInfo by remember { mutableStateOf(false) }
    var showProjectSelector by remember { mutableStateOf(false) }
    var consoleLogs by remember { mutableStateOf<List<String>>(emptyList()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(serverState is PreviewServerState.Running) {
        while (serverState is PreviewServerState.Running) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    BackHandler(enabled = isFullscreen) {
        isFullscreen = false
    }

    LaunchedEffect(Unit) {
        if (serverState is PreviewServerState.Stopped) {
            vm.preparePreviewForActiveTabOrProject()
        }
    }

    LaunchedEffect(reloadSignal, serverState, rendererCrashed) {
        val running = serverState as? PreviewServerState.Running ?: return@LaunchedEffect
        if (rendererCrashed) return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        val urlChanged = running.url != lastLoadedUrl
        val explicitReload = reloadSignal != lastHandledReload
        if (urlChanged || explicitReload) {
            lastLoadedUrl = running.url
            lastHandledReload = reloadSignal
            if (urlChanged) {
                wv.loadUrl(running.url)
            } else {
                wv.reload()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("preview_screen"),
    ) {
        if (!isFullscreen) {
            val subtitle = when (val st = serverState) {
                is PreviewServerState.Running -> {
                    val srcLabel = if (st.source.name == "SAF") "SAF" else "LOCAL"
                    "${s.serverRunning} • $srcLabel • :${st.port} • ${st.activeFile}"
                }
                is PreviewServerState.Error -> "Error: ${st.message}"
                PreviewServerState.Stopped -> s.serverStopped
            }
            AxTopBar(
                title = previewRootName.ifBlank { "Localhost ${s.preview}" },
                subtitle = subtitle,
                onBack = onBack,
                actions = {
                    val running = serverState is PreviewServerState.Running
                    IconButton(
                        onClick = { showProjectSelector = true },
                        modifier = Modifier.testTag("preview_select_project"),
                    ) {
                        Icon(Icons.Outlined.FolderOpen, contentDescription = "Pilih Proyek")
                    }
                    IconButton(
                        onClick = { showServerInfo = !showServerInfo },
                        modifier = Modifier.testTag("preview_server_info_toggle"),
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = "Info Server")
                    }
                    IconButton(
                        onClick = {
                            if (running) vm.stopLocalServer()
                            else vm.preparePreviewForActiveTabOrProject(projectRoot, previewSource)
                        },
                        modifier = Modifier.testTag("preview_start_stop"),
                    ) {
                        Icon(
                            if (running) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                            contentDescription = if (running) s.stopServer else s.startServer,
                        )
                    }
                    IconButton(
                        onClick = { isFullscreen = true },
                        modifier = Modifier.testTag("preview_fullscreen"),
                    ) {
                        Icon(Icons.Outlined.Fullscreen, contentDescription = s.fullscreen)
                    }
                },
            )

            // URL & Toolbar Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val running = serverState as? PreviewServerState.Running
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(
                            if (running != null) MaterialTheme.colorScheme.onBackground
                            else MaterialTheme.colorScheme.outline
                        ),
                )
                Text(
                    text = running?.url ?: "http://127.0.0.1:----/",
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Box {
                    AxBadge(
                        text = if (s.code == "en") settings.previewMode.labelEn else settings.previewMode.labelId,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { showModeMenu = true },
                    )
                    DropdownMenu(expanded = showModeMenu, onDismissRequest = { showModeMenu = false }) {
                        LivePreviewMode.entries.forEach { mode ->
                            DropdownMenuItem(
                                text = { Text(if (s.code == "en") mode.labelEn else mode.labelId) },
                                onClick = {
                                    showModeMenu = false
                                    vm.updateSettings { it.copy(previewMode = mode) }
                                },
                            )
                        }
                    }
                }
                if (htmlFiles.isNotEmpty()) {
                    Box {
                        val activeEntry = (serverState as? PreviewServerState.Running)?.activeFile
                            ?.substringAfterLast('/')
                            ?.takeIf { it.isNotBlank() } ?: "HTML"
                        AxBadge(
                            text = "$activeEntry ▾",
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable { showFilePicker = true }
                                .testTag("preview_entry_picker"),
                        )
                        DropdownMenu(expanded = showFilePicker, onDismissRequest = { showFilePicker = false }) {
                            htmlFiles.forEach { rel ->
                                val isCurrent = (serverState as? PreviewServerState.Running)?.activeFile == rel
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (isCurrent) "● $rel" else rel,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    onClick = {
                                        showFilePicker = false
                                        projectRoot?.let { vm.startLocalServer(it, rel, previewSource) }
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Navigation & Actions Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = s.back)
                }
                IconButton(onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = s.forward)
                }
                IconButton(onClick = { webViewRef?.reload() }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = s.refresh)
                }
                IconButton(onClick = {
                    (serverState as? PreviewServerState.Running)?.let { webViewRef?.loadUrl(it.url) }
                }) {
                    Icon(Icons.Outlined.Home, contentDescription = s.home)
                }
                IconButton(onClick = {
                    val running = serverState as? PreviewServerState.Running
                    vm.preparePreviewForActiveTabOrProject(projectRoot, previewSource, running?.activeFile)
                }) {
                    Icon(Icons.Outlined.Sync, contentDescription = s.reloadProject)
                }
                IconButton(onClick = {
                    (serverState as? PreviewServerState.Running)?.let { vm.copyText("Localhost URL", it.url) }
                }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = s.copyUrl)
                }
                IconButton(onClick = {
                    (serverState as? PreviewServerState.Running)?.let { vm.openExternalUrl(it.url) }
                }) {
                    Icon(Icons.Outlined.OpenInBrowser, contentDescription = s.openInBrowser)
                }
                IconButton(
                    onClick = { showConsole = !showConsole },
                    modifier = Modifier.testTag("preview_console_toggle"),
                ) {
                    Icon(
                        Icons.Outlined.Terminal,
                        contentDescription = "Console (${consoleLogs.size})",
                        tint = if (showConsole) MaterialTheme.colorScheme.onBackground else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            HorizontalDivider(color = border)
            AnimatedVisibility(
                visible = showServerInfo,
                enter = expandVertically(tween(motion.shortMs)) + fadeIn(tween(motion.shortMs)),
                exit = shrinkVertically(tween(motion.shortMs)) + fadeOut(tween(motion.shortMs)),
            ) {
                val running = serverState as? PreviewServerState.Running
                val uptimeSec = running?.let { ((nowMillis - it.startedAtMillis).coerceAtLeast(0L) / 1000L) } ?: 0L
                val uptimeLabel = if (running != null) {
                    val m = uptimeSec / 60
                    val sec = uptimeSec % 60
                    "${m}m ${sec}s"
                } else "—"
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    ServerInfoLine("Proyek", previewRootName.ifBlank { "Workspace" })
                    ServerInfoLine("Status Server", if (running != null) "Active (127.0.0.1 loopback)" else "Stopped")
                    ServerInfoLine("Alamat / URL", running?.url ?: "—")
                    ServerInfoLine("Port", running?.port?.toString() ?: "—")
                    ServerInfoLine("Entry Point", running?.activeFile ?: "—")
                    ServerInfoLine("Root Path", running?.rootPath ?: projectRoot ?: "—")
                    ServerInfoLine("Uptime", uptimeLabel)
                }
            }
        }

        AnimatedVisibility(
            visible = isLoading,
            enter = fadeIn(tween(motion.shortMs)),
            exit = fadeOut(tween(motion.shortMs)),
        ) {
            LinearProgressIndicator(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.onBackground,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
            )
        }

        if (errorMsg != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text("Preview Error: $errorMsg", style = MaterialTheme.typography.labelSmall)
            }
        }

        // Main WebView or Stopped State
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (val st = serverState) {
                is PreviewServerState.Running -> {
                    if (rendererCrashed) {
                        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                            AxEmptyState(
                                icon = Icons.Outlined.Refresh,
                                message = "WebView renderer berhenti sementara. Ketuk muat ulang untuk melanjutkan dalam mode aman.",
                                actionLabel = s.refresh,
                                onAction = {
                                    rendererCrashed = false
                                    errorMsg = null
                                    lastLoadedUrl = null
                                    webViewGeneration++
                                },
                            )
                        }
                    } else {
                        key(webViewGeneration) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        if (useSoftwareLayer) {
                                            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                        }
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_BOUND, true)
                                        }
                                        // Hardened WebView configuration: loopback only, no file://, no native JS bridge
                                        this.settings.javaScriptEnabled = settingsRef(vm)
                                        this.settings.domStorageEnabled = true
                                        this.settings.allowFileAccess = false
                                        this.settings.allowContentAccess = false
                                        @Suppress("DEPRECATION")
                                        this.settings.allowFileAccessFromFileURLs = false
                                        @Suppress("DEPRECATION")
                                        this.settings.allowUniversalAccessFromFileURLs = false
                                        this.settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        this.settings.setSupportZoom(true)
                                        this.settings.builtInZoomControls = true
                                        this.settings.displayZoomControls = false
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                                if (msg != null) {
                                                    val line = "[${msg.messageLevel().name}] ${msg.message()} (:${msg.lineNumber()})"
                                                    consoleLogs = (consoleLogs + line).takeLast(60)
                                                }
                                                return true
                                            }
                                        }
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                                isLoading = true
                                                errorMsg = null
                                            }

                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                isLoading = false
                                            }

                                            override fun onReceivedError(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                                error: WebResourceError?,
                                            ) {
                                                if (request?.isForMainFrame == true) {
                                                    isLoading = false
                                                    errorMsg = error?.description?.toString()
                                                }
                                            }

                                            override fun onRenderProcessGone(
                                                view: WebView?,
                                                detail: RenderProcessGoneDetail?,
                                            ): Boolean {
                                                isLoading = false
                                                useSoftwareLayer = true
                                                rendererCrashed = true
                                                errorMsg = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && detail?.didCrash() == true) {
                                                    "Renderer crashed — safe mode ready"
                                                } else {
                                                    "Renderer stopped — tap refresh to recover"
                                                }
                                                view?.let { dead ->
                                                    if (webViewRef === dead) webViewRef = null
                                                    runCatching {
                                                        dead.stopLoading()
                                                        (dead.parent as? android.view.ViewGroup)?.removeView(dead)
                                                        dead.destroy()
                                                    }
                                                }
                                                return true
                                            }

                                            override fun shouldOverrideUrlLoading(
                                                view: WebView?,
                                                request: WebResourceRequest?,
                                            ): Boolean {
                                                val uri = request?.url ?: return true
                                                val scheme = uri.scheme?.lowercase() ?: return true
                                                val host = uri.host
                                                if ((scheme == "http" || scheme == "https") && (host == "127.0.0.1" || host == "localhost")) {
                                                    return false
                                                }
                                                if (scheme == "http" || scheme == "https") {
                                                    vm.openExternalUrl(uri.toString())
                                                }
                                                return true
                                            }
                                        }
                                        webViewRef = this
                                        lastLoadedUrl = st.url
                                        lastHandledReload = reloadSignal
                                        loadUrl(st.url)
                                    }
                                },
                                update = { wv ->
                                    wv.settings.javaScriptEnabled = settings.previewEnableJs
                                },
                                onRelease = { wv ->
                                    if (webViewRef === wv) webViewRef = null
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
                is PreviewServerState.Error -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        AxEmptyState(
                            icon = Icons.Outlined.Stop,
                            message = st.message,
                            actionLabel = s.startServer,
                            onAction = { vm.preparePreviewForActiveTabOrProject(projectRoot) },
                        )
                    }
                }
                PreviewServerState.Stopped -> {
                    Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        AxEmptyState(
                            icon = Icons.Outlined.PlayArrow,
                            message = "${s.serverHint}\n\n${s.previewLimitNote}",
                            actionLabel = s.startServer,
                            onAction = { vm.preparePreviewForActiveTabOrProject(projectRoot) },
                        )
                    }
                }
            }

            if (isFullscreen) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.85f))
                        .border(1.dp, border, RoundedCornerShape(8.dp))
                        .clickable { isFullscreen = false }
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    Icon(Icons.Outlined.FullscreenExit, contentDescription = s.exitFullscreen)
                }
            }
        }

        AnimatedVisibility(
            visible = !isFullscreen && showConsole,
            enter = expandVertically(tween(motion.shortMs)) + fadeIn(tween(motion.shortMs)),
            exit = shrinkVertically(tween(motion.shortMs)) + fadeOut(tween(motion.shortMs)),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(132.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant),
            ) {
                HorizontalDivider(color = border)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Console (${consoleLogs.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    IconButton(onClick = { consoleLogs = emptyList() }) {
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Clear console", modifier = Modifier.size(18.dp))
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    if (consoleLogs.isEmpty()) {
                        Text(
                            "No console messages yet.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        consoleLogs.forEach { line ->
                            Text(
                                line,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }

        if (!isFullscreen) {
            HorizontalDivider(color = border)
            Text(
                text = s.serverHint,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
            )
        }
    }

    if (showProjectSelector) {
        AlertDialog(
            onDismissRequest = { showProjectSelector = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("Pilih Proyek Preview") },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        "Setiap proyek terisolasi pada folder root masing-masing agar file HTML/CSS/JS tidak tercampur.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (projects.isEmpty()) {
                        Text("Belum ada proyek tersimpan.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        projects.forEach { proj ->
                            val isSelected = projectRoot == proj.rootPath
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.background)
                                    .border(1.dp, if (isSelected) MaterialTheme.colorScheme.onBackground else border, RoundedCornerShape(8.dp))
                                    .clickable {
                                        showProjectSelector = false
                                        consoleLogs = emptyList()
                                        lastLoadedUrl = null
                                        vm.preparePreviewForActiveTabOrProject(
                                            projectRootOverride = proj.rootPath,
                                            sourceOverride = proj.source,
                                            entryOverride = proj.mainFile,
                                        )
                                    }
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(proj.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "${proj.mainFile} • ${proj.fileCount} file • ${proj.source.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isSelected) {
                                    AxBadge("ACTIVE")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showProjectSelector = false }) {
                    Text(s.close)
                }
            },
        )
    }
}

@Composable
private fun ServerInfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.38f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(0.62f),
        )
    }
}

private fun settingsRef(vm: AxViewModel): Boolean = vm.settings.value.previewEnableJs
