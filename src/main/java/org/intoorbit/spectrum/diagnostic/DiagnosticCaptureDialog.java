package org.intoorbit.spectrum.diagnostic;

import android.app.AlertDialog;
import android.content.Context;
import android.content.DialogInterface;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.util.Log;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import java.util.Locale;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.util.DialogStyler;
import org.intoorbit.spectrum.util.SpectrumExport;
import org.intoorbit.spectrum.views.SpectrumView;

public final class DiagnosticCaptureDialog {
    private static final String TAG = "SpectroidDiagnostic";
    private static final int CUSTOM_DURATION_POSITION = 2;
    private static final int MIN_DURATION_SECONDS = 10;
    private static final int MAX_DURATION_SECONDS = 300;

    private static CountDownTimer activeTimer;
    private static CaptureHost activeHost;
    private static AlertDialog activeDialog;
    private static boolean captureCancelled;

    public interface CaptureHost {
        String describeCaptureParameters();
        void setDiagnosticCaptureActive(boolean active);
        void takeDiagnosticFrame(DiagnosticAnalysis analysis);
        SpectrumView getSpectrumView();
        void startRawAudioCapture(File file);
        void stopRawAudioCapture();
        void showCaptureCountdown(int remainingSeconds);
        void hideCaptureCountdown();
    }

    private DiagnosticCaptureDialog() {
    }

    public static boolean isCaptureRunning() {
        return activeTimer != null;
    }

    public static void cancelActiveCapture(Context context) {
        captureCancelled = true;
        CountDownTimer timer = activeTimer;
        activeTimer = null;
        if (timer != null) {
            timer.cancel();
        }
        CaptureHost host = activeHost;
        activeHost = null;
        AlertDialog dialog = activeDialog;
        activeDialog = null;
        if (host != null) {
            host.setDiagnosticCaptureActive(false);
            host.stopRawAudioCapture();
            host.hideCaptureCountdown();
        }
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
        if (context != null) {
            Toast.makeText(context, R.string.diagnostic_capture_stopped, Toast.LENGTH_SHORT).show();
        }
    }

