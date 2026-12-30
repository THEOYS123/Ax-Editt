package com.ax.edit.data

import java.util.UUID

enum class CodeLanguage(
    val displayName: String,
    val extensions: List<String>,
    val lineComment: String? = null,
    val blockCommentStart: String? = null,
    val blockCommentEnd: String? = null,
) {
    HTML("HTML", listOf("html", "htm", "xhtml"), null, "<!--", "-->"),
    CSS("CSS", listOf("css", "scss", "sass", "less"), "/*", "/*", "*/"),
    JAVASCRIPT("JavaScript", listOf("js", "mjs", "cjs"), "//", "/*", "*/"),
    TYPESCRIPT("TypeScript", listOf("ts", "mts", "cts"), "//", "/*", "*/"),
    JSX("JSX", listOf("jsx"), "//", "/*", "*/"),
    TSX("TSX", listOf("tsx"), "//", "/*", "*/"),
    JSON("JSON", listOf("json", "jsonc"), "//"),
    XML("XML", listOf("xml", "svg", "xsd", "plist"), null, "<!--", "-->"),
    PHP("PHP", listOf("php", "phtml"), "//", "/*", "*/"),
    PYTHON("Python", listOf("py", "pyw", "pyi"), "#"),
    JAVA("Java", listOf("java"), "//", "/*", "*/"),
    KOTLIN("Kotlin", listOf("kt", "kts"), "//", "/*", "*/"),
    C("C", listOf("c", "h"), "//", "/*", "*/"),
    CPP("C++", listOf("cpp", "cc", "cxx", "hpp", "hh", "hxx"), "//", "/*", "*/"),
    CSHARP("C#", listOf("cs"), "//", "/*", "*/"),
    GO("Go", listOf("go"), "//", "/*", "*/"),
    RUST("Rust", listOf("rs"), "//", "/*", "*/"),
    SWIFT("Swift", listOf("swift"), "//", "/*", "*/"),
    DART("Dart", listOf("dart"), "//", "/*", "*/"),
    RUBY("Ruby", listOf("rb"), "#"),
    LUA("Lua", listOf("lua"), "--", "--[[", "]]"),
    SHELL("Shell", listOf("sh"), "#"),
    BASH("Bash", listOf("bash", "zsh"), "#"),
    SQL("SQL", listOf("sql"), "--", "/*", "*/"),
    YAML("YAML", listOf("yaml", "yml"), "#"),
    MARKDOWN("Markdown", listOf("md", "markdown"), null, "<!--", "-->"),
    PLAIN_TEXT("Plain Text", listOf("txt", "log", "env", "ini", "conf", "csv"));

    companion object {
        fun fromExtension(ext: String): CodeLanguage? {
            val clean = ext.lowercase().removePrefix(".")
            return entries.firstOrNull { clean in it.extensions }
        }

        fun fromName(name: String): CodeLanguage? =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) || it.displayName.equals(name, ignoreCase = true) }
    }
}

enum class DetectionConfidence(val label: String, val labelId: String) {
    HIGH("High", "Tinggi"),
    MEDIUM("Medium", "Sedang"),
    LOW("Low", "Rendah"),
    MANUAL("Manual", "Manual"),
}

data class LanguageDetectionResult(
    val language: CodeLanguage,
    val confidence: DetectionConfidence,
    val reason: String,
    val isManual: Boolean = false,
)

enum class FileSource { INTERNAL, SAF }

data class FileRecord(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val path: String, // absolute path for INTERNAL, content:// URI string for SAF
    val source: FileSource = FileSource.INTERNAL,
    val extension: String = name.substringAfterLast('.', "").lowercase(),
    val sizeBytes: Long = 0L,
    val lastModified: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isPinned: Boolean = false,
    val encoding: String = "UTF-8",
    val projectId: String? = null,
)

data class ProjectRecord(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val rootPath: String, // internal dir absolute path or SAF tree URI
    val source: FileSource = FileSource.INTERNAL,
    val mainFile: String = "index.html",
    val templateId: String = "html_basic",
    val createdAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = System.currentTimeMillis(),
    val fileCount: Int = 0,
    val autoRefreshPreview: Boolean = true,
)

