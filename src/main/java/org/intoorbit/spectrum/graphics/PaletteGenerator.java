package org.intoorbit.spectrum.graphics;

import android.graphics.Color;

public final class PaletteGenerator {
    private PaletteGenerator() {
    }

    public static int colorFor(
            float position, float hue, float saturation, float value, float gamma) {
        if (position < 0.0f || position > 1.0f) {
            throw new IllegalArgumentException();
        }
        double angle = (hue + (saturation * position)) * 6.2831855f;
        float cosine = (float) Math.cos(angle);
        float sine = (float) Math.sin(angle);
        float intensity = (float) Math.pow(position, gamma);
        float chroma = ((value * intensity) * (1.0f - intensity)) / 2.0f;
        int red = (int) (((((((-0.14861f) * cosine) + (1.78277f * sine)) * chroma) + intensity)
                * 255.0f) + 0.5f);
        int green = (int) (((((((-0.29227f) * cosine) + (sine * (-0.90649f))) * chroma)
                + intensity) * 255.0f) + 0.5f);
        int blue = (int) (((intensity + (chroma * cosine * 1.97294f)) * 255.0f) + 0.5f);
        return Color.rgb(clampChannel(red), clampChannel(green), clampChannel(blue));
    }

    public static int[] generate(int colorCount, float hue, float saturation, float value, float gamma) {
        if (colorCount < 0) {
            throw new IllegalArgumentException();
        }
        if (colorCount == 0) {
            return new int[0];
        }
        int[] colors = new int[colorCount];
        for (int index = 0; index < colorCount; index++) {
            colors[index] = colorFor(
                    (float) index / (colorCount - 1), hue, saturation, value, gamma);
        }
        return colors;
    }

    private static int clampChannel(int channel) {
        return Math.max(0, Math.min(255, channel));
    }
}
