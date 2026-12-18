package org.intoorbit.spectrum.diagnostic;

import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.File;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.util.DialogStyler;
import org.intoorbit.spectrum.util.SpectrumExport;

public final class DiagnosticReportDialog {
    private static final String TAG = "SpectroidDiagnostic";
    private static final int MAX_IMAGE_WIDTH_PX = 900;

    private DiagnosticReportDialog() {
    }

    public static void show(Context context, DiagnosticSession session) {
        View view = View.inflate(context, R.layout.dialog_diagnostic_report, null);
        TextView reportText = (TextView) view.findViewById(R.id.diagnostic_report_text);
        reportText.setText(DiagnosticReportView.formatSummary(context, session));

        boolean spectrumShown = !session.spectrumImagePath.isEmpty() && bindImage(
                context, view,
                R.id.diagnostic_report_spectrum_section,
                R.id.diagnostic_report_spectrum_image,
                session.spectrumImagePath);
        boolean waterfallShown = !session.waterfallImagePath.isEmpty() && bindImage(
                context, view,
                R.id.diagnostic_report_waterfall_section,
                R.id.diagnostic_report_waterfall_image,
                session.waterfallImagePath);
        bindImageTap(view, R.id.diagnostic_report_spectrum_image, session.spectrumImagePath);
        bindImageTap(view, R.id.diagnostic_report_waterfall_image, session.waterfallImagePath);
        if (!spectrumShown && !waterfallShown) {
            view.findViewById(R.id.diagnostic_report_images_missing)
                    .setVisibility(View.VISIBLE);
        }

        Button shareImage = (Button) view.findViewById(R.id.diagnostic_share_image_button);
        shareImage.setOnClickListener(unused -> shareImage(context, session));
        Button shareJson = (Button) view.findViewById(R.id.diagnostic_share_json_button);
        shareJson.setOnClickListener(unused -> shareBundle(context, session));
        Button shareText = (Button) view.findViewById(R.id.diagnostic_share_text_button);
        shareText.setOnClickListener(unused -> share(context, session, false));

        AlertDialog dialog = new AlertDialog.Builder(context)
                .setTitle(R.string.diagnostic_report_title)
                .setView(view)
                .create();
        DialogStyler.style(dialog);
        dialog.show();
    }

    private static boolean bindImage(
            Context context, View root, int sectionId, int imageId, String relativePath) {
        File file = DiagnosticStore.resolveAsset(context, relativePath);
        Bitmap bitmap = file == null ? null : decodeScaled(file);
        if (bitmap == null) {
            Log.w(TAG, "Report image unavailable: " + relativePath);
            return false;
        }
        ImageView image = (ImageView) root.findViewById(imageId);
        image.setImageBitmap(bitmap);
        root.findViewById(sectionId).setVisibility(View.VISIBLE);
        return true;
    }

    private static void bindImageTap(View root, int imageId, String relativePath) {
        ImageView image = (ImageView) root.findViewById(imageId);
        image.setOnClickListener(unused -> {
            File file = DiagnosticStore.resolveAsset(root.getContext(), relativePath);
            if (file == null) {
                return;
            }
            try {
                root.getContext().startActivity(Intent.createChooser(
                        SpectrumExport.shareFile(root.getContext(), file, "image/png"),
                        root.getContext().getString(R.string.diagnostic_share_chooser)));
            } catch (Exception exception) {
                Toast.makeText(root.getContext(), R.string.export_failed, Toast.LENGTH_LONG).show();
            }
        });
    }

    private static Bitmap decodeScaled(File file) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sampleSize = 1;
        while (bounds.outWidth / (sampleSize * 2) >= MAX_IMAGE_WIDTH_PX) {
            sampleSize *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sampleSize;
        try {
            return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        } catch (OutOfMemoryError error) {
            return null;
        }
    }

    private static void share(Context context, DiagnosticSession session, boolean json) {
        try {
            context.startActivity(Intent.createChooser(
                    DiagnosticReportFormatter.shareSession(context, session, json),
                    context.getString(R.string.diagnostic_share_chooser)));
        } catch (Exception exception) {
            Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static void shareImage(Context context, DiagnosticSession session) {
        File file = refreshLongReport(context, session);
        if (file == null || !file.isFile()) {
            file = DiagnosticReportImage.shareFile(context, session);
        }
        if (file == null) {
            Log.w(TAG, "Long report image missing for session " + session.id);
            Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show();
            return;
        }
        try {
            context.startActivity(Intent.createChooser(
                    SpectrumExport.shareFile(context, file, "image/png"),
                    context.getString(R.string.diagnostic_share_chooser)));
        } catch (Exception exception) {
            Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static void shareBundle(Context context, DiagnosticSession session) {
        refreshLongReport(context, session);
        try {
            context.startActivity(Intent.createChooser(
                    DiagnosticBundle.share(context, session),
                    context.getString(R.string.diagnostic_share_chooser)));
        } catch (Exception exception) {
            Log.e(TAG, "Could not share diagnostic bundle", exception);
            Toast.makeText(context, R.string.export_failed, Toast.LENGTH_LONG).show();
        }
    }

    private static File refreshLongReport(Context context, DiagnosticSession session) {
        File report = regenerateLongReport(context, session);
        return report == null ? DiagnosticReportImage.shareFile(context, session) : report;
    }

    private static File regenerateLongReport(Context context, DiagnosticSession session) {
        try {
            Bitmap spectrum = decodeAsset(context, session.spectrumImagePath);
            Bitmap waterfall = decodeAsset(context, session.waterfallImagePath);
            if (spectrum == null && waterfall == null) {
                return null;
            }
            return DiagnosticReportImage.create(context, session,
                    spectrum == null ? waterfall : spectrum,
                    waterfall == null ? spectrum : waterfall);
        } catch (Exception exception) {
            Log.e(TAG, "Could not rebuild long report image", exception);
            return null;
        }
    }

    private static Bitmap decodeAsset(Context context, String relativePath) {
        File file = DiagnosticStore.resolveAsset(context, relativePath);
        return file == null ? null : BitmapFactory.decodeFile(file.getAbsolutePath());
    }
}
