package org.intoorbit.spectrum.dsp;

import java.lang.reflect.Array;
import org.intoorbit.spectrum.window.RectangularWindow;
import org.intoorbit.spectrum.window.WindowFunction;

public final class SpectrumCalculator {
    private final int fftSize;
    private final int decimationCount;
    private final int spectrumSize;
    private final DecimatingInputFilter inputFilter;
    private final float[][] fftBuffers;
    private WindowFunction windowFunction = RectangularWindow.INSTANCE;
    private float[] windowValues;

    public SpectrumCalculator(int fftSize, int decimationCount) {
        if (fftSize <= 0) {
            throw new IllegalArgumentException("must be positive");
        }
        if (decimationCount < 0) {
            throw new IllegalArgumentException("must be non-negative");
        }
        this.fftSize = fftSize;
        this.decimationCount = decimationCount;
        spectrumSize = calculateSpectrumSize(fftSize, decimationCount);
        inputFilter = new DecimatingInputFilter(fftSize, decimationCount);
        fftBuffers = (float[][]) Array.newInstance(float.class, decimationCount + 1, fftSize);
        windowValues = new float[fftSize];
        windowFunction.fill(windowValues);
    }

    public static float[] createBinBandwidths(int fftSize, int decimationCount) {
        int upperHalf = fftSize / 2;
        int quarter = fftSize / 4;
        int eighth = fftSize / 8;
        int spectrumSize = calculateSpectrumSize(fftSize, decimationCount);
        float[] bandwidths = new float[spectrumSize];
        float bandwidth = 1.0f / fftSize;
        int destinationIndex = spectrumSize - 1;
        int band = 0;
        while (band < decimationCount + 1) {
            int lowerBound = band == decimationCount ? -1 : eighth;
            while (upperHalf > lowerBound) {
                bandwidths[destinationIndex] = bandwidth;
                upperHalf--;
                destinationIndex--;
            }
            bandwidth /= 2.0f;
            band++;
            upperHalf = quarter;
        }
        return bandwidths;
    }

    public static float[] createBinFrequencies(int fftSize, int decimationCount) {
        int upperHalf = fftSize / 2;
        int quarter = fftSize / 4;
        int eighth = fftSize / 8;
        int spectrumSize = calculateSpectrumSize(fftSize, decimationCount);
        float[] frequencies = new float[spectrumSize];
        float binWidth = 1.0f / fftSize;
        int destinationIndex = spectrumSize - 1;
        float frequency = 0.5f;
        int band = 0;
        while (band < decimationCount + 1) {
            int lowerBound = band == decimationCount ? -1 : eighth;
            while (upperHalf > lowerBound) {
                frequencies[destinationIndex] = frequency;
                frequency -= binWidth;
                upperHalf--;
                destinationIndex--;
            }
            binWidth /= 2.0f;
            band++;
            upperHalf = quarter;
        }
        return frequencies;
    }

    public static int calculateSpectrumSize(int fftSize, int decimationCount) {
        return (fftSize / 2) + (decimationCount * (fftSize / 8)) + 1;
    }

    public void addSamples(short[] samples, int offset, int count) {
        inputFilter.addSamples(samples, offset, count);
    }

    public int getSpectrumSize() {
        return spectrumSize;
    }

    public void setSubtractDc(boolean subtractDc) {
        inputFilter.setSubtractDc(subtractDc);
    }

    public boolean isReady() {
        return inputFilter.isReady();
    }

    public void setWindowFunction(WindowFunction windowFunction) {
        if (windowFunction == null) {
            throw new IllegalArgumentException("must not be null");
        }
        this.windowFunction = windowFunction;
        windowValues = new float[fftSize];
        windowFunction.fill(windowValues);
    }

    public void calculateSpectrum(float[] spectrum) {
        synchronized (fftBuffers) {
            inputFilter.transformWindowedBuffers(windowValues, fftBuffers);
            float normalization = 4.0f / (fftSize * fftSize);
            int halfSize = fftSize / 2;
            int quarter = fftSize / 4;
            int eighth = fftSize / 8;
            int sourceIndex = halfSize - 1;
            int destinationIndex = spectrum.length - 1;
            float dcImaginary = fftBuffers[0][1];
            spectrum[destinationIndex] = (dcImaginary * dcImaginary) * normalization;
            destinationIndex--;
            int band = 0;
            while (true) {
                if (band < decimationCount + 1) {
                    float[] buffer = fftBuffers[band];
                    int lowerBound = band == decimationCount ? 0 : eighth;
                    while (sourceIndex > lowerBound) {
                        int complexIndex = sourceIndex * 2;
                        float real = buffer[complexIndex];
                        float imaginary = buffer[complexIndex + 1];
                        spectrum[destinationIndex] =
                                ((real * real) + (imaginary * imaginary)) * normalization;
                        destinationIndex--;
                        sourceIndex--;
                    }
                    band++;
                    sourceIndex = quarter;
                } else {
                    float dcReal = fftBuffers[decimationCount][0];
                    spectrum[destinationIndex] = (dcReal * dcReal) * normalization;
                    break;
                }
            }
        }
    }
}
