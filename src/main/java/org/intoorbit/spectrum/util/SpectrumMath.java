package org.intoorbit.spectrum.util;

public final class SpectrumMath {
    private SpectrumMath() {
    }

    public static void maximum(float[] source, float[] comparison, float[] destination) {
        for (int index = 0; index < comparison.length; index++) {
            destination[index] = Math.max(source[index], comparison[index]);
        }
    }
}
