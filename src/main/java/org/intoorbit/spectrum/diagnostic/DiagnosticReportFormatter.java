package org.intoorbit.spectrum.diagnostic;

import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.intoorbit.spectrum.R;

public final class DiagnosticReportFormatter {
    private DiagnosticReportFormatter() {
    }

    public static String formatSummary(Context context, DiagnosticSession session) {
        StringBuilder result = new StringBuilder();
        result.append(context.getString(R.string.diagnostic_result_label))
                .append(' ')
                .append(localize(context, session.summary.level.name()))
                .append('\n');
        result.append(context.getString(R.string.diagnostic_record_time_label))
                .append(' ')
                .append(formatTime(session.createdAtMillis))
                .append('\n');
        result.append(context.getString(R.string.diagnostic_finished_at_label))
                .append(' ')
                .append(formatTime(session.finishedAtMillis))
                .append('\n');
        result.append(context.getString(R.string.diagnostic_duration_label))
                .append(' ')
                .append(session.durationSeconds)
                .append('\n');
        appendLocalizedList(context, result, R.string.diagnostic_facts_label, session.summary.facts);
        appendLocalizedList(context, result, R.string.diagnostic_evidence_label, session.summary.evidence);
        appendLocalizedList(context, result, R.string.diagnostic_missing_label, session.summary.missing);
        appendLocalizedList(context, result, R.string.diagnostic_next_actions_label, session.summary.nextActions);
        result.append(context.getString(R.string.diagnostic_disclaimer));
        return result.toString();
    }

