package org.intoorbit.spectrum.signal;

public final class SineSignal implements TestSignalSource {
    private static final float TWO_PI = (float) (2.0d * Math.PI);

    private final float frequency;
    private final float amplitude;
    private float phase;
    private float normalizedFrequency;

    public SineSignal(int frequency, float amplitude) {
        if (frequency <= 0) {
            throw new IllegalArgumentException("frequency must be positive");
        }
        if (amplitude < 0.0f || amplitude > 1.0f) {
            throw new IllegalArgumentException("amplitude must be in [0, 1]");
        }
        this.frequency = frequency;
        this.amplitude = amplitude;
    }

    @Override
    public void configure(int sampleRate) {
        normalizedFrequency = frequency / sampleRate;
    }

    @Override
    public void generateSamples(short[] buffer, int offset, int count) {
        for (int index = 0; index < count; index++) {
            phase += normalizedFrequency * TWO_PI;
            buffer[offset + index] = (short) (amplitude * 32767.0f * ((float) Math.sin(phase)));
        }
        phase %= TWO_PI;
    }
}
