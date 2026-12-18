package org.intoorbit.spectrum.dsp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.intoorbit.spectrum.window.CosineWindow;
import org.intoorbit.spectrum.window.FiveTermCosineWindow;
import org.intoorbit.spectrum.window.FourTermCosineWindow;
import org.intoorbit.spectrum.window.PowerCosineWindow;
import org.intoorbit.spectrum.window.RectangularWindow;
import org.intoorbit.spectrum.window.ThreeTermCosineWindow;
import org.intoorbit.spectrum.window.TriangularWindow;
import org.intoorbit.spectrum.window.WelchWindow;

public class SpectrumCalculatorTest {
    @Test
    public void spectrumBinsMatchTheRequestedTransformSize() {
        int transformSize = 256;
        float[] frequencies = SpectrumCalculator.createBinFrequencies(transformSize, 0);
        float[] bandwidths = SpectrumCalculator.createBinBandwidths(transformSize, 0);

        assertEquals(transformSize / 2 + 1, frequencies.length);
        assertEquals(0.0f, frequencies[0], 0.000001f);
        assertEquals(0.5f, frequencies[transformSize / 2], 0.000001f);
        assertEquals(1.0f / transformSize, bandwidths[0], 0.000001f);
    }

    @Test
    public void binFrequencyAndBandwidthRemainOrderedAcrossDecimationStages() {
        int transformSize = 256;
        int decimationCount = 3;
        float[] frequencies = SpectrumCalculator.createBinFrequencies(transformSize, decimationCount);
        float[] bandwidths = SpectrumCalculator.createBinBandwidths(transformSize, decimationCount);

        assertEquals(SpectrumCalculator.calculateSpectrumSize(transformSize, decimationCount), frequencies.length);
        assertEquals(frequencies.length, bandwidths.length);
        for (int index = 1; index < frequencies.length; index++) {
            assertTrue(frequencies[index] > frequencies[index - 1]);
            assertTrue(bandwidths[index] > 0.0f);
        }
    }

    @Test
    public void rectangularWindowKeepsEverySampleUnchanged() {
        float[] values = new float[32];
        RectangularWindow.INSTANCE.fill(values);

        for (float value : values) {
            assertEquals(1.0f, value, 0.0f);
        }
    }

    @Test
    public void everySupportedWindowProducesFiniteSamples() {
        org.intoorbit.spectrum.window.WindowFunction[] windows = {
                PowerCosineWindow.COSINE,
                CosineWindow.VON_HANN,
                CosineWindow.HAMMING,
                ThreeTermCosineWindow.BLACKMAN,
                FourTermCosineWindow.BLACKMAN_HARRIS,
                FiveTermCosineWindow.FLAT_TOP,
                RectangularWindow.INSTANCE,
                TriangularWindow.INSTANCE,
                WelchWindow.INSTANCE
        };

        for (org.intoorbit.spectrum.window.WindowFunction window : windows) {
            float[] coefficients = new float[512];
            window.fill(coefficients);
            for (float coefficient : coefficients) {
                assertTrue(Float.isFinite(coefficient));
            }
        }
    }

    @Test
    public void toneEnergyIsReportedAtItsInputBin() {
        int transformSize = 256;
        int expectedBin = 16;
        SpectrumCalculator calculator = new SpectrumCalculator(transformSize, 0);
        calculator.setWindowFunction(RectangularWindow.INSTANCE);
        short[] samples = new short[transformSize];
        for (int index = 0; index < samples.length; index++) {
            samples[index] = (short) (16000.0 * Math.sin(
                    2.0 * Math.PI * expectedBin * index / transformSize));
        }
        calculator.addSamples(samples, 0, samples.length);
        float[] spectrum = new float[calculator.getSpectrumSize()];

        calculator.calculateSpectrum(spectrum);

        int peakBin = 0;
        for (int index = 1; index < spectrum.length; index++) {
            if (spectrum[index] > spectrum[peakBin]) {
                peakBin = index;
            }
        }
        assertEquals(expectedBin, peakBin);
    }

