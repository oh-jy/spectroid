package org.intoorbit.spectrum.config;

import android.content.SharedPreferences;
import android.content.res.Resources;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.audio.AudioAnalyzer;
import org.intoorbit.spectrum.signal.TestSignalSource;
import org.intoorbit.spectrum.util.PreferenceValueReader;
import org.intoorbit.spectrum.window.WindowFunction;

public final class UserPreferences {
    private final SharedPreferences preferences;
    private final Resources resources;

    public UserPreferences(SharedPreferences preferences, Resources resources) {
        this.preferences = preferences;
        this.resources = resources;
    }

    public int getAudioSource() {
        return PreferenceValueReader.getStringAsInt(
                preferences, resources, R.string.pref_audioSource_key, R.string.pref_audioSource_default);
    }

    public int getDecimationCount() {
        return Math.max(0, Math.min(
                getFftSizeExponent(),
                PreferenceValueReader.getStringAsInt(
                        preferences, resources,
                        R.string.pref_decimations_key, R.string.pref_decimations_default)));
    }

    public int getFftSizeExponent() {
        return PreferenceValueReader.getStringAsInt(
                preferences, resources, R.string.pref_fftSizeLog_key, R.string.pref_fftSizeLog_default);
    }

    public boolean isLogarithmicFrequencyScale() {
        return preferences.getString(
                resources.getString(R.string.pref_frequencyAxisScale_key),
                resources.getString(R.string.pref_frequencyAxisScale_default))
                .equals(resources.getString(R.string.pref_frequencyAxisScale_logarithmic_value));
    }

    public boolean isMaxHoldEnabled() {
        return PreferenceValueReader.getBoolean(
                preferences, resources, R.string.pref_maxHoldTrace_key, R.string.pref_maxHoldTrace_default);
    }

    public int getPeakMarkerCount() {
        return PreferenceValueReader.getStringAsInt(
                preferences, resources, R.string.pref_peakMarkers_key, R.string.pref_peakMarkers_default);
    }

    public int getSampleRate() {
        return PreferenceValueReader.getStringAsInt(
                preferences, resources, R.string.pref_sampleRate_key, R.string.pref_sampleRate_default);
    }

    public float getSmoothingFactor() {
        return PreferenceValueReader.getFloat(
                preferences, resources, R.string.pref_smoothingFactor_key, R.string.pref_smoothingFactor_default);
    }

    public boolean isStayAwakeEnabled() {
        return PreferenceValueReader.getBoolean(
                preferences, resources, R.string.pref_stayAwake_key, R.string.pref_stayAwake_default);
    }

    public boolean isSubtractDcEnabled() {
        return PreferenceValueReader.getBoolean(
                preferences, resources, R.string.pref_subtractDc_key, R.string.pref_subtractDc_default);
    }

    public TestSignalSource getTestSignal() {
        return AudioAnalyzer.findTestSignal(preferences.getString(
                resources.getString(R.string.pref_testSignal_key),
                resources.getString(R.string.pref_testSignal_default)));
    }

    public int getTransformIntervalMillis() {
        return PreferenceValueReader.getStringAsInt(
                preferences, resources,
                R.string.pref_transformInterval_key, R.string.pref_transformInterval_default);
    }

    public float getWaterfallSizeFraction() {
        return PreferenceValueReader.getStringAsFloat(
                preferences, resources, R.string.pref_waterfallSize_key, R.string.pref_waterfallSize_default);
    }

    public WindowFunction getWindowFunction() {
        return AudioAnalyzer.findWindowFunction(preferences.getString(
                resources.getString(R.string.pref_windowFunction_key),
                resources.getString(R.string.pref_windowFunction_default)));
    }
}
