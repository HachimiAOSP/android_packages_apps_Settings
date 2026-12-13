// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.deviceinfo.aboutphone

import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.widget.Toast
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.android.settings.R
import com.android.settings.deviceinfo.storage.StorageCategoryColors
import com.android.settings.wifi.tether.WifiDeviceNameTextValidator
import com.android.settingslib.spa.framework.theme.SettingsTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CAT_LOGO_ASPECT_RATIO = 972f / 455f

// Layout tokens matching the finalized MD3E Bento specification.
private val OuterCornerRadius = 23.dp
private val DeviceNameCornerRadius = 20.dp
private val InnerCornerRadius = 7.dp
private val HeroInfoGap = 8.dp
private val BentoGap = 10.dp
private val SegmentedGap = 4.dp
private val GroupGap = 12.dp
private val WideBreakpoint = 560.dp

@Composable
private fun aboutCardColor(): Color {
    val colors = MaterialTheme.colorScheme
    return if (isSystemInDarkTheme()) colors.surfaceContainerHigh else colors.surfaceBright
}

@Composable
fun AboutDeviceScreen(
    onTapBuildNumber: () -> Unit,
    onOpenAndroidVersion: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenMoreDeviceInfo: () -> Unit,
) {
    SettingsTheme {
        AboutDeviceContent(
            onTapBuildNumber = onTapBuildNumber,
            onOpenAndroidVersion = onOpenAndroidVersion,
            onOpenStorage = onOpenStorage,
            onOpenBattery = onOpenBattery,
            onOpenMoreDeviceInfo = onOpenMoreDeviceInfo,
        )
    }
}

@Composable
private fun AboutDeviceContent(
    onTapBuildNumber: () -> Unit,
    onOpenAndroidVersion: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenBattery: () -> Unit,
    onOpenMoreDeviceInfo: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var snapshot by remember { mutableStateOf(AboutDeviceRepository.loadInitialSnapshot(context)) }
    var wallpaperBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
    var refreshTick by remember { mutableIntStateOf(0) }

    var showDeviceNameDialog by remember { mutableStateOf(false) }
    var showKernelDialog by remember { mutableStateOf(false) }
    var showHachimiDialog by remember { mutableStateOf(false) }

    DisposableEffect(context, lifecycleOwner) {
        val wallpaperReceiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                refreshTick++
            }
        }
        val filter = IntentFilter(Intent.ACTION_WALLPAPER_CHANGED)
        context.registerReceiver(wallpaperReceiver, filter, Context.RECEIVER_NOT_EXPORTED)

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshTick++
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            runCatching { context.unregisterReceiver(wallpaperReceiver) }
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(refreshTick) {
        snapshot = snapshot.copy(deviceName = AboutDeviceRepository.resolveDeviceName(context))
        val liveWallpaper = withContext(Dispatchers.IO) {
            AboutDeviceRepository.loadWallpaperBitmap(context)
        }
        if (liveWallpaper != null) {
            wallpaperBitmap = liveWallpaper
        }
        val liveStorage = withContext(Dispatchers.IO) {
            AboutDeviceRepository.loadLiveStorage(context)
        }
        snapshot = snapshot.copy(storage = liveStorage)
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val isWide = maxWidth >= WideBreakpoint

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 840.dp)
                .padding(horizontal = 16.dp)
                .padding(top = 4.dp, bottom = 28.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(GroupGap),
        ) {
            AboutHeroRow(
                wallpaper = wallpaperBitmap,
                androidVersion = snapshot.androidVersion,
                deviceName = snapshot.deviceName,
                canEditDeviceName = snapshot.canEditDeviceName,
                isWide = isWide,
                onOpenAndroidVersion = onOpenAndroidVersion,
                onEditDeviceName = { showDeviceNameDialog = true },
            )

            HardwareBentoSection(
                snapshot = snapshot,
                isWide = isWide,
                onCopyProcessor = {
                    copyToClipboard(
                        context = context,
                        label = context.getString(R.string.about_processor_title),
                        value = snapshot.processor.replace("\n", " "),
                    )
                },
                onCopyMemory = {
                    copyToClipboard(
                        context = context,
                        label = context.getString(R.string.about_memory_title),
                        value = snapshot.memory,
                    )
                },
                onOpenStorage = onOpenStorage,
                onOpenKernel = { showKernelDialog = true },
                onOpenBattery = onOpenBattery,
            )

            BottomInfoSegmentedList(
                hachimiVersion = snapshot.hachimiVersion,
                buildDisplay = snapshot.buildDisplay,
                onOpenHachimiVersion = { showHachimiDialog = true },
                onTapBuildNumber = onTapBuildNumber,
                onCopyBuildNumber = {
                    copyToClipboard(
                        context = context,
                        label = context.getString(R.string.build_number),
                        value = snapshot.buildDisplay,
                    )
                },
                onOpenMoreDeviceInfo = onOpenMoreDeviceInfo,
            )
        }
    }

    if (showDeviceNameDialog) {
        EditDeviceNameDialog(
            currentName = snapshot.deviceName,
            onDismiss = { showDeviceNameDialog = false },
            onConfirm = { newName ->
                context.updateDeviceName(newName)
                snapshot = snapshot.copy(deviceName = newName)
                showDeviceNameDialog = false
            },
        )
    }

    if (showKernelDialog) {
        AlertDialog(
            onDismissRequest = { showKernelDialog = false },
            title = { Text(text = stringResource(R.string.kernel_version)) },
            text = {
                Text(
                    text = snapshot.kernelFull,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        copyToClipboard(
                            context = context,
                            label = context.getString(R.string.kernel_version),
                            value = snapshot.kernelFull,
                        )
                        showKernelDialog = false
                    },
                ) {
                    Text(text = stringResource(android.R.string.copy))
                }
            },
            dismissButton = {
                TextButton(onClick = { showKernelDialog = false }) {
                    Text(text = stringResource(R.string.dlg_ok))
                }
            },
        )
    }

    if (showHachimiDialog) {
        AlertDialog(
            onDismissRequest = { showHachimiDialog = false },
            title = { Text(text = stringResource(R.string.about_hachimi_version_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DialogKeyValueRow(
                        label = stringResource(R.string.about_hachimi_version_title),
                        value = snapshot.hachimiVersion,
                    )
                    DialogKeyValueRow(
                        label = stringResource(R.string.about_hachimi_build_date),
                        value = snapshot.hachimiBuildDate,
                    )
                    DialogKeyValueRow(
                        label = stringResource(R.string.about_hachimi_maintainer),
                        value = snapshot.hachimiMaintainer,
                    )
                    DialogKeyValueRow(
                        label = stringResource(R.string.about_hachimi_build_display),
                        value = snapshot.buildDisplay,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showHachimiDialog = false }) {
                    Text(text = stringResource(R.string.dlg_ok))
                }
            },
        )
    }
}

