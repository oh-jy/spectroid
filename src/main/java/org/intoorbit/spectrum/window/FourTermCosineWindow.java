package org.intoorbit.spectrum.window;

public abstract class FourTermCosineWindow implements WindowFunction {
    public static final WindowFunction BLACKMAN_HARRIS = new BlackmanHarrisWindow();
    public static final WindowFunction NUTTALL = new NuttallWindow();
    public static final WindowFunction BLACKMAN_NUTTALL = new BlackmanNuttallWindow();

    private final float firstCoefficient;
    private final float secondCoefficient;
    private final float thirdCoefficient;
    private final float fourthCoefficient;

    public static final class BlackmanHarrisWindow extends FourTermCosineWindow {
        private BlackmanHarrisWindow() {
            super(0.35875f, 0.48829f, 0.14128f, 0.01168f);
        }
    }

    public static final class NuttallWindow extends FourTermCosineWindow {
        private NuttallWindow() {
            super(0.3635819f, 0.4891775f, 0.1365995f, 0.0106411f);
        }
    }

    public static final class BlackmanNuttallWindow extends FourTermCosineWindow {
        private BlackmanNuttallWindow() {
            super(0.355768f, 0.487396f, 0.144232f, 0.012604f);
        }
    }

    protected FourTermCosineWindow(
            float firstCoefficient,
            float secondCoefficient,
            float thirdCoefficient,
            float fourthCoefficient) {
        this.firstCoefficient = firstCoefficient;
        this.secondCoefficient = secondCoefficient;
        this.thirdCoefficient = thirdCoefficient;
        this.fourthCoefficient = fourthCoefficient;
    }

    @Override
    public void fill(float[] window) {
        int length = window.length;
        double denominator = length - 1;
        for (int index = 0; index < length; index++) {
            float value = firstCoefficient - (secondCoefficient
                    * ((float) Math.cos((6.283185307179586d * index) / denominator)));
            value += thirdCoefficient
                    * ((float) Math.cos((12.566370614359172d * index) / denominator));
            window[index] = value - (fourthCoefficient
                    * ((float) Math.cos((index * 18.84955592153876d) / denominator)));
        }
    }
}
