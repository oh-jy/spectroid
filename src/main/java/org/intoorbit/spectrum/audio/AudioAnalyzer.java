package org.intoorbit.spectrum.audio;

import android.content.Context;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.os.SystemClock;
import android.util.Log;
import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.Semaphore;
import org.intoorbit.spectrum.dsp.DecibelConverter;
import org.intoorbit.spectrum.dsp.SpectrumCalculator;
import org.intoorbit.spectrum.dsp.SpectrumSmoothing;
import org.intoorbit.spectrum.signal.LinearSweepSignal;
import org.intoorbit.spectrum.signal.LogarithmicSweepSignal;
import org.intoorbit.spectrum.signal.SineSignal;
import org.intoorbit.spectrum.signal.TestSignalSource;
import org.intoorbit.spectrum.signal.WhiteNoiseSignal;
import org.intoorbit.spectrum.util.AudioCapabilities;
import org.intoorbit.spectrum.window.CosineWindow;
import org.intoorbit.spectrum.window.FiveTermCosineWindow;
import org.intoorbit.spectrum.window.FourTermCosineWindow;
import org.intoorbit.spectrum.window.PowerCosineWindow;
import org.intoorbit.spectrum.window.RectangularWindow;
import org.intoorbit.spectrum.window.ThreeTermCosineWindow;
import org.intoorbit.spectrum.window.TriangularWindow;
import org.intoorbit.spectrum.window.WelchWindow;
import org.intoorbit.spectrum.window.WindowFunction;

public abstract class AudioAnalyzer {
    private static final HashMap<String, TestSignalSource> TEST_SIGNALS = new HashMap<>();
    private static final HashMap<String, WindowFunction> WINDOW_FUNCTIONS = new HashMap<>();

    private int sampleRate;
    private volatile TestSignalSource testSignal;
    private boolean subtractDc;
    private int fftSize;
    private int decimationCount;
    private volatile long transformIntervalMillis;
    private volatile float smoothingFactor;
    private SpectrumCalculator spectrumCalculator;
    private AudioRecord audioRecord;
    private AudioCaptureThread audioCaptureThread;
    private TransformThread transformThread;
    private final AudioManager audioManager;
    private int requestedAudioSource = 0;
    private int actualAudioSource = 0;
    private int requestedSampleRate = 0;
    private WindowFunction windowFunction = RectangularWindow.INSTANCE;
    private volatile long capturedSampleCount;
    private volatile long emptyReadCount;
    private volatile long audioReadErrorCount;
    private volatile long completedTransformCount;
    private volatile float averageTransformIntervalMillis;
    private volatile RawAudioSink rawAudioSink;

    public interface RawAudioSink {
        void onSamples(short[] samples, int offset, int count);
    }

    private final class AudioCaptureThread extends Thread {
        private volatile boolean stopped;

        private AudioCaptureThread() {
        }

        public void stopThread() {
            stopped = true;
            interrupt();
            try {
                join();
            } catch (InterruptedException unused) {
            }
        }

        public void run() {
            int readSize = sampleRate / 100;
            short[] samples = new short[readSize];
            while (!stopped) {
                AudioRecord currentAudioRecord = audioRecord;
                if (currentAudioRecord == null) {
                    break;
                }
                int readCount = currentAudioRecord.read(
                        samples, 0, readSize, AudioRecord.READ_NON_BLOCKING);
                if (readCount < 0) {
                    audioReadErrorCount++;
                    break;
                }
                if (readCount > 0) {
                    capturedSampleCount += readCount;
                    RawAudioSink sink = rawAudioSink;
                    if (sink != null) {
                        sink.onSamples(samples, 0, readCount);
                    }
                    TestSignalSource currentTestSignal = testSignal;
                    if (currentTestSignal != null) {
                        currentTestSignal.generateSamples(samples, 0, readCount);
                    }
                    spectrumCalculator.addSamples(samples, 0, readCount);
                    transformThread.requestTransform();
                } else {
                    emptyReadCount++;
                }
                try {
                    Thread.sleep(readCount == 0 ? 5L : 0L);
                } catch (InterruptedException unused) {
                }
            }
        }
    }

    private final class TransformThread extends Thread {
        private volatile boolean stopped;
        private final Semaphore inputAvailable = new Semaphore(0);
        private float processingTimeMillis;

        private TransformThread() {
        }

