package com.mira.app.util;

import android.content.Context;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.color.DynamicColors;
import com.mira.app.MiraApplication;

/**
 * Applies Material You colours when the user opted in. Android 12+ derives the
 * palette from the wallpaper; older versions and disabled preferences keep the
 * purple brand palette untouched.
 */
public final class MiraTheme {

    private MiraTheme() {
    }

    public static boolean apply(AppCompatActivity activity) {
        boolean enabled = usesDynamicColor(activity);
        if (enabled) {
            DynamicColors.applyToActivityIfAvailable(activity);
        }
        return enabled;
    }

    public static boolean usesDynamicColor(Context context) {
        return context
                .getSharedPreferences(
                        MiraApplication.PREFS,
                        Context.MODE_PRIVATE
                )
                .getBoolean(MiraApplication.PREF_DYNAMIC_COLOR, false);
    }
}
