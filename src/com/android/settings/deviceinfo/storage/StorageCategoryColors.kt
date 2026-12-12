// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.deviceinfo.storage

import androidx.annotation.ColorInt

object StorageCategoryColors {
    @JvmField
    @ColorInt
    val SYSTEM: Int = 0xFF8CD7CB.toInt()

    @JvmField
    @ColorInt
    val APPS: Int = 0xFFC19EEB.toInt()

    @JvmField
    @ColorInt
    val MEDIA: Int = 0xFFEEAA80.toInt()

    @JvmField
    @ColorInt
    val OTHER: Int = 0xFFEDD7A6.toInt()

    @JvmStatic
    @ColorInt
    fun colorForPreferenceKey(key: String?): Int = when (key) {
        StorageItemPreferenceController.SYSTEM_KEY,
        StorageItemPreferenceController.TEMPORARY_FILES_KEY -> SYSTEM
        StorageItemPreferenceController.APPS_KEY,
        StorageItemPreferenceController.GAMES_KEY -> APPS
        StorageItemPreferenceController.IMAGES_KEY,
        StorageItemPreferenceController.VIDEOS_KEY,
        StorageItemPreferenceController.AUDIO_KEY -> MEDIA
        StorageItemPreferenceController.DOCUMENTS_KEY,
        StorageItemPreferenceController.OTHER_KEY,
        StorageItemPreferenceController.TRASH_KEY -> OTHER
        else -> OTHER
    }
}
