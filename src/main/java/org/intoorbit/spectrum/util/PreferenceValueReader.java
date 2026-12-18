package org.intoorbit.spectrum.util;

import android.content.SharedPreferences;
import android.content.res.Resources;

public final class PreferenceValueReader {
    private PreferenceValueReader() {
    }

    public static boolean getBoolean(
            SharedPreferences preferences, Resources resources, int keyResource, int defaultValueResource) {
        String key = resources.getString(keyResource);
        boolean defaultValue = Boolean.parseBoolean(resources.getString(defaultValueResource));
        try {
            return preferences.getBoolean(key, defaultValue);
        } catch (Exception unused) {
            preferences.edit().remove(key).apply();
            return defaultValue;
        }
    }

    public static float getFloat(
            SharedPreferences preferences, Resources resources, int keyResource, int defaultValueResource) {
        String key = resources.getString(keyResource);
        float defaultValue = Float.parseFloat(resources.getString(defaultValueResource));
        try {
            return preferences.getFloat(key, defaultValue);
        } catch (Exception unused) {
            preferences.edit().remove(key).apply();
            return defaultValue;
        }
    }

    public static float getStringAsFloat(
            SharedPreferences preferences, Resources resources, int keyResource, int defaultValueResource) {
        String key = resources.getString(keyResource);
        try {
            String value = preferences.getString(key, null);
            if (value != null) {
                return Float.parseFloat(value);
            }
        } catch (Exception unused) {
            preferences.edit().remove(key).apply();
        }
        return Float.parseFloat(resources.getString(defaultValueResource));
    }

    public static int getStringAsInt(
            SharedPreferences preferences, Resources resources, int keyResource, int defaultValueResource) {
        String key = resources.getString(keyResource);
        try {
            String value = preferences.getString(key, null);
            if (value != null) {
                return Integer.parseInt(value);
            }
        } catch (Exception unused) {
            preferences.edit().remove(key).apply();
        }
        return Integer.parseInt(resources.getString(defaultValueResource));
    }
}
