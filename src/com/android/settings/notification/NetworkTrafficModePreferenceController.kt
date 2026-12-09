// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.notification

import android.content.Context
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceScreen
import com.android.settings.core.BasePreferenceController

class NetworkTrafficModePreferenceController(context: Context, key: String) :
    BasePreferenceController(context, key), Preference.OnPreferenceChangeListener {

    private var preferenceScreen: PreferenceScreen? = null

    override fun getAvailabilityStatus(): Int = AVAILABLE

    override fun displayPreference(screen: PreferenceScreen) {
        super.displayPreference(screen)
        preferenceScreen = screen
    }

    override fun updateState(preference: Preference) {
        val listPreference = preference as? ListPreference ?: return
        val mode =
            Settings.Secure.getInt(mContext.contentResolver, SETTING_MODE, 0)
        listPreference.value = mode.toString()
        listPreference.summary = listPreference.entry
        updateDependentPreferences(mode != 0)
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        val mode = (newValue as? String)?.toIntOrNull() ?: return false
        Settings.Secure.putInt(mContext.contentResolver, SETTING_MODE, mode)
        (preference as? ListPreference)?.let {
            it.value = mode.toString()
            it.summary = it.entry
        }
        updateDependentPreferences(mode != 0)
        return true
    }

    private fun updateDependentPreferences(enabled: Boolean) {
        preferenceScreen?.findPreference<Preference>(KEY_AUTOHIDE)?.isEnabled = enabled
        preferenceScreen?.findPreference<Preference>(KEY_UNITS)?.isEnabled = enabled
    }

    companion object {
        const val SETTING_MODE = "network_traffic_mode"
        const val KEY_AUTOHIDE = "network_traffic_autohide"
        const val KEY_UNITS = "network_traffic_units"
    }
}
