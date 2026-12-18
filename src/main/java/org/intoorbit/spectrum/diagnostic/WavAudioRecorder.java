package org.intoorbit.spectrum.diagnostic;

import java.io.File;
import java.io.IOException;
import java.io.RandomAccessFile;
import org.intoorbit.spectrum.audio.AudioAnalyzer;

public final class WavAudioRecorder implements AudioAnalyzer.RawAudioSink {
    private static final int HEADER_SIZE = 44;
    private final RandomAccessFile output;
    private final int sampleRate;
    private final int channels;
    private long dataBytes;
    private boolean closed;

    public WavAudioRecorder(File file, int sampleRate, int channels) throws IOException {
        this.output = new RandomAccessFile(file, "rw");
        this.sampleRate = sampleRate;
        this.channels = channels;
        writeHeader();
    }

    @Override
    public synchronized void onSamples(short[] samples, int offset, int count) {
        if (closed) {
            return;
        }
        try {
            byte[] bytes = new byte[count * 2];
            for (int index = 0; index < count; index++) {
                short value = samples[offset + index];
                bytes[index * 2] = (byte) (value & 0xff);
                bytes[(index * 2) + 1] = (byte) ((value >> 8) & 0xff);
            }
            output.write(bytes);
            dataBytes += bytes.length;
        } catch (IOException ignored) {
        }
    }

    public synchronized void close() {
        if (closed) {
            return;
        }
        closed = true;
        try {
            writeHeader();
            output.setLength(HEADER_SIZE + dataBytes);
            output.close();
        } catch (IOException ignored) {
        }
    }

    private void writeHeader() throws IOException {
        output.seek(0);
        writeAscii("RIFF");
        writeInt(36 + (int) dataBytes);
        writeAscii("WAVEfmt ");
        writeInt(16);
        writeShort(1);
        writeShort(channels);
        writeInt(sampleRate);
        writeInt(sampleRate * channels * 2);
        writeShort(channels * 2);
        writeShort(16);
        writeAscii("data");
        writeInt((int) dataBytes);
        output.seek(HEADER_SIZE + dataBytes);
    }

    private void writeAscii(String value) throws IOException {
        output.writeBytes(value);
    }

    private void writeInt(int value) throws IOException {
        output.write(value & 0xff);
        output.write((value >> 8) & 0xff);
        output.write((value >> 16) & 0xff);
        output.write((value >> 24) & 0xff);
    }

    private void writeShort(int value) throws IOException {
        output.write(value & 0xff);
        output.write((value >> 8) & 0xff);
    }
}
