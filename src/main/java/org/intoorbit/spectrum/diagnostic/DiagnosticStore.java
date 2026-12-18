package org.intoorbit.spectrum.diagnostic;

import android.content.Context;
import android.util.Log;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public final class DiagnosticStore {
    private static final String TAG = "SpectroidDiagnostic";
    private static final String DIRECTORY = "diagnostic-sessions";
    private static final String ASSET_DIRECTORY = "diagnostic-assets";
    private static final int MAX_SESSIONS = 50;

    private DiagnosticStore() {
    }

    public static DiagnosticSession save(Context context, DiagnosticSession session)
            throws IOException {
        File directory = requireDirectory(context);
        File file = new File(directory, safeId(session.id) + ".json");
        FileOutputStream output = new FileOutputStream(file);
        try {
            output.write(session.toJson().getBytes(StandardCharsets.UTF_8));
        } finally {
            output.close();
        }
        prune(context, directory);
        return session;
    }

    public static void delete(Context context, DiagnosticSession session) {
        File directory = sessionDirectory(context);
        new File(directory, safeId(session.id) + ".json").delete();
        deleteDirectory(new File(
                context.getFilesDir(), ASSET_DIRECTORY + "/" + safeId(session.id)));
    }

    public static List<DiagnosticSession> list(Context context) {
        File directory = sessionDirectory(context);
        File[] files = directory.listFiles();
        if (files == null) {
            return new ArrayList<>();
        }
        Arrays.sort(files, (first, second) -> {
            long firstTime = sessionTime(first);
            long secondTime = sessionTime(second);
            if (firstTime != secondTime) {
                return Long.compare(secondTime, firstTime);
            }
            return Long.compare(second.lastModified(), first.lastModified());
        });
        List<DiagnosticSession> sessions = new ArrayList<>();
        for (File file : files) {
            if (!file.getName().endsWith(".json")) {
                continue;
            }
            DiagnosticSession session = read(file);
            if (session != null) {
                sessions.add(session);
            }
        }
        return sessions;
    }

    private static File requireDirectory(Context context) throws IOException {
        File directory = sessionDirectory(context);
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create diagnostic directory");
        }
        migrateLegacyCache(context, directory);
        return directory;
    }

    private static File sessionDirectory(Context context) {
        return new File(context.getFilesDir(), DIRECTORY);
    }

    private static void migrateLegacyCache(Context context, File target) {
        File legacy = new File(context.getCacheDir(), DIRECTORY);
        File[] files = legacy.listFiles();
        if (files == null) {
            return;
        }
        for (File file : files) {
            if (!file.getName().endsWith(".json")) {
                continue;
            }
            File copy = new File(target, file.getName());
            if (copy.isFile()) {
                continue;
            }
            try {
                FileInputStream input = new FileInputStream(file);
                FileOutputStream output = new FileOutputStream(copy);
                try {
                    byte[] buffer = new byte[8192];
                    int count;
                    while ((count = input.read(buffer)) >= 0) {
                        output.write(buffer, 0, count);
                    }
                } finally {
                    output.close();
                    input.close();
                }
            } catch (IOException ignored) {
            }
        }
    }

    public static File requireAssetDirectory(Context context, String sessionId) throws IOException {
        File directory = new File(context.getFilesDir(), ASSET_DIRECTORY + "/" + safeId(sessionId));
        if (!directory.isDirectory() && !directory.mkdirs()) {
            throw new IOException("Could not create diagnostic asset directory");
        }
        return directory;
    }

    public static File assetFile(Context context, String sessionId, String name) throws IOException {
        return new File(requireAssetDirectory(context, sessionId), safeName(name));
    }

    public static String relativeAssetPath(String sessionId, String name) {
        return ASSET_DIRECTORY + "/" + safeId(sessionId) + "/" + safeName(name);
    }

    public static File resolveAsset(Context context, String relativePath) {
        if (relativePath == null || relativePath.isEmpty()) {
            return null;
        }
        File file = new File(context.getFilesDir(), safeRelativePath(relativePath));
        if (!file.isFile()) {
            Log.w(TAG, "Missing diagnostic asset: " + file.getAbsolutePath());
            return null;
        }
        return file;
    }

    private static String safeId(String value) {
        return value == null ? "unknown" : value.replaceAll("[^a-zA-Z0-9_-]", "_");
    }

    private static String safeName(String value) {
        return value == null ? "asset" : new File(value).getName().replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private static String safeRelativePath(String value) {
        String[] parts = value.split("/");
        StringBuilder result = new StringBuilder();
        for (String part : parts) {
            if (part.isEmpty() || part.equals(".") || part.equals("..")) {
                continue;
            }
            if (result.length() > 0) {
                result.append('/');
            }
            result.append(part.replaceAll("[^a-zA-Z0-9._-]", "_"));
        }
        return result.toString();
    }

    private static long sessionTime(File file) {
        try {
            FileInputStream input = new FileInputStream(file);
            try {
                byte[] bytes = new byte[input.available()];
                if (input.read(bytes) != bytes.length) {
                    return 0L;
                }
                String json = new String(bytes, StandardCharsets.UTF_8);
                org.json.JSONObject root = new org.json.JSONObject(json);
                return root.optLong("finished_at_ms", root.optLong("created_at_ms", 0L));
            } finally {
                input.close();
            }
        } catch (Exception ignored) {
            return 0L;
        }
    }

    private static void prune(Context context, File directory) {
        File[] files = directory.listFiles();
        if (files == null || files.length <= MAX_SESSIONS) {
            return;
        }
        Arrays.sort(files, (first, second) -> Long.compare(second.lastModified(), first.lastModified()));
        for (int index = MAX_SESSIONS; index < files.length; index++) {
            if (files[index].getName().endsWith(".json")) {
                String stem = files[index].getName();
                stem = stem.substring(0, stem.length() - 5);
                deleteDirectory(new File(context.getFilesDir(), ASSET_DIRECTORY + "/" + stem));
                files[index].delete();
            }
        }
    }

    private static void deleteDirectory(File directory) {
        File[] files = directory.listFiles();
        if (files != null) {
            for (File file : files) {
                file.delete();
            }
        }
        directory.delete();
    }

    private static DiagnosticSession read(File file) {
        try {
            FileInputStream input = new FileInputStream(file);
            byte[] bytes;
            try {
                bytes = new byte[input.available()];
                if (input.read(bytes) != bytes.length) {
                    return null;
                }
            } finally {
                input.close();
            }
            String json = new String(bytes, StandardCharsets.UTF_8);
            return DiagnosticSessionParser.parse(json);
        } catch (Exception ignored) {
            return null;
        }
    }
}
