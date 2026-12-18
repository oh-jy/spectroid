package org.intoorbit.spectrum.signal;

public interface TestSignalSource {
    void configure(int sampleRate);

    void generateSamples(short[] buffer, int offset, int count);
}
