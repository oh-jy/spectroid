package org.intoorbit.spectrum.diagnostic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

public final class DiagnosticAnalysis {
    public enum ResultLevel {
        INSUFFICIENT_DATA,
        QUIET_STABLE,
        STABLE_NARROWBAND,
        BROADBAND_OR_STRUCTURAL,
        STABLE_NARROWBAND_WITH_HARMONICS,
        UNSTABLE_SIGNAL,
        PERIODIC_EVENT
    }

    public static final class FrameSummary {
        public final long timestampMillis;
        public final float peakFrequencyHz;
        public final float peakDecibel;
        public final float topDecibel;
        public final float lowBandShare;
        public final float midBandShare;
        public final float highBandShare;
        public final float broadBandShare;
        public final int harmonicCount;

        public FrameSummary(
                long timestampMillis,
                float peakFrequencyHz,
                float peakDecibel,
                float topDecibel,
                float lowBandShare,
                float midBandShare,
                float highBandShare,
                float broadBandShare,
                int harmonicCount) {
            this.timestampMillis = timestampMillis;
            this.peakFrequencyHz = peakFrequencyHz;
            this.peakDecibel = peakDecibel;
            this.topDecibel = topDecibel;
            this.lowBandShare = lowBandShare;
            this.midBandShare = midBandShare;
            this.highBandShare = highBandShare;
            this.broadBandShare = broadBandShare;
            this.harmonicCount = harmonicCount;
        }
    }

    public static final class Summary {
        public final ResultLevel level;
        public final List<String> facts;
        public final List<String> evidence;
        public final List<String> missing;
        public final List<String> nextActions;

        public Summary(
                ResultLevel level,
                List<String> facts,
                List<String> evidence,
                List<String> missing,
                List<String> nextActions) {
            this.level = level;
            this.facts = facts;
            this.evidence = evidence;
            this.missing = missing;
            this.nextActions = nextActions;
        }
    }

    private static final float MIN_VALID_DECIBEL = -90.0f;
    private static final float QUIET_DECIBEL = -75.0f;
    private static final float FLOOR_DECIBEL = -100.0f;
    private static final float LOW_BAND_HZ = 200.0f;
    private static final float MID_BAND_HZ = 2000.0f;
    private static final float PROMINENCE_DECIBEL = 6.0f;
    private static final float BROADBAND_SHARE = 0.38f;
    private static final float DRIFT_HZ = 25.0f;
    private static final float HARMONIC_TOLERANCE = 0.08f;
    private static final int MIN_FRAME_COUNT = 12;
    private static final int MAX_FRAMES = 3000;

    private final List<FrameSummary> frames = new ArrayList<>();
    private final Object frameLock = new Object();
    private float[] lastFrequencies = new float[0];
    private float[] lastSpectrum = new float[0];
    private final double[] powerBins = new double[3];
    private int invalidFrameCount;

    public void addFrame(float[] frequencies, float[] spectrum) {
        addFrame(frequencies, spectrum, System.currentTimeMillis());
    }

    public void addFrame(float[] frequencies, float[] spectrum, long timestampMillis) {
        if (frames.size() >= MAX_FRAMES || frequencies == null || spectrum == null
                || frequencies.length < 2 || frequencies.length != spectrum.length) {
            invalidFrameCount++;
            return;
        }
        synchronized (frameLock) {
            lastFrequencies = Arrays.copyOf(frequencies, frequencies.length);
            lastSpectrum = Arrays.copyOf(spectrum, spectrum.length);
        }
        int peakBin = -1;
        float peakValue = Float.NEGATIVE_INFINITY;
        float topValue = Float.NEGATIVE_INFINITY;
        Arrays.fill(powerBins, 0.0);
        double totalPower = 0.0;
        for (int index = 1; index < spectrum.length; index++) {
            float value = spectrum[index];
            if (!Float.isFinite(value)) {
                invalidFrameCount++;
                return;
            }
            topValue = Math.max(topValue, value);
            if (value > peakValue) {
                peakValue = value;
                peakBin = index;
            }
            double power = Math.pow(10.0, (double) value / 10.0);
            powerBins[bandIndex(frequencies[index])] += power;
            totalPower += power;
        }
        if (peakBin < 0 || !Float.isFinite(topValue) || topValue < MIN_VALID_DECIBEL) {
            invalidFrameCount++;
            return;
        }
        double lowPowerSnapshot = powerBins[0];
        double midPowerSnapshot = powerBins[1];
        double highPowerSnapshot = powerBins[2];
        float peakFrequency = frequencies[peakBin];
        float broadBandShare = topValue < MIN_VALID_DECIBEL || totalPower <= 0.0
                ? 1.0f
                : (float) (1.0 - (Math.pow(10.0, (double) topValue / 10.0) / totalPower));
        int harmonicCount = countHarmonics(frequencies, spectrum, peakFrequency);
        synchronized (frameLock) {
            frames.add(new FrameSummary(
                    timestampMillis,
                    peakFrequency,
                    peakValue,
                    topValue,
                    (float) share(lowPowerSnapshot, totalPower),
                    (float) share(midPowerSnapshot, totalPower),
                    (float) share(highPowerSnapshot, totalPower),
                    Math.max(0.0f, Math.min(1.0f, broadBandShare)),
                    harmonicCount));
        }
    }

