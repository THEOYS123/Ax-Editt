package com.ax.edit.engine

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicInteger

enum class PerformanceModeState(val labelId: String, val labelEn: String) {
    NORMAL("Normal", "Normal"),
    ADAPTIVE_LARGE("Large File Mode", "Large File Mode"),
    LOW_MEMORY("Hemat Memori", "Low Memory"),
    THERMAL_GUARD("Mode Dingin", "Thermal Guard"),
}

data class PerformanceSnapshot(
    val autoHighPerformanceEnabled: Boolean = true,
    val modeState: PerformanceModeState = PerformanceModeState.NORMAL,
    val heapUsedMb: Int = 0,
    val heapMaxMb: Int = 0,
    val heapPercent: Int = 0,
    val systemAvailRamMb: Int = 0,
    val isLowMemory: Boolean = false,
    val thermalStatusLabel: String = "Normal",
    val activeBackgroundTasks: Int = 0,
    val largeFileModeActive: Boolean = false,
    val openTabCount: Int = 0,
    val renderingStatus: String = "Standar (Compose BasicTextField)",
) {
    val shouldThrottleBackground: Boolean
        get() = autoHighPerformanceEnabled && (isLowMemory || modeState == PerformanceModeState.THERMAL_GUARD || modeState == PerformanceModeState.LOW_MEMORY)

    val highlightCharBudget: Int
        get() = when {
            !autoHighPerformanceEnabled -> SyntaxHighlighter.MAX_HIGHLIGHT_CHARS
            isLowMemory || heapPercent >= 78 -> 30_000
            modeState == PerformanceModeState.THERMAL_GUARD -> 45_000
            else -> SyntaxHighlighter.MAX_HIGHLIGHT_CHARS
        }
}

/**
 * Adaptive runtime performance & memory telemetry controller.
 * Reports honest Android heap, system RAM, thermal, and background task metrics
 * without making false claims about controlling CPU/GPU clock speeds.
 */
class PerformanceController(private val context: Context) {

    private val activeTasks = AtomicInteger(0)
    private val _snapshot = MutableStateFlow(PerformanceSnapshot())
    val snapshot: StateFlow<PerformanceSnapshot> = _snapshot.asStateFlow()

    fun beginBackgroundTask(): Int = activeTasks.incrementAndGet()

    fun endBackgroundTask(): Int {
        val next = activeTasks.decrementAndGet()
        return if (next < 0) {
            activeTasks.set(0)
            0
        } else next
    }

    fun refresh(
        autoHighPerfEnabled: Boolean,
        largeFileActive: Boolean,
        openTabs: Int,
        renderingLabel: String? = null,
    ): PerformanceSnapshot {
        val rt = Runtime.getRuntime()
        val usedBytes = (rt.totalMemory() - rt.freeMemory()).coerceAtLeast(0L)
        val maxBytes = rt.maxMemory().coerceAtLeast(1L)
        val heapUsedMb = (usedBytes / (1024L * 1024L)).toInt()
        val heapMaxMb = (maxBytes / (1024L * 1024L)).toInt()
        val heapPercent = ((usedBytes * 100L) / maxBytes).toInt().coerceIn(0, 100)

        val am = runCatching { context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager }.getOrNull()
        val memInfo = ActivityManager.MemoryInfo()
        val hasMemInfo = runCatching { am?.getMemoryInfo(memInfo); am != null }.getOrDefault(false)
        val availRamMb = if (hasMemInfo) (memInfo.availMem / (1024L * 1024L)).toInt() else 0
        val lowMem = (hasMemInfo && memInfo.lowMemory) || heapPercent >= 80

        val thermalLabel = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val pm = runCatching { context.getSystemService(Context.POWER_SERVICE) as? PowerManager }.getOrNull()
            when (runCatching { pm?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE }.getOrDefault(PowerManager.THERMAL_STATUS_NONE)) {
                PowerManager.THERMAL_STATUS_NONE -> "Normal"
                PowerManager.THERMAL_STATUS_LIGHT -> "Hangat"
                PowerManager.THERMAL_STATUS_MODERATE -> "Sedang"
                PowerManager.THERMAL_STATUS_SEVERE -> "Panas"
                PowerManager.THERMAL_STATUS_CRITICAL,
                PowerManager.THERMAL_STATUS_EMERGENCY,
                PowerManager.THERMAL_STATUS_SHUTDOWN,
                -> "Sangat Panas"
                else -> "Normal"
            }
        } else {
            "N/A (API < 29)"
        }
        val isHot = thermalLabel == "Panas" || thermalLabel == "Sangat Panas"

        val modeState = when {
            lowMem && autoHighPerfEnabled -> PerformanceModeState.LOW_MEMORY
            isHot && autoHighPerfEnabled -> PerformanceModeState.THERMAL_GUARD
            largeFileActive -> PerformanceModeState.ADAPTIVE_LARGE
            else -> PerformanceModeState.NORMAL
        }

        val render = renderingLabel ?: when {
            largeFileActive -> "Virtualized LazyColumn (Per-Line Window)"
            autoHighPerfEnabled -> "Optimized Compose (Cached Highlight)"
            else -> "Standar Compose"
        }

        val next = PerformanceSnapshot(
            autoHighPerformanceEnabled = autoHighPerfEnabled,
            modeState = modeState,
            heapUsedMb = heapUsedMb,
            heapMaxMb = heapMaxMb,
            heapPercent = heapPercent,
            systemAvailRamMb = availRamMb,
            isLowMemory = lowMem,
            thermalStatusLabel = thermalLabel,
            activeBackgroundTasks = activeTasks.get().coerceAtLeast(0),
            largeFileModeActive = largeFileActive,
            openTabCount = openTabs,
            renderingStatus = render,
        )
        _snapshot.value = next
        return next
    }
}