        public void requestTransform() {
            inputAvailable.drainPermits();
            inputAvailable.release();
        }

        public void stopThread() {
            stopped = true;
            interrupt();
            try {
                join();
            } catch (InterruptedException unused) {
            }
        }

        public void run() {
            float[] result = null;
            float[] smoothed = null;
            long nextTransformTime = 0;
            long previousTransformTime = -1;
            while (!stopped) {
                try {
                    long waitMillis = (transformIntervalMillis + nextTransformTime)
                            - SystemClock.elapsedRealtime();
                    if (waitMillis > 0) {
                        Thread.sleep(Math.min(waitMillis, 20L));
                        continue;
                    }
                    if (!inputAvailable.tryAcquire(20L, java.util.concurrent.TimeUnit.MILLISECONDS)) {
                        continue;
                    }
                    if (!spectrumCalculator.isReady()) {
                        continue;
                    }
                    nextTransformTime = SystemClock.elapsedRealtime();
                    if (previousTransformTime >= 0) {
                        float interval = nextTransformTime - previousTransformTime;
                        averageTransformIntervalMillis =
                                (averageTransformIntervalMillis * 0.7f) + (interval * 0.3f);
                    }
                    previousTransformTime = nextTransformTime;
                    if (result == null || result.length != spectrumCalculator.getSpectrumSize()) {
                        result = new float[spectrumCalculator.getSpectrumSize()];
                        Arrays.fill(result, DecibelConverter.MIN_DECIBELS);
                    }
                    long transformStart = SystemClock.currentThreadTimeMillis();
                    spectrumCalculator.calculateSpectrum(result);
                    processingTimeMillis = (processingTimeMillis * 0.7f)
                            + ((SystemClock.currentThreadTimeMillis() - transformStart) * 0.3f);
                    DecibelConverter.convertToDecibels(result);
                    float currentSmoothingFactor = smoothingFactor;
                    if (currentSmoothingFactor != 0.0f) {
                        if (smoothed == null || smoothed.length != spectrumCalculator.getSpectrumSize()) {
                            smoothed = new float[spectrumCalculator.getSpectrumSize()];
                            System.arraycopy(result, 0, smoothed, 0, result.length);
                        } else {
                            SpectrumSmoothing.apply(smoothed, result, currentSmoothingFactor);
                            System.arraycopy(smoothed, 0, result, 0, smoothed.length);
                        }
                    }
                    result = processSpectrum(result);
                    completedTransformCount++;
                } catch (InterruptedException unused) {
                }
            }
        }
    }

    static {
        TEST_SIGNALS.put("whiteNoise", WhiteNoiseSignal.INSTANCE);
        TEST_SIGNALS.put("tone-1k", new SineSignal(1000, 1.0f));
        TEST_SIGNALS.put("logToneSweep-20", new LogarithmicSweepSignal(20.0f, 1.0f));
        TEST_SIGNALS.put("linearToneSweep-20", new LinearSweepSignal(20.0f, 1.0f));

        WINDOW_FUNCTIONS.put("cosine", PowerCosineWindow.COSINE);
        WINDOW_FUNCTIONS.put("vonHann", CosineWindow.VON_HANN);
        WINDOW_FUNCTIONS.put("hamming", CosineWindow.HAMMING);
        WINDOW_FUNCTIONS.put("blackman", ThreeTermCosineWindow.BLACKMAN);
        WINDOW_FUNCTIONS.put("blackmanHarris", FourTermCosineWindow.BLACKMAN_HARRIS);
        WINDOW_FUNCTIONS.put("flatTop", FiveTermCosineWindow.FLAT_TOP);
        WINDOW_FUNCTIONS.put("rectangular", RectangularWindow.INSTANCE);
        WINDOW_FUNCTIONS.put("triangular", TriangularWindow.INSTANCE);
        WINDOW_FUNCTIONS.put("welch", WelchWindow.INSTANCE);
    }

    protected AudioAnalyzer(Context context) {
        audioManager = (AudioManager) context.getSystemService(Context.AUDIO_SERVICE);
        sampleRate = AudioCapabilities.getNativeSampleRate(audioManager, actualAudioSource, 16, 2);
    }