    public float[] frequenciesSnapshot() {
        synchronized (frameLock) {
            return Arrays.copyOf(lastFrequencies, lastFrequencies.length);
        }
    }

    public float[] spectrumSnapshot() {
        synchronized (frameLock) {
            return Arrays.copyOf(lastSpectrum, lastSpectrum.length);
        }
    }

    public int getFrameCount() {
        return frames.size();
    }

    public int getInvalidFrameCount() {
        return invalidFrameCount;
    }

    public Summary buildSummary() {
        List<FrameSummary> framesSnapshot;
        int invalidCount;
        synchronized (frameLock) {
            framesSnapshot = new ArrayList<>(frames);
            invalidCount = invalidFrameCount;
        }
        List<String> facts = new ArrayList<>();
        List<String> evidence = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        List<String> nextActions = new ArrayList<>();
        if (framesSnapshot.size() < MIN_FRAME_COUNT) {
            facts.add("frames=" + framesSnapshot.size() + ", invalid=" + invalidCount);
            missing.add("not_enough_valid_frames");
            nextActions.add("keep_app_in_foreground");
            nextActions.add("check_microphone_and_source");
            return new Summary(ResultLevel.INSUFFICIENT_DATA, facts, evidence, missing, nextActions);
        }
        float[] peakFrequencies = new float[framesSnapshot.size()];
        float[] peakValues = new float[framesSnapshot.size()];
        double[] bandShares = new double[3];
        double broadbandTotal = 0.0;
        int framesWithHarmonics = 0;
        for (int index = 0; index < framesSnapshot.size(); index++) {
            FrameSummary frame = framesSnapshot.get(index);
            peakFrequencies[index] = frame.peakFrequencyHz;
            peakValues[index] = frame.peakDecibel;
            bandShares[0] += frame.lowBandShare;
            bandShares[1] += frame.midBandShare;
            bandShares[2] += frame.highBandShare;
            broadbandTotal += frame.broadBandShare;
            if (frame.harmonicCount >= 2) {
                framesWithHarmonics++;
            }
        }
        Arrays.sort(peakFrequencies);
        float medianFrequency = median(peakFrequencies);
        float frequencyDrift = peakFrequencies[peakFrequencies.length - 1] - peakFrequencies[0];
        float meanPeak = mean(peakValues);
        float peakVariation = maxDeviation(peakValues, meanPeak);
        float broadBandShare = (float) (broadbandTotal / framesSnapshot.size());
        float lowShare = (float) (bandShares[0] / framesSnapshot.size());
        float peakOccupancy = occupancyNearFrequency(peakFrequencies, medianFrequency, DRIFT_HZ);
        boolean stablePeak = peakOccupancy >= 0.7f && medianFrequency > 0.0f;
        float p10Frequency = percentile(peakFrequencies, 0.10f);
        float p90Frequency = percentile(peakFrequencies, 0.90f);
        float robustDrift = p90Frequency - p10Frequency;
        int strongFrames = countValuesAbove(peakValues, QUIET_DECIBEL);
        float quietFrameShare = (float) strongFrames / framesSnapshot.size();
        int impulseFrames = countImpulseFrames(framesSnapshot);
        float impulseShare = (float) impulseFrames / framesSnapshot.size();
        float estimatedPeriodSeconds = estimateDominantPeriod(framesSnapshot);
        ResultLevel level;
        if (quietFrameShare < 0.5f && peakVariation < 6.0f) {
            level = ResultLevel.QUIET_STABLE;
        } else if (impulseShare >= 0.12f && estimatedPeriodSeconds > 0.0f) {
            level = ResultLevel.PERIODIC_EVENT;
        } else if (stablePeak && framesWithHarmonics * 2 >= framesSnapshot.size()) {
            level = ResultLevel.STABLE_NARROWBAND_WITH_HARMONICS;
        } else if (stablePeak) {
            level = ResultLevel.STABLE_NARROWBAND;
        } else if (broadBandShare >= BROADBAND_SHARE && lowShare >= 0.45f
                && peakVariation < 18.0f) {
            level = ResultLevel.BROADBAND_OR_STRUCTURAL;
        } else {
            level = ResultLevel.UNSTABLE_SIGNAL;
        }
        facts.add(String.format(Locale.US, "frames=%d, invalid=%d", framesSnapshot.size(), invalidCount));
        facts.add(String.format(Locale.US, "peak_hz=%.2f, peak_dbfs=%.2f", medianFrequency, meanPeak));
        evidence.add(String.format(Locale.US, "peak_drift_hz=%.2f", frequencyDrift));
        evidence.add(String.format(Locale.US, "peak_occupancy=%.2f", peakOccupancy));
        evidence.add(String.format(Locale.US, "robust_drift_hz=%.2f", robustDrift));
        evidence.add(String.format(Locale.US, "peak_variation_db=%.2f", peakVariation));
        evidence.add(String.format(Locale.US, "broadband_share=%.2f", broadBandShare));
        evidence.add(String.format(Locale.US, "low_band_share=%.2f", lowShare));
        evidence.add(String.format(Locale.US, "frames_with_signal=%d/%d", strongFrames, framesSnapshot.size()));
        evidence.add(String.format(Locale.US, "impulse_frames=%d/%d", impulseFrames, framesSnapshot.size()));
        if (estimatedPeriodSeconds > 0.0f) {
            evidence.add(String.format(Locale.US, "period_seconds=%.2f", estimatedPeriodSeconds));
        }
        evidence.add(String.format(
                Locale.US,
                "harmonics=%d/%d",
                framesWithHarmonics,
                framesSnapshot.size()));
        if (level == ResultLevel.STABLE_NARROWBAND_WITH_HARMONICS) {
            nextActions.add("compare_switch_state");
        }
        if (level == ResultLevel.BROADBAND_OR_STRUCTURAL) {
            nextActions.add("compare_window_state");
            nextActions.add("compare_positions");
        }
        if (level == ResultLevel.PERIODIC_EVENT) {
            nextActions.add("capture_longer");
            nextActions.add("record_event_time");
        }
        if (level == ResultLevel.QUIET_STABLE) {
            nextActions.add("compare_when_audible");
        }
        if (level == ResultLevel.UNSTABLE_SIGNAL) {
            nextActions.add("extend_capture");
            nextActions.add("keep_conditions_steady");
        }
        nextActions.add("repeat_same_settings");
        addCandidates(contextlessCandidates(level, medianFrequency, lowShare, broadBandShare,
                peakVariation, stablePeak, framesWithHarmonics, framesSnapshot.size()), evidence);
        if (level == ResultLevel.UNSTABLE_SIGNAL || level == ResultLevel.PERIODIC_EVENT) {
            missing.add("stable_peak_or_broadband_pattern");
        }
        return new Summary(level, facts, evidence, missing, nextActions);
    }