@Composable
private fun AboutHeroRow(
    wallpaper: ImageBitmap?,
    androidVersion: String,
    deviceName: String,
    canEditDeviceName: Boolean,
    isWide: Boolean,
    onOpenAndroidVersion: () -> Unit,
    onEditDeviceName: () -> Unit,
) {
    val heroHeight = if (isWide) 150.dp else 151.dp
    val wallpaperFraction = if (isWide) 0.696f else 0.565f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight),
        horizontalArrangement = Arrangement.spacedBy(BentoGap),
    ) {
        BlurredWallpaperCard(
            wallpaper = wallpaper,
            catHeight = if (isWide) 40.dp else 35.dp,
            catOffsetX = if (isWide) (-160).dp else 0.dp,
            modifier = Modifier
                .fillMaxWidth(wallpaperFraction)
                .fillMaxHeight(),
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(HeroInfoGap),
        ) {
            HeroAndroidCard(
                androidVersion = androidVersion,
                onClick = onOpenAndroidVersion,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            )

            HeroDeviceNameCard(
                deviceName = deviceName,
                enabled = canEditDeviceName,
                onClick = onEditDeviceName,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
private fun BlurredWallpaperCard(
    wallpaper: ImageBitmap?,
    catHeight: Dp,
    catOffsetX: Dp,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(OuterCornerRadius) }
    val catBitmap = ImageBitmap.imageResource(id = R.drawable.hachimi_about_cat_logo)

    Surface(
        shape = cardShape,
        color = aboutCardColor(),
        modifier = modifier,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .clip(cardShape),
        ) {
            // Keep the cat clear of the rounded corner in narrow split-screen panes.
            val maxShift = ((maxWidth - catHeight * CAT_LOGO_ASPECT_RATIO) / 2 - OuterCornerRadius)
                .coerceAtLeast(0.dp)
            if (wallpaper != null) {
                Image(
                    bitmap = wallpaper,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.14f
                            scaleY = 1.14f
                        }
                        .blur(
                            radius = 11.dp,
                            edgeTreatment = BlurredEdgeTreatment.Rectangle,
                        ),
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.surfaceContainerHigh,
                                    MaterialTheme.colorScheme.secondaryContainer,
                                ),
                            ),
                        ),
                )
            }

            val scrimColor = if (isSystemInDarkTheme()) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor.copy(alpha = 0.24f)),
            )

            Image(
                bitmap = catBitmap,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                filterQuality = FilterQuality.None,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .absoluteOffset(x = catOffsetX.coerceAtLeast(-maxShift))
                    .height(catHeight)
                    .aspectRatio(CAT_LOGO_ASPECT_RATIO),
            )
        }
    }
}

