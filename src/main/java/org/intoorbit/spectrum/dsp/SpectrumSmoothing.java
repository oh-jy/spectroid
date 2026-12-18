package org.intoorbit.spectrum.dsp;

public final class SpectrumSmoothing {
    private SpectrumSmoothing() {
    }

    public static void apply(float[] smoothed, float[] current, float factor) {
        if (smoothed.length != current.length) {
            throw new IllegalArgumentException("array lengths must match");
        }
        if (factor < 0.0f || factor > 1.0f) {
            throw new IllegalArgumentException("factor must be within [0, 1]");
        }
        float currentWeight = 1.0f - factor;
        for (int index = 0; index < smoothed.length; index++) {
            smoothed[index] = (current[index] * currentWeight) + (smoothed[index] * factor);
        }
    }
}