    private void startAudioRecord() throws AudioInitializationException {
        int bufferSize = Math.max(
                Math.max(AudioRecord.getMinBufferSize(sampleRate, 16, 2), fftSize * 2),
                (sampleRate / 100) * 2 * 10);
        Log.d("AudioFft", String.format(
                "startAudioRecord: audioSource:%d sampleRate:%d channelConfig:%#x, encoding:%#x, bufferSize:%d",
                actualAudioSource, sampleRate, 16, 2, bufferSize));
        try {
            audioRecord = new AudioRecord(
                    actualAudioSource, sampleRate, 16, 2, bufferSize);
            if (audioRecord.getState() != AudioRecord.STATE_INITIALIZED) {
                throw new AudioInitializationException("Failed to initialize audio.");
            }
            audioRecord.startRecording();
            if (audioRecord.getRecordingState() != AudioRecord.RECORDSTATE_RECORDING) {
                throw new AudioInitializationException("Failed to record audio.");
            }
        } catch (IllegalArgumentException exception) {
            throw new AudioInitializationException("Failed to initialize audio.", exception);
        }
    }

    private void releaseAudioRecord() {
        AudioRecord currentAudioRecord = audioRecord;
        if (currentAudioRecord != null) {
            if (currentAudioRecord.getState() != AudioRecord.STATE_UNINITIALIZED) {
                currentAudioRecord.stop();
            }
            currentAudioRecord.release();
            audioRecord = null;
        }
    }

    public static TestSignalSource findTestSignal(String key) {
        return TEST_SIGNALS.get(key);
    }

    public static WindowFunction findWindowFunction(String key) {
        return WINDOW_FUNCTIONS.get(key);
    }

    public void setWindowFunction(WindowFunction windowFunction) {
        if (windowFunction == null) {
            throw new IllegalArgumentException("must not be null");
        }
        this.windowFunction = windowFunction;
        SpectrumCalculator calculator = spectrumCalculator;
        if (calculator != null) {
            calculator.setWindowFunction(windowFunction);
        }
    }

    public void start() throws Exception {
        if (spectrumCalculator != null) {
            throw new IllegalStateException("Already started");
        }
        SpectrumCalculator calculator = new SpectrumCalculator(fftSize, decimationCount);
        spectrumCalculator = calculator;
        calculator.setSubtractDc(subtractDc);
        calculator.setWindowFunction(windowFunction);
        try {
            startAudioRecord();
            transformThread = new TransformThread();
            transformThread.start();
            audioCaptureThread = new AudioCaptureThread();
            audioCaptureThread.start();
        } catch (Exception exception) {
            releaseAudioRecord();
            throw exception;
        }
    }

    public void stop() {
        AudioCaptureThread captureThread = audioCaptureThread;
        if (captureThread != null) {
            captureThread.stopThread();
            audioCaptureThread = null;
        }
        TransformThread currentTransformThread = transformThread;
        if (currentTransformThread != null) {
            currentTransformThread.stopThread();
            transformThread = null;
        }
        releaseAudioRecord();
        spectrumCalculator = null;
    }

    public int getDecimationCount() {
        return decimationCount;
    }

    public int getFftSize() {
        return fftSize;
    }

    public int getRequestedAudioSource() {
        return requestedAudioSource;
    }

    public int getRequestedSampleRate() {
        return requestedSampleRate;
    }

    public int getSampleRate() {
        return sampleRate;
    }

    public float getSmoothingFactor() {
        return smoothingFactor;
    }

    public Diagnostics getDiagnostics() {
        return new Diagnostics(
                requestedAudioSource,
                actualAudioSource,
                requestedSampleRate,
                sampleRate,
                transformIntervalMillis,
                averageTransformIntervalMillis,
                completedTransformCount,
                transformThread == null ? 0.0f : transformThread.processingTimeMillis,
                capturedSampleCount,
                emptyReadCount,
                audioReadErrorCount);
    }

    public TestSignalSource getTestSignal() {
        return testSignal;
    }

    public long getTransformIntervalMillis() {
        return transformIntervalMillis;
    }

    public boolean isRunning() {
        AudioRecord currentAudioRecord = audioRecord;
        return currentAudioRecord != null
                && currentAudioRecord.getRecordingState() == AudioRecord.RECORDSTATE_RECORDING;
    }

    protected abstract float[] processSpectrum(float[] spectrum);