@Composable
private fun HeroAndroidCard(
    androidVersion: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(OuterCornerRadius) }
    Surface(
        shape = cardShape,
        color = aboutCardColor(),
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 15.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_about_android),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.about_android_brand),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Text(
                text = androidVersion,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = 34.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.8).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun HeroDeviceNameCard(
    deviceName: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(DeviceNameCornerRadius) }
    Surface(
        shape = cardShape,
        color = aboutCardColor(),
        modifier = modifier
            .clip(cardShape)
            .clickable(enabled = enabled, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = stringResource(R.string.my_device_info_device_name_preference_title),
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Text(
                text = deviceName,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 14.5.sp,
                    lineHeight = 19.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun HardwareBentoSection(
    snapshot: AboutDeviceSnapshot,
    isWide: Boolean,
    onCopyProcessor: () -> Unit,
    onCopyMemory: () -> Unit,
    onOpenStorage: () -> Unit,
    onOpenKernel: () -> Unit,
    onOpenBattery: () -> Unit,
) {
    val (processorVendor, processorModel) = remember(snapshot.processor) {
        splitProcessor(snapshot.processor)
    }
    val (memoryCapacity, memoryType) = remember(snapshot.memory) {
        splitMemory(snapshot.memory)
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(BentoGap),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(BentoGap),
        ) {
            TonalSpecBentoCard(
                label = stringResource(R.string.about_processor_title),
                badge = processorVendor,
                value = processorModel,
                watermarkRes = R.drawable.ic_about_cpu,
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                valueFontSize = 15.5f,
                onLongClick = onCopyProcessor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 88.dp),
            )

            TonalSpecBentoCard(
                label = stringResource(R.string.about_memory_title),
                badge = memoryType,
                value = memoryCapacity,
                watermarkRes = R.drawable.ic_about_ram,
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                valueFontSize = 19f,
                onLongClick = onCopyMemory,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 88.dp),
            )
        }

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 110.dp),
                horizontalArrangement = Arrangement.spacedBy(BentoGap),
            ) {
                StorageBentoCard(
                    storage = snapshot.storage,
                    onClick = onOpenStorage,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(BentoGap),
                ) {
                    KernelBentoCard(
                        kernelShort = snapshot.kernelShort,
                        onClick = onOpenKernel,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                    BatteryBentoCard(
                        battery = snapshot.battery,
                        onClick = onOpenBattery,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                    )
                }
            }
        } else {
            StorageBentoCard(
                storage = snapshot.storage,
                onClick = onOpenStorage,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 106.dp),
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(IntrinsicSize.Min)
                    .heightIn(min = 78.dp),
                horizontalArrangement = Arrangement.spacedBy(BentoGap),
            ) {
                KernelBentoCard(
                    kernelShort = snapshot.kernelShort,
                    onClick = onOpenKernel,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
                BatteryBentoCard(
                    battery = snapshot.battery,
                    onClick = onOpenBattery,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun TonalSpecBentoCard(
    label: String,
    badge: String?,
    value: String,
    @DrawableRes watermarkRes: Int,
    containerColor: Color,
    contentColor: Color,
    valueFontSize: Float,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(OuterCornerRadius) }
    val isDark = isSystemInDarkTheme()
    val pillBackground = if (isDark) {
        lerp(containerColor, contentColor, 0.16f)
    } else {
        lerp(MaterialTheme.colorScheme.surfaceBright, containerColor, 0.38f)
    }

    Surface(
        shape = cardShape,
        color = containerColor,
        contentColor = contentColor,
        modifier = modifier
            .clip(cardShape)
            .combinedClickable(
                onClick = {},
                onLongClickLabel = stringResource(android.R.string.copy),
                onLongClick = onLongClick,
            ),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                painter = painterResource(watermarkRes),
                contentDescription = null,
                tint = contentColor.copy(alpha = 0.12f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 10.dp)
                    .size(64.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        ),
                        color = contentColor.copy(alpha = 0.88f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!badge.isNullOrBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = pillBackground,
                            contentColor = contentColor,
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = valueFontSize.sp,
                        lineHeight = (valueFontSize + 4f).sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun StorageBentoCard(
    storage: AboutStorageInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(OuterCornerRadius) }

    Surface(
        shape = cardShape,
        color = aboutCardColor(),
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 15.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.storage_settings),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Icon(
                    painter = painterResource(R.drawable.ic_about_storage),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (storage.usedDisplay.isNotBlank() && storage.totalDisplay.isNotBlank()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = storage.usedDisplay,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontSize = 20.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.4).sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        Text(
                            text = "/ ${storage.totalDisplay}",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                } else {
                    Text(
                        text = storage.summary,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                Md3eStorageProgressBar(
                    storage = storage,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
private fun KernelBentoCard(
    kernelShort: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(OuterCornerRadius) }
    val watermarkAlpha = if (isSystemInDarkTheme()) 0.11f else 0.09f

    Surface(
        shape = cardShape,
        color = aboutCardColor(),
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                painter = painterResource(R.drawable.ic_about_kernel),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = watermarkAlpha),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 8.dp, y = 12.dp)
                    .size(60.dp)
                    .rotate(22f),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.kernel_version),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = kernelShort,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        lineHeight = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.2).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BatteryBentoCard(
    battery: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember { RoundedCornerShape(OuterCornerRadius) }
    val watermarkAlpha = if (isSystemInDarkTheme()) 0.11f else 0.09f
    val (batteryNum, batteryUnit) = remember(battery) { splitBattery(battery) }

    Surface(
        shape = cardShape,
        color = aboutCardColor(),
        modifier = modifier
            .clip(cardShape)
            .clickable(onClick = onClick),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Icon(
                painter = painterResource(R.drawable.ic_about_battery),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = watermarkAlpha),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = 6.dp, y = 12.dp)
                    .size(62.dp),
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 15.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = stringResource(R.string.about_battery_title),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontSize = 13.sp,
                        lineHeight = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )

                Spacer(modifier = Modifier.height(8.dp))

                if (batteryUnit != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = batteryNum,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontSize = 16.sp,
                                lineHeight = 22.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.2).sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                        Text(
                            text = batteryUnit,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                } else {
                    Text(
                        text = battery,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            lineHeight = 22.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun Md3eStorageProgressBar(
    storage: AboutStorageInfo,
    modifier: Modifier = Modifier,
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val stopIndicatorColor = MaterialTheme.colorScheme.primary

    val total = storage.totalBytes.coerceAtLeast(1L).toFloat()
    val usedFraction = (storage.usedBytes.toFloat() / total).coerceIn(0f, 1f)
    val freeFraction = (1f - usedFraction).coerceAtLeast(0f)

    val segments = remember(storage) {
        listOf(
            Color(StorageCategoryColors.SYSTEM) to storage.systemBytes.coerceAtLeast(0L).toFloat(),
            Color(StorageCategoryColors.APPS) to storage.appsBytes.coerceAtLeast(0L).toFloat(),
            Color(StorageCategoryColors.MEDIA) to storage.mediaBytes.coerceAtLeast(0L).toFloat(),
            Color(StorageCategoryColors.OTHER) to storage.otherBytes.coerceAtLeast(0L).toFloat(),
        ).filter { it.second > 0f }
    }

    Row(
        modifier = modifier.height(8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (usedFraction > 0f) {
            Row(
                modifier = Modifier
                    .weight(usedFraction.coerceAtLeast(0.04f))
                    .fillMaxHeight()
                    .clip(CircleShape),
            ) {
                if (segments.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(StorageCategoryColors.SYSTEM)),
                    )
                } else {
                    segments.forEach { (color, bytes) ->
                        Box(
                            modifier = Modifier
                                .weight(bytes)
                                .fillMaxHeight()
                                .background(color),
                        )
                    }
                }
            }
        }

        if (freeFraction > 0.01f) {
            Box(
                modifier = Modifier
                    .weight(freeFraction)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(trackColor),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val dotRadius = 2.dp.toPx()
                    val centerX = size.width - 2.dp.toPx() - dotRadius
                    drawCircle(
                        color = stopIndicatorColor,
                        radius = dotRadius,
                        center = Offset(x = centerX, y = size.height / 2f),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BottomInfoSegmentedList(
    hachimiVersion: String,
    buildDisplay: String,
    onOpenHachimiVersion: () -> Unit,
    onTapBuildNumber: () -> Unit,
    onCopyBuildNumber: () -> Unit,
    onOpenMoreDeviceInfo: () -> Unit,
) {
    val topShape = remember {
        RoundedCornerShape(
            topStart = OuterCornerRadius,
            topEnd = OuterCornerRadius,
            bottomStart = InnerCornerRadius,
            bottomEnd = InnerCornerRadius,
        )
    }
    val midShape = remember { RoundedCornerShape(InnerCornerRadius) }
    val bottomShape = remember {
        RoundedCornerShape(
            topStart = InnerCornerRadius,
            topEnd = InnerCornerRadius,
            bottomStart = OuterCornerRadius,
            bottomEnd = OuterCornerRadius,
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(SegmentedGap),
    ) {
        Surface(
            shape = topShape,
            color = aboutCardColor(),
            modifier = Modifier
                .fillMaxWidth()
                .clip(topShape)
                .clickable(onClick = onOpenHachimiVersion),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_about_hachimi_cat),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp),
                )
                Text(
                    text = stringResource(R.string.about_hachimi_version_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = hachimiVersion,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }

        Surface(
            shape = midShape,
            color = aboutCardColor(),
            modifier = Modifier
                .fillMaxWidth()
                .clip(midShape)
                .combinedClickable(
                    onClick = onTapBuildNumber,
                    onLongClick = onCopyBuildNumber,
                ),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_about_build),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.build_number),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = buildDisplay,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontSize = 12.5.sp,
                            lineHeight = 16.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Surface(
            shape = bottomShape,
            color = aboutCardColor(),
            modifier = Modifier
                .fillMaxWidth()
                .clip(bottomShape)
                .clickable(onClick = onOpenMoreDeviceInfo),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_about_info),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(21.dp),
                )
                Text(
                    text = stringResource(R.string.about_more_device_info_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Icon(
                    painter = painterResource(R.drawable.ic_about_chevron_right),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun EditDeviceNameDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val validator = remember { WifiDeviceNameTextValidator() }
    var text by remember(currentName) { mutableStateOf(currentName) }
    val isValid = remember(text) { validator.isTextValid(text) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = stringResource(R.string.my_device_info_device_name_preference_title))
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    singleLine = true,
                    isError = !isValid,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = stringResource(R.string.about_phone_device_name_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = { onConfirm(text.trim()) },
            ) {
                Text(text = stringResource(android.R.string.ok))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(android.R.string.cancel))
            }
        },
    )
}

@Composable
private fun DialogKeyValueRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

private fun splitProcessor(raw: String): Pair<String?, String> {
    val lines = raw.lines().map { it.trim() }.filter { it.isNotEmpty() }
    return if (lines.size >= 2) {
        lines.first() to lines.drop(1).joinToString(" ")
    } else {
        null to raw.trim()
    }
}

private fun splitMemory(raw: String): Pair<String, String?> {
    val trimmed = raw.trim()
    val match = Regex("""^(\d+\s*[A-Za-z]+)\s+(.+)$""").find(trimmed)
    return if (match != null) {
        match.groupValues[1] to match.groupValues[2]
    } else {
        trimmed to null
    }
}

private fun splitBattery(raw: String): Pair<String, String?> {
    val trimmed = raw.trim()
    val match = Regex("""^(\d+)\s+(.+)$""").find(trimmed)
    return if (match != null) {
        match.groupValues[1] to match.groupValues[2]
    } else {
        trimmed to null
    }
}

private fun copyToClipboard(context: Context, label: String, value: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
    Toast.makeText(
        context,
        context.getString(R.string.about_copied_to_clipboard, label),
        Toast.LENGTH_SHORT,
    ).show()
}
