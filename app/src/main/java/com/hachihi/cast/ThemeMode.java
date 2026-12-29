package com.hachihi.cast;

import android.content.Context;
import android.content.res.Configuration;
import java.util.Calendar;

/** The 6 standardized Theme Selector modes supported across the app. */
enum ThemeMode {
    DAY("day", R.string.theme_day),
    NIGHT("night", R.string.theme_night),
    DAWN("dawn", R.string.theme_dawn),
    DUSK("dusk", R.string.theme_dusk),
    AUTO_TIME("auto_time", R.string.theme_auto_time),
    SYSTEM("system", R.string.theme_system);

    final String key;
    final int labelRes;

    ThemeMode(String key, int labelRes) {
        this.key = key;
        this.labelRes = labelRes;
    }

    static ThemeMode fromKey(String key, boolean legacyDark) {
        if (key != null) {
            for (ThemeMode m : values()) {
                if (m.key.equals(key)) return m;
            }
        }
        return legacyDark ? NIGHT : DAY;
    }

    /** Resolves meta-modes (AUTO_TIME, SYSTEM) to one of the 4 concrete palettes. */
    ThemeMode resolve(Context context) {
        if (this == AUTO_TIME) {
            int hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
            if (hour >= 6 && hour < 11) return DAWN;
            if (hour >= 11 && hour < 17) return DAY;
            if (hour >= 17 && hour < 20) return DUSK;
            return NIGHT;
        }
        if (this == SYSTEM) {
            int nightMask = context.getResources().getConfiguration().uiMode
                    & Configuration.UI_MODE_NIGHT_MASK;
            return nightMask == Configuration.UI_MODE_NIGHT_YES ? NIGHT : DAY;
        }
        return this;
    }
}
