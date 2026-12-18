package org.intoorbit.spectrum.window;

public abstract class PowerCosineWindow implements WindowFunction {
    public static final WindowFunction COSINE = new CosinePowerWindow();

    private final float exponent;

    public static final class CosinePowerWindow extends PowerCosineWindow {
        private CosinePowerWindow() {
            super(1.0f);
        }
    }

    protected PowerCosineWindow(float exponent) {
        this.exponent = exponent;
    }

    @Override
    public void fill(float[] window) {
        int length = window.length;
        double denominator = length - 1;
        for (int index = 0; index < length; index++) {
            window[index] = (float) Math.pow(
                    Math.cos(((index * 3.141592653589793d) / denominator) - 1.5707963267948966d),
                    exponent);
        }
    }
}
