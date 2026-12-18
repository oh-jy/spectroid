package org.intoorbit.spectrum.window;

public abstract class ThreeTermCosineWindow implements WindowFunction {
    public static final WindowFunction BLACKMAN = new BlackmanWindow();

    private final float firstCoefficient;
    private final float secondCoefficient;
    private final float thirdCoefficient;

    public static final class BlackmanWindow extends ThreeTermCosineWindow {
        private BlackmanWindow() {
            super(0.42659f, 0.49656f, 0.076849f);
        }
    }

    protected ThreeTermCosineWindow(
            float firstCoefficient, float secondCoefficient, float thirdCoefficient) {
        this.firstCoefficient = firstCoefficient;
        this.secondCoefficient = secondCoefficient;
        this.thirdCoefficient = thirdCoefficient;
    }

    @Override
    public void fill(float[] window) {
        int length = window.length;
        double denominator = length - 1;
        for (int index = 0; index < length; index++) {
            float value = firstCoefficient - (secondCoefficient
                    * ((float) Math.cos((6.283185307179586d * index) / denominator)));
            window[index] = value + (thirdCoefficient
                    * ((float) Math.cos((index * 12.566370614359172d) / denominator)));
        }
    }
}
