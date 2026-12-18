package org.intoorbit.spectrum.window;

public abstract class FiveTermCosineWindow implements WindowFunction {
    public static final WindowFunction FLAT_TOP = new FlatTopWindow();

    private final float firstCoefficient;
    private final float secondCoefficient;
    private final float thirdCoefficient;
    private final float fourthCoefficient;
    private final float fifthCoefficient;

    public static final class FlatTopWindow extends FiveTermCosineWindow {
        private FlatTopWindow() {
            super(1.0f, 1.93f, 1.29f, 0.388f, 0.028f);
        }
    }

    protected FiveTermCosineWindow(
            float firstCoefficient,
            float secondCoefficient,
            float thirdCoefficient,
            float fourthCoefficient,
            float fifthCoefficient) {
        this.firstCoefficient = firstCoefficient;
        this.secondCoefficient = secondCoefficient;
        this.thirdCoefficient = thirdCoefficient;
        this.fourthCoefficient = fourthCoefficient;
        this.fifthCoefficient = fifthCoefficient;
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
            value -= fourthCoefficient
                    * ((float) Math.cos((18.84955592153876d * index) / denominator));
            window[index] = value + (fifthCoefficient
                    * ((float) Math.cos((index * 25.132741228718345d) / denominator)));
        }
    }
}
