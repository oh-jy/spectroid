package org.intoorbit.spectrum.views;

import java.util.Iterator;

abstract class AxisTickProvider implements Iterable<Float> {
    private static final int[] FRACTION_DECADE_INDEX_MASKS = {8, 20, 84, 172, 188, 380, 508};
    private static final float[] SINGLE_DECADE_FRACTIONS = {(float) Math.log10(1.0d)};
    private static final float[] LOG_FRACTIONS = {
            (float) Math.log10(1.0d), (float) Math.log10(2.0d), (float) Math.log10(3.0d),
            (float) Math.log10(4.0d), (float) Math.log10(5.0d), (float) Math.log10(6.0d),
            (float) Math.log10(7.0d), (float) Math.log10(8.0d), (float) Math.log10(9.0d)
    };

    private static final class LinearTickProvider extends AxisTickProvider {
        private final float firstTick;
        private final float lastTick;
        private final float tickStep;

        private static final class LinearIterator implements Iterator<Float> {
            private final float firstTick;
            private final float lastTick;
            private final float tickStep;
            private int index;
            private float nextTick;

            private LinearIterator(float firstTick, float lastTick, float tickStep) {
                this.firstTick = firstTick;
                this.lastTick = lastTick;
                this.tickStep = tickStep;
                nextTick = firstTick;
            }

            @Override
            public Float next() {
                float currentTick = nextTick;
                index++;
                nextTick = firstTick + (index * tickStep);
                return currentTick;
            }

            @Override
            public boolean hasNext() {
                return nextTick <= lastTick;
            }

            @Override
            public void remove() {
                throw new UnsupportedOperationException();
            }
        }

        private LinearTickProvider(float firstTick, float lastTick, float tickStep) {
            this.firstTick = firstTick;
            this.lastTick = lastTick;
            this.tickStep = tickStep;
        }

        @Override
        public Iterator<Float> iterator() {
            return new LinearIterator(firstTick, lastTick, tickStep);
        }
    }

    private static final class FractionalDecadeTickProvider extends AxisTickProvider {
        private final float firstDecade;
        private final float lastDecade;
        private final float[] fractions;

        private static final class FractionalDecadeIterator implements Iterator<Float> {
            private final float lastDecade;
            private final float[] fractions;
            private float decade;
            private int fractionIndex;
            private float nextTick;

            private FractionalDecadeIterator(float firstDecade, float lastDecade, float[] fractions) {
                this.lastDecade = lastDecade;
                this.fractions = fractions;
                decade = firstDecade;
                nextTick = firstDecade + fractions[0];
            }

            @Override
            public Float next() {
                float currentTick = nextTick;
                fractionIndex++;
                if (fractionIndex >= fractions.length) {
                    decade += 1.0f;
                    fractionIndex = 0;
                }
                nextTick = decade + fractions[fractionIndex];
                return currentTick;
            }

            @Override
            public boolean hasNext() {
                return nextTick <= lastDecade;
            }

            @Override
            public void remove() {
                throw new UnsupportedOperationException();
            }
        }

        private FractionalDecadeTickProvider(
                float firstDecade, float lastDecade, float[] fractions) {
            this.firstDecade = firstDecade;
            this.lastDecade = lastDecade;
            this.fractions = fractions;
        }

        @Override
        public Iterator<Float> iterator() {
            return new FractionalDecadeIterator(firstDecade, lastDecade, fractions);
        }
    }

    private static final class LogarithmicTickProvider extends AxisTickProvider {
        private final AxisTickProvider linearProvider;

        private final class LogarithmicIterator implements Iterator<Float> {
            private final Iterator<Float> linearIterator;

            private LogarithmicIterator(Iterator<Float> linearIterator) {
                this.linearIterator = linearIterator;
            }

            @Override
            public Float next() {
                return (float) Math.log10(linearIterator.next());
            }

            @Override
            public boolean hasNext() {
                return linearIterator.hasNext();
            }

            @Override
            public void remove() {
                linearIterator.remove();
            }
        }

