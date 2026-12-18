package org.intoorbit.spectrum.util;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.net.Uri;
import android.preference.PreferenceManager;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.zip.CRC32;
import org.intoorbit.spectrum.views.SpectrumView;
import org.json.JSONArray;
import org.json.JSONObject;

public final class SpectrumExport {
    private SpectrumExport() {
    }

    public static Intent shareScreenshot(Context context, SpectrumView view, int actualSampleRate)
            throws IOException {
        File file = createFile(context, "spectrum", "png");
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        ByteArrayOutputStream imageBytes = new ByteArrayOutputStream();
        try {
            view.draw(new android.graphics.Canvas(bitmap));
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, imageBytes)) {
                throw new IOException("Could not encode screenshot");
            }
        } finally {
            bitmap.recycle();
        }
        FileOutputStream output = new FileOutputStream(file);
        try {
            writePngTextMetadata(
                    imageBytes.toByteArray(), output, screenshotMetadata(context, view, actualSampleRate));
        } finally {
            output.close();
        }
        return createShareIntent(context, file, "image/png");
    }

    public static void saveScreenshot(SpectrumView view, File file) throws IOException {
        Bitmap bitmap = Bitmap.createBitmap(view.getWidth(), view.getHeight(), Bitmap.Config.ARGB_8888);
        try {
            view.draw(new Canvas(bitmap));
            FileOutputStream output = new FileOutputStream(file);
            try {
                if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                    throw new IOException("Could not encode screenshot");
                }
            } finally {
                output.close();
            }
        } finally {
            bitmap.recycle();
        }
    }

    public static void saveBitmap(Bitmap bitmap, File file) throws IOException {
        FileOutputStream output = new FileOutputStream(file);
        try {
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                throw new IOException("Could not encode bitmap");
            }
        } finally {
            output.close();
        }
    }

    public static void saveSnapshotCsv(SpectrumView.ExportSnapshot snapshot, File file)
            throws IOException {
        Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
        try {
            writer.write("# frequency_axis=");
            writer.write(snapshot.logarithmicXAxis ? "logarithmic\n" : "linear\n");
            writer.write("frequency_hz,spectrum_db,max_hold_db,marker\n");
            for (int index = 0; index < snapshot.frequencies.length; index++) {
                writer.write(String.format(Locale.US, "%.7g,%.7g,", snapshot.frequencies[index], snapshot.spectrum[index]));
                if (snapshot.maxHold != null) {
                    writer.write(String.format(Locale.US, "%.7g", snapshot.maxHold[index]));
                }
                writer.write(",");
                writer.write(Integer.toString(index == snapshot.markerBin ? 1 : 0));
                writer.write('\n');
            }
        } finally {
            writer.close();
        }
    }

    private static Map<String, String> screenshotMetadata(
            Context context, SpectrumView view, int actualSampleRate) {
        android.content.SharedPreferences preferences =
                PreferenceManager.getDefaultSharedPreferences(context);
        Map<String, String> metadata = new LinkedHashMap<>();
        PackageInfo packageInfo;
        try {
            packageInfo = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            metadata.put("Software", "Spectroid Reconstruction " + packageInfo.versionName);
        } catch (Exception ignored) {
            metadata.put("Software", "Spectroid Reconstruction");
        }
        metadata.put("ExportedAt", new SimpleDateFormat(
                "yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date()));
        metadata.put("SampleRateRequestedHz", preferences.getString("sample_rate", "0"));
        metadata.put("SampleRateActualHz", Integer.toString(actualSampleRate));
        metadata.put("FftSize", Integer.toString(1 << parseInt(preferences.getString("fft_size_log", "9"), 9)));
        metadata.put("Decimations", preferences.getString("decimations", "5"));
        metadata.put("WindowFunction", preferences.getString("fft_window_function", "blackmanHarris"));
        metadata.put("MarkerBin", Integer.toString(view.getMarkerBin()));
        metadata.put("XAxisScale", view.getXAxisScaleIsLog() ? "logarithmic" : "linear");
        metadata.put("XAxisRangeHz", view.getXAxisMin() + "," + view.getXAxisMax());
        metadata.put("YAxisRangeDb", view.getYAxisMin() + "," + view.getYAxisMax());
        metadata.put("SamplingRateHelp", "frequency_resolution = sample_rate / (fft_size * 2^decimations)");
        metadata.put("DecibelNote", "dBFS is relative digital level, not calibrated sound pressure level");
        return metadata;
    }

    private static int parseInt(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException ignored) {
            return fallback;
        }
    }

    private static void writePngTextMetadata(
            byte[] png, FileOutputStream output, Map<String, String> metadata) throws IOException {
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(png));
        DataOutputStream dataOutput = new DataOutputStream(output);
        byte[] signature = new byte[8];
        input.readFully(signature);
        dataOutput.write(signature);
        while (input.available() > 0) {
            int length = input.readInt();
            byte[] type = new byte[4];
            input.readFully(type);
            byte[] chunkData = new byte[length];
            input.readFully(chunkData);
            input.readInt();
            writePngChunk(dataOutput, type, chunkData);
            if (new String(type, StandardCharsets.US_ASCII).equals("IHDR")) {
                for (Map.Entry<String, String> entry : metadata.entrySet()) {
                    byte[] keyword = entry.getKey().getBytes(StandardCharsets.ISO_8859_1);
                    byte[] value = entry.getValue().getBytes(StandardCharsets.ISO_8859_1);
                    byte[] text = new byte[keyword.length + value.length + 1];
                    System.arraycopy(keyword, 0, text, 0, keyword.length);
                    System.arraycopy(value, 0, text, keyword.length + 1, value.length);
                    writePngChunk(dataOutput, new byte[]{'t', 'E', 'X', 't'}, text);
                }
            }
            if (new String(type, StandardCharsets.US_ASCII).equals("IEND")) {
                break;
            }
        }
        dataOutput.flush();
    }

    private static void writePngChunk(DataOutputStream output, byte[] type, byte[] data)
            throws IOException {
        output.writeInt(data.length);
        output.write(type);
        output.write(data);
        CRC32 crc = new CRC32();
        crc.update(type);
        crc.update(data);
        output.writeInt((int) crc.getValue());
    }

    public static Intent exportCsv(Context context, SpectrumView view) throws IOException {
        File file = createFile(context, "spectrum", "csv");
        SpectrumView.ExportSnapshot snapshot = requireSnapshot(view);
        Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
        try {
            writer.write("# frequency_axis=");
            writer.write(snapshot.logarithmicXAxis ? "logarithmic\n" : "linear\n");
            writer.write(String.format(Locale.US, "# x_min=%.7g\n# x_max=%.7g\n# y_min=%.7g\n# y_max=%.7g\n",
                    snapshot.xAxisMin, snapshot.xAxisMax, snapshot.yAxisMin, snapshot.yAxisMax));
            writer.write("frequency_hz,spectrum_db,max_hold_db,marker\n");
            for (int index = 0; index < snapshot.frequencies.length; index++) {
                writer.write(String.format(Locale.US, "%.7g,%.7g,", snapshot.frequencies[index], snapshot.spectrum[index]));
                if (snapshot.maxHold != null) {
                    writer.write(String.format(Locale.US, "%.7g", snapshot.maxHold[index]));
                }
                writer.write(",");
                writer.write(Integer.toString(index == snapshot.markerBin ? 1 : 0));
                writer.write("\n");
            }
        } finally {
            writer.close();
        }
        return createShareIntent(context, file, "text/csv");
    }

    public static Intent exportJson(Context context, SpectrumView view) throws IOException {
        File file = createFile(context, "spectrum", "json");
        SpectrumView.ExportSnapshot snapshot = requireSnapshot(view);
        JSONObject root = new JSONObject();
        try {
            root.put("exported_at", new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ssXXX", Locale.US).format(new Date()));
            root.put("frequency_axis", snapshot.logarithmicXAxis ? "logarithmic" : "linear");
            root.put("x_min", snapshot.xAxisMin);
            root.put("x_max", snapshot.xAxisMax);
            root.put("y_min", snapshot.yAxisMin);
            root.put("y_max", snapshot.yAxisMax);
            root.put("marker_bin", snapshot.markerBin);
            root.put("secondary_marker_bin", snapshot.secondaryMarkerBin);
            JSONArray bins = new JSONArray();
            for (int index = 0; index < snapshot.frequencies.length; index++) {
                JSONObject bin = new JSONObject();
                bin.put("frequency_hz", snapshot.frequencies[index]);
                bin.put("spectrum_db", snapshot.spectrum[index]);
                if (snapshot.maxHold != null) {
                    bin.put("max_hold_db", snapshot.maxHold[index]);
                }
                bin.put("marker", index == snapshot.markerBin);
                bin.put("secondary_marker", index == snapshot.secondaryMarkerBin);
                bins.put(bin);
            }
            root.put("bins", bins);
            JSONObject preferences = new JSONObject();
            for (java.util.Map.Entry<String, ?> entry
                    : PreferenceManager.getDefaultSharedPreferences(context).getAll().entrySet()) {
                Object value = entry.getValue();
                if (value instanceof String || value instanceof Boolean || value instanceof Number) {
                    preferences.put(entry.getKey(), value);
                }
            }
            root.put("preferences", preferences);
        } catch (Exception exception) {
            throw new IOException("Could not build JSON export", exception);
        }
        Writer writer = new OutputStreamWriter(new FileOutputStream(file), "UTF-8");
        try {
            writer.write(root.toString(2));
        } catch (Exception exception) {
            throw new IOException("Could not write JSON export", exception);
        } finally {
            writer.close();
        }
        return createShareIntent(context, file, "application/json");
    }

    private static SpectrumView.ExportSnapshot requireSnapshot(SpectrumView view) throws IOException {
        SpectrumView.ExportSnapshot snapshot = view.getExportSnapshot();
        if (snapshot == null) {
            throw new IOException("Spectrum data is not ready");
        }
        return snapshot;
    }

    private static File createFile(Context context, String prefix, String extension) throws IOException {
        File directory = new File(context.getCacheDir(), "spectrum-exports");
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Could not create export directory");
        }
        String timestamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date());
        return new File(directory, prefix + "-" + timestamp + "." + extension);
    }

    public static Intent shareFile(Context context, File file, String mimeType) {
        File directory = new File(context.getCacheDir(), "spectrum-exports");
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IllegalStateException("Could not create export directory");
        }
        File shared = new File(directory, file.getName());
        try {
            if (!shared.getCanonicalPath().equals(file.getCanonicalPath())) {
                copyFile(file, shared);
            }
        } catch (IOException exception) {
            throw new IllegalStateException("Could not stage share file", exception);
        }
        pruneExportDirectory(directory, shared);
        return createShareIntent(context, shared, mimeType);
    }

    private static void copyFile(File source, File target) throws IOException {
        FileInputStream input = new FileInputStream(source);
        FileOutputStream output = new FileOutputStream(target);
        try {
            byte[] buffer = new byte[16384];
            int count;
            while ((count = input.read(buffer)) >= 0) {
                output.write(buffer, 0, count);
            }
        } finally {
            output.close();
            input.close();
        }
    }

    private static void pruneExportDirectory(File directory, File keep) {
        File[] files = directory.listFiles();
        if (files == null || files.length <= 20) {
            return;
        }
        java.util.Arrays.sort(
                files, (first, second) -> Long.compare(second.lastModified(), first.lastModified()));
        for (int index = 20; index < files.length; index++) {
            if (!files[index].equals(keep)) {
                files[index].delete();
            }
        }
    }

    private static Intent createShareIntent(Context context, File file, String mimeType) {
        Uri uri = Uri.parse("content://" + context.getPackageName() + ".export/" + file.getName());
        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType(mimeType);
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        intent.setClipData(android.content.ClipData.newRawUri(file.getName(), uri));
        return intent;
    }
}
