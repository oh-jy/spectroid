package org.intoorbit.spectrum.signal;

public final class LogarithmicSweepSignal implements TestSignalSource {
    private static final float MAX_NORMALIZED_FREQUENCY = 0.5f;
    private static final float TWO_PI = (float) (2.0d * Math.PI);

    private final float sweepsPerSecond;
    private final float amplitude;
    private float phase;
    private float normalizedFrequency;
    private float minimumNormalizedFrequency;
    private float frequencyMultiplier;
    private float forwardMultiplier;
    private float reverseMultiplier;

    public LogarithmicSweepSignal(float sweepsPerSecond, float amplitude) {
        this.sweepsPerSecond = sweepsPerSecond;
        this.amplitude = amplitude;
    }

    @Override
    public void configure(int sampleRate) {
        float sampleRateValue = sampleRate;
        minimumNormalizedFrequency = 1.0f / sampleRateValue;
        normalizedFrequency = minimumNormalizedFrequency;
        float multiplier = (float) Math.pow(
                MAX_NORMALIZED_FREQUENCY / minimumNormalizedFrequency,
                1.0f / (sweepsPerSecond * sampleRateValue));
        forwardMultiplier = multiplier;
        reverseMultiplier = 1.0f / multiplier;
        frequencyMultiplier = multiplier;
    }

    @Override
    public void generateSamples(short[] buffer, int offset, int count) {
        for (int index = 0; index < count; index++) {
            phase += normalizedFrequency * TWO_PI;
            buffer[offset + index] = (short) (amplitude * 32767.0f * ((float) Math.sin(phase)));
            normalizedFrequency *= frequencyMultiplier;
            if (normalizedFrequency >= MAX_NORMALIZED_FREQUENCY) {
                normalizedFrequency = MAX_NORMALIZED_FREQUENCY;
                frequencyMultiplier = reverseMultiplier;
            } else {
                if (normalizedFrequency <= minimumNormalizedFrequency) {
                    normalizedFrequency = minimumNormalizedFrequency;
                    frequencyMultiplier = forwardMultiplier;
                }
            }
        }
        phase %= TWO_PI;
    }
}
