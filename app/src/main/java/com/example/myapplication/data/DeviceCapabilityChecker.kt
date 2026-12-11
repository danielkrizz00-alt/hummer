package com.example.myapplication.data

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.compose.runtime.Immutable
import com.example.myapplication.haptics.HapticHardwareCapabilities
import java.io.File
import java.util.Locale

@Immutable
data class UnmetHardwareCriterion(
    val title: String,
    val detail: String,
    val impact: String
)

@Immutable
data class DevicePerformanceReport(
    val hasLraMotor: Boolean,
    val lraDetail: String,
    val hasFastProcessor: Boolean,
    val processorDetail: String,
    val hasSufficientMemory: Boolean,
    val memoryDetail: String,
    val unmetCriteria: List<UnmetHardwareCriterion>
) {
    val meetsAllCriteria: Boolean
        get() = unmetCriteria.isEmpty()
}

object DeviceCapabilityChecker {

    fun inspect(
        context: Context,
        hapticCapabilities: HapticHardwareCapabilities
    ): DevicePerformanceReport {
        val unmet = mutableListOf<UnmetHardwareCriterion>()

        // 1. Check Linear Resonant Actuator (LRA) haptic motor support.
        // Many flagship OEMs (Xiaomi HyperOS, OnePlus, Samsung, etc.) expose X-axis LRA motors via
        // hardware-prebaked VibrationEffect.EFFECT_* + AMPLITUDE_CONTROL while reporting empty
        // Composition primitives, so recognize all three hardware LRA indicators.
        val hasLra = hapticCapabilities.hasVibrator && (
            hapticCapabilities.supportsLraPrimitives ||
                hapticCapabilities.supportsThudPrimitive ||
                hapticCapabilities.supportsPredefinedEffects ||
                hapticCapabilities.hasAmplitudeControl
            )

        val lraDetail = when {
            !hapticCapabilities.hasVibrator -> "No vibration motor detected"
            hasLra -> hapticCapabilities.summaryLabel
            else -> "Standard ERM vibration motor (no LRA or amplitude control)"
        }

        if (!hasLra) {
            unmet.add(
                UnmetHardwareCriterion(
                    title = "Linear Resonant Actuator (LRA) Motor",
                    detail = lraDetail,
                    impact = "Tone-reactive beat haptics and crisp vinyl scrub detents will fall back to slower standard motor pulses."
                )
            )
        }

        // 2. Check processor capability (cores, max frequency, 64-bit ABI, Media Performance Class)
        val cores = Runtime.getRuntime().availableProcessors()
        val is64Bit = Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val maxClockKhz = readMaxCpuFreqKhz(cores)
        val maxClockGhz = if (maxClockKhz > 0L) maxClockKhz / 1_000_000.0 else null
        val mediaPerfClass = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Build.VERSION.MEDIA_PERFORMANCE_CLASS
        } else {
            0
        }

        val clockFastEnough = maxClockGhz == null || maxClockGhz >= 1.95
        val coresFastEnough = cores >= 6 || (cores >= 4 && (maxClockGhz ?: 0.0) >= 2.2)
        val hasFastProcessor = is64Bit && coresFastEnough && clockFastEnough

        val clockLabel = maxClockGhz?.let { String.format(Locale.US, "%.2f GHz", it) } ?: "clock N/A"
        val archLabel = if (is64Bit) "64-bit" else "32-bit"
        val perfClassLabel = if (mediaPerfClass > 0) " · MPC $mediaPerfClass" else ""
        val processorDetail = "$cores cores · $clockLabel · $archLabel$perfClassLabel"

        if (!hasFastProcessor) {
            val reasons = buildList {
                if (!is64Bit) add("32-bit CPU architecture")
                if (!coresFastEnough) add("only $cores CPU cores detected")
                if (!clockFastEnough) {
                    add("peak CPU frequency ${String.format(Locale.US, "%.2f GHz", maxClockGhz)} (< 2.0 GHz)")
                }
            }.joinToString(", ")
            unmet.add(
                UnmetHardwareCriterion(
                    title = "High-Speed Processor",
                    detail = reasons.ifBlank { processorDetail },
                    impact = "60/120fps vinyl platter rendering, wavy playback animations, and real-time FLAC DSP may drop frames."
                )
            )
        }

        // 3. Check RAM / Low-RAM device status for smooth UI + lossless FLAC decoding
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)
        val totalRamGb = memInfo.totalMem.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val isLowRam = activityManager?.isLowRamDevice == true
        val hasSufficientMemory = !isLowRam && (memInfo.totalMem == 0L || totalRamGb >= 3.5)
        val memoryDetail = if (memInfo.totalMem > 0L) {
            String.format(Locale.US, "%.1f GB RAM%s", totalRamGb, if (isLowRam) " (Low-RAM)" else "")
        } else {
            "RAM info unavailable"
        }

        if (!hasSufficientMemory) {
            unmet.add(
                UnmetHardwareCriterion(
                    title = "System Memory",
                    detail = memoryDetail,
                    impact = "Background lossless FLAC playback and artwork caching may be constrained under memory pressure."
                )
            )
        }

        return DevicePerformanceReport(
            hasLraMotor = hasLra,
            lraDetail = lraDetail,
            hasFastProcessor = hasFastProcessor,
            processorDetail = processorDetail,
            hasSufficientMemory = hasSufficientMemory,
            memoryDetail = memoryDetail,
            unmetCriteria = unmet
        )
    }

    private fun readMaxCpuFreqKhz(coreCount: Int): Long {
        var maxKhz = 0L
        val limit = coreCount.coerceIn(1, 16)
        for (cpu in 0 until limit) {
            try {
                val file = File("/sys/devices/system/cpu/cpu$cpu/cpufreq/cpuinfo_max_freq")
                if (file.isFile && file.canRead()) {
                    val value = file.readText().trim().toLongOrNull() ?: 0L
                    if (value > maxKhz) maxKhz = value
                }
            } catch (_: Exception) {
                // Restricted SELinux / sysfs access on some OEM devices — ignore safely
            }
        }
        return maxKhz
    }
}
