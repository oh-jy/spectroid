package org.intoorbit.spectrum.util;

import android.media.AudioManager;
import android.media.AudioRecord;
import android.os.Build;
import android.util.Log;
import java.util.ArrayList;
import java.util.List;

public final class AudioCapabilities {
    private static final int[] SAMPLE_RATES = {96000, 48000, 44100, 22050, 16000, 11025, 8000};

    private AudioCapabilities() {
    }

    public static int[] getAvailableAudioSources(int channelConfig, int audioFormat) {
        ArrayList<Integer> audioSources = new ArrayList<>();
        int[] candidates = {0, 1, 2, 3, 4, 5, 6, 7};
        for (int audioSource : candidates) {
            if (isAudioSourceSupported(audioSource, channelConfig, audioFormat)) {
                audioSources.add(audioSource);
            }
        }
        int sdkVersion = Build.VERSION.SDK_INT;
        if (sdkVersion >= 19 && isAudioSourceSupported(8, channelConfig, audioFormat)) {
            audioSources.add(8);
        }
        if (sdkVersion >= 24 && isAudioSourceSupported(9, channelConfig, audioFormat)) {
            audioSources.add(9);
        }
        return toIntArray(audioSources);
    }

    public static int[] getSupportedSampleRates(int audioSource, int channelConfig, int audioFormat) {
        ArrayList<Integer> sampleRates = new ArrayList<>();
        for (int sampleRate : SAMPLE_RATES) {
            if (isSampleRateSupported(audioSource, sampleRate, channelConfig, audioFormat)) {
                sampleRates.add(sampleRate);
            }
        }
        return toIntArray(sampleRates);
    }

    public static int getNativeSampleRate(
            AudioManager audioManager, int audioSource, int channelConfig, int audioFormat) {
        if (Build.VERSION.SDK_INT >= 17 && audioManager != null) {
            try {
                int outputSampleRate = Integer.parseInt(
                        audioManager.getProperty("android.media.property.OUTPUT_SAMPLE_RATE"));
                if (isSampleRateSupported(audioSource, outputSampleRate, channelConfig, audioFormat)) {
                    return outputSampleRate;
                }
            } catch (NumberFormatException unused) {
            }
        }
        for (int sampleRate : SAMPLE_RATES) {
            if (isSampleRateSupported(audioSource, sampleRate, channelConfig, audioFormat)) {
                return sampleRate;
            }
        }
        return 44100;
    }

    public static boolean isAudioSourceSupported(int audioSource, int channelConfig, int audioFormat) {
        for (int sampleRate : SAMPLE_RATES) {
            if (isSampleRateSupported(audioSource, sampleRate, channelConfig, audioFormat)) {
                return true;
            }
        }
        return false;
    }

    public static boolean isSampleRateSupported(
            int audioSource, int sampleRate, int channelConfig, int audioFormat) {
        boolean supported = false;
        try {
            int minBufferSize = AudioRecord.getMinBufferSize(sampleRate, channelConfig, audioFormat);
            if (minBufferSize > 0) {
                AudioRecord audioRecord = new AudioRecord(
                        audioSource, sampleRate, channelConfig, audioFormat, minBufferSize);
                supported = audioRecord.getState() != 0;
                try {
                    audioRecord.release();
                } catch (IllegalArgumentException unused) {
                }
            }
        } catch (IllegalArgumentException unused2) {
        }
        Log.d("AudioUtility", String.format(
                "isSampleRateSupported: audioSource:%d sampleRate:%d channelConfig:%#x encoding:%#x -> %b",
                audioSource, sampleRate, channelConfig, audioFormat, supported));
        return supported;
    }

    private static int[] toIntArray(List<Integer> values) {
        int[] result = new int[values.size()];
        for (int index = 0; index < values.size(); index++) {
            result[index] = values.get(index);
        }
        return result;
    }
}
