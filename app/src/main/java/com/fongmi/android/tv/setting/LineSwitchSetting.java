package com.fongmi.android.tv.setting;

import com.github.catvod.utils.Prefers;

public class LineSwitchSetting {

    public static boolean isEnabled() {
        return Prefers.getBoolean("line_switch_enabled", true);
    }

    public static void putEnabled(boolean enabled) {
        Prefers.put("line_switch_enabled", enabled);
    }
}