    public static String formatPlainReport(Context context, DiagnosticSession session) {
        StringBuilder result = new StringBuilder();
        result.append(context.getString(R.string.diagnostic_report_title)).append('\n');
        result.append(context.getString(R.string.diagnostic_record_id_label))
                .append(' ')
                .append(session.id)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_record_time_label))
                .append(' ')
                .append(formatTime(session.createdAtMillis))
                .append('\n');
        result.append(context.getString(R.string.diagnostic_finished_at_label))
                .append(' ')
                .append(formatTime(session.finishedAtMillis))
                .append('\n');
        result.append(context.getString(R.string.diagnostic_duration_label))
                .append(' ')
                .append(session.durationSeconds)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_frames_label))
                .append(' ')
                .append(session.frameCount)
                .append(" / ")
                .append(session.invalidFrameCount)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_location_label))
                .append(' ')
                .append(session.location)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_window_label))
                .append(' ')
                .append(session.windowState)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_device_state_label))
                .append(' ')
                .append(session.deviceState)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_problem_type_label))
                .append(' ')
                .append(session.problemType)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_preset_label))
                .append(' ')
                .append(session.preset)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_note_label))
                .append(' ')
                .append(session.note)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_capture_parameters_label))
                .append(' ')
                .append(session.captureParameters)
                .append('\n');
        result.append(context.getString(R.string.diagnostic_attachments_label)).append('\n');
        appendAttachment(context, result, R.string.diagnostic_attachment_report_image, session.reportImagePath);
        appendAttachment(context, result, R.string.diagnostic_attachment_spectrum_image, session.spectrumImagePath);
        appendAttachment(context, result, R.string.diagnostic_attachment_waterfall_image, session.waterfallImagePath);
        appendAttachment(context, result, R.string.diagnostic_attachment_raw_data, session.rawDataPath);
        appendAttachment(context, result, R.string.diagnostic_attachment_audio, session.audioPath);
        result.append(context.getString(R.string.diagnostic_result_label))
                .append(' ')
                .append(localize(context, session.summary.level.name()))
                .append('\n');
        appendLocalizedList(context, result, R.string.diagnostic_facts_label, session.summary.facts);
        appendLocalizedList(context, result, R.string.diagnostic_evidence_label, session.summary.evidence);
        appendLocalizedList(context, result, R.string.diagnostic_missing_label, session.summary.missing);
        appendLocalizedList(context, result, R.string.diagnostic_next_actions_label, session.summary.nextActions);
        result.append(context.getString(R.string.diagnostic_disclaimer)).append('\n');
        return result.toString();
    }

    public static Intent shareSession(Context context, DiagnosticSession session, boolean json)
            throws IOException {
        File directory = new File(context.getCacheDir(), "spectrum-exports");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create export directory");
        }
        String extension = json ? "json" : "txt";
        String mimeType = json ? "application/json" : "text/plain";
        File file = new File(directory, "diagnostic-" + session.id + "." + extension);
        String content = json ? session.toJson() : formatPlainReport(context, session);
        FileOutputStream output = new FileOutputStream(file);
        try {
            output.write(content.getBytes(StandardCharsets.UTF_8));
        } finally {
            output.close();
        }
        Uri uri = Uri.parse("content://" + context.getPackageName() + ".export/" + file.getName());
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(android.content.ClipData.newRawUri(file.getName(), uri));
        return intent;
    }

    private static void appendLocalizedList(
            Context context, StringBuilder output, int labelResId, List<String> values) {
        output.append(context.getString(labelResId)).append('\n');
        for (String value : values) {
            output.append("- ").append(localize(context, value)).append('\n');
        }
    }

    private static void appendAttachment(
            Context context, StringBuilder output, int labelResId, String path) {
        output.append("- ")
                .append(context.getString(labelResId))
                .append(": ")
                .append(path == null || path.isEmpty()
                        ? context.getString(R.string.diagnostic_none)
                        : path)
                .append('\n');
    }

    public static String localize(Context context, String token) {
        int resourceId = tokenResourceId(token);
        if (resourceId == 0) {
            return token;
        }
        return context.getString(resourceId);
    }

    public static String localizeDetail(Context context, String value) {
        String localized = localize(context, value);
        if (!localized.equals(value)) {
            return localized;
        }
        Matcher matcher = Pattern.compile("^frames=(\\d+), invalid=(\\d+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_fact_frames,
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)));
        }
        matcher = Pattern.compile("^peak_hz=([-\\d.]+), peak_dbfs=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_fact_peak,
                    Float.parseFloat(matcher.group(1)),
                    Float.parseFloat(matcher.group(2)));
        }
        matcher = Pattern.compile("^peak_drift_hz=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_evidence_peak_drift,
                    Float.parseFloat(matcher.group(1)));
        }
        matcher = Pattern.compile("^peak_variation_db=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_evidence_peak_variation,
                    Float.parseFloat(matcher.group(1)));
        }
        matcher = Pattern.compile("^broadband_share=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_evidence_broadband,
                    Float.parseFloat(matcher.group(1)));
        }
        matcher = Pattern.compile("^low_band_share=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_evidence_low_band,
                    Float.parseFloat(matcher.group(1)));
        }
        matcher = Pattern.compile("^harmonics=(\\d+)/(\\d+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(
                    R.string.diagnostic_evidence_harmonics,
                    Integer.parseInt(matcher.group(1)),
                    Integer.parseInt(matcher.group(2)));
        }
        matcher = Pattern.compile("^peak_occupancy=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(R.string.diagnostic_evidence_peak_occupancy,
                    Float.parseFloat(matcher.group(1)));
        }
        matcher = Pattern.compile("^robust_drift_hz=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(R.string.diagnostic_evidence_robust_drift,
                    Float.parseFloat(matcher.group(1)));
        }
        matcher = Pattern.compile("^frames_with_signal=(\\d+)/(\\d+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(R.string.diagnostic_evidence_frames_with_signal,
                    Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
        }
        matcher = Pattern.compile("^impulse_frames=(\\d+)/(\\d+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(R.string.diagnostic_evidence_impulse_frames,
                    Integer.parseInt(matcher.group(1)), Integer.parseInt(matcher.group(2)));
        }
        matcher = Pattern.compile("^period_seconds=([-\\d.]+)$").matcher(value);
        if (matcher.matches()) {
            return context.getString(R.string.diagnostic_evidence_period,
                    Float.parseFloat(matcher.group(1)));
        }
        if (value.startsWith("candidate:")) {
            return context.getString(R.string.diagnostic_candidate_prefix)
                    + localize(context, value.substring("candidate:".length()));
        }
        return value;
    }

    private static int tokenResourceId(String token) {
        switch (token) {
            case "INSUFFICIENT_DATA":
                return R.string.diagnostic_result_insufficient_data;
            case "STABLE_NARROWBAND":
                return R.string.diagnostic_result_stable_narrowband;
            case "STABLE_NARROWBAND_WITH_HARMONICS":
                return R.string.diagnostic_result_stable_narrowband_harmonics;
            case "BROADBAND_OR_STRUCTURAL":
                return R.string.diagnostic_result_broadband_structural;
            case "QUIET_STABLE":
                return R.string.diagnostic_result_quiet_stable;
            case "UNSTABLE_SIGNAL":
                return R.string.diagnostic_result_unstable_signal;
            case "PERIODIC_EVENT":
                return R.string.diagnostic_result_periodic_event;
            case "not_enough_valid_frames":
                return R.string.diagnostic_missing_frames;
            case "stable_peak_or_broadband_pattern":
                return R.string.diagnostic_missing_pattern;
            case "keep_app_in_foreground":
                return R.string.diagnostic_next_keep_foreground;
            case "check_microphone_and_source":
                return R.string.diagnostic_next_check_source;
            case "extend_capture":
                return R.string.diagnostic_next_extend;
            case "compare_switch_state":
                return R.string.diagnostic_next_compare_switch;
            case "compare_window_state":
                return R.string.diagnostic_next_compare_window;
            case "compare_positions":
                return R.string.diagnostic_next_compare_positions;
            case "repeat_same_settings":
                return R.string.diagnostic_next_repeat;
            case "capture_longer":
                return R.string.diagnostic_next_capture_longer;
            case "record_event_time":
                return R.string.diagnostic_next_record_event_time;
            case "compare_when_audible":
                return R.string.diagnostic_next_compare_when_audible;
            case "keep_conditions_steady":
                return R.string.diagnostic_next_keep_conditions_steady;
            case "quiet_background":
                return R.string.diagnostic_candidate_quiet_background;
            case "periodic_interrupt":
                return R.string.diagnostic_candidate_periodic_interrupt;
            case "unstable_or_short_event":
                return R.string.diagnostic_candidate_unstable_short_event;
            case "water_pipe_vibration":
                return R.string.diagnostic_candidate_water_pipe;
            case "air_duct":
                return R.string.diagnostic_candidate_air_duct;
            case "structure_borne":
                return R.string.diagnostic_candidate_structure_borne;
            case "motor_pump_fan":
                return R.string.diagnostic_candidate_motor_pump_fan;
            case "aquarium_pump_or_fan":
                return R.string.diagnostic_candidate_aquarium_pump_fan;
            case "air_conditioner_outdoor":
                return R.string.diagnostic_candidate_ac_outdoor;
            case "computer_or_us_mains_device":
                return R.string.diagnostic_candidate_computer_us_mains;
            case "transformer_room":
                return R.string.diagnostic_candidate_transformer;
            case "electromagnetic_noise":
                return R.string.diagnostic_candidate_electromagnetic;
            case "pipe_air_intake":
                return R.string.diagnostic_candidate_pipe_air;
            case "gas_boiler_or_low_frequency_appliance":
                return R.string.diagnostic_candidate_gas_boiler;
            default:
                return 0;
        }
    }

    public static String formatTime(long timestampMillis) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
                .format(new Date(timestampMillis));
    }
}
