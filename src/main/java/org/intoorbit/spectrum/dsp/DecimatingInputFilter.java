package org.intoorbit.spectrum.dsp;

import java.lang.reflect.Array;
import java.util.Arrays;

public final class DecimatingInputFilter {
    private final int fftSize;
    private final int decimationCount;
    private final float[][] stageSamples;
    private final int[] stageWritePositions;
    private final boolean[] stageReady;
    private boolean subtractDc;
    private final float dcFeedback;
    private final float dcInputGain;
    private float dcAverage;
    private final Decimator[] decimators;
    private final FastFourierTransform fft;

    static final class HalfBandDecimator implements Decimator {
        private float inputHistory0;
        private float inputHistory1;
        private float inputHistory2;
        private float inputHistory3;
        private float inputHistory4;
        private float inputHistory5;
        private float outputHistory0;
        private float outputHistory1;
        private float outputHistory2;
        private float outputHistory3;
        private float outputHistory4;
        private float outputHistory5;
        private int decimationCounter = 1;

        HalfBandDecimator() {
        }

        @Override
        public int decimate(
                float[] source, int sourceOffset, int sourceCount,
                float[] destination, int destinationOffset) {
            int sourceIndex = sourceOffset;
            int destinationIndex = destinationOffset;
            for (int index = 0; index < sourceCount; index++) {
                float input = source[sourceIndex];
                inputHistory5 = inputHistory4;
                inputHistory4 = inputHistory3;
                inputHistory3 = inputHistory2;
                inputHistory2 = inputHistory1;
                inputHistory1 = inputHistory0;
                inputHistory0 = input;
                outputHistory5 = outputHistory4;
                outputHistory4 = outputHistory3;
                outputHistory3 = outputHistory2;
                outputHistory2 = outputHistory1;
                outputHistory1 = outputHistory0;
                float output = ((((((((inputHistory0 + inputHistory5) * 0.009734564f)
                        + ((inputHistory1 + inputHistory4) * 0.041262843f))
                        + ((inputHistory2 + inputHistory3) * 0.076286614f))
                        - (outputHistory1 * (-1.8866786f)))
                        - (outputHistory2 * 1.8955362f))
                        - (outputHistory3 * (-1.0168133f)))
                        - (outputHistory4 * 0.29918352f))
                        - (outputHistory5 * (-0.036659777f));
                outputHistory0 = output;
                sourceIndex++;
                if (decimationCounter == 0) {
                    destination[destinationIndex] = output;
                    destinationIndex++;
                    decimationCounter = 1;
                } else {
                    decimationCounter--;
                }
            }
            return destinationIndex - destinationOffset;
        }
    }

    private interface Decimator {
        int decimate(
                float[] source, int sourceOffset, int sourceCount,
                float[] destination, int destinationOffset);
    }

    public DecimatingInputFilter(int fftSize, int decimationCount) {
        if (fftSize < 1) {
            throw new IllegalArgumentException("size must be positive");
        }
        if (!isPowerOfTwo(fftSize)) {
            throw new IllegalArgumentException("size must be a power of 2");
        }
        if (decimationCount < 0) {
            throw new IllegalArgumentException("decimationCount must be non-negative");
        }
        if ((fftSize >> decimationCount) < 1) {
            throw new IllegalArgumentException("insufficient size for decimationCount");
        }
        this.fftSize = fftSize;
        this.decimationCount = decimationCount;
        int stageCount = decimationCount + 1;
        stageSamples = (float[][]) Array.newInstance(float.class, stageCount, fftSize);
        stageWritePositions = new int[stageCount];
        stageReady = new boolean[stageCount];
        dcInputGain = 1.0f / (fftSize * 9);
        dcFeedback = 1.0f - dcInputGain;
        decimators = new HalfBandDecimator[decimationCount];
        for (int stage = 0; stage < decimationCount; stage++) {
            decimators[stage] = new HalfBandDecimator();
        }
        fft = new FastFourierTransform(fftSize);
    }

    private static void copySamples(
            short[] source, int sourceOffset, float[] destination, int destinationOffset, int count) {
        int end = destinationOffset + count;
        while (destinationOffset < end) {
            destination[destinationOffset] = source[sourceOffset];
            destinationOffset++;
            sourceOffset++;
        }
    }

    private void removeDcAndCopy(
            short[] source, int sourceOffset, float[] destination, int destinationOffset, int count) {
        float average = dcAverage;
        int end = destinationOffset + count;
        while (destinationOffset < end) {
            float sample = source[sourceOffset];
            destination[destinationOffset] = sample - average;
            average = (average * dcFeedback) + (sample * dcInputGain);
            destinationOffset++;
            sourceOffset++;
        }
        dcAverage = average;
    }

    private static boolean isPowerOfTwo(int value) {
        return value > 0 && (value & (value - 1)) == 0;
    }

    private void advanceStages(int count) {
        float[] source = stageSamples[0];
        int sourceOffset = stageWritePositions[0];
        stageWritePositions[0] += count;
        if (stageWritePositions[0] == fftSize) {
            stageWritePositions[0] = 0;
            stageReady[0] = true;
        }
        int availableSamples = count;
        int currentOffset = sourceOffset;
        int stage = 0;
        while (stage < decimationCount) {
            int nextStage = stage + 1;
            float[] destination = stageSamples[nextStage];
            int destinationOffset = stageWritePositions[nextStage];
            availableSamples = decimators[stage].decimate(
                    source, currentOffset, availableSamples, destination, destinationOffset);
            stageWritePositions[nextStage] += availableSamples;
            if (stageWritePositions[nextStage] == fftSize) {
                stageWritePositions[nextStage] = 0;
                stageReady[nextStage] = true;
            }
            stage = nextStage;
            source = destination;
            currentOffset = destinationOffset;
        }
    }

    public synchronized void addSamples(short[] samples, int offset, int count) {
        float[] firstStage = stageSamples[0];
        while (count > 0) {
            int destinationOffset = stageWritePositions[0];
            int copiedCount = Math.min(firstStage.length - destinationOffset, count);
            if (subtractDc) {
                removeDcAndCopy(samples, offset, firstStage, destinationOffset, copiedCount);
            } else {
                copySamples(samples, offset, firstStage, destinationOffset, copiedCount);
            }
            advanceStages(copiedCount);
            offset += copiedCount;
            count -= copiedCount;
        }
    }

    public void setSubtractDc(boolean subtractDc) {
        this.subtractDc = subtractDc;
    }

    public synchronized boolean isReady() {
        for (boolean ready : stageReady) {
            if (!ready) {
                return false;
            }
        }
        return true;
    }

    public synchronized void transformWindowedBuffers(
            float[] windowValues, float[][] fftBuffers) {
        for (int stage = 0; stage < decimationCount + 1; stage++) {
            float[] fftBuffer = fftBuffers[stage];
            if (stageReady[stage]) {
                float[] samples = stageSamples[stage];
                int writePosition = stageWritePositions[stage];
                int sourceIndex = writePosition;
                int destinationIndex = 0;
                while (sourceIndex < samples.length) {
                    fftBuffer[destinationIndex] =
                            samples[sourceIndex] * windowValues[destinationIndex];
                    sourceIndex++;
                    destinationIndex++;
                }
                int leadingIndex = 0;
                while (leadingIndex < writePosition) {
                    fftBuffer[destinationIndex] =
                            samples[leadingIndex] * windowValues[destinationIndex];
                    leadingIndex++;
                    destinationIndex++;
                }
                fft.realForward(fftBuffer);
            } else {
                Arrays.fill(fftBuffer, 0.0f);
            }
        }
    }
}
