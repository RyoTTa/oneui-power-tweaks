package com.galaxy.powermanager.data

/**
 * The only system settings this app is allowed to touch.
 *
 * [key] and [enabledValue] are the raw values written to Settings.Global.
 * What these values do on a given Samsung firmware is NOT asserted here;
 * user-facing descriptions live in string resources and are worded as
 * "reported behaviour", separate from the raw values.
 */
enum class ManagedSetting(val key: String, val enabledValue: String) {
    CPU_PERFORMANCE_RESTRICTION("restricted_device_performance", "1,1"),
    BACKGROUND_DATA_RETENTION("low_power_back_data_off", "0");

    companion object {
        /** Allow-list lookup. Any key not listed here can never be written. */
        fun fromKey(key: String): ManagedSetting? = entries.firstOrNull { it.key == key }
        val allowedKeys: Set<String> get() = entries.map { it.key }.toSet()
    }
}

enum class PowerProfile {
    /** Every managed setting is at the value it had before this app first changed it. */
    ORIGINAL,

    /** restricted_device_performance = 1,1 and low_power_back_data_off = 0. */
    CUSTOM_POWER_SAVING,

    /** Anything else: settings were changed individually. */
    CUSTOM;

    companion object {
        fun fromName(name: String?): PowerProfile? = entries.firstOrNull { it.name == name }

        /** Target state for each setting: true = enabled value, false = original value. */
        val POWER_SAVING_TARGETS: Map<ManagedSetting, Boolean> =
            ManagedSetting.entries.associateWith { true }
        val ORIGINAL_TARGETS: Map<ManagedSetting, Boolean> =
            ManagedSetting.entries.associateWith { false }
    }
}
