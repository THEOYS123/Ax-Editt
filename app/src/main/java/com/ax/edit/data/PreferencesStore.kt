package com.ax.edit.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.axDataStore: DataStore<Preferences> by preferencesDataStore(name = "ax_edit_preferences")

class PreferencesStore(private val context: Context) {

    object Keys {
        val HAS_SEEN_WELCOME = booleanPreferencesKey("has_seen_welcome")
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val FONT_SIZE_SP = intPreferencesKey("font_size_sp")
        val FONT_FAMILY = stringPreferencesKey("font_family")
        val TAB_SIZE = intPreferencesKey("tab_size")
        val USE_SPACES_TAB = booleanPreferencesKey("use_spaces_for_tab")
        val LINE_SPACING = floatPreferencesKey("line_spacing")
        val AUTOSAVE = booleanPreferencesKey("autosave_enabled")
        val AUTO_BRACKETS = booleanPreferencesKey("auto_brackets")
        val AUTO_INDENT = booleanPreferencesKey("auto_indent")
        val WORD_WRAP = booleanPreferencesKey("word_wrap")
        val LINE_NUMBERS = booleanPreferencesKey("line_numbers")
        val SYNTAX_HIGHLIGHT = booleanPreferencesKey("syntax_highlight")
        val SYNTAX_THEME = stringPreferencesKey("syntax_theme")
        val SHOW_WHITESPACES = booleanPreferencesKey("show_whitespaces")
        val SHOW_LINE_ENDINGS = booleanPreferencesKey("show_line_endings")
        val SHOW_MINIMAP = booleanPreferencesKey("show_minimap")
        val DEFAULT_ENCODING = stringPreferencesKey("default_encoding")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val RECENT_LIMIT = intPreferencesKey("recent_file_limit")
        val DEFAULT_PROJECT_DIR = stringPreferencesKey("default_project_dir")
        val PREVIEW_MODE = stringPreferencesKey("preview_mode")
        val PREVIEW_ENABLE_JS = booleanPreferencesKey("preview_enable_js")
        val PREVIEW_DEFAULT_FILE = stringPreferencesKey("preview_default_file")
        val PREVIEW_FULLSCREEN_DEFAULT = booleanPreferencesKey("preview_fullscreen_default")
        val SMOOTH_MODE = booleanPreferencesKey("smooth_mode_enabled")
        val ANIMATION_INTENSITY = stringPreferencesKey("animation_intensity")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val RESTORE_SESSION = booleanPreferencesKey("restore_session")
        val STARTUP_SCREEN = stringPreferencesKey("startup_screen")
        val AUTO_HIGH_PERF = booleanPreferencesKey("auto_high_performance")
        val LARGE_FILE_THRESHOLD_KB = intPreferencesKey("large_file_threshold_kb")
        val BG_INDEXING = booleanPreferencesKey("background_indexing")
        val CACHE_LIMIT_MB = intPreferencesKey("cache_limit_mb")
        val WELCOME_ANIM = booleanPreferencesKey("welcome_animation_enabled")
    }

