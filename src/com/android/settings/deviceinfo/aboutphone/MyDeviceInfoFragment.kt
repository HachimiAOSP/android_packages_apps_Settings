// Copyright (C) 2026 The HachimiAOSP Project
// SPDX-License-Identifier: Apache-2.0

package com.android.settings.deviceinfo.aboutphone

import android.app.settings.SettingsEnums
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.widget.NestedScrollView
import com.android.settings.R
import com.android.settings.core.InstrumentedFragment
import com.android.settings.core.SubSettingLauncher
import com.android.settings.deviceinfo.BuildNumberPreferenceController
import com.android.settings.deviceinfo.StorageDashboardFragment
import com.android.settings.deviceinfo.batteryinfo.BatteryInfoFragment
import com.android.settings.deviceinfo.firmwareversion.FirmwareVersionSettings
import com.android.settings.fuelgauge.batteryusage.PowerUsageSummary
import com.android.settings.overlay.FeatureFactory
import com.android.settings.support.actionbar.HelpResourceProvider

// LINT.IfChange
class MyDeviceInfoFragment : InstrumentedFragment(), HelpResourceProvider {

    private lateinit var buildNumberController: BuildNumberPreferenceController

    override fun onAttach(context: Context) {
        super.onAttach(context)
        buildNumberController = BuildNumberPreferenceController(context, "build_number")
        buildNumberController.setHost(this)
        settingsLifecycle.addObserver(buildNumberController)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        if (!buildNumberController.onActivityResult(requestCode, resultCode, data)) {
            super.onActivityResult(requestCode, resultCode, data)
        }
    }

    override fun getMetricsCategory(): Int = SettingsEnums.DEVICEINFO

    override fun getHelpResource(): Int = R.string.help_uri_about

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        val context = requireContext()
        val composeView = ComposeView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
            )
            setContent {
                AboutDeviceScreen(
                    onTapBuildNumber = { buildNumberController.onBuildNumberClick() },
                    onOpenAndroidVersion = {
                        SubSettingLauncher(context)
                            .setDestination(FirmwareVersionSettings::class.java.name)
                            .setTitleRes(R.string.firmware_version)
                            .setSourceMetricsCategory(getMetricsCategory())
                            .launch()
                    },
                    onOpenStorage = {
                        SubSettingLauncher(context)
                            .setDestination(StorageDashboardFragment::class.java.name)
                            .setArguments(Bundle())
                            .setTitleRes(R.string.storage_settings)
                            .setSourceMetricsCategory(getMetricsCategory())
                            .launch()
                    },
                    onOpenBattery = {
                        val batteryInfoEnabled = FeatureFactory.featureFactory
                            .batterySettingsFeatureProvider
                            .isBatteryInfoEnabled(context)
                        val destination = if (batteryInfoEnabled) {
                            BatteryInfoFragment::class.java.name
                        } else {
                            PowerUsageSummary::class.java.name
                        }
                        val titleRes = if (batteryInfoEnabled) {
                            R.string.battery_info
                        } else {
                            R.string.power_usage_summary_title
                        }
                        SubSettingLauncher(context)
                            .setDestination(destination)
                            .setTitleRes(titleRes)
                            .setSourceMetricsCategory(getMetricsCategory())
                            .launch()
                    },
                    onOpenMoreDeviceInfo = {
                        SubSettingLauncher(context)
                            .setDestination(MoreDeviceInfoFragment::class.java.name)
                            .setTitleRes(R.string.about_more_device_info_title)
                            .setSourceMetricsCategory(getMetricsCategory())
                            .launch()
                    },
                )
            }
        }

        return NestedScrollView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
            )
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            addView(composeView)
        }
    }
}
// LINT.ThenChange(MyDeviceInfoScreen.kt, MyDeviceInfoApiFirstScreen.kt)
