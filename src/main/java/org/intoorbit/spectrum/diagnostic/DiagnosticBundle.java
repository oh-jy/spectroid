package org.intoorbit.spectrum.diagnostic;

import android.content.Context;
import android.content.Intent;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.util.SpectrumExport;

public final class DiagnosticBundle {
    private DiagnosticBundle() {
    }

    public static Intent share(Context context, DiagnosticSession session) {
        try {
            File directory = new File(context.getCacheDir(), "spectrum-exports");
            if (!directory.isDirectory() && !directory.mkdirs()) {
                throw new IOException("Could not create export directory");
            }
            File zipFile = new File(
                    directory, "diagnostic-" + session.id + "-bundle.zip");
            ZipOutputStream output = new ZipOutputStream(new FileOutputStream(zipFile));
            try {
                putText(output, "report.txt",
                        DiagnosticReportFormatter.formatPlainReport(context, session));
                putText(output, "report.json", session.toJson());
                putText(output, "README.txt", bundleReadme(context));
                putFile(output, "report.png", DiagnosticStore.resolveAsset(
                        context, session.reportImagePath));
                putFile(output, "spectrum.png", DiagnosticStore.resolveAsset(
                        context, session.spectrumImagePath));
                putFile(output, "waterfall.png", DiagnosticStore.resolveAsset(
                        context, session.waterfallImagePath));
                putFile(output, "spectrum.csv", DiagnosticStore.resolveAsset(
                        context, session.rawDataPath));
                putFile(output, "audio.wav", DiagnosticStore.resolveAsset(
                        context, session.audioPath));
            } finally {
                output.close();
            }
            return SpectrumExport.shareFile(context, zipFile, "application/zip");
        } catch (Exception exception) {
            throw new IllegalStateException("Could not create diagnostic bundle", exception);
        }
    }

    private static void putText(ZipOutputStream output, String name, String content)
            throws IOException {
        output.putNextEntry(new ZipEntry(name));
        output.write(content.getBytes(StandardCharsets.UTF_8));
        output.closeEntry();
    }

    private static void putFile(ZipOutputStream output, String name, File file)
            throws IOException {
        if (file == null || !file.isFile()) {
            return;
        }
        output.putNextEntry(new ZipEntry(name));
        java.io.FileInputStream input = new java.io.FileInputStream(file);
        try {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) >= 0) {
                output.write(buffer, 0, count);
            }
        } finally {
            input.close();
        }
        output.closeEntry();
    }

    private static String bundleReadme(Context context) {
        List<String> lines = new ArrayList<>();
        lines.add(context.getString(R.string.diagnostic_bundle_readme_title));
        lines.add("");
        lines.add(context.getString(R.string.diagnostic_bundle_readme_report));
        lines.add(context.getString(R.string.diagnostic_bundle_readme_json));
        lines.add(context.getString(R.string.diagnostic_bundle_readme_images));
        lines.add(context.getString(R.string.diagnostic_bundle_readme_raw));
        lines.add("");
        lines.add(context.getString(R.string.diagnostic_disclaimer));
        return String.join("\n", lines);
    }
}
