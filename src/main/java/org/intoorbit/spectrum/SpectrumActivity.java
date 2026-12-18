package org.intoorbit.spectrum;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.Resources;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.preference.PreferenceManager;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Locale;
import org.intoorbit.spectrum.audio.AudioAnalyzer;
import org.intoorbit.spectrum.audio.AudioInitializationException;
import org.intoorbit.spectrum.config.UserPreferences;
import org.intoorbit.spectrum.dsp.DecibelConverter;
import org.intoorbit.spectrum.dsp.SpectrumCalculator;
import org.intoorbit.spectrum.diagnostic.DiagnosticAnalysis;
import org.intoorbit.spectrum.diagnostic.DiagnosticCaptureDialog;
import org.intoorbit.spectrum.diagnostic.DiagnosticGuideActivity;
import org.intoorbit.spectrum.diagnostic.DiagnosticHistoryActivity;
import org.intoorbit.spectrum.diagnostic.WavAudioRecorder;
import org.intoorbit.spectrum.signal.TestSignalSource;
import org.intoorbit.spectrum.util.AppLocale;
import org.intoorbit.spectrum.util.DialogStyler;
import org.intoorbit.spectrum.views.SpectrumView;
import org.intoorbit.spectrum.util.SpectrumExport;

public class SpectrumActivity extends Activity
        implements SpectrumView.OnMarkerChangeListener, DiagnosticCaptureDialog.CaptureHost {

    private Resources resources;
    private SharedPreferences preferences;
    private UserPreferences userPreferences;
    private SpectrumView spectrumView;
    private MenuItem hideMarkerMenuItem;
    private AudioAnalyzer analyzer;
    private boolean resumeAnalyzerOnStart;
    private final Object captureLock = new Object();
    private float[] lastFrequencies = new float[0];
    private float[] lastSpectrum = new float[0];
    private volatile boolean captureActive;
    private WavAudioRecorder rawAudioRecorder;
    private TextView captureCountdownOverlay;
    private int captureRemainingSeconds;

    private final class LiveAudioAnalyzer extends AudioAnalyzer {
        private LiveAudioAnalyzer(Context context) {
            super(context);
        }

        @Override
        protected float[] processSpectrum(float[] spectrum) {
            float[] previous = spectrumView.setSpectrum(spectrum);
            if (captureActive) {
                synchronized (captureLock) {
                    lastSpectrum = spectrum.clone();
                    SpectrumView.ExportSnapshot snapshot = spectrumView.getExportSnapshot();
                    if (snapshot != null) {
                        lastFrequencies = snapshot.frequencies;
                    } else if (lastFrequencies.length != spectrum.length) {
                        lastFrequencies = new float[spectrum.length];
                    }
                }
            }
            return previous;
        }
    }

    @Override
    public String describeCaptureParameters() {
        AudioAnalyzer.Diagnostics diagnostics = analyzer.getDiagnostics();
        return String.format(
                Locale.US,
                "audio_source=%d->%d,sample_rate=%d->%d,fft=%d,decimations=%d,window=%s,interval_ms=%d,smoothing=%.2f,axis=%s,test_signal=%s",
                diagnostics.requestedAudioSource,
                diagnostics.actualAudioSource,
                diagnostics.requestedSampleRate,
                diagnostics.actualSampleRate,
                analyzer.getFftSize(),
                analyzer.getDecimationCount(),
                userPreferences.getWindowFunction().getClass().getSimpleName(),
                userPreferences.getTransformIntervalMillis(),
                userPreferences.getSmoothingFactor(),
                userPreferences.isLogarithmicFrequencyScale() ? "logarithmic" : "linear",
                userPreferences.getTestSignal() == null
                        ? "off" : userPreferences.getTestSignal().getClass().getSimpleName());
    }

    @Override
    public void setDiagnosticCaptureActive(boolean active) {
        if (!active) {
            stopRawAudioCapture();
        }
        captureActive = active;
    }

    @Override
    public void takeDiagnosticFrame(DiagnosticAnalysis analysis) {
        synchronized (captureLock) {
            if (captureActive && lastFrequencies.length > 0 && lastSpectrum.length > 0) {
                analysis.addFrame(lastFrequencies, lastSpectrum);
            }
        }
    }

    @Override
    public SpectrumView getSpectrumView() {
        return spectrumView;
    }

    @Override
    public void startRawAudioCapture(java.io.File file) {
        stopRawAudioCapture();
        try {
            rawAudioRecorder = new WavAudioRecorder(file, analyzer.getSampleRate(), 2);
            analyzer.setRawAudioSink(rawAudioRecorder);
        } catch (Exception exception) {
            rawAudioRecorder = null;
        }
    }

    @Override
    public void stopRawAudioCapture() {
        if (analyzer != null) {
            analyzer.setRawAudioSink(null);
        }
        if (rawAudioRecorder != null) {
            rawAudioRecorder.close();
            rawAudioRecorder = null;
        }
    }

    @Override
    public void showCaptureCountdown(int remainingSeconds) {
        captureRemainingSeconds = remainingSeconds;
        if (captureCountdownOverlay == null) {
            TextView overlay = new TextView(this);
            overlay.setGravity(Gravity.CENTER);
            overlay.setTextColor(Color.WHITE);
            overlay.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
            overlay.setTypeface(Typeface.DEFAULT_BOLD);
            overlay.setBackgroundResource(R.drawable.bg_capture_countdown);
            overlay.setElevation(dp(6));
            overlay.setOnClickListener(unused -> showCaptureCountdownDialog());
            FrameLayout.LayoutParams params =
                    new FrameLayout.LayoutParams(dp(76), dp(76));
            params.gravity = Gravity.BOTTOM | Gravity.END;
            params.setMargins(0, 0, dp(24), dp(24));
            addContentView(overlay, params);
            captureCountdownOverlay = overlay;
        }
        captureCountdownOverlay.setVisibility(View.VISIBLE);
        captureCountdownOverlay.setText(String.valueOf(remainingSeconds));
        captureCountdownOverlay.setContentDescription(
                getString(R.string.diagnostic_capture_overlay_description, remainingSeconds));
    }

    @Override
    public void hideCaptureCountdown() {
        if (captureCountdownOverlay != null) {
            captureCountdownOverlay.setVisibility(View.GONE);
        }
    }

    private void showCaptureCountdownDialog() {
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.diagnostic_capture_overlay_title)
                .setMessage(getString(
                        R.string.diagnostic_capture_overlay_message, captureRemainingSeconds))
                .setPositiveButton(R.string.diagnostic_capture_stop,
                        (unused, which) -> DiagnosticCaptureDialog.cancelActiveCapture(this))
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        DialogStyler.style(dialog);
        dialog.show();
    }

    private int dp(int value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, getResources().getDisplayMetrics()));
    }

    private boolean requestMicrophonePermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < 23 || checkSelfPermission("android.permission.RECORD_AUDIO") == 0) {
            return false;
        }
        requestPermissions(new String[]{"android.permission.RECORD_AUDIO"}, 0);
        return true;
    }

    private void restorePlotBounds() {
        spectrumView.setAxisRange(
                preferences.getFloat("spectrum_plot_x_min_linear", Float.NEGATIVE_INFINITY),
                preferences.getFloat("spectrum_plot_x_max_linear", Float.POSITIVE_INFINITY),
                preferences.getFloat("spectrum_plot_y_min", Float.NEGATIVE_INFINITY),
                preferences.getFloat("spectrum_plot_y_max", Float.POSITIVE_INFINITY));
    }

    private void startAnalyzer() {
        if (requestMicrophonePermissionIfNeeded()) {
            return;
        }
        analyzer.stop();
        applyAudioSource();
        applySampleRate();
        try {
            analyzer.start();
        } catch (AudioInitializationException exception) {
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
            analyzer.stop();
        } catch (Exception exception) {
            Toast.makeText(this, exception.getMessage(), Toast.LENGTH_LONG).show();
            analyzer.stop();
        }
        invalidateOptionsMenu();
        if (analyzer.isRunning() && userPreferences.isStayAwakeEnabled()) {
            getWindow().addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void stopAnalyzer() {
        getWindow().clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        analyzer.stop();
        invalidateOptionsMenu();
    }

    private void savePlotBounds() {
        preferences.edit()
                .putFloat("spectrum_plot_x_min_linear", spectrumView.getXAxisMin())
                .putFloat("spectrum_plot_x_max_linear", spectrumView.getXAxisMax())
                .putFloat("spectrum_plot_y_min", spectrumView.getYAxisMin())
                .putFloat("spectrum_plot_y_max", spectrumView.getYAxisMax())
                .apply();
    }

    private void applyAudioSource() {
        int audioSource = userPreferences.getAudioSource();
        if (analyzer.getRequestedAudioSource() != audioSource) {
            boolean wasRunning = analyzer.isRunning();
            if (wasRunning) {
                stopAnalyzer();
            }
            analyzer.setAudioSource(audioSource);
            if (wasRunning) {
                startAnalyzer();
            }
        }
    }

    private void applyTransformSize() {
        int fftSize = 1 << userPreferences.getFftSizeExponent();
        int decimationCount = userPreferences.getDecimationCount();
        if (analyzer.getFftSize() == fftSize && analyzer.getDecimationCount() == decimationCount) {
            return;
        }
        boolean wasRunning = analyzer.isRunning();
        if (wasRunning) {
            stopAnalyzer();
        }
        analyzer.setTransformSize(fftSize, decimationCount);
        applyFrequencyBins();
        if (wasRunning) {
            startAnalyzer();
        }
    }

    private void applyMaxHold() {
        spectrumView.setMaxHoldTraceEnabled(userPreferences.isMaxHoldEnabled());
    }

    private void applyPeakMarkers() {
        spectrumView.setPeakMarkerCount(userPreferences.getPeakMarkerCount());
    }

    private void applySampleRate() {
        int sampleRate = userPreferences.getSampleRate();
        if (analyzer.getRequestedSampleRate() != sampleRate) {
            boolean wasRunning = analyzer.isRunning();
            if (wasRunning) {
                stopAnalyzer();
            }
            analyzer.setSampleRate(sampleRate);
            applyFrequencyBins();
            if (wasRunning) {
                startAnalyzer();
            }
        }
    }

    private void applySmoothing() {
        float smoothingFactor = userPreferences.getSmoothingFactor();
        if (analyzer.getSmoothingFactor() != smoothingFactor) {
            analyzer.setSmoothingFactor(smoothingFactor);
        }
    }

    private void applyFrequencyBins() {
        boolean logarithmicScale = userPreferences.isLogarithmicFrequencyScale();
        if (!logarithmicScale) {
            spectrumView.setXAxisScaleIsLog(false);
        }
        int fftSize = analyzer.getFftSize();
        int decimationCount = analyzer.getDecimationCount();
        int sampleRate = analyzer.getSampleRate();
        if (fftSize > 0) {
            float[] frequencies = SpectrumCalculator.createBinFrequencies(fftSize, decimationCount);
            for (int index = 0; index < frequencies.length; index++) {
                frequencies[index] *= sampleRate;
            }
            float[] bandwidths = SpectrumCalculator.createBinBandwidths(fftSize, decimationCount);
            for (int index = 0; index < bandwidths.length; index++) {
                bandwidths[index] *= sampleRate;
            }
            spectrumView.setFrequencies(frequencies, bandwidths);
            spectrumView.setAxisLimits(
                    frequencies[logarithmicScale ? 1 : 0],
                    frequencies[frequencies.length - 1],
                    DecibelConverter.MIN_DECIBELS,
                    0.0f);
        }
        if (logarithmicScale) {
            spectrumView.setXAxisScaleIsLog(true);
        }
    }

    private void applySubtractDc() {
        analyzer.setSubtractDc(userPreferences.isSubtractDcEnabled());
    }

    private void applyTestSignal() {
        TestSignalSource testSignal = userPreferences.getTestSignal();
        if (analyzer.getTestSignal() != testSignal) {
            analyzer.setTestSignal(testSignal);
        }
    }

    private void applyTransformInterval() {
        long transformInterval = userPreferences.getTransformIntervalMillis();
        if (analyzer.getTransformIntervalMillis() != transformInterval) {
            analyzer.setTransformIntervalMillis(transformInterval);
        }
    }

    private void applyWaterfallSize() {
        spectrumView.setWaterfallHeightFraction(userPreferences.getWaterfallSizeFraction());
    }

    private void applyWindowFunction() {
        analyzer.setWindowFunction(userPreferences.getWindowFunction());
    }

    private void shareExport(int itemId) {
        try {
            Intent shareIntent;
            if (itemId == R.id.action_share_screenshot) {
                shareIntent = SpectrumExport.shareScreenshot(this, spectrumView, analyzer.getSampleRate());
            } else if (itemId == R.id.action_export_csv) {
                shareIntent = SpectrumExport.exportCsv(this, spectrumView);
            } else {
                shareIntent = SpectrumExport.exportJson(this, spectrumView);
            }
            startActivity(Intent.createChooser(shareIntent, getString(R.string.export_chooser_title)));
        } catch (Exception exception) {
            Toast.makeText(this, R.string.export_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void copyMarkerReading() {
        SpectrumView.MarkerReading reading = spectrumView.getMarkerReading();
        if (reading == null) {
            return;
        }
        String text = String.format(Locale.US, "%.7g Hz, %.2f dB",
                reading.frequencyHz, reading.decibel);
        SpectrumView.MarkerDifference difference = spectrumView.getMarkerDifference();
        if (difference != null) {
            text += String.format(Locale.US, "\nDelta: %.7g Hz, %.2f dB",
                    difference.frequencyHz, difference.decibel);
        }
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("Spectroid marker", text));
        Toast.makeText(this, R.string.marker_copy_success, Toast.LENGTH_SHORT).show();
    }

    private void showDiagnostics() {
        AudioAnalyzer.Diagnostics diagnostics = analyzer.getDiagnostics();
        String message = getString(
                R.string.diagnostic_body,
                diagnostics.requestedAudioSource,
                diagnostics.actualAudioSource,
                diagnostics.requestedSampleRate,
                diagnostics.actualSampleRate,
                diagnostics.requestedTransformIntervalMillis,
                diagnostics.actualTransformIntervalMillis,
                diagnostics.completedTransformCount,
                diagnostics.capturedSampleCount,
                diagnostics.emptyReadCount,
                diagnostics.audioReadErrorCount,
                diagnostics.requestedSampleRate > 0
                        && diagnostics.requestedSampleRate != diagnostics.actualSampleRate
                        ? getString(R.string.diagnostic_sample_rate_mismatch) : "",
                diagnostics.averageProcessingTimeMillis,
                spectrumView.getRenderedFrameCount(),
                spectrumView.getDelayedFrameCount());
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.diagnostic_title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .create();
        DialogStyler.style(dialog);
        dialog.show();
    }

    @Override
    public void onMarkerChanged(SpectrumView spectrumView, int markerBin) {
        MenuItem menuItem = hideMarkerMenuItem;
        if (menuItem != null) {
            menuItem.setVisible(markerBin >= 0);
        }
    }

    @Override // android.app.Activity
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (Build.VERSION.SDK_INT >= 18) {
            setRequestedOrientation(13);
        }
        resources = getResources();
        SharedPreferences defaultSharedPreferences = PreferenceManager.getDefaultSharedPreferences(this);
        preferences = defaultSharedPreferences;
        userPreferences = new UserPreferences(defaultSharedPreferences, resources);
        setContentView(R.layout.activity_spectrum);
        SpectrumView spectrumView = (SpectrumView) findViewById(R.id.view_spectrum);
        this.spectrumView = spectrumView;
        spectrumView.setOnMarkerChangeListener(this);
        analyzer = new LiveAudioAnalyzer(this);
        if (savedInstanceState == null) {
            resumeAnalyzerOnStart = true;
        } else {
            resumeAnalyzerOnStart = savedInstanceState.getBoolean("SpectrumActivity.running");
        }
    }

    @Override // android.app.Activity
    public boolean onCreateOptionsMenu(Menu menu) {
        boolean zOnCreateOptionsMenu = super.onCreateOptionsMenu(menu);
        getMenuInflater().inflate(R.menu.spectrum, menu);
        hideMarkerMenuItem = menu.findItem(R.id.action_hide_marker);
        return zOnCreateOptionsMenu;
    }

    @Override // android.app.Activity
    protected void onDestroy() {
        if (isFinishing() && DiagnosticCaptureDialog.isCaptureRunning()) {
            DiagnosticCaptureDialog.cancelActiveCapture(null);
        }
        super.onDestroy();
    }

    @Override // android.app.Activity
    public boolean onOptionsItemSelected(MenuItem menuItem) {
        int itemId = menuItem.getItemId();
        if (itemId == R.id.action_hide_marker) {
            spectrumView.setMarkerBin(-1);
            return true;
        }
        if (itemId == R.id.action_copy_marker_reading) {
            copyMarkerReading();
            return true;
        }
        if (itemId == R.id.action_toggle_marker_lock) {
            spectrumView.setMarkerLocked(!spectrumView.isMarkerLocked());
            invalidateOptionsMenu();
            return true;
        }
        if (itemId == R.id.action_set_second_marker) {
            spectrumView.beginSecondaryMarkerSelection();
            Toast.makeText(this, R.string.action_setSecondMarker, Toast.LENGTH_SHORT).show();
            return true;
        }
        if (itemId == R.id.action_clear_second_marker) {
            spectrumView.clearSecondaryMarker();
            invalidateOptionsMenu();
            return true;
        }
        if (itemId == R.id.action_pause) {
            if (analyzer.isRunning()) {
                stopAnalyzer();
            } else {
                startAnalyzer();
            }
            return true;
        }
        if (itemId == R.id.action_reset_max_hold) {
            spectrumView.resetMaxHold();
            return true;
        }
        if (itemId == R.id.action_share_screenshot
                || itemId == R.id.action_export_csv
                || itemId == R.id.action_export_json) {
            shareExport(itemId);
            return true;
        }
        if (itemId == R.id.action_show_diagnostics) {
            showDiagnostics();
            return true;
        }
        if (itemId == R.id.action_start_diagnostic_capture) {
            DiagnosticCaptureDialog.show(this, this);
            return true;
        }
        if (itemId == R.id.action_diagnostic_history) {
            startActivity(new Intent(this, DiagnosticHistoryActivity.class));
            return true;
        }
        if (itemId == R.id.action_diagnostic_guide) {
            startActivity(new Intent(this, DiagnosticGuideActivity.class));
            return true;
        }
        if (itemId == R.id.action_settings) {
            startActivity(new Intent(this, (Class<?>) SettingsActivity.class));
            return true;
        }
        return super.onOptionsItemSelected(menuItem);
    }

    @Override // android.app.Activity
    protected void onPause() {
        super.onPause();
        savePlotBounds();
    }

    @Override // android.app.Activity
    public boolean onPrepareOptionsMenu(Menu menu) {
        boolean zOnPrepareOptionsMenu = super.onPrepareOptionsMenu(menu);
        hideMarkerMenuItem.setVisible(((float) spectrumView.getMarkerBin()) >= 0.0f);
        boolean hasMarker = spectrumView.getMarkerBin() >= 0;
        menu.findItem(R.id.action_copy_marker_reading)
                .setVisible(spectrumView.getMarkerBin() >= 0);
        menu.findItem(R.id.action_toggle_marker_lock)
                .setVisible(hasMarker)
                .setTitle(spectrumView.isMarkerLocked()
                        ? R.string.action_unlockMarker : R.string.action_lockMarker);
        menu.findItem(R.id.action_set_second_marker).setVisible(hasMarker);
        menu.findItem(R.id.action_clear_second_marker)
                .setVisible(spectrumView.getSecondaryMarkerBin() >= 0);
        MenuItem menuItemFindItem = menu.findItem(R.id.action_pause);
        if (analyzer.isRunning()) {
            menuItemFindItem.setIcon(R.drawable.ic_action_pause);
            menuItemFindItem.setTitle(R.string.action_pause);
        } else {
            menuItemFindItem.setIcon(R.drawable.ic_action_play);
            menuItemFindItem.setTitle(R.string.action_unpause);
        }
        menu.findItem(R.id.action_reset_max_hold)
                .setVisible(spectrumView.getMaxHoldTraceEnabled());
        return zOnPrepareOptionsMenu;
    }

    @Override // android.app.Activity
    public void onRequestPermissionsResult(
            int requestCode, String[] permissions, int[] grantResults) {
        if (requestCode != 0) {
            return;
        }
        if (grantResults.length <= 0 || grantResults[0] != 0) {
            Toast.makeText(this, R.string.toast_permissionRequiredRecordAudio, Toast.LENGTH_LONG).show();
        } else {
            if (analyzer.isRunning()) {
                return;
            }
            startAnalyzer();
        }
    }

    @Override // android.app.Activity
    protected void onRestoreInstanceState(Bundle savedInstanceState) {
        super.onRestoreInstanceState(savedInstanceState);
    }

    @Override // android.app.Activity
    protected void onResume() {
        super.onResume();
        if (!AppLocale.isCurrent(this)) {
            recreate();
        }
    }

    @Override
    protected void attachBaseContext(Context newBase) {
        super.attachBaseContext(AppLocale.wrap(newBase));
    }

    @Override // android.app.Activity
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putBoolean("SpectrumActivity.running", analyzer.isRunning());
    }

    @Override // android.app.Activity
    protected void onStart() {
        super.onStart();
        applyAudioSource();
        applySampleRate();
        applySubtractDc();
        applyTransformSize();
        applyWindowFunction();
        applyTransformInterval();
        applySmoothing();
        applyTestSignal();
        applyFrequencyBins();
        applyWaterfallSize();
        applyMaxHold();
        applyPeakMarkers();
        restorePlotBounds();
        if (resumeAnalyzerOnStart) {
            startAnalyzer();
        }
    }

    @Override // android.app.Activity
    protected void onStop() {
        super.onStop();
        stopRawAudioCapture();
        boolean wasRunning = analyzer.isRunning();
        resumeAnalyzerOnStart = wasRunning;
        if (wasRunning) {
            stopAnalyzer();
        }
    }
}
