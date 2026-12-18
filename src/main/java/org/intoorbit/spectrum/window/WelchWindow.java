package org.intoorbit.spectrum.window;

public final class WelchWindow implements WindowFunction {
    public static final WindowFunction INSTANCE = new WelchWindow();

    private WelchWindow() {
    }

    @Override
    public void fill(float[] window) {
        int length = window.length;
        float lengthValue = length;
        for (int index = 0; index < length; index++) {
            window[index] = 1.0f - ((float) Math.pow(
                    (index - ((lengthValue - 1.0f) / 2.0f)) / ((lengthValue + 1.0f) / 2.0f), 2.0d));
        }
    }
}