    public static final class Diagnostics {
        public final int requestedAudioSource;
        public final int actualAudioSource;
        public final int requestedSampleRate;
        public final int actualSampleRate;
        public final long requestedTransformIntervalMillis;
        public final float actualTransformIntervalMillis;
        public final long completedTransformCount;
        public final float averageProcessingTimeMillis;
        public final long capturedSampleCount;
        public final long emptyReadCount;
        public final long audioReadErrorCount;

        private Diagnostics(
                int requestedAudioSource,
                int actualAudioSource,
                int requestedSampleRate,
                int actualSampleRate,
                long requestedTransformIntervalMillis,
                float actualTransformIntervalMillis,
                long completedTransformCount,
                float averageProcessingTimeMillis,
                long capturedSampleCount,
                long emptyReadCount,
                long audioReadErrorCount) {
            this.requestedAudioSource = requestedAudioSource;
            this.actualAudioSource = actualAudioSource;
            this.requestedSampleRate = requestedSampleRate;
            this.actualSampleRate = actualSampleRate;
            this.requestedTransformIntervalMillis = requestedTransformIntervalMillis;
            this.actualTransformIntervalMillis = actualTransformIntervalMillis;
            this.completedTransformCount = completedTransformCount;
            this.averageProcessingTimeMillis = averageProcessingTimeMillis;
            this.capturedSampleCount = capturedSampleCount;
            this.emptyReadCount = emptyReadCount;
            this.audioReadErrorCount = audioReadErrorCount;
        }
    }

    public void setAudioSource(int audioSource) {
        if (isRunning()) {
            throw new IllegalStateException("must not be running");
        }
        requestedAudioSource = audioSource;
        actualAudioSource = AudioCapabilities.isAudioSourceSupported(audioSource, 16, 2)
                ? audioSource : 0;
        Log.d("AudioFft", String.format(
                "setAudioSource: asked:%d got:%d", audioSource, actualAudioSource));
        setSampleRate(requestedSampleRate);
    }

    public void setTransformSize(int fftSize, int decimationCount) {
        if (fftSize < 1) {
            throw new IllegalArgumentException("size must be positive");
        }
        if ((fftSize & (fftSize - 1)) != 0) {
            throw new IllegalArgumentException("size must be a power of 2");
        }
        if (decimationCount < 0) {
            throw new IllegalArgumentException("decimationCount must be non-negative");
        }
        if ((fftSize >> decimationCount) < 1) {
            throw new IllegalArgumentException("insufficient size for decimationCount");
        }
        if (isRunning()) {
            throw new IllegalStateException("must not be running");
        }
        this.fftSize = fftSize;
        this.decimationCount = decimationCount;
    }

    public void setSampleRate(int sampleRate) {
        if (sampleRate < 0) {
            throw new IllegalArgumentException("must be non-negative");
        }
        if (isRunning()) {
            throw new IllegalStateException("must not be running");
        }
        requestedSampleRate = sampleRate;
        this.sampleRate = sampleRate == 0
                || !AudioCapabilities.isSampleRateSupported(actualAudioSource, sampleRate, 16, 2)
                ? AudioCapabilities.getNativeSampleRate(audioManager, actualAudioSource, 16, 2)
                : sampleRate;
        Log.d("AudioFft", String.format(
                "setSampleRate: asked:%d got:%d", sampleRate, this.sampleRate));
        if (testSignal != null) {
            testSignal.configure(this.sampleRate);
        }
    }

    public void setSmoothingFactor(float smoothingFactor) {
        if (smoothingFactor < 0.0f || smoothingFactor >= 1.0f) {
            throw new IllegalArgumentException("must be within (0, 1]");
        }
        this.smoothingFactor = smoothingFactor;
    }

    public void setSubtractDc(boolean subtractDc) {
        this.subtractDc = subtractDc;
        SpectrumCalculator calculator = spectrumCalculator;
        if (calculator != null) {
            calculator.setSubtractDc(subtractDc);
        }
    }

    public void setTestSignal(TestSignalSource testSignal) {
        if (testSignal != null) {
            testSignal.configure(sampleRate);
        }
        this.testSignal = testSignal;
    }

    public void setTransformIntervalMillis(long transformIntervalMillis) {
        if (transformIntervalMillis <= 0) {
            throw new IllegalArgumentException("must be positive");
        }
        this.transformIntervalMillis = transformIntervalMillis;
    }

    public void setRawAudioSink(RawAudioSink sink) {
        rawAudioSink = sink;
    }
}
