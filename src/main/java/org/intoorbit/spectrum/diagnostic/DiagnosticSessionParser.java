package org.intoorbit.spectrum.diagnostic;

import java.util.ArrayList;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.intoorbit.spectrum.diagnostic.DiagnosticAnalysis.ResultLevel;
import org.intoorbit.spectrum.diagnostic.DiagnosticAnalysis.Summary;

public final class DiagnosticSessionParser {
    private DiagnosticSessionParser() {
    }

    public static DiagnosticSession parse(String json) throws Exception {
        JSONObject root = new JSONObject(json);
        Summary summary = new Summary(
                ResultLevel.valueOf(root.getString("result_level")),
                stringList(root.getJSONArray("facts")),
                stringList(root.getJSONArray("evidence")),
                stringList(root.getJSONArray("missing")),
                stringList(root.getJSONArray("next_actions")));
        return new DiagnosticSession(
                root.getString("id"),
                root.getLong("created_at_ms"),
                root.optLong("finished_at_ms", root.getLong("created_at_ms")),
                root.getInt("duration_seconds"),
                root.optString("location", ""),
                root.optString("window_state", ""),
                root.optString("device_state", ""),
                root.optString("problem_type", ""),
                root.optString("preset", ""),
                root.optString("note", ""),
                root.optString("capture_parameters", ""),
                root.optString("report_image_path", ""),
                root.optString("spectrum_image_path", ""),
                root.optString("waterfall_image_path", ""),
                root.optString("raw_data_path", ""),
                root.optString("audio_path", ""),
                root.optInt("frame_count"),
                root.optInt("invalid_frame_count"),
                summary,
                root.optString("frames", "[]"));
    }

    private static List<String> stringList(JSONArray array) {
        List<String> values = new ArrayList<>();
        for (int index = 0; index < array.length(); index++) {
            values.add(array.optString(index, ""));
        }
        return values;
    }
}
