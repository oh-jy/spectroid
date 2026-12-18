package org.intoorbit.spectrum.dsp;

public final class DecibelConverter {
    public static final float MIN_DECIBELS =
            ((float) Math.log10(2.842170943040401E-14d)) * 10.0f;

    private DecibelConverter() {
    }

    public static void convertToDecibels(float[] spectrum) {
        for (int index = 0; index < spectrum.length; index++) {
            float power = Math.max(3.0517578E-5f, spectrum[index]);
            spectrum[index] = ((float) Math.log10(power / 1.0737418E9f)) * 10.0f;
        }
    }
}