    private static void addCandidates(List<String> candidates, List<String> evidence) {
        for (String candidate : candidates) {
            evidence.add("candidate:" + candidate);
        }
    }

    private static List<String> contextlessCandidates(
            ResultLevel level, float peakHz, float lowShare, float broadbandShare,
            float peakVariation, boolean stablePeak, int harmonicFrames, int frameCount) {
        List<String> candidates = new ArrayList<>();
        if (level == ResultLevel.QUIET_STABLE) {
            candidates.add("quiet_background");
            return candidates;
        }
        if (level == ResultLevel.PERIODIC_EVENT) {
            candidates.add("periodic_interrupt");
            return candidates;
        }
        if (level == ResultLevel.UNSTABLE_SIGNAL) {
            candidates.add("unstable_or_short_event");
            return candidates;
        }
        if (level == ResultLevel.BROADBAND_OR_STRUCTURAL) {
            if (peakHz < 100.0f) {
                candidates.add("water_pipe_vibration");
            } else if (peakHz < 500.0f) {
                candidates.add("air_duct");
            } else {
                candidates.add("structure_borne");
            }
            return candidates;
        }
        if (!stablePeak) {
            return candidates;
        }
        boolean nearFifty = isNear(peakHz, 50.0f) || isNear(peakHz, 100.0f);
        boolean nearAc = matchesAny(peakHz, 44.0f, 47.0f, 59.0f, 67.0f, 73.0f, 94.0f,
                97.0f, 132.0f, 144.0f, 188.0f);
        boolean nearElectrical = isNear(peakHz, 60.0f) || isNear(peakHz, 120.0f);
        boolean nearTransformer = isNear(peakHz, 100.0f) || isNear(peakHz, 199.0f)
                || isNear(peakHz, 299.0f);
        if (harmonicFrames * 2 >= frameCount) {
            candidates.add("motor_pump_fan");
        }
        if (nearFifty) {
            candidates.add("aquarium_pump_or_fan");
        }
        if (nearAc) {
            candidates.add("air_conditioner_outdoor");
        }
        if (nearElectrical) {
            candidates.add("computer_or_us_mains_device");
        }
        if (nearTransformer) {
            candidates.add("transformer_room");
        }
        if (peakHz >= 1000.0f && peakVariation < 6.0f) {
            candidates.add("electromagnetic_noise");
        }
        if (peakHz >= 150.0f && peakHz <= 500.0f && broadbandShare < 0.55f) {
            candidates.add("pipe_air_intake");
        }
        if (lowShare >= 0.45f && peakHz < 100.0f) {
            candidates.add("gas_boiler_or_low_frequency_appliance");
        }
        return candidates;
    }

