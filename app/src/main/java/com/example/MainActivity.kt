package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.ax.edit.ui.AppStartGate
import com.ax.edit.ui.AxViewModel
import com.ax.edit.ui.components.CommandPaletteDialog
import com.ax.edit.ui.i18n.LocalAxStrings
import com.ax.edit.ui.i18n.stringsForLanguage
import com.ax.edit.ui.screens.AboutScreen
import com.ax.edit.ui.screens.DashboardScreen
import com.ax.edit.ui.screens.DevToolsScreen
import com.ax.edit.ui.screens.DeveloperContactScreen
import com.ax.edit.ui.screens.EditorScreen
import com.ax.edit.ui.screens.FileManagerScreen
import com.ax.edit.ui.screens.GlobalSearchScreen
import com.ax.edit.ui.screens.PerformanceMonitorScreen
import com.ax.edit.ui.screens.PreviewScreen
import com.ax.edit.ui.screens.ProjectsScreen
import com.ax.edit.ui.screens.SettingsScreen
import com.ax.edit.ui.screens.SnippetsScreen
import com.ax.edit.ui.screens.WelcomeScreen
import com.ax.edit.ui.theme.AxEditTheme
import com.ax.edit.ui.theme.LocalAxMotion
import java.io.File

class MainActivity : ComponentActivity() {

