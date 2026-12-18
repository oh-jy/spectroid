package org.intoorbit.spectrum.window;

public abstract class CosineWindow implements WindowFunction {
    public static final WindowFunction HAMMING = new HammingWindow();
    public static final WindowFunction VON_HANN = new VonHannWindow();

    private final float offset;
    private final float amplitude;

    public static final class HammingWindow extends CosineWindow {
        private HammingWindow() {
            super(0.54f, 0.46f);
        }
    }

    public static final class VonHannWindow extends CosineWindow {
        private VonHannWindow() {
            super(0.5f, 0.5f);
        }
    }

    protected CosineWindow(float offset, float amplitude) {
        this.offset = offset;
        this.amplitude = amplitude;
    }

    @Override
    public void fill(float[] window) {
        int length = window.length;
        double denominator = length - 1;
        for (int index = 0; index < length; index++) {
            window[index] = offset - (amplitude
                    * ((float) Math.cos((index * 6.283185307179586d) / denominator)));
        }
    }
}
