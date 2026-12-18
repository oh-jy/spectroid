package org.intoorbit.spectrum.util;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Build;
import android.preference.PreferenceManager;
import org.intoorbit.spectrum.R;
import java.util.Locale;

public final class AppLocale {
    private static final String LANGUAGE_SYSTEM = "system";
    private static final String LANGUAGE_CHINESE = "zh";

    private AppLocale() {
    }

    public static Context wrap(Context context) {
        String language = getSelectedLanguage(context);
        if (LANGUAGE_SYSTEM.equals(language)) {
            return context;
        }
        Locale locale = LANGUAGE_CHINESE.equals(language)
                ? Locale.SIMPLIFIED_CHINESE
                : Locale.ENGLISH;
        Configuration configuration = new Configuration(context.getResources().getConfiguration());
        configuration.setLocale(locale);
        if (Build.VERSION.SDK_INT >= 24) {
            configuration.setLayoutDirection(locale);
        }
        return context.createConfigurationContext(configuration);
    }

    public static boolean isCurrent(Context context) {
        String language = getSelectedLanguage(context);
        Locale expectedLocale = LANGUAGE_SYSTEM.equals(language)
                ? Locale.getDefault()
                : LANGUAGE_CHINESE.equals(language) ? Locale.SIMPLIFIED_CHINESE : Locale.ENGLISH;
        Locale actualLocale = context.getResources().getConfiguration().locale;
        return actualLocale != null && actualLocale.getLanguage().equals(expectedLocale.getLanguage());
    }

    private static String getSelectedLanguage(Context context) {
        return PreferenceManager.getDefaultSharedPreferences(context)
                .getString(context.getString(R.string.pref_language_key), LANGUAGE_SYSTEM);
    }
}