data class EditorTab(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val path: String? = null, // null = unsaved scratch buffer
    val source: FileSource = FileSource.INTERNAL,
    val content: String = "",
    val savedContent: String = "",
    val encoding: String = "UTF-8",
    val cursorIndex: Int = 0,
    val selectionEnd: Int = 0,
    val detectedLanguage: CodeLanguage = CodeLanguage.PLAIN_TEXT,
    val detectionConfidence: DetectionConfidence = DetectionConfidence.LOW,
    val manualLanguage: CodeLanguage? = null,
    val lastSavedAt: Long = 0L,
    val projectId: String? = null,
    val isLargeFile: Boolean = false,
    val largeByteSize: Long = 0L,
    val largeLineCount: Int = 0,
    val largeIsDirty: Boolean = false,
    val scrollY: Int = 0,
    val scrollX: Int = 0,
) {
    val isDirty: Boolean get() = if (isLargeFile) largeIsDirty else content != savedContent
    val activeLanguage: CodeLanguage get() = manualLanguage ?: detectedLanguage
    val extension: String get() = fileName.substringAfterLast('.', "").lowercase()
}

data class SnippetItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val category: String,
    val language: String,
    val code: String,
    val description: String = "",
    val isBuiltIn: Boolean = false,
)

data class FileBrowserEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModified: Long,
    val extension: String,
    val source: FileSource = FileSource.INTERNAL,
    val mimeType: String = "text/plain",
)

data class GlobalSearchMatch(
    val fileName: String,
    val filePath: String,
    val source: FileSource,
    val lineNumber: Int,
    val linePreview: String,
    val matchStartInLine: Int,
    val projectId: String? = null,
)

enum class LivePreviewMode(val labelId: String, val labelEn: String) {
    MANUAL("Manual", "Manual"),
    AUTO("Auto Refresh", "Auto Refresh"),
    ON_SAVE("Saat Simpan", "After Save"),
}

enum class AnimationIntensity(val labelId: String, val labelEn: String) {
    SUBTLE("Halus", "Subtle"),
    BALANCED("Seimbang", "Balanced"),
}

enum class SyntaxTheme(val labelId: String, val labelEn: String) {
    AX_VIBRANT("Vibrant", "Vibrant"),
    AX_SOFT("Soft", "Soft"),
    AX_MONOCHROME("Monokrom", "Monochrome"),
}

data class AxSettings(
    val hasSeenWelcome: Boolean = false,
    val isDarkTheme: Boolean = true,
    val appLanguage: String = "id", // "id" primary, "en" alternative
    val fontSizeSp: Int = 13,
    val fontFamily: String = "JetBrains Mono",
    val tabSize: Int = 4,
    val useSpacesForTab: Boolean = true,
    val lineSpacingMultiplier: Float = 1.4f,
    val autosaveEnabled: Boolean = true,
    val autoBracketsEnabled: Boolean = true,
    val autoIndentEnabled: Boolean = true,
    val wordWrapEnabled: Boolean = false,
    val lineNumbersEnabled: Boolean = true,
    val syntaxHighlightEnabled: Boolean = true,
    val syntaxTheme: SyntaxTheme = SyntaxTheme.AX_VIBRANT,
    val showWhitespaces: Boolean = false,
    val showLineEndings: Boolean = false,
    val showMinimap: Boolean = false,
    val defaultEncoding: String = "UTF-8",
    val confirmBeforeDelete: Boolean = true,
    val recentFileLimit: Int = 30,
    val defaultProjectDir: String = "Internal Workspace",
    val previewMode: LivePreviewMode = LivePreviewMode.ON_SAVE,
    val previewEnableJs: Boolean = true,
    val previewDefaultFile: String = "index.html",
    val previewFullscreenDefault: Boolean = false,
    val smoothModeEnabled: Boolean = true,
    val animationIntensity: AnimationIntensity = AnimationIntensity.BALANCED,
    val hapticFeedback: Boolean = true,
    val restorePreviousSession: Boolean = true,
    val startupScreen: String = "dashboard", // "dashboard" or "editor"
    val autoHighPerformanceEnabled: Boolean = true,
    val largeFileThresholdKb: Int = 256,
    val backgroundIndexingEnabled: Boolean = true,
    val cacheLimitMb: Int = 32,
    val welcomeAnimationEnabled: Boolean = true,
)

data class FavoriteFolder(
    val name: String,
    val path: String,
    val source: FileSource,
)

enum class FileSortMode { NAME, DATE, SIZE }

sealed class PreviewServerState {
    data object Stopped : PreviewServerState()
    data class Running(
        val url: String,
        val port: Int,
        val rootPath: String,
        val activeFile: String,
        val source: FileSource = FileSource.INTERNAL,
        val rootDisplayName: String = "",
        val startedAtMillis: Long = System.currentTimeMillis(),
    ) : PreviewServerState()
    data class Error(val message: String) : PreviewServerState()
}
