// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.notification

import android.content.Context
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import com.android.settings.core.BasePreferenceController

class NetworkTrafficUnitsPreferenceController(context: Context, key: String) :
    BasePreferenceController(context, key), Preference.OnPreferenceChangeListener {

    override fun getAvailabilityStatus(): Int = AVAILABLE

    override fun updateState(preference: Preference) {
        val listPreference = preference as? ListPreference ?: return
        val units = Settings.Secure.getInt(mContext.contentResolver, SETTING_UNITS, 0)
        listPreference.value = units.toString()
        listPreference.summary = listPreference.entry
        val mode =
            Settings.Secure.getInt(
                mContext.contentResolver,
                NetworkTrafficModePreferenceController.SETTING_MODE,
                0,
            )
        listPreference.isEnabled = mode != 0
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        val units = (newValue as? String)?.toIntOrNull() ?: return false
        Settings.Secure.putInt(mContext.contentResolver, SETTING_UNITS, units)
        (preference as? ListPreference)?.let {
            it.value = units.toString()
            it.summary = it.entry
        }
        return true
    }

    companion object {
        private const val SETTING_UNITS = "network_traffic_units"
    }
}