    @Test
    public void decibelConversionClampsSilenceAndPreservesExpectedLevel() {
        float[] values = {0.0f, 1.0737418E9f};

        DecibelConverter.convertToDecibels(values);

        assertEquals(DecibelConverter.MIN_DECIBELS, values[0], 0.001f);
        assertEquals(0.0f, values[1], 0.001f);
    }

    @Test
    public void readinessWaitsForEveryDecimationStage() {
        int transformSize = 64;
        int decimationCount = 2;
        int requiredSamples = transformSize * (1 << decimationCount);
        SpectrumCalculator calculator = new SpectrumCalculator(transformSize, decimationCount);
        short[] samples = new short[requiredSamples];

        assertTrue(!calculator.isReady());
        calculator.addSamples(samples, 0, requiredSamples - 1);
        assertTrue(!calculator.isReady());
        calculator.addSamples(samples, 0, 1);
        assertTrue(calculator.isReady());
    }

    @Test
    public void smoothingFactorBoundariesMatchTheirDefinitions() {
        float[] current = {-20.0f, -60.0f};
        float[] smoothed = {-80.0f, -40.0f};

        SpectrumSmoothing.apply(smoothed, current, 0.0f);
        assertEquals(-20.0f, smoothed[0], 0.0f);
        assertEquals(-60.0f, smoothed[1], 0.0f);

        SpectrumSmoothing.apply(smoothed, new float[]{0.0f, 0.0f}, 0.95f);
        assertEquals(-19.0f, smoothed[0], 0.0001f);
        assertEquals(-57.0f, smoothed[1], 0.0001f);
    }

    @Test
    public void subtractDcRemovesAConstantInputAfterTheRunningAverageSettles() {
        int transformSize = 128;
        short[] constantSamples = new short[transformSize * 200];
        java.util.Arrays.fill(constantSamples, (short) 12000);
        SpectrumCalculator withoutDcRemoval = new SpectrumCalculator(transformSize, 0);
        SpectrumCalculator withDcRemoval = new SpectrumCalculator(transformSize, 0);
        withDcRemoval.setSubtractDc(true);
        withoutDcRemoval.addSamples(constantSamples, 0, constantSamples.length);
        withDcRemoval.addSamples(constantSamples, 0, constantSamples.length);
        float[] unfilteredSpectrum = new float[withoutDcRemoval.getSpectrumSize()];
        float[] filteredSpectrum = new float[withDcRemoval.getSpectrumSize()];

        withoutDcRemoval.calculateSpectrum(unfilteredSpectrum);
        withDcRemoval.calculateSpectrum(filteredSpectrum);

        assertTrue(unfilteredSpectrum[0] > filteredSpectrum[0] * 100.0f);
    }

    @Test
    public void halfBandDecimatorPassesLowFrequenciesAndRejectsNearNyquist() {
        float passbandRms = measureDecimatedRms(0.05f);
        float stopbandRms = measureDecimatedRms(0.4f);

        assertTrue(passbandRms > 0.5f);
        assertTrue(stopbandRms < passbandRms * 0.1f);
    }

    private float measureDecimatedRms(float normalizedFrequency) {
        int sampleCount = 8192;
        float[] input = new float[sampleCount];
        float[] output = new float[sampleCount / 2];
        for (int index = 0; index < sampleCount; index++) {
            input[index] = (float) Math.sin(2.0 * Math.PI * normalizedFrequency * index);
        }
        DecimatingInputFilter.HalfBandDecimator decimator =
                new DecimatingInputFilter.HalfBandDecimator();
        int outputCount = decimator.decimate(input, 0, input.length, output, 0);
        double squaredSum = 0.0;
        for (int index = 128; index < outputCount; index++) {
            squaredSum += output[index] * output[index];
        }
        return (float) Math.sqrt(squaredSum / (outputCount - 128));
    }
}