    private static boolean isNear(float value, float target) {
        return Math.abs(value - target) <= Math.max(DRIFT_HZ, target * HARMONIC_TOLERANCE);
    }

    private static boolean matchesAny(float value, float... targets) {
        for (float target : targets) {
            if (isNear(value, target)) {
                return true;
            }
        }
        return false;
    }

    private static float occupancyNearFrequency(float[] values, float center, float tolerance) {
        int count = 0;
        for (float value : values) {
            if (Math.abs(value - center) <= tolerance) {
                count++;
            }
        }
        return values.length == 0 ? 0.0f : (float) count / values.length;
    }

    private static float percentile(float[] sortedValues, float fraction) {
        if (sortedValues.length == 0) {
            return 0.0f;
        }
        int index = Math.min(sortedValues.length - 1,
                Math.max(0, (int) Math.floor((sortedValues.length - 1) * fraction)));
        return sortedValues[index];
    }

    private static int countValuesAbove(float[] values, float threshold) {
        int count = 0;
        for (float value : values) {
            if (value >= threshold) {
                count++;
            }
        }
        return count;
    }

    private static int countImpulseFrames(List<FrameSummary> frames) {
        int count = 0;
        float[] levels = new float[frames.size()];
        for (int index = 0; index < frames.size(); index++) {
            levels[index] = frames.get(index).peakDecibel;
        }
        float average = mean(levels);
        for (float value : levels) {
            if (value >= average + 6.0f && value >= QUIET_DECIBEL) {
                count++;
            }
        }
        return count;
    }

