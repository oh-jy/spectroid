package org.intoorbit.spectrum.diagnostic;

public final class DiagnosticPresets {
    public static final int[] DURATION_SECONDS = {45, 60};

    public static final int[] GUIDANCE_LABELS = {
            org.intoorbit.spectrum.R.string.diagnostic_guidance_general,
            org.intoorbit.spectrum.R.string.diagnostic_guidance_hum,
            org.intoorbit.spectrum.R.string.diagnostic_guidance_impact,
            org.intoorbit.spectrum.R.string.diagnostic_guidance_squeal
    };

    public static final int[] LOCATION_LABELS = {
            org.intoorbit.spectrum.R.string.diagnostic_location_living_room,
            org.intoorbit.spectrum.R.string.diagnostic_location_bedroom,
            org.intoorbit.spectrum.R.string.diagnostic_location_master_bedroom,
            org.intoorbit.spectrum.R.string.diagnostic_location_second_bedroom,
            org.intoorbit.spectrum.R.string.diagnostic_location_study,
            org.intoorbit.spectrum.R.string.diagnostic_location_dining_room,
            org.intoorbit.spectrum.R.string.diagnostic_location_kitchen,
            org.intoorbit.spectrum.R.string.diagnostic_location_bathroom,
            org.intoorbit.spectrum.R.string.diagnostic_location_master_bathroom,
            org.intoorbit.spectrum.R.string.diagnostic_location_second_bathroom,
            org.intoorbit.spectrum.R.string.diagnostic_location_balcony,
            org.intoorbit.spectrum.R.string.diagnostic_location_window,
            org.intoorbit.spectrum.R.string.diagnostic_location_wall,
            org.intoorbit.spectrum.R.string.diagnostic_custom
    };

    public static final int DEFAULT_LOCATION_POSITION = 0;
    public static final int HUM_LOCATION_POSITION = 10;
    public static final int IMPACT_LOCATION_POSITION = 1;
    public static final int SQUEAL_LOCATION_POSITION = 9;

    public static final int[] WINDOW_LABELS = {
            org.intoorbit.spectrum.R.string.diagnostic_window_closed,
            org.intoorbit.spectrum.R.string.diagnostic_window_open,
            org.intoorbit.spectrum.R.string.diagnostic_window_unknown,
            org.intoorbit.spectrum.R.string.diagnostic_custom
    };

    public static final int[] DEVICE_LABELS = {
            org.intoorbit.spectrum.R.string.diagnostic_device_none,
            org.intoorbit.spectrum.R.string.diagnostic_device_ac,
            org.intoorbit.spectrum.R.string.diagnostic_device_fan,
            org.intoorbit.spectrum.R.string.diagnostic_device_pump,
            org.intoorbit.spectrum.R.string.diagnostic_device_refrigerator,
            org.intoorbit.spectrum.R.string.diagnostic_device_other,
            org.intoorbit.spectrum.R.string.diagnostic_custom
    };

    private DiagnosticPresets() {
    }
}
