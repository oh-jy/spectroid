package org.intoorbit.spectrum.diagnostic;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.text.Layout;
import android.text.StaticLayout;
import android.text.TextPaint;
import android.util.Log;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.List;
import org.intoorbit.spectrum.R;

public final class DiagnosticReportImage {
    private static final String TAG = "SpectroidDiagnostic";
    private static final int BACKGROUND = Color.rgb(13, 20, 28);
    private static final int SURFACE = Color.rgb(24, 34, 45);
    private static final int ACCENT = Color.rgb(0, 179, 164);
    private static final int TEXT = Color.rgb(235, 235, 235);
    private static final int MUTED = Color.rgb(160, 170, 180);

    private DiagnosticReportImage() {
    }

    public static File create(
            Context context,
            DiagnosticSession session,
            Bitmap spectrumImage,
            Bitmap waterfallImage) throws IOException {
        int width = 1080;
        int padding = 48;
        TextPaint titlePaint = createPaint(52, Color.WHITE, true);
        TextPaint labelPaint = createPaint(32, ACCENT, true);
        TextPaint bodyPaint = createPaint(30, TEXT, false);
        TextPaint mutedPaint = createPaint(26, MUTED, false);
        TextPaint imageTitlePaint = createPaint(34, Color.WHITE, true);

        StringBuilder text = new StringBuilder();
        appendLine(text, context.getString(R.string.diagnostic_result_label) + " "
                + DiagnosticReportFormatter.localize(context, session.summary.level.name()));
        appendLine(text, context.getString(R.string.diagnostic_explanation_label));
        appendLine(text, context.getString(explanationResource(session.summary.level)));
        appendLine(text, context.getString(R.string.diagnostic_explanation_not_diagnosis));
        appendLine(text, context.getString(R.string.diagnostic_record_time_label) + " "
                + DiagnosticReportFormatter.formatTime(session.createdAtMillis));
        appendLine(text, context.getString(R.string.diagnostic_duration_label) + " "
                + session.durationSeconds);
        appendLine(text, context.getString(R.string.diagnostic_location_label) + " "
                + session.location);
        appendLine(text, context.getString(R.string.diagnostic_window_label) + " "
                + session.windowState);
        appendLine(text, context.getString(R.string.diagnostic_device_state_label) + " "
                + session.deviceState);
        if (session.note != null && !session.note.isEmpty()) {
            appendLine(text, context.getString(R.string.diagnostic_note_label) + " "
                    + session.note);
        }
        appendList(context, text, R.string.diagnostic_facts_label, session.summary.facts);
        appendList(context, text, R.string.diagnostic_evidence_label, session.summary.evidence);
        appendList(context, text, R.string.diagnostic_missing_label, session.summary.missing);
        appendList(context, text, R.string.diagnostic_next_actions_label, session.summary.nextActions);
        appendLine(text, context.getString(R.string.diagnostic_disclaimer));

        int contentWidth = width - (padding * 2);
        int textHeight = measureHeight(text.toString(), bodyPaint, contentWidth);
        int titleHeight = measureHeight(context.getString(R.string.diagnostic_report_title), titlePaint, contentWidth);
        int spectrumTitleHeight = measureHeight(context.getString(R.string.diagnostic_report_spectrum_title), imageTitlePaint, contentWidth);
        int waterfallTitleHeight = measureHeight(context.getString(R.string.diagnostic_report_waterfall_title), imageTitlePaint, contentWidth);
        int spectrumHeight = scaledHeight(spectrumImage, contentWidth);
        int waterfallHeight = scaledHeight(waterfallImage, contentWidth);
        int totalHeight = padding + titleHeight + 32
                + textHeight + 40
                + spectrumTitleHeight + 12 + spectrumHeight + 32
                + waterfallTitleHeight + 12 + waterfallHeight + padding;

        Bitmap bitmap = Bitmap.createBitmap(width, totalHeight, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        canvas.drawColor(BACKGROUND);
        int y = padding;
        y = drawBlock(canvas, context.getString(R.string.diagnostic_report_title), titlePaint, contentWidth, y, padding);
        y += 32;
        canvas.drawRoundRect(new android.graphics.RectF(padding, y - 12, width - padding, y + textHeight + 12),
                18, 18, createPaint(1, SURFACE, true));
        y = drawBlock(canvas, text.toString(), bodyPaint, contentWidth, y, padding);
        y += 40;
        y = drawBlock(canvas, context.getString(R.string.diagnostic_report_spectrum_title), imageTitlePaint, contentWidth, y, padding);
        y += 12;
        y = drawImage(canvas, spectrumImage, padding, y, contentWidth, spectrumHeight);
        y += 32;
        y = drawBlock(canvas, context.getString(R.string.diagnostic_report_waterfall_title), imageTitlePaint, contentWidth, y, padding);
        y += 12;
        y = drawImage(canvas, waterfallImage, padding, y, contentWidth, waterfallHeight);

        File file = DiagnosticStore.assetFile(context, session.id, "report.png");
        FileOutputStream output = new FileOutputStream(file);
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw new IOException("Could not encode diagnostic report image");
            }
        } finally {
            output.close();
            bitmap.recycle();
        }
        Log.i(TAG, "Long report image written: " + file.getAbsolutePath()
                + " (" + file.length() + " bytes)");
        return file;
    }

    public static File shareFile(Context context, DiagnosticSession session) {
        return DiagnosticStore.resolveAsset(
                context, DiagnosticStore.relativeAssetPath(session.id, "report.png"));
    }

    private static TextPaint createPaint(int size, int color, boolean bold) {
        TextPaint paint = new TextPaint();
        paint.setAntiAlias(true);
        paint.setColor(color);
        paint.setTextSize(size);
        paint.setFakeBoldText(bold);
        return paint;
    }

    private static int measureHeight(String text, TextPaint paint, int width) {
        Layout layout = new StaticLayout(
                text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.25f, 0.0f, false);
        return layout.getHeight();
    }

    private static int drawBlock(
            Canvas canvas, String text, TextPaint paint, int width, int top, int left) {
        Layout layout = new StaticLayout(
                text, paint, width, Layout.Alignment.ALIGN_NORMAL, 1.25f, 0.0f, false);
        canvas.save();
        canvas.translate(left, top);
        layout.draw(canvas);
        canvas.restore();
        return top + layout.getHeight();
    }

    private static int drawImage(
            Canvas canvas, Bitmap image, int left, int top, int width, int height) {
        if (image == null || image.isRecycled()) {
            Paint paint = createPaint(28, MUTED, false);
            canvas.drawRect(new Rect(left, top, left + width, top + 240), paint);
            return top + 240;
        }
        Rect destination = new Rect(left, top, left + width, top + height);
        canvas.drawBitmap(image, null, destination, null);
        return top + height;
    }

    private static int scaledHeight(Bitmap image, int width) {
        if (image == null || image.isRecycled() || image.getWidth() <= 0) {
            return 240;
        }
        return Math.min(720, Math.max(240, width * image.getHeight() / image.getWidth()));
    }

    private static void appendLine(StringBuilder output, String value) {
        output.append(value).append('\n');
    }

    private static void appendList(
            Context context, StringBuilder output, int labelResId, List<String> values) {
        output.append('\n').append(context.getString(labelResId)).append('\n');
        if (values.isEmpty()) {
            output.append("- ").append(context.getString(R.string.diagnostic_none)).append('\n');
            return;
        }
        for (String value : values) {
            output.append("- ")
                    .append(DiagnosticReportFormatter.localizeDetail(context, value))
                    .append('\n');
        }
    }

    private static int explanationResource(DiagnosticAnalysis.ResultLevel level) {
        switch (level) {
            case STABLE_NARROWBAND:
                return R.string.diagnostic_explanation_stable_narrowband;
            case STABLE_NARROWBAND_WITH_HARMONICS:
                return R.string.diagnostic_explanation_harmonics;
            case BROADBAND_OR_STRUCTURAL:
                return R.string.diagnostic_explanation_broadband;
            case QUIET_STABLE:
                return R.string.diagnostic_explanation_quiet_stable;
            case UNSTABLE_SIGNAL:
                return R.string.diagnostic_explanation_unstable_signal;
            case PERIODIC_EVENT:
                return R.string.diagnostic_explanation_periodic_event;
            default:
                return R.string.diagnostic_explanation_insufficient;
        }
    }
}
