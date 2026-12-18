package org.intoorbit.spectrum;

import android.app.ActionBar;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.media.AudioManager;
import android.os.Bundle;
import android.preference.ListPreference;
import android.preference.Preference;
import android.preference.PreferenceActivity;
import android.preference.PreferenceFragment;
import android.preference.PreferenceManager;
import android.view.Menu;
import android.view.MenuInflater;
import android.view.MenuItem;
import java.text.DecimalFormat;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.intoorbit.spectrum.preferences.SeekBarPreference;
import org.intoorbit.spectrum.preferences.InfoListPreference;
import org.intoorbit.spectrum.preferences.InfoSeekBarPreference;
import org.intoorbit.spectrum.util.AudioCapabilities;
import org.intoorbit.spectrum.util.AppLocale;
import org.intoorbit.spectrum.util.OpenSourceLicenseDialog;
import org.intoorbit.spectrum.util.PackageInfoProvider;

public class SettingsActivity extends PreferenceActivity {

    private static final Set<String> VALID_FRAGMENTS = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    AudioPreferenceFragment.class.getName(),
                    DisplayPreferenceFragment.class.getName(),
                    MiscellaneousPreferenceFragment.class.getName(),
                    AboutPreferenceFragment.class.getName())));

    public static class AboutPreferenceFragment extends PreferenceFragment {

        private final class LicenseClickListener implements Preference.OnPreferenceClickListener {
            private LicenseClickListener() {
            }

            @Override // android.preference.Preference.OnPreferenceClickListener
            public boolean onPreferenceClick(Preference preference) {
                OpenSourceLicenseDialog.create(getActivity()).show();
                return true;
            }
        }

        @Override // android.preference.PreferenceFragment, android.app.Fragment
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.pref_about);
            Activity activity = getActivity();
            try {
                findPreference(getString(R.string.pref_version_key))
                        .setSummary(PackageInfoProvider.getPackageInfo(activity).versionName);
            } catch (Exception unused) {
            }
            findPreference(getString(R.string.pref_openSourceLicenses_key))
                    .setOnPreferenceClickListener(new LicenseClickListener());
        }
    }

    public static class AudioPreferenceFragment extends PreferenceFragment implements SharedPreferences.OnSharedPreferenceChangeListener {

        private Resources resources;
        private AudioManager audioManager;
        private InfoListPreference audioSourcePreference;
        private InfoListPreference sampleRatePreference;
        private InfoListPreference fftSizePreference;
        private InfoListPreference decimationPreference;
        private InfoListPreference windowFunctionPreference;
        private InfoListPreference transformIntervalPreference;
        private InfoSeekBarPreference smoothingPreference;

        private int getNativeSampleRate() {
            return AudioCapabilities.getNativeSampleRate(
                    audioManager, Integer.parseInt(audioSourcePreference.getValue()), 16, 2);
        }

        private int getSelectedSampleRate() {
            int sampleRate = Integer.parseInt(sampleRatePreference.getValue());
            return sampleRate == 0 ? getNativeSampleRate() : sampleRate;
        }

        private int[] getAvailableAudioSources() {
            return AudioCapabilities.getAvailableAudioSources(16, 2);
        }

        private int[] getSupportedSampleRates() {
            return AudioCapabilities.getSupportedSampleRates(
                    Integer.parseInt(audioSourcePreference.getValue()), 16, 2);
        }

        private void populateAudioSources() {
            int[] audioSources = getAvailableAudioSources();
            CharSequence[] values = new CharSequence[audioSources.length];
            CharSequence[] names = new CharSequence[audioSources.length];
            for (int index = 0; index < audioSources.length; index++) {
                int audioSource = audioSources[index];
                values[index] = resources.getStringArray(R.array.pref_audioSource_values)[audioSource];
                names[index] = resources.getStringArray(R.array.pref_audioSource_names)[audioSource];
            }
            audioSourcePreference.setEntryValues(values);
            audioSourcePreference.setEntries(names);
        }

        private void populateDecimations() {
            int fftSizeExponent = Integer.parseInt(fftSizePreference.getValue());
            CharSequence[] values = new CharSequence[fftSizeExponent];
            CharSequence[] entries = new CharSequence[fftSizeExponent];
            int sampleRate = getSelectedSampleRate();
            DecimalFormat decimalFormat = new DecimalFormat();
            decimalFormat.setGroupingUsed(false);
            for (int decimation = 0; decimation < fftSizeExponent; decimation++) {
                double binWidth = (double) sampleRate / (1 << (fftSizeExponent + decimation));
                decimalFormat.setMaximumFractionDigits(
                        Math.max(0, ((int) (-Math.floor(Math.log10(binWidth)))) + 1));
                values[decimation] = Integer.toString(decimation);
                entries[decimation] = resources.getString(
                        R.string.pref_decimations_entry,
                        decimation,
                        decimalFormat.format(binWidth));
            }
            decimationPreference.setEntryValues(values);
            decimationPreference.setEntries(entries);
            if (Arrays.binarySearch(values, decimationPreference.getValue()) < 0) {
                decimationPreference.setValueIndex(
                        decimationPreference.getEntryValues().length - 1);
            }
        }

        private void populateFftSizes() {
            CharSequence[] entryValues = fftSizePreference.getEntryValues();
            CharSequence[] entries = new CharSequence[entryValues.length];
            int sampleRate = getSelectedSampleRate();
            DecimalFormat decimalFormat = new DecimalFormat();
            decimalFormat.setGroupingUsed(false);
            for (int index = 0; index < entryValues.length; index++) {
                int fftSize = 1 << Integer.parseInt(entryValues[index].toString());
                double binWidth = (double) sampleRate / fftSize;
                decimalFormat.setMaximumFractionDigits(
                        Math.max(0, ((int) (-Math.floor(Math.log10(binWidth)))) + 1));
                entries[index] = resources.getString(
                        R.string.pref_fftSizeLog_entry,
                        fftSize,
                        decimalFormat.format(binWidth));
            }
            fftSizePreference.setEntries(entries);
        }

        private void populateSampleRates() {
            int[] supportedSampleRates = getSupportedSampleRates();
            int length = supportedSampleRates.length + 1;
            CharSequence[] values = new CharSequence[length];
            CharSequence[] entries = new CharSequence[length];
            int nativeSampleRate = getNativeSampleRate();
            values[0] = Integer.toString(0);
            entries[0] = resources.getString(
                    R.string.pref_sampleRate_entry_native, nativeSampleRate);
            for (int index = 0; index < supportedSampleRates.length; index++) {
                int sampleRate = supportedSampleRates[index];
                values[index + 1] = Integer.toString(sampleRate);
                entries[index + 1] = resources.getString(
                        R.string.pref_sampleRate_entry, sampleRate);
            }
            sampleRatePreference.setEntryValues(values);
            sampleRatePreference.setEntries(entries);
        }

        @Override // android.preference.PreferenceFragment, android.app.Fragment
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            setHasOptionsMenu(true);
            addPreferencesFromResource(R.xml.pref_audio);
            Activity activity = getActivity();
            audioManager = (AudioManager) activity.getSystemService(Context.AUDIO_SERVICE);
            Resources resources = getResources();
            this.resources = resources;
            audioSourcePreference = (InfoListPreference) findPreference(
                    resources.getString(R.string.pref_audioSource_key));
            sampleRatePreference = (InfoListPreference) findPreference(
                    resources.getString(R.string.pref_sampleRate_key));
            fftSizePreference = (InfoListPreference) findPreference(
                    resources.getString(R.string.pref_fftSizeLog_key));
            decimationPreference = (InfoListPreference) findPreference(
                    resources.getString(R.string.pref_decimations_key));
            windowFunctionPreference = (InfoListPreference) findPreference(
                    resources.getString(R.string.pref_windowFunction_key));
            transformIntervalPreference = (InfoListPreference) findPreference(
                    resources.getString(R.string.pref_transformInterval_key));
            smoothingPreference = (InfoSeekBarPreference) findPreference(
                    resources.getString(R.string.pref_smoothingFactor_key));
            populateAudioSources();
            populateSampleRates();
            populateFftSizes();
            populateDecimations();
            PreferenceManager.getDefaultSharedPreferences(activity).registerOnSharedPreferenceChangeListener(this);
        }

        @Override // android.app.Fragment
        public void onCreateOptionsMenu(Menu menu, MenuInflater menuInflater) {
            super.onCreateOptionsMenu(menu, menuInflater);
            getActivity().getMenuInflater().inflate(R.menu.settings, menu);
        }

        @Override // android.preference.PreferenceFragment, android.app.Fragment
        public void onDestroy() {
            super.onDestroy();
            PreferenceManager.getDefaultSharedPreferences(getActivity()).unregisterOnSharedPreferenceChangeListener(this);
        }

        @Override // android.app.Fragment
        public boolean onOptionsItemSelected(MenuItem menuItem) {
            if (menuItem.getItemId() != R.id.action_reset_to_defaults) {
                return super.onOptionsItemSelected(menuItem);
            }
            fftSizePreference.setValue(resources.getString(R.string.pref_fftSizeLog_default));
            decimationPreference.setValue(resources.getString(R.string.pref_decimations_default));
            windowFunctionPreference.setValue(
                    resources.getString(R.string.pref_windowFunction_default));
            transformIntervalPreference.setValue(
                    resources.getString(R.string.pref_transformInterval_default));
        smoothingPreference.setValue(
                    Float.parseFloat(resources.getString(R.string.pref_smoothingFactor_default)));
            return true;
        }

        @Override // android.content.SharedPreferences.OnSharedPreferenceChangeListener
        public void onSharedPreferenceChanged(SharedPreferences sharedPreferences, String str) {
            if (str.equals(resources.getString(R.string.pref_audioSource_key))) {
                populateSampleRates();
                populateFftSizes();
                populateDecimations();
            } else if (str.equals(resources.getString(R.string.pref_sampleRate_key))) {
                populateFftSizes();
                populateDecimations();
            } else if (str.equals(resources.getString(R.string.pref_fftSizeLog_key))) {
                populateDecimations();
            }
        }
    }

    public static class DisplayPreferenceFragment extends PreferenceFragment {
        @Override // android.preference.PreferenceFragment, android.app.Fragment
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.pref_display);
        }
    }

    public static class MiscellaneousPreferenceFragment extends PreferenceFragment {
        @Override // android.preference.PreferenceFragment, android.app.Fragment
        public void onCreate(Bundle savedInstanceState) {
            super.onCreate(savedInstanceState);
            addPreferencesFromResource(R.xml.pref_misc);
            findPreference(getString(R.string.pref_language_key))
                    .setOnPreferenceChangeListener((preference, newValue) -> {
                        getActivity().recreate();
                        return true;
                    });
        }
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

    @Override // android.preference.PreferenceActivity
    protected boolean isValidFragment(String str) {
        return VALID_FRAGMENTS.contains(str);
    }

    @Override // android.preference.PreferenceActivity
    public void onBuildHeaders(List<PreferenceActivity.Header> list) {
        loadHeadersFromResource(R.xml.pref_headers, list);
    }

    @Override // android.preference.PreferenceActivity, android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ActionBar actionBar = getActionBar();
        if (actionBar != null) {
            actionBar.setDisplayHomeAsUpEnabled(true);
        }
    }

    @Override // android.preference.PreferenceActivity, android.app.Activity
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        if (menuItem.getItemId() != 16908332) {
            return super.onOptionsItemSelected(menuItem);
        }
        onBackPressed();
        return true;
    }
}
