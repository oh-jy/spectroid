package org.intoorbit.spectrum.window;

public final class TriangularWindow implements WindowFunction {
    public static final WindowFunction INSTANCE = new TriangularWindow();

    private TriangularWindow() {
    }

    @Override
    public void fill(float[] window) {
        int length = window.length;
        float lengthValue = length;
        for (int index = 0; index < length; index++) {
            window[index] = 1.0f - Math.abs(
                    (index - ((lengthValue - 1.0f) / 2.0f)) / ((lengthValue + 1.0f) / 2.0f));
        }
    }
}
