package org.intoorbit.spectrum.signal;

public final class LinearSweepSignal implements TestSignalSource {
    private static final float MAX_NORMALIZED_FREQUENCY = 0.5f;
    private static final float TWO_PI = (float) (2.0d * Math.PI);

    private final float sweepsPerSecond;
    private final float amplitude;
    private float phase;
    private float normalizedFrequency;
    private float minimumNormalizedFrequency;
    private float frequencyStep;
    private float forwardStep;
    private float reverseStep;

    public LinearSweepSignal(float sweepsPerSecond, float amplitude) {
        this.sweepsPerSecond = sweepsPerSecond;
        this.amplitude = amplitude;
    }

    @Override
    public void configure(int sampleRate) {
        float sampleRateValue = sampleRate;
        minimumNormalizedFrequency = 1.0f / sampleRateValue;
        normalizedFrequency = minimumNormalizedFrequency;
        float step = (MAX_NORMALIZED_FREQUENCY - minimumNormalizedFrequency)
                / (sweepsPerSecond * sampleRateValue);
        forwardStep = step;
        reverseStep = -step;
        frequencyStep = step;
    }

    @Override
    public void generateSamples(short[] buffer, int offset, int count) {
        for (int index = 0; index < count; index++) {
            phase += normalizedFrequency * TWO_PI;
            buffer[offset + index] = (short) (amplitude * 32767.0f * ((float) Math.sin(phase)));
            normalizedFrequency += frequencyStep;
            if (normalizedFrequency >= MAX_NORMALIZED_FREQUENCY) {
                normalizedFrequency = MAX_NORMALIZED_FREQUENCY;
                frequencyStep = reverseStep;
            } else {
                if (normalizedFrequency <= minimumNormalizedFrequency) {
                    normalizedFrequency = minimumNormalizedFrequency;
                    frequencyStep = forwardStep;
                }
            }
        }
        phase %= TWO_PI;
    }
}
