// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.deviceinfo.aboutphone

import android.app.ActivityManager
import android.app.WallpaperManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Environment
import android.os.SystemProperties
import android.os.UserHandle
import android.os.storage.StorageManager
import android.provider.Settings
import android.system.Os
import android.text.format.Formatter
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.android.internal.os.PowerProfile
import com.android.settings.R
import com.android.settings.Utils
import com.android.settings.deviceinfo.storage.StorageCacheHelper
import com.android.settingslib.DeviceInfoUtils
import java.io.BufferedReader
import java.io.FileReader
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import kotlin.math.max
import kotlin.math.roundToInt

data class AboutStorageInfo(
    val totalBytes: Long = 0L,
    val usedBytes: Long = 0L,
    val systemBytes: Long = 0L,
    val appsBytes: Long = 0L,
    val mediaBytes: Long = 0L,
    val otherBytes: Long = 0L,
    val usedDisplay: String = "",
    val totalDisplay: String = "",
    val summary: String = "",
)

data class AboutDeviceSnapshot(
    val deviceName: String,
    val canEditDeviceName: Boolean,
    val androidVersion: String,
    val processor: String,
    val memory: String,
    val battery: String,
    val kernelShort: String,
    val kernelFull: String,
    val hachimiVersion: String,
    val hachimiBuildDate: String,
    val hachimiMaintainer: String,
    val buildDisplay: String,
    val storage: AboutStorageInfo,
)

object AboutDeviceRepository {
    private const val TAG = "AboutDeviceRepo"
    private const val WALLPAPER_MAX_DIM_PX = 720

    private val QUALCOMM_SOC_MAP = mapOf(
        "SM8750" to "Qualcomm®\nSnapdragon 8 Elite",
        "SM8650" to "Qualcomm®\nSnapdragon 8 Gen 3",
        "SM8635" to "Qualcomm®\nSnapdragon 8s Gen 3",
        "SM8550" to "Qualcomm®\nSnapdragon 8 Gen 2",
        "SM8475" to "Qualcomm®\nSnapdragon 8+ Gen 1",
        "SM8450" to "Qualcomm®\nSnapdragon 8 Gen 1",
        "SM8350" to "Qualcomm®\nSnapdragon 888",
        "SM8250" to "Qualcomm®\nSnapdragon 870",
        "SM7675" to "Qualcomm®\nSnapdragon 7+ Gen 3",
        "SM7475" to "Qualcomm®\nSnapdragon 7+ Gen 2",
    )

    private val RAM_TIERS_GB = intArrayOf(1, 2, 3, 4, 6, 8, 12, 16, 18, 24, 32, 48, 64)

    fun loadInitialSnapshot(context: Context): AboutDeviceSnapshot {
        val deviceName = resolveDeviceName(context)
        val canEditDeviceName =
            context.resources.getBoolean(R.bool.config_show_device_name) &&
                !Utils.isGuestUser(context)
        val unameRelease = runCatching { Os.uname().release }.getOrNull()
        val kernelFull = DeviceInfoUtils.getFormattedKernelVersion(context)
        val kernelShort =
            unameRelease?.takeIf { it.isNotBlank() }
                ?: kernelFull.lineSequence().firstOrNull().orEmpty()
                    .ifBlank { context.getString(R.string.device_info_default) }

        return AboutDeviceSnapshot(
            deviceName = deviceName,
            canEditDeviceName = canEditDeviceName,
            androidVersion = Build.VERSION.RELEASE_OR_PREVIEW_DISPLAY,
            processor = resolveProcessor(context),
            memory = resolveMemory(context),
            battery = resolveBattery(context),
            kernelShort = kernelShort,
            kernelFull = kernelFull,
            hachimiVersion = SystemProperties.get("ro.hachimi.version", "17.2")
                .ifBlank { "17.2" },
            hachimiBuildDate = resolveBuildDate(context),
            hachimiMaintainer = SystemProperties.get("ro.hachimi.maintainer", "")
                .ifBlank { context.getString(R.string.device_info_default) },
            buildDisplay = Build.DISPLAY,
            storage = loadCachedStorage(context),
        )
    }

    private fun resolveBuildDate(context: Context): String {
        val date = try {
            LocalDate.parse(
                SystemProperties.get("ro.hachimi.build_date"),
                DateTimeFormatter.BASIC_ISO_DATE,
            )
        } catch (_: DateTimeParseException) {
            if (Build.TIME <= 0) return context.getString(R.string.device_info_default)
            Instant.ofEpochMilli(Build.TIME).atZone(ZoneOffset.UTC).toLocalDate()
        }
        return DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(context.resources.configuration.locales[0])
            .format(date)
    }