    val settingsFlow: Flow<AxSettings> = context.axDataStore.data.map { prefs ->
        val previewModeName = prefs[Keys.PREVIEW_MODE] ?: LivePreviewMode.ON_SAVE.name
        val previewMode = LivePreviewMode.entries.firstOrNull { it.name == previewModeName }
            ?: LivePreviewMode.ON_SAVE
        AxSettings(
            hasSeenWelcome = prefs[Keys.HAS_SEEN_WELCOME] ?: false,
            isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
            appLanguage = prefs[Keys.APP_LANGUAGE] ?: "id",
            fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 13,
            fontFamily = prefs[Keys.FONT_FAMILY] ?: "JetBrains Mono",
            tabSize = prefs[Keys.TAB_SIZE] ?: 4,
            useSpacesForTab = prefs[Keys.USE_SPACES_TAB] ?: true,
            lineSpacingMultiplier = prefs[Keys.LINE_SPACING] ?: 1.4f,
            autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
            autoBracketsEnabled = prefs[Keys.AUTO_BRACKETS] ?: true,
            autoIndentEnabled = prefs[Keys.AUTO_INDENT] ?: true,
            wordWrapEnabled = prefs[Keys.WORD_WRAP] ?: false,
            lineNumbersEnabled = prefs[Keys.LINE_NUMBERS] ?: true,
            syntaxHighlightEnabled = prefs[Keys.SYNTAX_HIGHLIGHT] ?: true,
            syntaxTheme = SyntaxTheme.entries.firstOrNull { it.name == prefs[Keys.SYNTAX_THEME] } ?: SyntaxTheme.AX_VIBRANT,
            showWhitespaces = prefs[Keys.SHOW_WHITESPACES] ?: false,
            showLineEndings = prefs[Keys.SHOW_LINE_ENDINGS] ?: false,
            showMinimap = prefs[Keys.SHOW_MINIMAP] ?: false,
            defaultEncoding = prefs[Keys.DEFAULT_ENCODING] ?: "UTF-8",
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
            recentFileLimit = prefs[Keys.RECENT_LIMIT] ?: 30,
            defaultProjectDir = prefs[Keys.DEFAULT_PROJECT_DIR] ?: "Internal Workspace",
            previewMode = previewMode,
            previewEnableJs = prefs[Keys.PREVIEW_ENABLE_JS] ?: true,
            previewDefaultFile = prefs[Keys.PREVIEW_DEFAULT_FILE] ?: "index.html",
            previewFullscreenDefault = prefs[Keys.PREVIEW_FULLSCREEN_DEFAULT] ?: false,
            smoothModeEnabled = prefs[Keys.SMOOTH_MODE] ?: true,
            animationIntensity = AnimationIntensity.entries.firstOrNull { it.name == prefs[Keys.ANIMATION_INTENSITY] } ?: AnimationIntensity.BALANCED,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            restorePreviousSession = prefs[Keys.RESTORE_SESSION] ?: true,
            startupScreen = prefs[Keys.STARTUP_SCREEN] ?: "dashboard",
            autoHighPerformanceEnabled = prefs[Keys.AUTO_HIGH_PERF] ?: true,
            largeFileThresholdKb = prefs[Keys.LARGE_FILE_THRESHOLD_KB] ?: 256,
            backgroundIndexingEnabled = prefs[Keys.BG_INDEXING] ?: true,
            cacheLimitMb = prefs[Keys.CACHE_LIMIT_MB] ?: 32,
            welcomeAnimationEnabled = prefs[Keys.WELCOME_ANIM] ?: true,
        )
    }

    suspend fun markWelcomeSeen() {
        context.axDataStore.edit { it[Keys.HAS_SEEN_WELCOME] = true }
    }

