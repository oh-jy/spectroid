package org.intoorbit.spectrum.signal;

import java.util.Random;

public final class WhiteNoiseSignal implements TestSignalSource {
    public static final TestSignalSource INSTANCE = new WhiteNoiseSignal();

    private final Random random = new Random();

    private WhiteNoiseSignal() {
    }

    @Override
    public void configure(int sampleRate) {
    }

    @Override
    public void generateSamples(short[] buffer, int offset, int count) {
        for (int index = 0; index < count; index++) {
            buffer[offset + index] = (short) (random.nextInt(65536) - (-32768));
        }
    }
}