    private static float estimateDominantPeriod(List<FrameSummary> frames) {
        if (frames.size() < 12) {
            return 0.0f;
        }
        long first = frames.get(0).timestampMillis;
        long last = frames.get(frames.size() - 1).timestampMillis;
        float durationSeconds = (last - first) / 1000.0f;
        if (durationSeconds <= 0.0f) {
            return 0.0f;
        }
        int intervalCount = Math.max(3, Math.min(12, (int) Math.ceil(durationSeconds / 5.0f)));
        float intervalSeconds = durationSeconds / intervalCount;
        float[] energy = new float[intervalCount];
        int[] counts = new int[intervalCount];
        for (FrameSummary frame : frames) {
            int bucket = Math.min(intervalCount - 1,
                    (int) ((frame.timestampMillis - first) / 1000.0f / intervalSeconds));
            energy[bucket] += frame.peakDecibel;
            counts[bucket]++;
        }
        float average = 0.0f;
        int validBuckets = 0;
        for (int index = 0; index < intervalCount; index++) {
            if (counts[index] > 0) {
                energy[index] /= counts[index];
                average += energy[index];
                validBuckets++;
            }
        }
        if (validBuckets < 3) {
            return 0.0f;
        }
        average /= validBuckets;
        int peaks = 0;
        boolean above = false;
        for (float value : energy) {
            boolean currentlyAbove = value >= average + 3.0f;
            if (currentlyAbove && !above) {
                peaks++;
            }
            above = currentlyAbove;
        }
        return peaks >= 2 ? intervalSeconds * 2.0f : 0.0f;
    }

    public String toJson() {
        List<FrameSummary> framesSnapshot;
        int invalidCount;
        synchronized (frameLock) {
            framesSnapshot = new ArrayList<>(frames);
            invalidCount = invalidFrameCount;
        }
        StringBuilder result = new StringBuilder();
        result.append("{\"version\":1,\"frames\":[");
        for (int index = 0; index < framesSnapshot.size(); index++) {
            FrameSummary frame = framesSnapshot.get(index);
            if (index > 0) {
                result.append(',');
            }
            result.append(String.format(
                    Locale.US,
                    "{\"t\":%d,\"peak_hz\":%.4f,\"peak_dbfs\":%.2f,\"low\":%.4f,\"mid\":%.4f,\"high\":%.4f,\"broadband\":%.4f}",
                    frame.timestampMillis,
                    frame.peakFrequencyHz,
                    frame.peakDecibel,
                    frame.lowBandShare,
                    frame.midBandShare,
                    frame.highBandShare,
                    frame.broadBandShare));
        }
        result.append("],\"invalid_frames\":").append(invalidCount).append('}');
        return result.toString();
    }

    private static int bandIndex(float frequencyHz) {
        if (frequencyHz < LOW_BAND_HZ) {
            return 0;
        }
        return frequencyHz < MID_BAND_HZ ? 1 : 2;
    }

    private static float localAverage(float[] spectrum, int peakBin) {
        int start = Math.max(1, peakBin - 3);
        int end = Math.min(spectrum.length, peakBin + 4);
        double sum = 0.0;
        int count = 0;
        for (int index = start; index < end; index++) {
            if (index == peakBin) {
                continue;
            }
            sum += spectrum[index];
            count++;
        }
        return count == 0 ? FLOOR_DECIBEL : (float) (sum / count);
    }

    private static double share(double value, double total) {
        return total <= 0.0 ? 0.0 : value / total;
    }

    private static float median(float[] values) {
        int middle = values.length / 2;
        return values.length % 2 == 0
                ? (values[middle - 1] + values[middle]) / 2.0f
                : values[middle];
    }

    private static float mean(float[] values) {
        double sum = 0.0;
        for (float value : values) {
            sum += value;
        }
        return (float) (sum / values.length);
    }

    private static float maxDeviation(float[] values, float center) {
        float maximum = 0.0f;
        for (float value : values) {
            maximum = Math.max(maximum, Math.abs(value - center));
        }
        return maximum;
    }

    private static int countHarmonics(float[] frequencies, float[] spectrum, float fundamental) {
        if (fundamental <= 0.0f) {
            return 0;
        }
        int count = 0;
        for (int multiple = 2; multiple <= 5; multiple++) {
            float expected = fundamental * multiple;
            int bin = -1;
            float bestDistance = Float.MAX_VALUE;
            for (int index = 1; index < frequencies.length; index++) {
                float distance = Math.abs(frequencies[index] - expected);
                if (distance < bestDistance) {
                    bestDistance = distance;
                    bin = index;
                }
            }
            if (bin < 0
                    || bestDistance > Math.max(DRIFT_HZ, expected * HARMONIC_TOLERANCE)) {
                continue;
            }
            if (spectrum[bin] > localAverage(spectrum, bin) + PROMINENCE_DECIBEL
                    && spectrum[bin] > MIN_VALID_DECIBEL) {
                count++;
            }
        }
        return count;
    }
}