    suspend fun update(transform: (AxSettings) -> AxSettings) {
        context.axDataStore.edit { prefs ->
            val current = AxSettings(
                hasSeenWelcome = prefs[Keys.HAS_SEEN_WELCOME] ?: false,
                isDarkTheme = prefs[Keys.IS_DARK_THEME] ?: true,
                appLanguage = prefs[Keys.APP_LANGUAGE] ?: "id",
                fontSizeSp = prefs[Keys.FONT_SIZE_SP] ?: 13,
                fontFamily = prefs[Keys.FONT_FAMILY] ?: "JetBrains Mono",
                tabSize = prefs[Keys.TAB_SIZE] ?: 4,
                useSpacesForTab = prefs[Keys.USE_SPACES_TAB] ?: true,
                lineSpacingMultiplier = prefs[Keys.LINE_SPACING] ?: 1.4f,
                autosaveEnabled = prefs[Keys.AUTOSAVE] ?: true,
                autoBracketsEnabled = prefs[Keys.AUTO_BRACKETS] ?: true,
                autoIndentEnabled = prefs[Keys.AUTO_INDENT] ?: true,
                wordWrapEnabled = prefs[Keys.WORD_WRAP] ?: false,
                lineNumbersEnabled = prefs[Keys.LINE_NUMBERS] ?: true,
                syntaxHighlightEnabled = prefs[Keys.SYNTAX_HIGHLIGHT] ?: true,
                syntaxTheme = SyntaxTheme.entries.firstOrNull { it.name == prefs[Keys.SYNTAX_THEME] } ?: SyntaxTheme.AX_VIBRANT,
                showWhitespaces = prefs[Keys.SHOW_WHITESPACES] ?: false,
                showLineEndings = prefs[Keys.SHOW_LINE_ENDINGS] ?: false,
                showMinimap = prefs[Keys.SHOW_MINIMAP] ?: false,
                defaultEncoding = prefs[Keys.DEFAULT_ENCODING] ?: "UTF-8",
                confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
                recentFileLimit = prefs[Keys.RECENT_LIMIT] ?: 30,
                defaultProjectDir = prefs[Keys.DEFAULT_PROJECT_DIR] ?: "Internal Workspace",
                previewMode = LivePreviewMode.entries.firstOrNull {
                    it.name == (prefs[Keys.PREVIEW_MODE] ?: LivePreviewMode.ON_SAVE.name)
                } ?: LivePreviewMode.ON_SAVE,
                previewEnableJs = prefs[Keys.PREVIEW_ENABLE_JS] ?: true,
                previewDefaultFile = prefs[Keys.PREVIEW_DEFAULT_FILE] ?: "index.html",
                previewFullscreenDefault = prefs[Keys.PREVIEW_FULLSCREEN_DEFAULT] ?: false,
                smoothModeEnabled = prefs[Keys.SMOOTH_MODE] ?: true,
                animationIntensity = AnimationIntensity.entries.firstOrNull { it.name == prefs[Keys.ANIMATION_INTENSITY] } ?: AnimationIntensity.BALANCED,
                hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
                restorePreviousSession = prefs[Keys.RESTORE_SESSION] ?: true,
                startupScreen = prefs[Keys.STARTUP_SCREEN] ?: "dashboard",
                autoHighPerformanceEnabled = prefs[Keys.AUTO_HIGH_PERF] ?: true,
                largeFileThresholdKb = prefs[Keys.LARGE_FILE_THRESHOLD_KB] ?: 256,
                backgroundIndexingEnabled = prefs[Keys.BG_INDEXING] ?: true,
                cacheLimitMb = prefs[Keys.CACHE_LIMIT_MB] ?: 32,
                welcomeAnimationEnabled = prefs[Keys.WELCOME_ANIM] ?: true,
            )
            val next = transform(current)
            prefs[Keys.HAS_SEEN_WELCOME] = next.hasSeenWelcome
            prefs[Keys.IS_DARK_THEME] = next.isDarkTheme
            prefs[Keys.APP_LANGUAGE] = next.appLanguage
            prefs[Keys.FONT_SIZE_SP] = next.fontSizeSp.coerceIn(9, 28)
            prefs[Keys.FONT_FAMILY] = next.fontFamily
            prefs[Keys.TAB_SIZE] = next.tabSize.coerceIn(2, 8)
            prefs[Keys.USE_SPACES_TAB] = next.useSpacesForTab
            prefs[Keys.LINE_SPACING] = next.lineSpacingMultiplier.coerceIn(1.1f, 2.2f)
            prefs[Keys.AUTOSAVE] = next.autosaveEnabled
            prefs[Keys.AUTO_BRACKETS] = next.autoBracketsEnabled
            prefs[Keys.AUTO_INDENT] = next.autoIndentEnabled
            prefs[Keys.WORD_WRAP] = next.wordWrapEnabled
            prefs[Keys.LINE_NUMBERS] = next.lineNumbersEnabled
            prefs[Keys.SYNTAX_HIGHLIGHT] = next.syntaxHighlightEnabled
            prefs[Keys.SYNTAX_THEME] = next.syntaxTheme.name
            prefs[Keys.SHOW_WHITESPACES] = next.showWhitespaces
            prefs[Keys.SHOW_LINE_ENDINGS] = next.showLineEndings
            prefs[Keys.SHOW_MINIMAP] = next.showMinimap
            prefs[Keys.DEFAULT_ENCODING] = next.defaultEncoding
            prefs[Keys.CONFIRM_BEFORE_DELETE] = next.confirmBeforeDelete
            prefs[Keys.RECENT_LIMIT] = next.recentFileLimit.coerceIn(5, 100)
            prefs[Keys.DEFAULT_PROJECT_DIR] = next.defaultProjectDir
            prefs[Keys.PREVIEW_MODE] = next.previewMode.name
            prefs[Keys.PREVIEW_ENABLE_JS] = next.previewEnableJs
            prefs[Keys.PREVIEW_DEFAULT_FILE] = next.previewDefaultFile
            prefs[Keys.PREVIEW_FULLSCREEN_DEFAULT] = next.previewFullscreenDefault
            prefs[Keys.SMOOTH_MODE] = next.smoothModeEnabled
            prefs[Keys.ANIMATION_INTENSITY] = next.animationIntensity.name
            prefs[Keys.HAPTIC_FEEDBACK] = next.hapticFeedback
            prefs[Keys.RESTORE_SESSION] = next.restorePreviousSession
            prefs[Keys.STARTUP_SCREEN] = next.startupScreen
            prefs[Keys.AUTO_HIGH_PERF] = next.autoHighPerformanceEnabled
            prefs[Keys.LARGE_FILE_THRESHOLD_KB] = next.largeFileThresholdKb.coerceIn(128, 8192)
            prefs[Keys.BG_INDEXING] = next.backgroundIndexingEnabled
            prefs[Keys.CACHE_LIMIT_MB] = next.cacheLimitMb.coerceIn(8, 128)
            prefs[Keys.WELCOME_ANIM] = next.welcomeAnimationEnabled
        }
    }

    suspend fun resetPreferencesPreserveWelcome() {
        context.axDataStore.edit { prefs ->
            val seen = prefs[Keys.HAS_SEEN_WELCOME] ?: true
            prefs.clear()
            prefs[Keys.HAS_SEEN_WELCOME] = seen
        }
    }
}