        private LogarithmicTickProvider(float firstLog10, float lastLog10, float desiredSpacing) {
            linearProvider = AxisTickProvider.forLinearRange(
                    (float) Math.pow(10.0d, firstLog10),
                    (float) Math.pow(10.0d, lastLog10),
                    desiredSpacing);
        }

        @Override
        public Iterator<Float> iterator() {
            return new LogarithmicIterator(linearProvider.iterator());
        }
    }

    AxisTickProvider() {
    }

    static AxisTickProvider forLinearRange(
            float minimum, float maximum, float desiredSpacing) {
        float rawStep = (maximum - minimum) / desiredSpacing;
        float magnitude = (float) Math.pow(10.0d, Math.floor(Math.log10(rawStep)));
        float normalizedStep = rawStep / magnitude;
        float multiplier;
        if (normalizedStep < 1.5f) {
            multiplier = 1.0f;
        } else if (normalizedStep < 2.25f) {
            multiplier = 2.0f;
        } else if (normalizedStep < 3.75f) {
            multiplier = 2.5f;
        } else {
            multiplier = normalizedStep < 7.5f ? 5.0f : 10.0f;
        }
        float step = multiplier * magnitude;
        float firstTick = ((float) Math.ceil(minimum / step)) * step;
        return new LinearTickProvider(firstTick, maximum, step);
    }

    static AxisTickProvider forLogarithmicRange(
            float minimumLog10, float maximumLog10, float desiredSpacing, boolean fullDecades) {
        float[] fractions;
        float logSpan = maximumLog10 - minimumLog10;
        if (logSpan < 1.0f) {
            return new LogarithmicTickProvider(minimumLog10, maximumLog10, desiredSpacing);
        }
        int decadeCount = Math.round(desiredSpacing / logSpan);
        if (decadeCount < 2) {
            fractions = SINGLE_DECADE_FRACTIONS;
        } else if (decadeCount >= 9 || fullDecades) {
            fractions = decadeCount < 20
                    ? LOG_FRACTIONS
                    : buildDecadeFractions(decadeCount / 2);
        } else {
            fractions = buildFractionSubset(decadeCount);
        }
        return new FractionalDecadeTickProvider(
                (int) Math.floor(minimumLog10), maximumLog10, fractions);
    }

    private static float[] buildFractionSubset(int count) {
        int mask = FRACTION_DECADE_INDEX_MASKS[count - 2];
        float[] fractions = new float[count];
        int logIndex = 0;
        int destinationIndex = 1;
        while (logIndex < LOG_FRACTIONS.length) {
            int nextIndex = logIndex + 1;
            if (((1 << nextIndex) & mask) != 0) {
                fractions[destinationIndex] = LOG_FRACTIONS[logIndex];
                destinationIndex++;
            }
            logIndex = nextIndex;
        }
        return fractions;
    }

    private static float[] buildDecadeFractions(int count) {
        float rawStep = 9.0f / count;
        float magnitude = (float) Math.pow(10.0d, Math.floor(Math.log10(rawStep)));
        float normalizedStep = rawStep / magnitude;
        float multiplier;
        if (normalizedStep < 1.5f) {
            multiplier = 1.0f;
        } else if (normalizedStep < 2.25f) {
            multiplier = 2.0f;
        } else if (normalizedStep < 3.75f) {
            multiplier = 2.5f;
        } else {
            multiplier = normalizedStep < 7.5f ? 5.0f : 10.0f;
        }
        float step = multiplier * magnitude;
        int fractionCount = Math.round(9.0f / step);
        float[] fractions = new float[fractionCount];
        float value = 1.0f;
        for (int index = 0; index < fractionCount; index++) {
            fractions[index] = (float) Math.log10(value);
            value += step;
        }
        return fractions;
    }

    static int decimalPlacesForSpacing(float minimum, float maximum, float spacing) {
        return Math.max(
                0, ((int) Math.ceil(-((float) Math.log10((maximum - minimum) / spacing)))) + 1);
    }

    static int integerDigits(float first, float second) {
        return Math.max(
                1,
                ((int) Math.floor(Math.log10(Math.max(Math.abs(first), Math.abs(second))))) + 1);
    }
}
