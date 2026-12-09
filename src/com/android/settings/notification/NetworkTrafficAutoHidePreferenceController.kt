// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.notification

import android.content.Context
import android.provider.Settings
import androidx.preference.Preference
import com.android.settings.R
import com.android.settings.core.TogglePreferenceController

class NetworkTrafficAutoHidePreferenceController(context: Context, key: String) :
    TogglePreferenceController(context, key) {

    override fun getAvailabilityStatus(): Int = AVAILABLE

    override fun isChecked(): Boolean =
        Settings.Secure.getInt(mContext.contentResolver, SETTING_AUTOHIDE, 1) != 0

    override fun setChecked(isChecked: Boolean): Boolean =
        Settings.Secure.putInt(
            mContext.contentResolver,
            SETTING_AUTOHIDE,
            if (isChecked) 1 else 0,
        )

    override fun updateState(preference: Preference) {
        super.updateState(preference)
        val mode =
            Settings.Secure.getInt(
                mContext.contentResolver,
                NetworkTrafficModePreferenceController.SETTING_MODE,
                0,
            )
        preference.isEnabled = mode != 0
    }

    override fun getSliceHighlightMenuRes(): Int = R.string.menu_key_system

    companion object {
        private const val SETTING_AUTOHIDE = "network_traffic_autohide"
    }
}
