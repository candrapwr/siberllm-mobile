package id.siberllm.mobile

import android.app.ActivityManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.os.Build
import android.os.storage.StorageManager
import java.io.IOException

data class DeviceInfo(
    val chip: String,
    val abi: String,
    val advertisedRam: Long?,
    val systemRam: Long,
    val totalStorage: Long,
    val freeStorage: Long
)

fun ramForModel(context: Context): Long {
    val memory = memoryInfo(context)
    return (memory.availMem - memory.threshold).coerceAtLeast(0)
}

// StorageStatsManager can block. Call from a worker thread.
fun deviceInfo(context: Context): DeviceInfo {
    val memory = memoryInfo(context)
    val chip = if (Build.VERSION.SDK_INT >= 31 && Build.SOC_MODEL != Build.UNKNOWN) {
        listOf(Build.SOC_MANUFACTURER, Build.SOC_MODEL)
            .filter { it.isNotBlank() && it != Build.UNKNOWN }.joinToString(" ")
    } else {
        Build.HARDWARE
    }
    val storage = context.getSystemService(StorageStatsManager::class.java)
    val internal = StorageManager.UUID_DEFAULT
    val (totalStorage, freeStorage) = try {
        storage.getTotalBytes(internal) to storage.getFreeBytes(internal)
    } catch (_: IOException) {
        context.filesDir.totalSpace to context.filesDir.usableSpace
    }
    return DeviceInfo(
        chip = chip,
        abi = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
        advertisedRam = if (Build.VERSION.SDK_INT >= 34) memory.advertisedMem.takeIf { it > 0 } else null,
        systemRam = memory.totalMem,
        totalStorage = totalStorage,
        freeStorage = freeStorage
    )
}

private fun memoryInfo(context: Context) = ActivityManager.MemoryInfo().also {
    context.getSystemService(ActivityManager::class.java).getMemoryInfo(it)
}
