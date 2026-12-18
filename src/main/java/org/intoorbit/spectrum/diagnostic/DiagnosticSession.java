package org.intoorbit.spectrum.diagnostic;

import java.util.ArrayList;
import java.util.List;

public final class DiagnosticSession {
    public final String id;
    public final long createdAtMillis;
    public final long finishedAtMillis;
    public final int durationSeconds;
    public final String location;
    public final String windowState;
    public final String deviceState;
    public final String problemType;
    public final String preset;
    public final String note;
    public final String captureParameters;
    public final String reportImagePath;
    public final String spectrumImagePath;
    public final String waterfallImagePath;
    public final String rawDataPath;
    public final String audioPath;
    public final int frameCount;
    public final int invalidFrameCount;
    public final DiagnosticAnalysis.Summary summary;
    public final String frameData;

    public DiagnosticSession(
            String id,
            long createdAtMillis,
            long finishedAtMillis,
            int durationSeconds,
            String location,
            String windowState,
            String deviceState,
            String problemType,
            String preset,
            String note,
            String captureParameters,
            String reportImagePath,
            String spectrumImagePath,
            String waterfallImagePath,
            String rawDataPath,
            String audioPath,
            int frameCount,
            int invalidFrameCount,
            DiagnosticAnalysis.Summary summary,
            String frameData) {
        this.id = id;
        this.createdAtMillis = createdAtMillis;
        this.finishedAtMillis = finishedAtMillis;
        this.durationSeconds = durationSeconds;
        this.location = location;
        this.windowState = windowState;
        this.deviceState = deviceState;
        this.problemType = problemType;
        this.preset = preset;
        this.note = note;
        this.captureParameters = captureParameters;
        this.reportImagePath = reportImagePath;
        this.spectrumImagePath = spectrumImagePath;
        this.waterfallImagePath = waterfallImagePath;
        this.rawDataPath = rawDataPath;
        this.audioPath = audioPath;
        this.frameCount = frameCount;
        this.invalidFrameCount = invalidFrameCount;
        this.summary = summary;
        this.frameData = frameData;
    }

    public String toJson() {
        StringBuilder result = new StringBuilder("{\n");
        result.append("  \"version\": 1,\n");
        result.append("  \"id\": ").append(quote(id)).append(",\n");
        result.append("  \"created_at_ms\": ").append(createdAtMillis).append(",\n");
        result.append("  \"finished_at_ms\": ").append(finishedAtMillis).append(",\n");
        result.append("  \"duration_seconds\": ").append(durationSeconds).append(",\n");
        result.append("  \"location\": ").append(quote(location)).append(",\n");
        result.append("  \"window_state\": ").append(quote(windowState)).append(",\n");
        result.append("  \"device_state\": ").append(quote(deviceState)).append(",\n");
        result.append("  \"problem_type\": ").append(quote(problemType)).append(",\n");
        result.append("  \"preset\": ").append(quote(preset)).append(",\n");
        result.append("  \"note\": ").append(quote(note)).append(",\n");
        result.append("  \"capture_parameters\": ").append(quote(captureParameters)).append(",\n");
        result.append("  \"report_image_path\": ").append(quote(reportImagePath)).append(",\n");
        result.append("  \"spectrum_image_path\": ").append(quote(spectrumImagePath)).append(",\n");
        result.append("  \"waterfall_image_path\": ").append(quote(waterfallImagePath)).append(",\n");
        result.append("  \"raw_data_path\": ").append(quote(rawDataPath)).append(",\n");
        result.append("  \"audio_path\": ").append(quote(audioPath)).append(",\n");
        result.append("  \"frame_count\": ").append(frameCount).append(",\n");
        result.append("  \"invalid_frame_count\": ").append(invalidFrameCount).append(",\n");
        result.append("  \"result_level\": ").append(quote(summary.level.name())).append(",\n");
        result.append("  \"facts\": ").append(jsonArray(summary.facts)).append(",\n");
        result.append("  \"evidence\": ").append(jsonArray(summary.evidence)).append(",\n");
        result.append("  \"missing\": ").append(jsonArray(summary.missing)).append(",\n");
        result.append("  \"next_actions\": ").append(jsonArray(summary.nextActions)).append(",\n");
        result.append("  \"frames\": ").append(frameData).append("\n}");
        return result.toString();
    }

    private static String jsonArray(List<String> values) {
        List<String> quoted = new ArrayList<>();
        for (String value : values) {
            quoted.add(quote(value));
        }
        return "[" + String.join(",", quoted) + "]";
    }

    private static String quote(String value) {
        StringBuilder result = new StringBuilder("\"");
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            if (character == '"' || character == '\\') {
                result.append('\\');
            }
            result.append(character);
        }
        return result.append('"').toString();
    }
}
