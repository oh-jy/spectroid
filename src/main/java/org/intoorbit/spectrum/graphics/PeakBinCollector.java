package org.intoorbit.spectrum.graphics;

import java.util.Iterator;
import java.util.NoSuchElementException;

public final class PeakBinCollector implements Iterable<Integer> {
    private final float[] scores;
    private final int[] bins;
    private int size;

    public final class PeakIterator implements Iterator<Integer> {
        private int index = -1;
        private boolean canRemove;

        private PeakIterator() {
        }

        @Override // java.util.Iterator
        public Integer next() {
            if (!hasNext()) {
                throw new NoSuchElementException();
            }
            canRemove = true;
            index++;
            return bins[index];
        }

        @Override // java.util.Iterator
        public boolean hasNext() {
            return index < size - 1;
        }

        @Override // java.util.Iterator
        public void remove() {
            if (!canRemove) {
                throw new IllegalStateException();
            }
            canRemove = false;
            removeAt(index);
            index--;
        }
    }

    public PeakBinCollector(int capacity) {
        if (capacity < 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        scores = new float[capacity];
        bins = new int[capacity];
        size = 0;
    }

    private void removeAt(int index) {
        int lastIndex = size - 1;
        size = lastIndex;
        float score = scores[lastIndex];
        int bin = bins[lastIndex];
        scores[index] = score;
        bins[index] = bin;
        siftDown(index);
        if (score == scores[index]) {
            siftUp(index);
        }
    }

    private void siftDown(int index) {
        float score = scores[index];
        int bin = bins[index];
        while (true) {
            int child = (index * 2) + 1;
            if (child >= size) {
                break;
            }
            int rightChild = child + 1;
            if (rightChild < size && scores[rightChild] < scores[child]) {
                child = rightChild;
            }
            if (score <= scores[child]) {
                break;
            }
            scores[index] = scores[child];
            bins[index] = bins[child];
            index = child;
        }
        scores[index] = score;
        bins[index] = bin;
    }

    private void siftUp(int index) {
        float score = scores[index];
        int bin = bins[index];
        while (index > 0) {
            int parent = (index - 1) / 2;
            float parentScore = scores[parent];
            int parentBin = bins[parent];
            if (parentScore <= score) {
                break;
            }
            scores[index] = parentScore;
            bins[index] = parentBin;
            index = parent;
        }
        scores[index] = score;
        bins[index] = bin;
    }

    public int getCapacity() {
        return scores.length;
    }

    public void clear() {
        size = 0;
    }

    @Override
    public PeakIterator iterator() {
        return new PeakIterator();
    }

    public boolean add(float score, int bin) {
        if (size == scores.length) {
            if (scores.length == 0 || score < scores[0]) {
                return false;
            }
            removeAt(0);
        }
        scores[size] = score;
        bins[size] = bin;
        siftUp(size);
        size++;
        return true;
    }
}