    fun resolveDeviceName(context: Context): String {
        return Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME)
            ?.takeIf { it.isNotBlank() }
            ?: Build.MODEL
    }

    fun loadCachedStorage(context: Context): AboutStorageInfo {
        return runCatching {
            val helper = StorageCacheHelper(context, UserHandle.myUserId())
            if (!helper.hasCachedSizeInfo()) {
                return AboutStorageInfo(summary = context.getString(R.string.summary_placeholder))
            }
            val cache = helper.retrieveCachedSize()
            buildStorageInfo(
                context = context,
                totalBytes = cache.totalSize,
                usedBytes = cache.totalUsedSize,
                systemBytes = cache.systemSize,
                appsBytes = cache.allAppsExceptGamesSize + cache.gamesSize,
                mediaBytes = cache.imagesSize + cache.videosSize + cache.audioSize,
            )
        }.getOrElse {
            AboutStorageInfo(summary = context.getString(R.string.summary_placeholder))
        }
    }

    fun loadLiveStorage(context: Context): AboutStorageInfo {
        return runCatching {
            val statsManager = context.getSystemService(StorageStatsManager::class.java)
                ?: return loadCachedStorage(context)
            val uuid = StorageManager.UUID_DEFAULT
            val userHandle = UserHandle.of(UserHandle.myUserId())
            val totalBytes = statsManager.getTotalBytes(uuid).coerceAtLeast(0L)
            val freeBytes = statsManager.getFreeBytes(uuid).coerceAtLeast(0L)
            val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)

            val systemBytes = (totalBytes - Environment.getDataDirectory().totalSpace)
                .coerceAtLeast(0L)

            val cacheHelper = StorageCacheHelper(context, UserHandle.myUserId())
            if (cacheHelper.hasCachedSizeInfo()) {
                val cached = cacheHelper.retrieveCachedSize()
                val cachedApps = (cached.allAppsExceptGamesSize + cached.gamesSize).coerceAtLeast(0L)
                val cachedMedia = (cached.imagesSize + cached.videosSize + cached.audioSize)
                    .coerceAtLeast(0L)
                val cachedSys = cached.systemSize.coerceAtLeast(systemBytes)
                if (cachedApps > 0L || cachedMedia > 0L) {
                    return buildStorageInfo(
                        context = context,
                        totalBytes = totalBytes,
                        usedBytes = usedBytes,
                        systemBytes = cachedSys,
                        appsBytes = cachedApps,
                        mediaBytes = cachedMedia,
                    )
                }
            }

            val extStats = runCatching {
                statsManager.queryExternalStatsForUser(uuid, userHandle)
            }.getOrNull()
            val userStats = runCatching {
                statsManager.queryStatsForUser(uuid, userHandle)
            }.getOrNull()

            val mediaBytes = extStats?.let {
                (it.imageBytes + it.videoBytes + it.audioBytes).coerceAtLeast(0L)
            } ?: 0L
            val appsBytes = userStats?.let {
                val rawApps = it.appBytes + it.dataBytes - it.cacheBytes
                val externalNonApp = extStats?.let { ext ->
                    (ext.totalBytes - ext.appBytes).coerceAtLeast(0L)
                } ?: 0L
                (rawApps - externalNonApp).coerceAtLeast(it.appBytes).coerceAtLeast(0L)
            } ?: 0L

            buildStorageInfo(
                context = context,
                totalBytes = totalBytes,
                usedBytes = usedBytes,
                systemBytes = systemBytes,
                appsBytes = appsBytes,
                mediaBytes = mediaBytes,
            )
        }.getOrElse { e ->
            Log.w(TAG, "Failed to query live storage stats", e)
            loadCachedStorage(context)
        }
    }

    private fun buildStorageInfo(
        context: Context,
        totalBytes: Long,
        usedBytes: Long,
        systemBytes: Long,
        appsBytes: Long,
        mediaBytes: Long,
    ): AboutStorageInfo {
        if (totalBytes <= 0L) {
            return AboutStorageInfo(summary = context.getString(R.string.device_info_default))
        }
        val clampedUsed = usedBytes.coerceIn(0L, totalBytes)
        val sys = systemBytes.coerceIn(0L, clampedUsed)
        val apps = appsBytes.coerceIn(0L, (clampedUsed - sys).coerceAtLeast(0L))
        val media = mediaBytes.coerceIn(0L, (clampedUsed - sys - apps).coerceAtLeast(0L))
        val other = (clampedUsed - sys - apps - media).coerceAtLeast(0L)

        val totalFormatted = Formatter.formatShortFileSize(context, totalBytes)
        val usedFormatted = Formatter.formatShortFileSize(context, clampedUsed)
        val summary = context.getString(
            R.string.about_storage_summary_format,
            totalFormatted,
            usedFormatted,
        )
        return AboutStorageInfo(
            totalBytes = totalBytes,
            usedBytes = clampedUsed,
            systemBytes = sys,
            appsBytes = apps,
            mediaBytes = media,
            otherBytes = other,
            usedDisplay = usedFormatted,
            totalDisplay = totalFormatted,
            summary = summary,
        )
    }

    fun loadWallpaperBitmap(context: Context): ImageBitmap? {
        return runCatching {
            val wm = WallpaperManager.getInstance(context)
            val drawable: Drawable? =
                wm.wallpaperInfo?.loadThumbnail(context.packageManager)
                    ?: runCatching { wm.drawable }.getOrNull()
                    ?: runCatching { wm.builtInDrawable }.getOrNull()
            drawable?.let { drawableToScaledBitmap(it, WALLPAPER_MAX_DIM_PX) }?.asImageBitmap()
        }.getOrElse { e ->
            Log.w(TAG, "Failed to load system wallpaper", e)
            null
        }
    }

    private fun drawableToScaledBitmap(drawable: Drawable, maxDimPx: Int): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val src = drawable.bitmap
            val w = src.width
            val h = src.height
            if (w <= 0 || h <= 0) return null
            val longest = max(w, h)
            val scaled = if (longest > maxDimPx) {
                val scale = maxDimPx.toFloat() / longest.toFloat()
                val dstW = (w * scale).roundToInt().coerceAtLeast(1)
                val dstH = (h * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(src, dstW, dstH, true)
            } else {
                src
            }
            return if (scaled.config == Bitmap.Config.HARDWARE) {
                scaled.copy(Bitmap.Config.ARGB_8888, false)
            } else {
                scaled
            }
        }

        val intrinsicW = drawable.intrinsicWidth.takeIf { it > 0 } ?: maxDimPx
        val intrinsicH = drawable.intrinsicHeight.takeIf { it > 0 } ?: (maxDimPx * 2 / 3)
        val longest = max(intrinsicW, intrinsicH)
        val scale = if (longest > maxDimPx) maxDimPx.toFloat() / longest.toFloat() else 1f
        val dstW = (intrinsicW * scale).roundToInt().coerceAtLeast(1)
        val dstH = (intrinsicH * scale).roundToInt().coerceAtLeast(1)

        val bitmap = Bitmap.createBitmap(dstW, dstH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, dstW, dstH)
        drawable.draw(canvas)
        return bitmap
    }

    private fun resolveProcessor(context: Context): String {
        val override = context.getString(R.string.config_about_processor_override).trim()
        if (override.isNotEmpty()) return override

        val socModel = Build.SOC_MODEL
            .takeIf { !it.isNullOrBlank() && it != Build.UNKNOWN }
            ?: SystemProperties.get("ro.soc.model", "")
        val socMfg = Build.SOC_MANUFACTURER
            .takeIf { !it.isNullOrBlank() && it != Build.UNKNOWN }
            ?: SystemProperties.get("ro.soc.manufacturer", "")

        if (socModel.isNotBlank()) {
            val normalizedModel = socModel.uppercase().substringBefore("-")
            QUALCOMM_SOC_MAP[normalizedModel]?.let { return it }
            if (socMfg.isNotBlank()) {
                val mfgDisplay = when (socMfg.uppercase()) {
                    "QTI", "QUALCOMM" -> "Qualcomm®"
                    else -> socMfg
                }
                return "$mfgDisplay\n$socModel"
            }
            return socModel
        }

        val cpuInfoHardware = readCpuInfoHardware()
        if (!cpuInfoHardware.isNullOrBlank()) return cpuInfoHardware

        val platform = SystemProperties.get("ro.board.platform", "")
        return platform.ifBlank { context.getString(R.string.device_info_default) }
    }

    private fun readCpuInfoHardware(): String? {
        return runCatching {
            BufferedReader(FileReader("/proc/cpuinfo")).use { reader ->
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    val trimmed = line ?: continue
                    if (trimmed.startsWith("Hardware", ignoreCase = true)) {
                        val value = trimmed.substringAfter(":", "").trim()
                        if (value.isNotEmpty()) return@use value
                    }
                }
                null
            }
        }.getOrNull()
    }

    private fun resolveMemory(context: Context): String {
        val activityManager = context.getSystemService(ActivityManager::class.java)
            ?: return context.getString(R.string.device_info_default)
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)
        val totalBytes = memInfo.totalMem
        if (totalBytes <= 0L) return context.getString(R.string.device_info_default)

        val totalGiB = totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0)
        val nominalGb = RAM_TIERS_GB.firstOrNull { totalGiB <= it.toDouble() }
            ?: totalGiB.roundToInt().coerceAtLeast(1)

        val ramType = context.getString(R.string.config_about_ram_type_override).trim()
        return if (ramType.isNotEmpty()) "$nominalGb GB $ramType" else "$nominalGb GB"
    }

    private fun resolveBattery(context: Context): String {
        val capacityMah = runCatching {
            PowerProfile(context).batteryCapacity.roundToInt()
        }.getOrDefault(0)
        return if (capacityMah > 0) {
            context.getString(R.string.about_battery_capacity_format, capacityMah)
        } else {
            context.getString(R.string.device_info_default)
        }
    }
}
