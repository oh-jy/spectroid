package org.intoorbit.spectrum.window;

import java.util.Arrays;

public final class RectangularWindow implements WindowFunction {
    public static final WindowFunction INSTANCE = new RectangularWindow();

    private RectangularWindow() {
    }

    @Override
    public void fill(float[] window) {
        Arrays.fill(window, 1.0f);
    }
}