    private var pendingIncomingUri by mutableStateOf<Uri?>(null)
    private var appViewModel: AxViewModel? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.action == Intent.ACTION_VIEW) {
            pendingIncomingUri = intent.data
        }
        setContent {
            val vm: AxViewModel = viewModel()
            appViewModel = vm
            val settings by vm.settings.collectAsState()
            val startGate by vm.startGate.collectAsState()

            LaunchedEffect(pendingIncomingUri, startGate) {
                val uri = pendingIncomingUri
                if (uri != null && startGate == AppStartGate.Ready) {
                    vm.openSafDocument(uri)
                    pendingIncomingUri = null
                }
            }

            AxEditTheme(
                darkTheme = settings.isDarkTheme,
                syntaxTheme = settings.syntaxTheme,
                smoothModeEnabled = settings.smoothModeEnabled,
                animationIntensity = settings.animationIntensity,
            ) {
                CompositionLocalProvider(
                    LocalAxStrings provides stringsForLanguage(settings.appLanguage),
                ) {
                    when (startGate) {
                        AppStartGate.Loading -> {
                            Box(Modifier.fillMaxSize().background(Color(0xFF000000)))
                        }
                        AppStartGate.ShowWelcome -> {
                            WelcomeScreen(
                                animate = settings.welcomeAnimationEnabled,
                                onComplete = { vm.onWelcomeFinished() },
                            )
                        }
                        AppStartGate.Ready -> {
                            AxEditAppShell(vm = vm)
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_VIEW) {
            pendingIncomingUri = intent.data
        }
    }

    override fun onPause() {
        appViewModel?.flushPendingSaves()
        super.onPause()
    }
}

@Composable
private fun AxEditAppShell(vm: AxViewModel) {
    val s = LocalAxStrings.current
    val motion = LocalAxMotion.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route ?: "dashboard"

    var pendingExportDirPath by remember { mutableStateOf<String?>(null) }
    var showCommandPalette by remember { mutableStateOf(false) }

    val openFileLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.openSafDocument(uri)
    }

    val openFolderLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) vm.openSafFolder(uri)
    }

    val importZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = vm.repo.getDisplayNameForUri(uri).removeSuffix(".zip").ifBlank { "Imported Project" }
            vm.importZip(uri, name)
        }
    }

    val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        val src = pendingExportDirPath
        pendingExportDirPath = null
        if (uri != null && src != null) {
            vm.exportProjectZip(src, uri)
        }
    }

    LaunchedEffect(Unit) {
        vm.pendingNavRoute.collect { route ->
            navController.navigate(route) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val showBottomBar = currentRoute in setOf("dashboard", "files", "projects", "tools")

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    val items = listOf(
                        Triple("dashboard", s.dashboard, Icons.Filled.Home to Icons.Outlined.Home),
                        Triple("editor", s.editor, Icons.Filled.Code to Icons.Outlined.Code),
                        Triple("files", s.files, Icons.Filled.Folder to Icons.Outlined.Folder),
                        Triple("preview", s.preview, Icons.Filled.Public to Icons.Outlined.Public),
                        Triple("tools", s.tools, Icons.Filled.Build to Icons.Outlined.Build),
                    )
                    items.forEach { (route, label, icons) ->
                        val selected = currentRoute == route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (route == "preview") vm.preparePreviewForActiveTabOrProject()
                                navController.navigate(route) {
                                    launchSingleTop = true
                                    if (route == "dashboard") popUpTo("dashboard") { inclusive = false }
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (selected) icons.first else icons.second,
                                    contentDescription = label,
                                )
                            },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                selectedTextColor = MaterialTheme.colorScheme.onBackground,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                            modifier = Modifier.testTag("nav_$route"),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        ) {
            NavHost(
                navController = navController,
                startDestination = "dashboard",
                enterTransition = {
                    if (!motion.active) EnterTransition.None
                    else fadeIn(tween(motion.shortMs)) +
                        slideInHorizontally(tween(motion.mediumMs)) { (it * motion.slideFraction).toInt() }
                },
                exitTransition = {
                    if (!motion.active) ExitTransition.None
                    else fadeOut(tween(motion.shortMs)) +
                        slideOutHorizontally(tween(motion.mediumMs)) { -(it * motion.slideFraction * 0.5f).toInt() }
                },
                popEnterTransition = {
                    if (!motion.active) EnterTransition.None
                    else fadeIn(tween(motion.shortMs)) +
                        slideInHorizontally(tween(motion.mediumMs)) { -(it * motion.slideFraction * 0.5f).toInt() }
                },
                popExitTransition = {
                    if (!motion.active) ExitTransition.None
                    else fadeOut(tween(motion.shortMs)) +
                        slideOutHorizontally(tween(motion.mediumMs)) { (it * motion.slideFraction).toInt() }
                },
            ) {
                composable("dashboard") {
                    DashboardScreen(
                        vm = vm,
                        onOpenFilePicker = {
                            openFileLauncher.launch(arrayOf("*/*"))
                        },
                        onOpenFolderPicker = {
                            openFolderLauncher.launch(null)
                        },
                        onNavigate = { route ->
                            navController.navigate(route) { launchSingleTop = true }
                        },
                        onOpenCommandPalette = { showCommandPalette = true },
                    )
                }
                composable("editor") {
                    EditorScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenPreview = { navController.navigate("preview") { launchSingleTop = true } },
                        onOpenSnippets = { navController.navigate("snippets") { launchSingleTop = true } },
                        onOpenCommandPalette = { showCommandPalette = true },
                    )
                }
                composable("preview") {
                    PreviewScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("files") {
                    FileManagerScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenFilePicker = { openFileLauncher.launch(arrayOf("*/*")) },
                        onOpenFolderPicker = { openFolderLauncher.launch(null) },
                        onImportZipPicker = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                        onExportZipPicker = { dirPath ->
                            pendingExportDirPath = dirPath
                            exportZipLauncher.launch("${File(dirPath).name}.zip")
                        },
                    )
                }
                composable("projects") {
                    ProjectsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenPreview = { navController.navigate("preview") { launchSingleTop = true } },
                        onImportZipPicker = { importZipLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "*/*")) },
                        onExportZipPicker = { dirPath ->
                            pendingExportDirPath = dirPath
                            exportZipLauncher.launch("${File(dirPath).name}.zip")
                        },
                    )
                }
                composable("snippets") {
                    SnippetsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onInsertedNavigateEditor = { navController.navigate("editor") { launchSingleTop = true } },
                    )
                }
                composable("tools") {
                    DevToolsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onInsertedEditor = { navController.navigate("editor") { launchSingleTop = true } },
                    )
                }
                composable("search") {
                    GlobalSearchScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("settings") {
                    SettingsScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                        onOpenDeveloper = { navController.navigate("developer") { launchSingleTop = true } },
                        onOpenAbout = { navController.navigate("about") { launchSingleTop = true } },
                        onOpenPerformance = { navController.navigate("performance") { launchSingleTop = true } },
                    )
                }
                composable("about") {
                    AboutScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("performance") {
                    PerformanceMonitorScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
                composable("developer") {
                    DeveloperContactScreen(
                        vm = vm,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }

    if (showCommandPalette) {
        CommandPaletteDialog(
            vm = vm,
            onNavigate = { route ->
                navController.navigate(route) { launchSingleTop = true }
            },
            onDismiss = { showCommandPalette = false },
        )
    }
}
