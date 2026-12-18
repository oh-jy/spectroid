package org.intoorbit.spectrum.diagnostic;

import android.content.Context;
import android.graphics.Color;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.BulletSpan;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.graphics.Typeface;
import java.util.List;
import org.intoorbit.spectrum.R;

public final class DiagnosticReportView {
    private static final int COLOR_TITLE = Color.rgb(255, 210, 0);
    private static final int COLOR_LABEL = Color.rgb(130, 220, 255);
    private static final int COLOR_TEXT = Color.rgb(235, 235, 235);
    private static final int COLOR_HINT = Color.rgb(170, 170, 170);

    private DiagnosticReportView() {
    }

    public static CharSequence formatSummary(Context context, DiagnosticSession session) {
        SpannableStringBuilder output = new SpannableStringBuilder();
        appendBadge(output, context.getString(R.string.diagnostic_result_label)
                + " " + DiagnosticReportFormatter.localize(context, session.summary.level.name()));
        appendExplanation(context, output, session.summary.level);
        appendLine(output, context.getString(R.string.diagnostic_record_id_label)
                + " " + session.id, COLOR_HINT);
        appendLine(output, context.getString(R.string.diagnostic_record_time_label)
                + " " + DiagnosticReportFormatter.formatTime(session.createdAtMillis), COLOR_TEXT);
        appendLine(output, context.getString(R.string.diagnostic_finished_at_label)
                + " " + DiagnosticReportFormatter.formatTime(session.finishedAtMillis), COLOR_TEXT);
        appendLine(output, context.getString(R.string.diagnostic_duration_label)
                + " " + session.durationSeconds, COLOR_TEXT);
        appendLine(output, context.getString(R.string.diagnostic_location_label)
                + " " + session.location, COLOR_TEXT);
        appendLine(output, context.getString(R.string.diagnostic_window_label)
                + " " + session.windowState, COLOR_TEXT);
        appendLine(output, context.getString(R.string.diagnostic_device_state_label)
                + " " + session.deviceState, COLOR_TEXT);
        if (session.note != null && !session.note.isEmpty()) {
            appendLine(output, context.getString(R.string.diagnostic_note_label)
                    + " " + session.note, COLOR_TEXT);
        }
        appendList(context, output, R.string.diagnostic_facts_label, session.summary.facts);
        appendList(context, output, R.string.diagnostic_evidence_label, session.summary.evidence);
        appendList(context, output, R.string.diagnostic_missing_label, session.summary.missing);
        appendList(context, output, R.string.diagnostic_next_actions_label, session.summary.nextActions);
        appendAttachments(context, output, session);
        appendLine(output, context.getString(R.string.diagnostic_disclaimer), COLOR_HINT);
        return output;
    }

    private static void appendAttachments(
            Context context, SpannableStringBuilder output, DiagnosticSession session) {
        output.append('\n');
        appendLabel(output, context.getString(R.string.diagnostic_attachments_label));
        output.append('\n');
        appendAttachmentLine(context, output, R.string.diagnostic_attachment_report_image,
                session.reportImagePath);
        appendAttachmentLine(context, output, R.string.diagnostic_attachment_spectrum_image,
                session.spectrumImagePath);
        appendAttachmentLine(context, output, R.string.diagnostic_attachment_waterfall_image,
                session.waterfallImagePath);
        appendAttachmentLine(context, output, R.string.diagnostic_attachment_raw_data,
                session.rawDataPath);
        appendAttachmentLine(context, output, R.string.diagnostic_attachment_audio,
                session.audioPath);
    }

    private static void appendAttachmentLine(
            Context context, SpannableStringBuilder output, int labelResId, String path) {
        appendLine(output, "- " + context.getString(labelResId) + ": "
                + (path == null || path.isEmpty()
                        ? context.getString(R.string.diagnostic_none)
                        : path), COLOR_HINT);
    }

    private static void appendList(
            Context context, SpannableStringBuilder output, int labelResId, List<String> values) {
        output.append('\n');
        appendLabel(output, context.getString(labelResId));
        output.append('\n');
        if (values.isEmpty()) {
            appendLine(output, "- " + context.getString(R.string.diagnostic_none), COLOR_HINT);
            return;
        }
        for (String value : values) {
            int start = output.length();
            output.append("- ").append(DiagnosticReportFormatter.localizeDetail(context, value)).append('\n');
            output.setSpan(new BulletSpan(12, COLOR_LABEL), start, output.length() - 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            output.setSpan(new ForegroundColorSpan(COLOR_TEXT), start, output.length() - 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }

    private static void appendExplanation(
            Context context, SpannableStringBuilder output, DiagnosticAnalysis.ResultLevel level) {
        output.append('\n');
        appendLabel(output, context.getString(R.string.diagnostic_explanation_label));
        output.append('\n');
        int resourceId;
        switch (level) {
            case STABLE_NARROWBAND:
                resourceId = R.string.diagnostic_explanation_stable_narrowband;
                break;
            case STABLE_NARROWBAND_WITH_HARMONICS:
                resourceId = R.string.diagnostic_explanation_harmonics;
                break;
            case BROADBAND_OR_STRUCTURAL:
                resourceId = R.string.diagnostic_explanation_broadband;
                break;
            case QUIET_STABLE:
                resourceId = R.string.diagnostic_explanation_quiet_stable;
                break;
            case UNSTABLE_SIGNAL:
                resourceId = R.string.diagnostic_explanation_unstable_signal;
                break;
            case PERIODIC_EVENT:
                resourceId = R.string.diagnostic_explanation_periodic_event;
                break;
            default:
                resourceId = R.string.diagnostic_explanation_insufficient;
                break;
        }
        appendLine(output, context.getString(resourceId), COLOR_TEXT);
        appendLine(output, context.getString(R.string.diagnostic_explanation_not_diagnosis), COLOR_HINT);
    }

    private static void appendTitle(SpannableStringBuilder output, String text) {
        int start = output.length();
        output.append(text).append('\n');
        output.setSpan(new StyleSpan(Typeface.BOLD), start, output.length() - 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        output.setSpan(new RelativeSizeSpan(1.2f), start, output.length() - 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        output.setSpan(new ForegroundColorSpan(COLOR_TITLE), start, output.length() - 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void appendBadge(SpannableStringBuilder output, String text) {
        int start = output.length();
        output.append(text).append('\n');
        output.setSpan(new StyleSpan(Typeface.BOLD), start, output.length() - 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        output.setSpan(new ForegroundColorSpan(COLOR_TITLE), start, output.length() - 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void appendLabel(SpannableStringBuilder output, String text) {
        int start = output.length();
        output.append(text);
        output.setSpan(new StyleSpan(Typeface.BOLD), start, output.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        output.setSpan(new ForegroundColorSpan(COLOR_LABEL), start, output.length(),
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private static void appendLine(SpannableStringBuilder output, String text, int color) {
        int start = output.length();
        output.append(text).append('\n');
        output.setSpan(new ForegroundColorSpan(color), start, output.length() - 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }
}