    public static void show(final Context context, final CaptureHost host) {
        View view = View.inflate(context, R.layout.dialog_diagnostic_capture, null);
        final EditText locationField = (EditText) view.findViewById(R.id.diagnostic_location);
        final EditText windowField = (EditText) view.findViewById(R.id.diagnostic_window_state);
        final EditText deviceField = (EditText) view.findViewById(R.id.diagnostic_device_state);
        final EditText noteField = (EditText) view.findViewById(R.id.diagnostic_note);
        final EditText problemTypeField = (EditText) view.findViewById(R.id.diagnostic_problem_type);
        final EditText customDurationField =
                (EditText) view.findViewById(R.id.diagnostic_custom_duration);
        final Spinner presetSpinner = (Spinner) view.findViewById(R.id.diagnostic_preset);
        final Spinner locationPreset = (Spinner) view.findViewById(R.id.diagnostic_location_preset);
        final Spinner windowPreset = (Spinner) view.findViewById(R.id.diagnostic_window_preset);
        final Spinner devicePreset = (Spinner) view.findViewById(R.id.diagnostic_device_preset);
        final Spinner durationSpinner = (Spinner) view.findViewById(R.id.diagnostic_duration);
        final TextView status = (TextView) view.findViewById(R.id.diagnostic_capture_status);
        bindInfoButton(view, R.id.diagnostic_preset_info, R.string.diagnostic_info_preset);
        bindInfoButton(view, R.id.diagnostic_duration_info, R.string.diagnostic_info_duration);
        bindInfoButton(view, R.id.diagnostic_custom_duration_info,
                R.string.diagnostic_info_custom_duration);
        bindInfoButton(view, R.id.diagnostic_problem_info, R.string.diagnostic_info_problem);
        bindInfoButton(view, R.id.diagnostic_location_info, R.string.diagnostic_info_location);
        bindInfoButton(view, R.id.diagnostic_window_info, R.string.diagnostic_info_window);
        bindInfoButton(view, R.id.diagnostic_device_info, R.string.diagnostic_info_device);
        bindInfoButton(view, R.id.diagnostic_note_info, R.string.diagnostic_info_note);
        bindInfoButton(view, R.id.diagnostic_window_field_info, R.string.diagnostic_info_window);
        bindInfoButton(view, R.id.diagnostic_device_field_info, R.string.diagnostic_info_device);
        durationSpinner.setAdapter(new ArrayAdapter<>(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{
                        context.getString(R.string.diagnostic_duration_45),
                        context.getString(R.string.diagnostic_duration_60),
                        context.getString(R.string.diagnostic_duration_custom)
                }));
        presetSpinner.setAdapter(new ArrayAdapter<>(
                context,
                android.R.layout.simple_spinner_dropdown_item,
                new String[]{
                        context.getString(R.string.diagnostic_preset_general),
                        context.getString(R.string.diagnostic_preset_hum),
                        context.getString(R.string.diagnostic_preset_impact),
                        context.getString(R.string.diagnostic_preset_squeal)
                }));
        addSpinnerPresets(context, locationPreset, DiagnosticPresets.LOCATION_LABELS);
        addSpinnerPresets(context, windowPreset, DiagnosticPresets.WINDOW_LABELS);
        addSpinnerPresets(context, devicePreset, DiagnosticPresets.DEVICE_LABELS);
        bindCustomField(locationPreset, locationField, DiagnosticPresets.LOCATION_LABELS.length - 1);
        bindCustomField(windowPreset, windowField, DiagnosticPresets.WINDOW_LABELS.length - 1);
        bindCustomField(devicePreset, deviceField, DiagnosticPresets.DEVICE_LABELS.length - 1);
        durationSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selectedView, int position, long id) {
                setCustomFieldVisible(customDurationField,
                        position == CUSTOM_DURATION_POSITION);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                setCustomFieldVisible(customDurationField, false);
            }
        });
        presetSpinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View selectedView, int position, long id) {
                applyPreset(position, durationSpinner, locationPreset, windowPreset, devicePreset);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
            }
        });
        final boolean[] captureStarted = {false};
        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.diagnostic_capture_title)
                .setView(view)
                .setNegativeButton(android.R.string.cancel, (unused, which) -> {
                    if (!captureStarted[0]) {
                        host.setDiagnosticCaptureActive(false);
                    }
                })
                .setPositiveButton(R.string.diagnostic_start_capture, null)
                .create();
        DialogStyler.style(dialog);
        dialog.setOnCancelListener(unused -> {
            if (!captureStarted[0]) {
                host.setDiagnosticCaptureActive(false);
            }
        });
        dialog.setOnDismissListener(unused -> {
            if (!captureStarted[0]) {
                host.setDiagnosticCaptureActive(false);
            }
        });
        dialog.setOnShowListener(dialogInterface -> {
            AlertDialog alertDialog = (AlertDialog) dialogInterface;
            status.setVisibility(View.VISIBLE);
            status.setText(R.string.diagnostic_capture_ready);
            alertDialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(true);
            alertDialog.getButton(DialogInterface.BUTTON_POSITIVE)
                    .setOnClickListener(positive -> startCapture(
                            context, host, alertDialog, captureStarted,
                            locationField, windowField, deviceField, noteField,
                            problemTypeField, customDurationField, durationSpinner,
                            presetSpinner, locationPreset, windowPreset, devicePreset, status));
        });
        dialog.show();
    }

    private static void startCapture(
            final Context context,
            final CaptureHost host,
            final AlertDialog dialog,
            final boolean[] captureStarted,
            EditText locationField,
            EditText windowField,
            EditText deviceField,
            EditText noteField,
            EditText problemTypeField,
            EditText customDurationField,
            Spinner durationSpinner,
            Spinner presetSpinner,
            Spinner locationPreset,
            Spinner windowPreset,
            Spinner devicePreset,
            TextView status) {
        final int durationSeconds = selectedDuration(
                durationSpinner, customDurationField, status);
        if (durationSeconds <= 0) {
            return;
        }
        final String location = presetOrField(locationField, locationPreset,
                DiagnosticPresets.LOCATION_LABELS);
        final String windowState = presetOrField(windowField, windowPreset,
                DiagnosticPresets.WINDOW_LABELS);
        final String deviceState = presetOrField(deviceField, devicePreset,
                DiagnosticPresets.DEVICE_LABELS);
        final String note = textOf(noteField);
        final String problemType = textOf(problemTypeField);
        final String preset = context.getResources()
                .getStringArray(R.array.diagnostic_preset_values)
                [presetSpinner.getSelectedItemPosition()];
        final String parameters = host.describeCaptureParameters();
        final long startedAtMillis = System.currentTimeMillis();
        final String sessionId = String.format(Locale.US, "%d", startedAtMillis);
        final DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        captureCancelled = false;
        host.setDiagnosticCaptureActive(true);
        String startedAudioPath = "";
        try {
            File audioFile = DiagnosticStore.assetFile(context, sessionId, "audio.wav");
            host.startRawAudioCapture(audioFile);
            startedAudioPath = DiagnosticStore.relativeAssetPath(sessionId, "audio.wav");
        } catch (Exception exception) {
            Log.w(TAG, "Could not start raw audio capture", exception);
        }
        final String audioPath = startedAudioPath;
        activeHost = host;
        activeDialog = dialog;
        captureStarted[0] = true;
        dialog.getButton(DialogInterface.BUTTON_POSITIVE).setEnabled(false);
        host.showCaptureCountdown(durationSeconds);
        Toast.makeText(context, R.string.diagnostic_capture_minimized, Toast.LENGTH_SHORT).show();
        dialog.dismiss();
        activeTimer = new CountDownTimer(durationSeconds * 1000L, 100L) {
            @Override
            public void onTick(long millisUntilFinished) {
                if (captureCancelled) {
                    return;
                }
                host.takeDiagnosticFrame(analysis);
                host.showCaptureCountdown((int) ((millisUntilFinished + 999) / 1000));
            }

            @Override
            public void onFinish() {
                activeTimer = null;
                if (captureCancelled) {
                    return;
                }
                host.hideCaptureCountdown();
                host.setDiagnosticCaptureActive(false);
                DiagnosticAnalysis.Summary summary = analysis.buildSummary();
                String reportImagePath = "";
                String spectrumImagePath = "";
                String waterfallImagePath = "";
                String rawDataPath = "";
                try {
                    SpectrumView spectrumView = host.getSpectrumView();
                    SpectrumView.ExportSnapshot snapshot = spectrumView.getExportSnapshot();
                    File spectrumFile = DiagnosticStore.assetFile(
                            context, sessionId, "spectrum.png");
                    SpectrumExport.saveScreenshot(spectrumView, spectrumFile);
                    spectrumImagePath = DiagnosticStore.relativeAssetPath(
                            sessionId, "spectrum.png");
                    if (snapshot != null) {
                        File rawFile = DiagnosticStore.assetFile(
                                context, sessionId, "spectrum.csv");
                        SpectrumExport.saveSnapshotCsv(snapshot, rawFile);
                        rawDataPath = DiagnosticStore.relativeAssetPath(
                                sessionId, "spectrum.csv");
                    }
                    android.graphics.Bitmap spectrumImage =
                            android.graphics.BitmapFactory.decodeFile(
                                    spectrumFile.getAbsolutePath());
                    android.graphics.Bitmap waterfallImage =
                            spectrumView.getWaterfallSnapshot();
                    if (waterfallImage != null) {
                        File waterfallFile = DiagnosticStore.assetFile(
                                context, sessionId, "waterfall.png");
                        SpectrumExport.saveBitmap(waterfallImage, waterfallFile);
                        waterfallImagePath = DiagnosticStore.relativeAssetPath(
                                sessionId, "waterfall.png");
                    }
                    DiagnosticReportImage.create(
                            context, new DiagnosticSession(
                                    sessionId, startedAtMillis, System.currentTimeMillis(),
                                    durationSeconds, location, windowState, deviceState,
                                    problemType, preset, note, parameters, "", "", "", "", "",
                                    analysis.getFrameCount(), analysis.getInvalidFrameCount(),
                                    summary, analysis.toJson()),
                            spectrumImage, waterfallImage == null ? spectrumImage : waterfallImage);
                    reportImagePath = DiagnosticStore.relativeAssetPath(
                            sessionId, "report.png");
                    if (waterfallImage != null && waterfallImage != spectrumImage
                            && !waterfallImage.isRecycled()) {
                        waterfallImage.recycle();
                    }
                    if (spectrumImage != null && !spectrumImage.isRecycled()) {
                        spectrumImage.recycle();
                    }
                } catch (Exception exception) {
                    reportImagePath = "";
                    Log.e(TAG, "Could not create diagnostic report image", exception);
                }
                DiagnosticSession session = new DiagnosticSession(
                        sessionId,
                        startedAtMillis,
                        System.currentTimeMillis(),
                        durationSeconds,
                        location,
                        windowState,
                        deviceState,
                        problemType,
                        preset,
                        note,
                        parameters,
                        reportImagePath,
                        spectrumImagePath,
                        waterfallImagePath,
                        rawDataPath,
                        audioPath,
                        analysis.getFrameCount(),
                        analysis.getInvalidFrameCount(),
                        summary,
                        analysis.toJson());
                activeHost = null;
                activeDialog = null;
                try {
                    DiagnosticStore.save(context, session);
                    DiagnosticReportDialog.show(context, session);
                } catch (Exception exception) {
                    Log.e(TAG, "Could not save diagnostic session", exception);
                    Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show();
                }
            }
        }.start();
    }

    private static int selectedDuration(
            Spinner durationSpinner, EditText customDurationField, TextView status) {
        int position = durationSpinner.getSelectedItemPosition();
        if (position == 0) {
            return DiagnosticPresets.DURATION_SECONDS[0];
        }
        if (position == 1) {
            return DiagnosticPresets.DURATION_SECONDS[1];
        }
        try {
            int value = Integer.parseInt(textOf(customDurationField));
            if (value >= MIN_DURATION_SECONDS && value <= MAX_DURATION_SECONDS) {
                return value;
            }
        } catch (NumberFormatException ignored) {
        }
        status.setText(R.string.diagnostic_capture_invalid_duration);
        return -1;
    }

    private static String textOf(EditText field) {
        return field.getText() == null ? "" : field.getText().toString().trim();
    }

    private static String presetOrField(EditText field, Spinner preset, int[] labels) {
        if (preset.getSelectedItemPosition() < 0
                || preset.getSelectedItemPosition() >= labels.length) {
            return "";
        }
        int position = preset.getSelectedItemPosition();
        if (position == labels.length - 1) {
            String typed = textOf(field);
            return typed.isEmpty()
                    ? field.getResources().getString(R.string.diagnostic_custom)
                    : typed;
        }
        return field.getResources().getString(labels[position]);
    }

    private static void applyPreset(
            int presetPosition,
            Spinner durationSpinner,
            Spinner locationPreset,
            Spinner windowPreset,
            Spinner devicePreset) {
        if (presetPosition == 1 || presetPosition == 2 || presetPosition == 3) {
            durationSpinner.setSelection(1);
        }
        if (presetPosition == 0) {
            locationPreset.setSelection(DiagnosticPresets.DEFAULT_LOCATION_POSITION);
            windowPreset.setSelection(0);
            devicePreset.setSelection(0);
        } else if (presetPosition == 1) {
            locationPreset.setSelection(DiagnosticPresets.HUM_LOCATION_POSITION);
            devicePreset.setSelection(1);
        } else if (presetPosition == 2) {
            locationPreset.setSelection(DiagnosticPresets.IMPACT_LOCATION_POSITION);
            devicePreset.setSelection(0);
        } else if (presetPosition == 3) {
            locationPreset.setSelection(DiagnosticPresets.SQUEAL_LOCATION_POSITION);
            devicePreset.setSelection(0);
        }
    }

    private static void addSpinnerPresets(Context context, Spinner spinner, int[] labels) {
        String[] values = new String[labels.length];
        for (int index = 0; index < labels.length; index++) {
            values[index] = context.getString(labels[index]);
        }
        spinner.setAdapter(new ArrayAdapter<>(
                context, android.R.layout.simple_spinner_dropdown_item, values));
    }

    private static void bindCustomField(Spinner preset, EditText field, int customPosition) {
        preset.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                setCustomFieldVisible(field, position == customPosition);
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                setCustomFieldVisible(field, false);
            }
        });
    }

    private static void setCustomFieldVisible(EditText field, boolean visible) {
        View row = field.getParent() instanceof View ? (View) field.getParent() : field;
        row.setVisibility(visible ? View.VISIBLE : View.GONE);
        if (!visible) {
            field.getText().clear();
        }
    }

    private static void bindInfoButton(View root, int buttonId, final int messageResId) {
        ImageButton button = (ImageButton) root.findViewById(buttonId);
        if (button == null) {
            return;
        }
        button.setOnClickListener(clicked -> {
            AlertDialog dialog = new AlertDialog.Builder(root.getContext())
                    .setTitle(R.string.pref_info_content_description)
                    .setMessage(messageResId)
                    .setPositiveButton(android.R.string.ok, null)
                    .create();
            DialogStyler.style(dialog);
            dialog.show();
        });
    }
}
