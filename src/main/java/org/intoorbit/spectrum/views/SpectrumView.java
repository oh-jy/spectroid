package org.intoorbit.spectrum.views;

import android.content.Context;
import android.content.res.Resources;
import android.content.res.TypedArray;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.Region;
import android.os.Build;
import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextPaint;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import java.text.DecimalFormat;
import java.text.FieldPosition;
import java.util.Arrays;
import java.util.Iterator;
import org.intoorbit.spectrum.R;
import org.intoorbit.spectrum.config.SpectrumViewAttributes;
import org.intoorbit.spectrum.graphics.PaletteGenerator;
import org.intoorbit.spectrum.graphics.PeakBinCollector;
import org.intoorbit.spectrum.input.DragGestureDetector;
import org.intoorbit.spectrum.input.ScaleGestureDetector;
import org.intoorbit.spectrum.util.SpectrumMath;

public class SpectrumView extends View
        implements DragGestureDetector.Listener, ScaleGestureDetector.Listener {

    private static final int[] WATERFALL_PALETTE =
            PaletteGenerator.generate(256, 0.6666667f, 1.0f, 1.0f, 1.0f);
    private static final FieldPosition FIELD_POSITION = new FieldPosition(-1);

    private float yAxisMin;
    private float yAxisMax;
    private float waterfallHeightFraction;
    private Rect spectrumRect;
    private Rect waterfallRect;
    private Bitmap backgroundBitmap;
    private Canvas backgroundCanvas;
    private boolean backgroundValid;
    private final DecimalFormat frequencyFormat;
    private final DecimalFormat decibelFormat;
    private final StringBuffer formatBuffer;
    private float[] frequencies;
    private float[] frequencyGroupIds;
    private String[] frequencyLabels;
    private float[] spectrumLinePoints;
    private final Object spectrumLock;
    private float[] spectrumValues;
    private float[] maxHoldValues;
    private PeakBinCollector peakMarkers;
    private int markerBin;
    private int secondaryMarkerBin;
    private boolean markerLocked;
    private boolean selectingSecondaryMarker;
    private final Object waterfallLock;
    private int[] waterfallColumns;
    private int[] waterfallRowPixels;
    private final int touchSlop;
    private long renderedFrameCount;
    private long delayedFrameCount;
    private long lastDrawTimeMillis;
    private Bitmap[] waterfallBitmaps;
    private final DragGestureDetector dragDetector;
    private int waterfallBitmapIndex;
    private final ScaleGestureDetector scaleDetector;
    private int waterfallRowIndex;
    private LineStyle spectrumTraceStyle;
    private OnMarkerChangeListener markerChangeListener;
    private LineStyle peakTraceStyle;
    private OnAxesChangedListener axesChangedListener;
    private GridStyle gridStyle;
    private boolean scaleHorizontal;
    private AxisLabelStyle axisLabelStyle;
    private boolean scaleVertical;
    private MarkerStyle peakMarkerStyle;
    private boolean panHorizontal;
    private MarkerLabelStyle peakLabelStyle;
    private boolean panVertical;
    private MarkerStubStyle peakStubStyle;
    private float gestureStartXAxisMin;
    private MarkerStyle markerStyle;
    private float gestureStartXAxisMax;
    private MarkerLabelStyle markerLabelStyle;
    private float gestureStartYAxisMin;
    private MarkerStubStyle markerStubStyle;
    private float gestureStartYAxisMax;
    private Paint markerInnerPaint;
    private Rect gestureStartRect;
    private Paint markerOuterPaint;
    private Paint secondaryMarkerPaint;
    private TextPaint differenceTextPaint;
    private TextPaint differenceOutlinePaint;
    private float xAxisMinLogLimit;
    private float xAxisMaxLogLimit;
    private float xAxisMinLimit;
    private float xAxisMaxLimit;
    private float xAxisMinLog;
    private float xAxisMaxLog;
    private float xAxisMin;
    private float xAxisMax;
    private boolean logarithmicXAxis;
    private float yAxisMinLimit;
    private float yAxisMaxLimit;

    private static final class GridStyle {
        private final int majorColor;
        private final int minorColor;
        private final Paint majorPaint;
        private final Paint minorPaint;

        private float getStrokeWidth() {
            return this.majorPaint.getStrokeWidth();
        }

        private GridStyle(int majorColor, int minorColor, float strokeWidth) {
            this.majorColor = majorColor;
            this.minorColor = minorColor;
            Paint majorPaint = new Paint();
            this.majorPaint = majorPaint;
            majorPaint.setStrokeWidth(strokeWidth);
            majorPaint.setColor(majorColor);
            Paint minorPaint = new Paint();
            this.minorPaint = minorPaint;
            minorPaint.setStrokeWidth(strokeWidth);
            minorPaint.setColor(minorColor);
        }
    }

    private static final class MarkerLabelStyle {
        private final int textColor;
        private final float textSize;
        private final TextPaint textPaint;
        private final TextPaint outlinePaint;
        private final Paint.FontMetrics fontMetrics;
        private final float lineHeight;

        private MarkerLabelStyle(int textColor, float textSize) {
            this.textColor = textColor;
            this.textSize = textSize;
            TextPaint textPaint = new TextPaint();
            this.textPaint = textPaint;
            textPaint.setAntiAlias(true);
            textPaint.setTextAlign(Paint.Align.CENTER);
            textPaint.setColor(textColor);
            textPaint.setTextSize(textSize);
            TextPaint outlinePaint = new TextPaint(textPaint);
            this.outlinePaint = outlinePaint;
            outlinePaint.setColor(-16777216);
            outlinePaint.setStyle(Paint.Style.FILL_AND_STROKE);
            outlinePaint.setStrokeWidth(outlinePaint.getTextSize() / 5.0f);
            Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            this.fontMetrics = fontMetrics;
            this.lineHeight = fontMetrics.leading + (-fontMetrics.ascent) + fontMetrics.descent;
        }
    }

    private static final class MarkerStubStyle {
        private final int textColor;
        private final float textSize;
        private final TextPaint textPaint;
        private final TextPaint outlinePaint;
        private final float zeroWidth;
        private final Paint.FontMetrics fontMetrics;

        private MarkerStubStyle(int textColor, float textSize) {
            this.textColor = textColor;
            this.textSize = textSize;
            TextPaint textPaint = new TextPaint();
            this.textPaint = textPaint;
            textPaint.setAntiAlias(true);
            textPaint.setColor(textColor);
            textPaint.setTextSize(textSize);
            TextPaint outlinePaint = new TextPaint(textPaint);
            this.outlinePaint = outlinePaint;
            outlinePaint.setColor(-16777216);
            outlinePaint.setStyle(Paint.Style.FILL_AND_STROKE);
            outlinePaint.setStrokeWidth(outlinePaint.getTextSize() / 5.0f);
            this.zeroWidth = textPaint.measureText("0");
            this.fontMetrics = textPaint.getFontMetrics();
        }
    }

    private static final class MarkerStyle {
        private final float radius;
        private final int color;
        private final Paint paint;

        private float getStrokeWidth() {
            return this.paint.getStrokeWidth();
        }

        private MarkerStyle(float radius, int color, float strokeWidth) {
            this.radius = radius;
            this.color = color;
            Paint paint = new Paint();
            this.paint = paint;
            paint.setAntiAlias(true);
            paint.setStrokeWidth(strokeWidth);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
        }
    }

    public interface OnAxesChangedListener {
        void onAxesChanged(
                SpectrumView spectrumView,
                float xAxisMin, float xAxisMax,
                float yAxisMin, float yAxisMax);
    }

    public static final class ExportSnapshot {
        public final float[] frequencies;
        public final float[] spectrum;
        public final float[] maxHold;
        public final int markerBin;
        public final int secondaryMarkerBin;
        public final float xAxisMin;
        public final float xAxisMax;
        public final float yAxisMin;
        public final float yAxisMax;
        public final boolean logarithmicXAxis;

        private ExportSnapshot(
                float[] frequencies, float[] spectrum, float[] maxHold,
                int markerBin, int secondaryMarkerBin,
                float xAxisMin, float xAxisMax, float yAxisMin, float yAxisMax,
                boolean logarithmicXAxis) {
            this.frequencies = frequencies;
            this.spectrum = spectrum;
            this.maxHold = maxHold;
            this.markerBin = markerBin;
            this.secondaryMarkerBin = secondaryMarkerBin;
            this.xAxisMin = xAxisMin;
            this.xAxisMax = xAxisMax;
            this.yAxisMin = yAxisMin;
            this.yAxisMax = yAxisMax;
            this.logarithmicXAxis = logarithmicXAxis;
        }
    }

    public static final class MarkerReading {
        public final int bin;
        public final float frequencyHz;
        public final float decibel;

        private MarkerReading(int bin, float frequencyHz, float decibel) {
            this.bin = bin;
            this.frequencyHz = frequencyHz;
            this.decibel = decibel;
        }
    }

    public static final class MarkerDifference {
        public final float frequencyHz;
        public final float decibel;

        private MarkerDifference(float frequencyHz, float decibel) {
            this.frequencyHz = frequencyHz;
            this.decibel = decibel;
        }
    }

    public interface OnMarkerChangeListener {
        void onMarkerChanged(SpectrumView spectrumView, int markerBin);
    }

    private static final class SavedState extends View.BaseSavedState {
        public static final Parcelable.Creator<SavedState> CREATOR = new SavedStateCreator();

        public float xAxisMinLimit;
        public float xAxisMaxLimit;
        public float xAxisMin;
        public float xAxisMax;
        public boolean logarithmicXAxis;
        public float yAxisMinLimit;
        public float yAxisMaxLimit;
        public float yAxisMin;
        public float yAxisMax;
        public float waterfallHeightFraction;
        public float[] frequencies;
        public float[] frequencyGroupIds;
        public float[] spectrumValues;
        public float[] maxHoldValues;
        public int peakMarkerCount;
        public int markerBin;
        public int secondaryMarkerBin;
        public boolean markerLocked;

        static class SavedStateCreator implements Parcelable.Creator<SavedState> {
            SavedStateCreator() {
            }

            @Override // android.os.Parcelable.Creator
            public SavedState createFromParcel(Parcel parcel) {
                return new SavedState(parcel);
            }

            @Override // android.os.Parcelable.Creator
            public SavedState[] newArray(int size) {
                return new SavedState[size];
            }
        }

        @Override // android.view.View.BaseSavedState, android.view.AbsSavedState, android.os.Parcelable
        public void writeToParcel(Parcel parcel, int flags) {
            super.writeToParcel(parcel, flags);
            parcel.writeFloat(this.xAxisMinLimit);
            parcel.writeFloat(this.xAxisMaxLimit);
            parcel.writeFloat(this.xAxisMin);
            parcel.writeFloat(this.xAxisMax);
            parcel.writeByte(this.logarithmicXAxis ? (byte) 1 : (byte) 0);
            parcel.writeFloat(this.yAxisMinLimit);
            parcel.writeFloat(this.yAxisMaxLimit);
            parcel.writeFloat(this.yAxisMin);
            parcel.writeFloat(this.yAxisMax);
            parcel.writeFloat(this.waterfallHeightFraction);
            parcel.writeFloatArray(this.frequencies);
            parcel.writeFloatArray(this.frequencyGroupIds);
            parcel.writeFloatArray(this.spectrumValues);
            parcel.writeFloatArray(this.maxHoldValues);
            parcel.writeInt(this.peakMarkerCount);
            parcel.writeInt(this.markerBin);
            parcel.writeInt(this.secondaryMarkerBin);
            parcel.writeByte(this.markerLocked ? (byte) 1 : (byte) 0);
        }

        public SavedState(Parcelable superState) {
            super(superState);
        }

        private SavedState(Parcel parcel) {
            super(parcel);
            this.xAxisMinLimit = parcel.readFloat();
            this.xAxisMaxLimit = parcel.readFloat();
            this.xAxisMin = parcel.readFloat();
            this.xAxisMax = parcel.readFloat();
            this.logarithmicXAxis = parcel.readByte() != 0;
            this.yAxisMinLimit = parcel.readFloat();
            this.yAxisMaxLimit = parcel.readFloat();
            this.yAxisMin = parcel.readFloat();
            this.yAxisMax = parcel.readFloat();
            this.waterfallHeightFraction = parcel.readFloat();
            this.frequencies = parcel.createFloatArray();
            this.frequencyGroupIds = parcel.createFloatArray();
            this.spectrumValues = parcel.createFloatArray();
            this.maxHoldValues = parcel.createFloatArray();
            this.peakMarkerCount = parcel.readInt();
            this.markerBin = parcel.readInt();
            this.secondaryMarkerBin = parcel.readInt();
            this.markerLocked = parcel.readByte() != 0;
        }
    }

    private static final class LineStyle {
        private final int color;
        private final Paint paint;

        public float getStrokeWidth() {
            return this.paint.getStrokeWidth();
        }

        private LineStyle(int color, float strokeWidth) {
            this.color = color;
            Paint paint = new Paint();
            this.paint = paint;
            paint.setAntiAlias(false);
            paint.setStrokeWidth(strokeWidth);
            paint.setStyle(Paint.Style.STROKE);
            paint.setColor(color);
        }
    }

    private static final class AxisLabelStyle {
        private final int textColor;
        private final float textSize;
        private final TextPaint textPaint;
        private final TextPaint outlinePaint;
        private final float zeroWidth;
        private final Paint.FontMetrics fontMetrics;
        private final float textHeight;
        private final float lineHeight;

        private AxisLabelStyle(int textColor, float textSize) {
            this.textColor = textColor;
            this.textSize = textSize;
            TextPaint textPaint = new TextPaint();
            this.textPaint = textPaint;
            textPaint.setAntiAlias(true);
            textPaint.setColor(textColor);
            textPaint.setTextSize(textSize);
            TextPaint outlinePaint = new TextPaint(textPaint);
            this.outlinePaint = outlinePaint;
            outlinePaint.setColor(-16777216);
            outlinePaint.setStyle(Paint.Style.FILL_AND_STROKE);
            outlinePaint.setStrokeWidth(outlinePaint.getTextSize() / 5.0f);
            this.zeroWidth = textPaint.measureText("0");
            Paint.FontMetrics fontMetrics = textPaint.getFontMetrics();
            this.fontMetrics = fontMetrics;
            float textHeight = (-fontMetrics.ascent) + fontMetrics.descent;
            this.textHeight = textHeight;
            this.lineHeight = fontMetrics.leading + textHeight;
        }
    }

    public SpectrumView(Context context, AttributeSet attributeSet) {
        this(context, attributeSet, 0);
    }

    private void updatePlotRects() {
        int width = getWidth();
        int height = getHeight();
        AxisLabelStyle axisStyle = this.axisLabelStyle;
        int axisLabelWidth = (int) Math.ceil(axisStyle.zeroWidth * 5.0f);
        int axisLabelHeight = (int) Math.ceil(axisStyle.textHeight);
        double waterfallHeight = (height - axisLabelHeight) * this.waterfallHeightFraction;
        int waterfallTop = height - ((int) (waterfallHeight + 0.5d));
        this.spectrumRect =
                new Rect(axisLabelWidth, 0, width, waterfallTop - axisLabelHeight);
        this.waterfallRect = new Rect(axisLabelWidth, waterfallTop, width, height);
        allocateWaterfallBitmaps();
        this.backgroundValid = false;
        buildSpectrumSegments();
        buildWaterfallColumns();
    }

    private void updatePeakMarkers(float[] spectrum) {
        PeakBinCollector peakMarkers = this.peakMarkers;
        if (peakMarkers.getCapacity() == 0) {
            return;
        }
        float minimumFrequency = this.xAxisMinLimit;
        float[] frequencies = this.frequencies;
        peakMarkers.clear();
        int index = 0;
        while (frequencies[index] < minimumFrequency) {
            index++;
        }
        float previousValue = Float.NEGATIVE_INFINITY;
        float valueBeforePrevious = Float.NEGATIVE_INFINITY;
        while (index < spectrum.length) {
            float currentValue = spectrum[index];
            if (valueBeforePrevious <= previousValue && currentValue <= previousValue) {
                peakMarkers.add(previousValue, index - 1);
            }
            index++;
            valueBeforePrevious = previousValue;
            previousValue = currentValue;
        }
        peakMarkers.add(previousValue, index - 1);
    }

    private void buildSpectrumSegments() {
        Rect spectrumRect = this.spectrumRect;
        if (spectrumRect == null) {
            return;
        }
        boolean logarithmic = this.logarithmicXAxis;
        float axisMin = logarithmic ? this.xAxisMinLog : this.xAxisMin;
        float axisMax = logarithmic ? this.xAxisMaxLog : this.xAxisMax;
        int left = spectrumRect.left;
        int width = spectrumRect.width();
        float[] frequencies = this.frequencies;
        float[] groupIds = this.frequencyGroupIds;
        if (this.spectrumLinePoints == null
                || this.spectrumLinePoints.length != frequencies.length * 4) {
            this.spectrumLinePoints = new float[frequencies.length * 4];
        }
        float[] linePoints = this.spectrumLinePoints;
        float scale = (width - 1) / (axisMax - axisMin);
        float offset = left + ((-axisMin) * scale);
        float segmentStart = 0.0f;
        float previousGroup = Float.NaN;

        if (!logarithmic) {
            for (int index = 0; index < frequencies.length; index++) {
                float group = groupIds[index];
                float x = (frequencies[index] * scale) + offset;
                int pointIndex = index * 4;
                if (group != previousGroup) {
                    segmentStart = x;
                }
                linePoints[pointIndex] = segmentStart;
                linePoints[pointIndex + 2] = x;
                previousGroup = group;
                segmentStart = x;
            }
            return;
        }

        for (int index = 0; index < frequencies.length; index++) {
            float group = groupIds[index];
            float x = (((float) Math.log10(frequencies[index])) * scale) + offset;
            if (x == Float.NEGATIVE_INFINITY) {
                x = left - width;
            }
            int pointIndex = index * 4;
            if (group != previousGroup) {
                segmentStart = x;
            }
            linePoints[pointIndex] = segmentStart;
            linePoints[pointIndex + 2] = x;
            previousGroup = group;
            segmentStart = x;
        }
    }

    private void updateWaterfallRow(float[] spectrum) {
        int[] palette = WATERFALL_PALETTE;
        int lastColorIndex = palette.length - 1;
        synchronized (this.waterfallLock) {
            int[] rowPixels = this.waterfallRowPixels;
            if (rowPixels == null) {
                return;
            }
            int[] columns = this.waterfallColumns;
            if (columns == null || columns.length != spectrum.length * 2) {
                return;
            }
            int lastPixelIndex = rowPixels.length - 1;
            float yMax = this.yAxisMax;
            float yMin = this.yAxisMin;
            float scale = lastColorIndex / (yMax - yMin);
            float offset = (-yMin) * scale;
            int previousColumn = columns[0] - 1;
            float lastProcessedValue = 0.0f;
            float previousValue = 0.0f;

            for (int index = 0; index < spectrum.length; index++) {
                int columnStart = columns[index * 2];
                int columnEnd = columns[(index * 2) + 1];
                float value = (spectrum[index] * scale) + offset;
                if (columnEnd >= 0) {
                    if (columnEnd == previousColumn) {
                        if (value > lastProcessedValue && columnEnd > 0) {
                            rowPixels[columnEnd] = (int) (value + 0.5f);
                        }
                        if (columnEnd > lastPixelIndex) {
                            break;
                        }
                    } else {
                        if (columnStart <= previousColumn) {
                            columnStart++;
                        }
                        if (columnStart < 0) {
                            columnStart = 0;
                        }
                        int clampedEnd = Math.min(columnEnd, lastPixelIndex);
                        float slope = (value - previousValue) / (columnEnd - previousColumn);
                        float pixelValue = value - (((columnEnd - columnStart) + 1) * slope);
                        while (columnStart <= clampedEnd) {
                            pixelValue += slope;
                            rowPixels[columnStart] = (int) (pixelValue + 0.5f);
                            columnStart++;
                        }
                    }
                    lastProcessedValue = value;
                    if (columnEnd > lastPixelIndex) {
                        break;
                    }
                }
                previousColumn = columnEnd;
                previousValue = value;
            }

            for (int index = 0; index < rowPixels.length; index++) {
                int colorIndex = rowPixels[index];
                if (colorIndex < 0) {
                    colorIndex = 0;
                } else if (colorIndex > lastColorIndex) {
                    colorIndex = lastColorIndex;
                }
                rowPixels[index] = palette[colorIndex];
            }

            Bitmap[] bitmaps = this.waterfallBitmaps;
            Bitmap targetBitmap;
            if (this.waterfallRowIndex == 0) {
                int bitmapIndex = this.waterfallBitmapIndex;
                if (bitmapIndex == 0) {
                    bitmapIndex = bitmaps.length;
                }
                this.waterfallBitmapIndex = bitmapIndex - 1;
                targetBitmap = bitmaps[this.waterfallBitmapIndex];
                this.waterfallRowIndex = targetBitmap.getHeight() - 1;
            } else {
                targetBitmap = bitmaps[this.waterfallBitmapIndex];
                this.waterfallRowIndex--;
            }
            targetBitmap.setPixels(
                    rowPixels,
                    0,
                    rowPixels.length,
                    0,
                    this.waterfallRowIndex,
                    rowPixels.length,
                    1);
        }
    }

    private void buildWaterfallColumns() {
        Rect waterfallRect = this.waterfallRect;
        if (waterfallRect == null) {
            return;
        }
        boolean logarithmic = this.logarithmicXAxis;
        float axisMin = logarithmic ? this.xAxisMinLog : this.xAxisMin;
        float axisMax = logarithmic ? this.xAxisMaxLog : this.xAxisMax;
        int width = waterfallRect.width();
        float[] frequencies = this.frequencies;

        synchronized (this.waterfallLock) {
            if (this.waterfallColumns == null
                    || this.waterfallColumns.length != frequencies.length * 2) {
                this.waterfallColumns = new int[frequencies.length * 2];
            }
            int[] columns = this.waterfallColumns;
            float scale = (width - 1) / (axisMax - axisMin);
            float offset = (-axisMin) * scale;
            int previousColumn = 0;
            for (int index = 0; index < frequencies.length; index++) {
                int column;
                if (logarithmic) {
                    if (frequencies[index] > 0.0f) {
                        column = (int)
                                ((((float) Math.log10(frequencies[index])) * scale)
                                        + offset
                                        + 0.5f);
                    } else {
                        column = 0;
                    }
                } else {
                    column = (int) ((frequencies[index] * scale) + offset + 0.5f);
                }
                if (column < 0) {
                    column = 0;
                } else if (column > width - 1) {
                    column = width - 1;
                }
                columns[index * 2] = index == 0 ? column : previousColumn;
                columns[(index * 2) + 1] = column;
                previousColumn = column;
            }
        }
    }

    private void allocateWaterfallBitmaps() {
        int width = this.waterfallRect.width();
        int height = this.waterfallRect.height();
        synchronized (this.waterfallLock) {
            Bitmap[] oldBitmaps = this.waterfallBitmaps;
            if (oldBitmaps != null) {
                for (Bitmap bitmap : oldBitmaps) {
                    bitmap.recycle();
                }
            }
            if (width > 0 && height > 0) {
                this.waterfallRowPixels = new int[width];
                this.waterfallBitmaps = new Bitmap[((height + 16) + 127) / 128];
                int i = 0;
                while (true) {
                    Bitmap[] bitmaps = this.waterfallBitmaps;
                    if (i >= bitmaps.length) {
                        break;
                    }
                    bitmaps[i] = Bitmap.createBitmap(width, 128, Bitmap.Config.ARGB_8888);
                    this.waterfallBitmaps[i].eraseColor(-16777216);
                    i++;
                }
            } else {
                this.waterfallRowPixels = null;
                this.waterfallBitmaps = null;
            }
            this.waterfallBitmapIndex = 0;
            this.waterfallRowIndex = 0;
        }
    }

    private void drawMarkerCrosshair(Canvas canvas, float scale, float offset, float[] values) {
        drawMarkerCrosshair(canvas, scale, offset, values, this.markerBin);
    }

    private void drawMarkerCrosshair(
            Canvas canvas, float scale, float offset, float[] values, int markerBin) {
        if (markerBin < 0) {
            return;
        }
        MarkerStyle markerStyle = this.markerStyle;
        Rect spectrumRect = this.spectrumRect;
        float x = this.spectrumLinePoints[(markerBin * 4) + 2];
        float y = (values[markerBin] * scale) + offset;
        canvas.save();
        canvas.clipRect(spectrumRect);
        canvas.drawLine(x, spectrumRect.top, x, spectrumRect.bottom, markerStyle.paint);
        canvas.drawLine(spectrumRect.left, y, spectrumRect.right, y, markerStyle.paint);
        canvas.restore();
        if (x < spectrumRect.left
                || x > spectrumRect.right
                || y < spectrumRect.top
                || y > spectrumRect.bottom) {
            return;
        }
        canvas.drawCircle(x, y, markerStyle.radius, markerStyle.paint);
    }

    private void drawSecondaryMarker(Canvas canvas, float scale, float offset, float[] values) {
        int bin = secondaryMarkerBin;
        if (bin < 0) {
            return;
        }
        float x = spectrumLinePoints[(bin * 4) + 2];
        float y = (values[bin] * scale) + offset;
        canvas.save();
        canvas.clipRect(spectrumRect);
        canvas.drawLine(x, spectrumRect.top, x, spectrumRect.bottom, secondaryMarkerPaint);
        canvas.drawLine(spectrumRect.left, y, spectrumRect.right, y, secondaryMarkerPaint);
        if (x >= spectrumRect.left && x <= spectrumRect.right
                && y >= spectrumRect.top && y <= spectrumRect.bottom) {
            canvas.drawCircle(x, y, markerStyle.radius, secondaryMarkerPaint);
        }
        canvas.restore();
    }

    private void drawMarkerReadout(Canvas canvas, float scale, float offset, float[] values) {
        int markerBin = this.markerBin;
        if (markerBin < 0) {
            return;
        }
        Rect spectrumRect = this.spectrumRect;
        MarkerLabelStyle labelStyle = this.markerLabelStyle;
        MarkerStubStyle stubStyle = this.markerStubStyle;
        float firstLabelOffset = this.markerStyle.radius + labelStyle.fontMetrics.descent;
        float secondLabelOffset = labelStyle.lineHeight + firstLabelOffset;
        float stubBaseline =
                (stubStyle.fontMetrics.leading / 2.0f)
                        + spectrumRect.bottom
                        + (-stubStyle.fontMetrics.ascent);
        float stubX = spectrumRect.left - (stubStyle.zeroWidth / 3.0f);
        float stubVerticalOffset = (-stubStyle.fontMetrics.ascent) / 2.0f;
        float x = this.spectrumLinePoints[(markerBin * 4) + 2];
        float y = (values[markerBin] * scale) + offset;
        if (x < spectrumRect.left || x > spectrumRect.right) {
            return;
        }

        String frequencyLabel = getFrequencyLabel(markerBin);
        stubStyle.outlinePaint.setTextAlign(Paint.Align.CENTER);
        stubStyle.textPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(frequencyLabel, x, stubBaseline, stubStyle.outlinePaint);
        canvas.drawText(frequencyLabel, x, stubBaseline, stubStyle.textPaint);
        if (y < spectrumRect.top || y > spectrumRect.bottom) {
            return;
        }

        this.formatBuffer.setLength(0);
        this.decibelFormat.format(values[markerBin], this.formatBuffer, FIELD_POSITION);
        String decibelLabel = this.formatBuffer.toString();
        stubStyle.outlinePaint.setTextAlign(Paint.Align.RIGHT);
        stubStyle.textPaint.setTextAlign(Paint.Align.RIGHT);
        canvas.drawText(
                decibelLabel, stubX, y + stubVerticalOffset, stubStyle.outlinePaint);
        canvas.drawText(decibelLabel, stubX, y + stubVerticalOffset, stubStyle.textPaint);

        String frequencyText = frequencyLabel + " Hz";
        canvas.drawText(
                frequencyText, x, y - firstLabelOffset, labelStyle.outlinePaint);
        canvas.drawText(frequencyText, x, y - firstLabelOffset, labelStyle.textPaint);
        String decibelText = decibelLabel + " dB";
        canvas.drawText(decibelText, x, y - secondLabelOffset, labelStyle.outlinePaint);
        canvas.drawText(decibelText, x, y - secondLabelOffset, labelStyle.textPaint);
    }

    private void drawPeakMarkerReadouts(Canvas canvas, float scale, float offset, float[] values) {
        PeakBinCollector peakMarkers = this.peakMarkers;
        if (peakMarkers.getCapacity() == 0) {
            return;
        }
        Rect spectrumRect = this.spectrumRect;
        MarkerLabelStyle labelStyle = this.peakLabelStyle;
        MarkerStubStyle stubStyle = this.peakStubStyle;
        float firstLabelOffset =
                this.peakMarkerStyle.radius + labelStyle.fontMetrics.descent;
        float secondLabelOffset = labelStyle.lineHeight + firstLabelOffset;
        float stubBaseline =
                (stubStyle.fontMetrics.leading / 2.0f)
                        + spectrumRect.bottom
                        + (-stubStyle.fontMetrics.ascent);
        stubStyle.outlinePaint.setTextAlign(Paint.Align.CENTER);
        stubStyle.textPaint.setTextAlign(Paint.Align.CENTER);

        PeakBinCollector.PeakIterator iterator = peakMarkers.iterator();
        while (iterator.hasNext()) {
            int bin = iterator.next().intValue();
            float x = this.spectrumLinePoints[(bin * 4) + 2];
            float y = (values[bin] * scale) + offset;
            if (x < spectrumRect.left || x > spectrumRect.right) {
                continue;
            }
            String frequencyLabel = getFrequencyLabel(bin);
            canvas.drawText(frequencyLabel, x, stubBaseline, stubStyle.outlinePaint);
            canvas.drawText(frequencyLabel, x, stubBaseline, stubStyle.textPaint);
            if (y < spectrumRect.top || y > spectrumRect.bottom) {
                continue;
            }
            this.formatBuffer.setLength(0);
            this.decibelFormat.format(values[bin], this.formatBuffer, FIELD_POSITION);
            String decibelLabel = this.formatBuffer.toString();
            String frequencyText = frequencyLabel + " Hz";
            canvas.drawText(
                    frequencyText, x, y - firstLabelOffset, labelStyle.outlinePaint);
            canvas.drawText(frequencyText, x, y - firstLabelOffset, labelStyle.textPaint);
            String decibelText = decibelLabel + " dB";
            canvas.drawText(
                    decibelText, x, y - secondLabelOffset, labelStyle.outlinePaint);
            canvas.drawText(decibelText, x, y - secondLabelOffset, labelStyle.textPaint);
        }
    }

    private void drawPeakMarkerDots(Canvas canvas, float scale, float offset, float[] values) {
        PeakBinCollector peakMarkers = this.peakMarkers;
        if (peakMarkers.getCapacity() == 0) {
            return;
        }
        MarkerStyle markerStyle = this.peakMarkerStyle;
        Rect spectrumRect = this.spectrumRect;
        PeakBinCollector.PeakIterator iterator = peakMarkers.iterator();
        while (iterator.hasNext()) {
            int bin = iterator.next().intValue();
            float x = this.spectrumLinePoints[(bin * 4) + 2];
            float y = (values[bin] * scale) + offset;
            if (x >= spectrumRect.left
                    && x <= spectrumRect.right
                    && y >= spectrumRect.top
                    && y <= spectrumRect.bottom) {
                canvas.drawCircle(x, y, markerStyle.radius, markerStyle.paint);
            }
        }
    }

    private void drawTraceLines(
            Canvas canvas, float scale, float offset, float[] values, LineStyle lineStyle) {
        Rect spectrumRect = this.spectrumRect;
        int bottom = spectrumRect.bottom;
        int height = spectrumRect.height();
        float[] linePoints = this.spectrumLinePoints;
        float previousY = bottom - 1;
        for (int index = 0; index < values.length; index++) {
            float y = (values[index] * scale) + offset;
            if (y == Float.POSITIVE_INFINITY) {
                y = bottom + height;
            }
            int pointIndex = index * 4;
            if (linePoints[pointIndex] == linePoints[pointIndex + 2]) {
                previousY = y;
            }
            linePoints[pointIndex + 1] = previousY;
            linePoints[pointIndex + 3] = y;
            previousY = y;
        }
        canvas.save();
        canvas.clipRect(spectrumRect);
        canvas.drawLines(linePoints, lineStyle.paint);
        canvas.restore();
    }

    private void drawWaterfall(Canvas canvas) {
        Rect waterfallRect = this.waterfallRect;
        canvas.save();
        canvas.clipRect(waterfallRect);
        synchronized (this.waterfallLock) {
            Bitmap[] bitmaps = this.waterfallBitmaps;
            if (bitmaps != null) {
                int bitmapIndex = this.waterfallBitmapIndex;
                int y = waterfallRect.top - this.waterfallRowIndex;
                while (true) {
                    Bitmap bitmap = bitmaps[bitmapIndex];
                    canvas.drawBitmap(bitmap, waterfallRect.left, y, (Paint) null);
                    if (y >= waterfallRect.bottom) {
                        break;
                    }
                    bitmapIndex++;
                    if (bitmapIndex == bitmaps.length) {
                        bitmapIndex = 0;
                    }
                    y += bitmap.getHeight();
                }
            }
        }
        canvas.restore();
    }

    private void drawMarkerCursor(Canvas canvas) {
        int markerBin = this.markerBin;
        if (markerBin <= 0) {
            return;
        }
        Rect waterfallRect = this.waterfallRect;
        float x;
        synchronized (this.waterfallLock) {
            x = waterfallRect.left + this.waterfallColumns[(markerBin * 2) + 1];
        }
        float innerStrokeWidth = this.markerInnerPaint.getStrokeWidth();
        float outerStrokeWidth =
                ((this.markerInnerPaint.getStrokeWidth() * 3.0f)
                                + this.markerOuterPaint.getStrokeWidth())
                        / 2.0f;
        canvas.save();
        canvas.clipRect(waterfallRect);
        canvas.drawLine(
                x - outerStrokeWidth,
                waterfallRect.top,
                x - outerStrokeWidth,
                waterfallRect.bottom,
                this.markerOuterPaint);
        canvas.drawLine(
                x - innerStrokeWidth,
                waterfallRect.top,
                x - innerStrokeWidth,
                waterfallRect.bottom,
                this.markerInnerPaint);
        canvas.drawLine(
                x + innerStrokeWidth,
                waterfallRect.top,
                x + innerStrokeWidth,
                waterfallRect.bottom,
                this.markerInnerPaint);
        canvas.drawLine(
                x + outerStrokeWidth,
                waterfallRect.top,
                x + outerStrokeWidth,
                waterfallRect.bottom,
                this.markerOuterPaint);
        canvas.restore();
    }

    private static int findNearestBin(float[] frequencies, float frequency) {
        int index = Arrays.binarySearch(frequencies, frequency);
        if (index < 0) {
            index = -(index + 1);
        }
        if (index >= frequencies.length) {
            index = frequencies.length - 1;
        }
        if (index == 0) {
            return index;
        }
        int lowerIndex = index - 1;
        return frequency - frequencies[lowerIndex]
                        < frequencies[index] - frequency
                ? lowerIndex
                : index;
    }

    private String getFrequencyLabel(int index) {
        String[] labels = this.frequencyLabels;
        String label = labels[index];
        if (label != null) {
            return label;
        }
        this.formatBuffer.setLength(0);
        this.frequencyFormat.format(
                this.frequencies[index], this.formatBuffer, FIELD_POSITION);
        label = this.formatBuffer.toString();
        labels[index] = label;
        return label;
    }

    private void setXAxisRange(float xMin, float xMax) {
        this.xAxisMin = xMin;
        this.xAxisMax = xMax;
        float minLimit = this.xAxisMinLimit;
        float maxLimit = this.xAxisMaxLimit;
        if (xMin < minLimit) {
            this.xAxisMin = minLimit;
        } else if (xMin > maxLimit) {
            this.xAxisMin = maxLimit;
        }
        if (xMax < minLimit) {
            this.xAxisMax = minLimit;
        } else if (xMax > maxLimit) {
            this.xAxisMax = maxLimit;
        }
        float clampedMin = this.xAxisMin;
        float clampedMax = this.xAxisMax;
        if (clampedMin == clampedMax) {
            if (clampedMin - minLimit > maxLimit - clampedMax) {
                this.xAxisMin = Math.nextAfter(clampedMin, Double.NEGATIVE_INFINITY);
            } else {
                this.xAxisMax = Math.nextAfter(clampedMax, Double.POSITIVE_INFINITY);
            }
        }
        this.xAxisMinLog = (float) Math.log10(this.xAxisMin);
        float maxLog = (float) Math.log10(this.xAxisMax);
        this.xAxisMaxLog = maxLog;
        float minLog = this.xAxisMinLog;
        if (minLog == maxLog) {
            if (minLog - this.xAxisMinLogLimit > this.xAxisMaxLogLimit - maxLog) {
                float nextMinLog = Math.nextAfter(minLog, Double.NEGATIVE_INFINITY);
                this.xAxisMinLog = nextMinLog;
                this.xAxisMin = (float) Math.pow(10.0d, nextMinLog);
            } else {
                float nextMaxLog = Math.nextAfter(maxLog, Double.POSITIVE_INFINITY);
                this.xAxisMaxLog = nextMaxLog;
                this.xAxisMax = (float) Math.pow(10.0d, nextMaxLog);
            }
        }
    }

    private void setYAxisRange(float yMin, float yMax) {
        this.yAxisMin = yMin;
        this.yAxisMax = yMax;
        float minLimit = this.yAxisMinLimit;
        float maxLimit = this.yAxisMaxLimit;
        if (yMin < minLimit) {
            this.yAxisMin = minLimit;
        } else if (yMin > maxLimit) {
            this.yAxisMin = maxLimit;
        }
        if (yMax < minLimit) {
            this.yAxisMax = minLimit;
        } else if (yMax > maxLimit) {
            this.yAxisMax = maxLimit;
        }
        float clampedMin = this.yAxisMin;
        float clampedMax = this.yAxisMax;
        if (clampedMin == clampedMax) {
            if (clampedMin - minLimit > maxLimit - clampedMax) {
                this.yAxisMin = Math.nextAfter(clampedMin, Double.NEGATIVE_INFINITY);
            } else {
                this.yAxisMax = Math.nextAfter(clampedMax, Double.POSITIVE_INFINITY);
            }
        }
    }

    private void renderBackground() {
        GridStyle gridStyle = this.gridStyle;
        AxisLabelStyle axisStyle = this.axisLabelStyle;
        Canvas canvas = this.backgroundCanvas;
        canvas.drawColor(Color.BLACK);

        Rect spectrumRect = this.spectrumRect;
        int left = spectrumRect.left;
        int top = spectrumRect.top;
        int right = spectrumRect.right;
        int bottom = spectrumRect.bottom;
        int width = spectrumRect.width();
        int height = spectrumRect.height();

        float xMin = this.xAxisMin;
        float xMax = this.xAxisMax;
        boolean logarithmic = this.logarithmicXAxis;
        float axisXMin = logarithmic ? this.xAxisMinLog : xMin;
        float axisXMax = logarithmic ? this.xAxisMaxLog : xMax;

        int integerDigits = AxisTickProvider.integerDigits(xMin, xMax);
        int fractionDigits = 0;
        float majorXTickSpacing;
        while (true) {
            majorXTickSpacing =
                    (width * 0.3f) / (((integerDigits + fractionDigits) + 0.5f) * axisStyle.zeroWidth);
            if (AxisTickProvider.decimalPlacesForSpacing(xMin, xMax, majorXTickSpacing)
                    <= fractionDigits) {
                break;
            }
            fractionDigits++;
        }
        float minorXTickSpacing = majorXTickSpacing * 5.0f;

        this.frequencyFormat.setGroupingUsed(false);
        this.frequencyFormat.setMaximumFractionDigits(fractionDigits);
        Arrays.fill(this.frequencyLabels, (Object) null);

        float yMin = this.yAxisMin;
        float yMax = this.yAxisMax;
        float majorYTickSpacing = (height * 0.3f) / axisStyle.lineHeight;
        float minorYTickSpacing = majorYTickSpacing * 5.0f;
        int decibelFractionDigits =
                AxisTickProvider.decimalPlacesForSpacing(yMin, yMax, majorYTickSpacing);
        this.decibelFormat.setGroupingUsed(false);
        this.decibelFormat.setMaximumFractionDigits(decibelFractionDigits);
        String decibelUnit = "dB";

        float xScale = (width - 1) / (axisXMax - axisXMin);
        float xOffset = (-axisXMin) * xScale;
        float yScale = (height - 1) / (yMin - yMax);
        float yOffset = (-yMax) * yScale;

        if (height > 0) {
            canvas.save();
            canvas.clipRect(spectrumRect);

            AxisTickProvider minorXTicks = logarithmic
                    ? AxisTickProvider.forLogarithmicRange(
                            axisXMin, axisXMax, minorXTickSpacing, true)
                    : AxisTickProvider.forLinearRange(axisXMin, axisXMax, minorXTickSpacing);
            for (float tick : minorXTicks) {
                if (tick < axisXMin) {
                    continue;
                }
                if (tick > axisXMax) {
                    break;
                }
                float x = left + (tick * xScale) + xOffset;
                canvas.drawLine(x, top, x, bottom, gridStyle.minorPaint);
            }

            for (float tick : AxisTickProvider.forLinearRange(yMin, yMax, minorYTickSpacing)) {
                if (tick < yMin) {
                    continue;
                }
                if (tick > yMax) {
                    break;
                }
                float y = top + (tick * yScale) + yOffset;
                canvas.drawLine(left, y, right, y, gridStyle.minorPaint);
            }
            canvas.restore();

            AxisTickProvider majorXTicks = logarithmic
                    ? AxisTickProvider.forLogarithmicRange(
                            axisXMin, axisXMax, majorXTickSpacing, false)
                    : AxisTickProvider.forLinearRange(axisXMin, axisXMax, majorXTickSpacing);
            axisStyle.textPaint.setTextAlign(Paint.Align.CENTER);
            float xLabelBaseline = bottom + (-axisStyle.fontMetrics.ascent);
            for (float tick : majorXTicks) {
                if (tick < axisXMin) {
                    continue;
                }
                if (tick > axisXMax) {
                    break;
                }
                float frequency = logarithmic ? (float) Math.pow(10.0d, tick) : tick;
                this.formatBuffer.setLength(0);
                this.frequencyFormat.format(frequency, this.formatBuffer, FIELD_POSITION);
                String label = this.formatBuffer.toString();
                float x = left + (tick * xScale) + xOffset;
                canvas.save();
                canvas.clipRect(spectrumRect);
                canvas.drawLine(x, top, x, bottom, gridStyle.majorPaint);
                canvas.restore();
                canvas.drawText(label, x, xLabelBaseline, axisStyle.textPaint);
            }

            axisStyle.outlinePaint.setTextAlign(Paint.Align.RIGHT);
            axisStyle.textPaint.setTextAlign(Paint.Align.RIGHT);
            canvas.drawText("Hz", right, xLabelBaseline, axisStyle.outlinePaint);
            canvas.drawText("Hz", right, xLabelBaseline, axisStyle.textPaint);

            axisStyle.textPaint.setTextAlign(Paint.Align.RIGHT);
            float yLabelX = left - (axisStyle.zeroWidth / 3.0f);
            for (float tick : AxisTickProvider.forLinearRange(yMin, yMax, majorYTickSpacing)) {
                if (tick < yMin) {
                    continue;
                }
                if (tick > yMax) {
                    break;
                }
                this.formatBuffer.setLength(0);
                this.decibelFormat.format(tick, this.formatBuffer, FIELD_POSITION);
                String label = this.formatBuffer.toString();
                float y = top + (tick * yScale) + yOffset;
                canvas.save();
                canvas.clipRect(spectrumRect);
                canvas.drawLine(left, y, right, y, gridStyle.majorPaint);
                canvas.restore();
                canvas.drawText(
                        label,
                        yLabelX,
                        y + ((-axisStyle.fontMetrics.ascent) / 2.0f),
                        axisStyle.textPaint);
            }

            axisStyle.outlinePaint.setTextAlign(Paint.Align.RIGHT);
            axisStyle.textPaint.setTextAlign(Paint.Align.RIGHT);
            float decibelBaseline = top + (-axisStyle.fontMetrics.ascent);
            canvas.drawText(decibelUnit, yLabelX, decibelBaseline, axisStyle.outlinePaint);
            canvas.drawText(decibelUnit, yLabelX, decibelBaseline, axisStyle.textPaint);
        }

        Rect waterfallRect = this.waterfallRect;
        int waterfallTop = waterfallRect.top;
        int waterfallBottom = waterfallRect.bottom;
        int waterfallHeight = waterfallRect.height();
        if (waterfallHeight > 0) {
            int[] palette = WATERFALL_PALETTE;
            int lastColorIndex = palette.length - 1;
            float waterfallScale = (waterfallHeight - 1) / (yMin - yMax);
            float waterfallOffset = (-yMax) * waterfallScale;
            float colorScale = lastColorIndex / (yMax - yMin);
            float colorOffset = (-yMin) * colorScale;
            float waterfallTickSpacing = (waterfallHeight * 0.8f) / axisStyle.lineHeight;

            AxisTickProvider waterfallTicks =
                    AxisTickProvider.forLinearRange(yMin, yMax, waterfallTickSpacing);
            axisStyle.textPaint.setTextAlign(Paint.Align.RIGHT);
            Paint tickPaint = new Paint(axisStyle.textPaint);
            float yLabelX = left - (axisStyle.zeroWidth / 3.0f);
            for (float tick : waterfallTicks) {
                if (tick < yMin) {
                    continue;
                }
                if (tick > yMax) {
                    break;
                }
                this.formatBuffer.setLength(0);
                this.decibelFormat.format(tick, this.formatBuffer, FIELD_POSITION);
                String label = this.formatBuffer.toString();
                int colorIndex = (int) ((tick * colorScale) + colorOffset + 0.5f);
                if (colorIndex < 0) {
                    colorIndex = 0;
                } else if (colorIndex > lastColorIndex) {
                    colorIndex = lastColorIndex;
                }
                tickPaint.setColor(palette[colorIndex]);
                canvas.drawText(
                        label,
                        yLabelX,
                        waterfallTop
                                + (tick * waterfallScale)
                                + waterfallOffset
                                + ((-axisStyle.fontMetrics.ascent) / 2.0f),
                        tickPaint);
            }

            axisStyle.outlinePaint.setTextAlign(Paint.Align.RIGHT);
            axisStyle.textPaint.setTextAlign(Paint.Align.RIGHT);
            float decibelBaseline =
                    waterfallBottom - axisStyle.fontMetrics.descent;
            canvas.drawText(decibelUnit, yLabelX, decibelBaseline, axisStyle.outlinePaint);
            canvas.drawText(decibelUnit, yLabelX, decibelBaseline, axisStyle.textPaint);
        }
    }

    public float[] setSpectrum(float[] newSpectrum) {
        if (newSpectrum == null) {
            throw new IllegalArgumentException("must not be null");
        }
        synchronized (this.spectrumLock) {
            float[] previousSpectrum = this.spectrumValues;
            if (newSpectrum.length != previousSpectrum.length) {
                return newSpectrum;
            }
            this.spectrumValues = newSpectrum;
            float[] maxHold = this.maxHoldValues;
            if (maxHold != null) {
                SpectrumMath.maximum(newSpectrum, maxHold, maxHold);
            }
            updateWaterfallRow(newSpectrum);
            postInvalidate();
            return previousSpectrum;
        }
    }

    @Override // org.intoorbit.spectrum.input.DragGestureDetector.Listener
    public void onTap(DragGestureDetector detector) {
        if (markerLocked && !selectingSecondaryMarker) {
            return;
        }
        Rect spectrumRect = this.spectrumRect;
        if (spectrumRect == null) {
            return;
        }
        boolean logarithmic = this.logarithmicXAxis;
        float axisMin = logarithmic ? this.xAxisMinLog : this.xAxisMin;
        float axisMax = logarithmic ? this.xAxisMaxLog : this.xAxisMax;
        int width = spectrumRect.width();
        float[] frequencies = this.frequencies;
        float scale = (width - 1) / (axisMax - axisMin);
        float offset = spectrumRect.left + ((-axisMin) * scale);
        float tapX = detector.getCurrentX();
        int selectedBin = findNearestBin(
                        frequencies,
                        logarithmic
                                ? (float) Math.pow(10.0d, (tapX - offset) / scale)
                                : (tapX - offset) / scale);
        if (selectingSecondaryMarker) {
            secondaryMarkerBin = selectedBin;
            selectingSecondaryMarker = false;
        } else {
            setMarkerBin(selectedBin);
        }
        invalidate();
    }

    @Override // org.intoorbit.spectrum.input.DragGestureDetector.Listener
    public boolean onDrag(DragGestureDetector detector) {
        onTap(detector);
        return true;
    }

    @Override // org.intoorbit.spectrum.input.ScaleGestureDetector.Listener
    public void onScaleCancel(ScaleGestureDetector detector) {
    }

    @Override // org.intoorbit.spectrum.input.ScaleGestureDetector.Listener
    public boolean onScaleBegin(ScaleGestureDetector detector) {
        Rect spectrumRect = this.spectrumRect;
        Rect waterfallRect = this.waterfallRect;
        float currentSpanX = detector.getCurrentSpanX();
        float currentSpanY = detector.getCurrentSpanY();
        boolean horizontalScale =
                currentSpanX > this.touchSlop && currentSpanX > currentSpanY * 2.0f;
        this.scaleHorizontal = horizontalScale;
        boolean verticalScale =
                currentSpanY > this.touchSlop && currentSpanY > 2.0f * currentSpanX;
        this.scaleVertical = verticalScale;
        boolean gesture = horizontalScale || verticalScale;
        if (!gesture) {
            float gestureStartSpanX = detector.getGestureStartSpanX();
            float gestureStartSpanY = detector.getGestureStartSpanY();
            boolean spanChangedX =
                    Math.abs(currentSpanX - gestureStartSpanX) > this.touchSlop * 2;
            this.scaleHorizontal = spanChangedX;
            boolean spanChangedY =
                    Math.abs(currentSpanY - gestureStartSpanY) > this.touchSlop * 2;
            this.scaleVertical = spanChangedY;
            gesture = spanChangedX || spanChangedY;
        }
        float gestureStartFocusX = detector.getGestureStartFocusX();
        float gestureStartFocusY = detector.getGestureStartFocusY();
        if (!gesture) {
            float initialFocusX = detector.getInitialFocusX();
            float initialFocusY = detector.getInitialFocusY();
            this.panHorizontal =
                    Math.abs(initialFocusX - gestureStartFocusX) > this.touchSlop;
            this.panVertical =
                    Math.abs(initialFocusY - gestureStartFocusY) > this.touchSlop;
            gesture = this.panHorizontal || this.panVertical;
        }
        if (gesture) {
            if (this.logarithmicXAxis) {
                this.gestureStartXAxisMin = this.xAxisMinLog;
                this.gestureStartXAxisMax = this.xAxisMaxLog;
            } else {
                this.gestureStartXAxisMin = this.xAxisMin;
                this.gestureStartXAxisMax = this.xAxisMax;
            }
            this.gestureStartYAxisMin = this.yAxisMin;
            this.gestureStartYAxisMax = this.yAxisMax;
            int focusX = (int) (gestureStartFocusX + 0.5f);
            int focusY = (int) (gestureStartFocusY + 0.5f);
            if (spectrumRect.contains(focusX, focusY)) {
                this.gestureStartRect = spectrumRect;
            } else {
                if (!waterfallRect.contains(focusX, focusY)) {
                    return false;
                }
                this.gestureStartRect = waterfallRect;
            }
        }
        return gesture;
    }

    @Override // org.intoorbit.spectrum.input.DragGestureDetector.Listener
    public boolean onDragBegin(DragGestureDetector detector) {
        return Math.abs(detector.getTouchStartX() - detector.getCurrentX())
                > ((float) (this.touchSlop * 2));
    }

    @Override // org.intoorbit.spectrum.input.ScaleGestureDetector.Listener
    public void onScaleEnd(ScaleGestureDetector detector) {
    }

    @Override // org.intoorbit.spectrum.input.ScaleGestureDetector.Listener
    public boolean onScale(ScaleGestureDetector detector) {
        Rect gestureRect = this.gestureStartRect;
        int left = gestureRect.left;
        int top = gestureRect.top;
        int width = gestureRect.width();
        int height = gestureRect.height();
        float initialFocusX = detector.getInitialFocusX();
        float currentFocusX = detector.getCurrentFocusX();
        float initialFocusFractionX = (initialFocusX - left) / width;
        float currentFocusFractionX =
                Math.abs(currentFocusX - initialFocusX) > this.touchSlop * 1.5f
                        ? (currentFocusX - left) / width
                        : initialFocusFractionX;
        float spanScaleX;
        if (this.scaleHorizontal) {
            float initialSpanX = detector.getInitialSpanX();
            float currentSpanX = detector.getCurrentSpanX();
            if (Math.abs(currentSpanX - initialSpanX) > this.touchSlop * 1.5f) {
                spanScaleX = initialSpanX / currentSpanX;
            } else {
                spanScaleX = 1.0f;
            }
        } else {
            spanScaleX = 1.0f;
        }
        float startXAxisMax = this.gestureStartXAxisMax;
        float startXAxisMin = this.gestureStartXAxisMin;
        float xSpan = startXAxisMax - startXAxisMin;
        float focusXValue = startXAxisMin + (initialFocusFractionX * xSpan);
        float scaledXSpan = spanScaleX * xSpan;
        float newXMin = focusXValue - (scaledXSpan * currentFocusFractionX);
        float newXMax = focusXValue + ((1.0f - currentFocusFractionX) * scaledXSpan);
        boolean logarithmic = this.logarithmicXAxis;
        float xMinLimit;
        float xMaxLimit;
        if (logarithmic) {
            xMinLimit = this.xAxisMinLogLimit;
            xMaxLimit = this.xAxisMaxLogLimit;
        } else {
            xMinLimit = this.xAxisMinLimit;
            xMaxLimit = this.xAxisMaxLimit;
        }
        if (newXMin < xMinLimit) {
            float shift = (currentFocusFractionX - initialFocusFractionX) * xSpan;
            float distance = xMinLimit - newXMin;
            if (shift > distance) {
                shift = distance;
            }
            newXMin += shift;
            newXMax += shift;
        }
        if (newXMax > xMaxLimit) {
            float shift = (currentFocusFractionX - initialFocusFractionX) * xSpan;
            float distance = xMaxLimit - newXMax;
            if (shift < distance) {
                shift = distance;
            }
            newXMin += shift;
            newXMax += shift;
        }
        double minMargin = newXMin - xMinLimit;
        double minSpan = ((double) scaledXSpan) * 0.01d;
        if (minMargin >= minSpan) {
            xMinLimit = newXMin;
        }
        if (xMaxLimit - newXMax >= minSpan) {
            xMaxLimit = newXMax;
        }
        if (logarithmic) {
            xMinLimit = (float) Math.pow(10.0d, xMinLimit);
            xMaxLimit = (float) Math.pow(10.0d, xMaxLimit);
        }
        if (xMinLimit < xMaxLimit) {
            setXAxisRange(xMinLimit, xMaxLimit);
        }

        float initialFocusY = detector.getInitialFocusY();
        float currentFocusY = detector.getCurrentFocusY();
        float initialFocusFractionY = 1.0f - ((initialFocusY - top) / height);
        float currentFocusFractionY =
                Math.abs(currentFocusY - initialFocusY) > this.touchSlop * 1.5f
                        ? 1.0f - ((currentFocusY - top) / height)
                        : initialFocusFractionY;
        float spanScaleY;
        if (this.scaleVertical) {
            float initialSpanY = detector.getInitialSpanY();
            float currentSpanY = detector.getCurrentSpanY();
            if (Math.abs(currentSpanY - initialSpanY) > this.touchSlop * 1.5f) {
                spanScaleY = initialSpanY / currentSpanY;
            } else {
                spanScaleY = 1.0f;
            }
        } else {
            spanScaleY = 1.0f;
        }
        float startYAxisMax = this.gestureStartYAxisMax;
        float startYAxisMin = this.gestureStartYAxisMin;
        float ySpan = startYAxisMax - startYAxisMin;
        float focusYValue = startYAxisMin + (initialFocusFractionY * ySpan);
        float scaledYSpan = spanScaleY * ySpan;
        float newYMin = focusYValue - (scaledYSpan * currentFocusFractionY);
        float newYMax = focusYValue + ((1.0f - currentFocusFractionY) * scaledYSpan);
        float yMinLimit = this.yAxisMinLimit;
        float yMaxLimit = this.yAxisMaxLimit;
        if (newYMin < yMinLimit) {
            float shift = (currentFocusFractionY - initialFocusFractionY) * ySpan;
            float distance = yMinLimit - newYMin;
            if (shift > distance) {
                shift = distance;
            }
            newYMin += shift;
            newYMax += shift;
        }
        if (newYMax > yMaxLimit) {
            float shift = (currentFocusFractionY - initialFocusFractionY) * ySpan;
            float distance = yMaxLimit - newYMax;
            if (shift < distance) {
                shift = distance;
            }
            newYMin += shift;
            newYMax += shift;
        }
        double yMinMargin = newYMin - yMinLimit;
        double yMinSpan = ((double) scaledYSpan) * 0.01d;
        if (yMinMargin >= yMinSpan) {
            yMinLimit = newYMin;
        }
        if (yMaxLimit - newYMax >= yMinSpan) {
            yMaxLimit = newYMax;
        }
        if (yMinLimit < yMaxLimit) {
            setYAxisRange(yMinLimit, yMaxLimit);
        }
        this.backgroundValid = false;
        buildSpectrumSegments();
        buildWaterfallColumns();
        invalidate();
        OnAxesChangedListener listener = this.axesChangedListener;
        if (listener == null) {
            return true;
        }
        listener.onAxesChanged(this, this.xAxisMin, this.xAxisMax, this.yAxisMin, this.yAxisMax);
        return true;
    }

    public int getGridMajorColor() {
        return this.gridStyle.majorColor;
    }

    public ExportSnapshot getExportSnapshot() {
        synchronized (this.spectrumLock) {
            if (this.frequencies == null || this.spectrumValues == null) {
                return null;
            }
            return new ExportSnapshot(
                    Arrays.copyOf(this.frequencies, this.frequencies.length),
                    Arrays.copyOf(this.spectrumValues, this.spectrumValues.length),
                    this.maxHoldValues == null
                            ? null
                            : Arrays.copyOf(this.maxHoldValues, this.maxHoldValues.length),
                    this.markerBin,
                    this.secondaryMarkerBin,
                    this.xAxisMin,
                    this.xAxisMax,
                    this.yAxisMin,
                    this.yAxisMax,
                    this.logarithmicXAxis);
        }
    }

    public Bitmap getWaterfallSnapshot() {
        Rect rect = this.waterfallRect;
        if (rect == null || rect.width() <= 0 || rect.height() <= 0) {
            return null;
        }
        Bitmap full = Bitmap.createBitmap(getWidth(), getHeight(), Bitmap.Config.ARGB_8888);
        try {
            draw(new Canvas(full));
            return Bitmap.createBitmap(full, rect.left, rect.top, rect.width(), rect.height());
        } finally {
            full.recycle();
        }
    }

    public int getGridMinorColor() {
        return this.gridStyle.minorColor;
    }

    public int getMarkerBin() {
        return this.markerBin;
    }

    public int getSecondaryMarkerBin() {
        return secondaryMarkerBin;
    }

    public boolean isMarkerLocked() {
        return markerLocked;
    }

    public void setMarkerLocked(boolean locked) {
        markerLocked = locked;
    }

    public void beginSecondaryMarkerSelection() {
        selectingSecondaryMarker = true;
    }

    public void clearSecondaryMarker() {
        secondaryMarkerBin = -1;
        selectingSecondaryMarker = false;
        postInvalidate();
    }

    public MarkerDifference getMarkerDifference() {
        synchronized (spectrumLock) {
            if (markerBin < 0 || secondaryMarkerBin < 0) {
                return null;
            }
            return new MarkerDifference(
                    frequencies[secondaryMarkerBin] - frequencies[markerBin],
                    spectrumValues[secondaryMarkerBin] - spectrumValues[markerBin]);
        }
    }

    public MarkerReading getMarkerReading() {
        synchronized (this.spectrumLock) {
            int bin = this.markerBin;
            if (bin < 0 || this.frequencies == null || this.spectrumValues == null
                    || bin >= this.frequencies.length || bin >= this.spectrumValues.length) {
                return null;
            }
            return new MarkerReading(bin, this.frequencies[bin], this.spectrumValues[bin]);
        }
    }

    public int getMarkerColor() {
        return this.markerStyle.color;
    }

    public int getMarkerLabelTextColor() {
        return this.markerLabelStyle.textColor;
    }

    public float getMarkerLabelTextSize() {
        return this.markerLabelStyle.textSize;
    }

    public int getMarkerStubTextColor() {
        return this.markerStubStyle.textColor;
    }

    public float getMarkerStubTextSize() {
        return this.markerStubStyle.textSize;
    }

    public boolean getMaxHoldTraceEnabled() {
        boolean enabled;
        synchronized (this.spectrumLock) {
            enabled = this.maxHoldValues != null;
        }
        return enabled;
    }

    public int getPeakMarkerColor() {
        return this.peakMarkerStyle.color;
    }

    public int getPeakMarkerCount() {
        return this.peakMarkers.getCapacity();
    }

    public int getPeakMarkerLabelTextColor() {
        return this.peakLabelStyle.textColor;
    }

    public float getPeakMarkerLabelTextSize() {
        return this.peakLabelStyle.textSize;
    }

    public int getPeakMarkerStubTextColor() {
        return this.peakStubStyle.textColor;
    }

    public float getPeakMarkerStubTextSize() {
        return this.peakStubStyle.textSize;
    }

    public int getPeakSpectrumColor() {
        return this.peakTraceStyle.color;
    }

    public int getSpectrumColor() {
        return this.spectrumTraceStyle.color;
    }

    public int getStubTextColor() {
        return this.axisLabelStyle.textColor;
    }

    public float getStubTextSize() {
        return this.axisLabelStyle.textSize;
    }

    public float getWaterfallHeightFraction() {
        return this.waterfallHeightFraction;
    }

    public float getXAxisMax() {
        return this.xAxisMax;
    }

    public float getXAxisMaxLimit() {
        return this.xAxisMaxLimit;
    }

    public float getXAxisMin() {
        return this.xAxisMin;
    }

    public float getXAxisMinLimit() {
        return this.xAxisMinLimit;
    }

    public boolean getXAxisScaleIsLog() {
        return this.logarithmicXAxis;
    }

    public float getYAxisMax() {
        return this.yAxisMax;
    }

    public float getYAxisMaxLimit() {
        return this.yAxisMaxLimit;
    }

    public float getYAxisMin() {
        return this.yAxisMin;
    }

    public float getYAxisMinLimit() {
        return this.yAxisMinLimit;
    }

    @Override // org.intoorbit.spectrum.input.DragGestureDetector.Listener
    public void onDragCancel(DragGestureDetector detector) {
    }

    @Override // org.intoorbit.spectrum.input.DragGestureDetector.Listener
    public void onDragEnd(DragGestureDetector detector) {
    }

    @Override // android.view.View
    protected void onDraw(Canvas canvas) {
        long drawTimeMillis = android.os.SystemClock.uptimeMillis();
        if (lastDrawTimeMillis > 0 && drawTimeMillis - lastDrawTimeMillis > 34) {
            delayedFrameCount++;
        }
        lastDrawTimeMillis = drawTimeMillis;
        renderedFrameCount++;
        super.onDraw(canvas);
        int width = canvas.getWidth();
        int height = canvas.getHeight();
        int sdkVersion = Build.VERSION.SDK_INT;
        if (sdkVersion >= 24 && sdkVersion < 28) {
            canvas.clipRect(0.0f, 0.0f, width, height, Region.Op.REPLACE);
        }
        if (this.backgroundBitmap != null) {
            if (!this.backgroundValid) {
                renderBackground();
                this.backgroundValid = true;
            }
            canvas.drawBitmap(this.backgroundBitmap, 0.0f, 0.0f, (Paint) null);
        }
        float yMin = this.yAxisMin;
        float yMax = this.yAxisMax;
        Rect spectrumRect = this.spectrumRect;
        int spectrumBottom = spectrumRect.bottom;
        int spectrumHeight = spectrumRect.height();
        int waterfallHeight = this.waterfallRect.height();
        float yScale = (-(spectrumHeight - 1)) / (yMax - yMin);
        float yOffset = (spectrumBottom - 1) + ((-yMin) * yScale);
        synchronized (this.spectrumLock) {
            float[] spectrum = this.spectrumValues;
            updatePeakMarkers(spectrum);
            if (spectrumHeight > 0) {
                float[] maxHold = this.maxHoldValues;
                if (maxHold != null) {
                    drawTraceLines(canvas, yScale, yOffset, maxHold, this.peakTraceStyle);
                }
                drawPeakMarkerDots(canvas, yScale, yOffset, spectrum);
                drawMarkerCrosshair(canvas, yScale, yOffset, spectrum);
                drawTraceLines(canvas, yScale, yOffset, spectrum, this.spectrumTraceStyle);
            }
            drawPeakMarkerReadouts(canvas, yScale, yOffset, spectrum);
            drawMarkerReadout(canvas, yScale, yOffset, spectrum);
            drawSecondaryMarker(canvas, yScale, yOffset, spectrum);
            MarkerDifference difference = getMarkerDifference();
            if (difference != null) {
                String differenceLabel = getResources().getString(
                        R.string.marker_delta, difference.frequencyHz, difference.decibel);
                float labelX = spectrumRect.right - 8.0f;
                float labelY = spectrumRect.top + differenceTextPaint.getTextSize() + 4.0f;
                canvas.drawText(differenceLabel, labelX, labelY, differenceOutlinePaint);
                canvas.drawText(differenceLabel, labelX, labelY, differenceTextPaint);
            }
        }
        if (waterfallHeight > 0) {
            drawWaterfall(canvas);
            drawMarkerCursor(canvas);
        }
    }

    public long getRenderedFrameCount() {
        return renderedFrameCount;
    }

    public long getDelayedFrameCount() {
        return delayedFrameCount;
    }

    @Override // android.view.View
    protected void onRestoreInstanceState(Parcelable state) {
        if (!(state instanceof SavedState)) {
            super.onRestoreInstanceState(state);
            return;
        }
        SavedState savedState = (SavedState) state;
        super.onRestoreInstanceState(savedState.getSuperState());
        float xMinLimit = savedState.xAxisMinLimit;
        this.xAxisMinLimit = xMinLimit;
        this.xAxisMaxLimit = savedState.xAxisMaxLimit;
        this.xAxisMinLogLimit = (float) Math.log10(xMinLimit);
        this.xAxisMaxLogLimit = (float) Math.log10(this.xAxisMaxLimit);
        float xMin = savedState.xAxisMin;
        this.xAxisMin = xMin;
        this.xAxisMax = savedState.xAxisMax;
        this.xAxisMinLog = (float) Math.log10(xMin);
        this.xAxisMaxLog = (float) Math.log10(this.xAxisMax);
        this.logarithmicXAxis = savedState.logarithmicXAxis;
        this.yAxisMinLimit = savedState.yAxisMinLimit;
        this.yAxisMaxLimit = savedState.yAxisMaxLimit;
        this.yAxisMin = savedState.yAxisMin;
        this.yAxisMax = savedState.yAxisMax;
        this.waterfallHeightFraction = savedState.waterfallHeightFraction;
        this.peakMarkers = new PeakBinCollector(savedState.peakMarkerCount);
        this.markerBin = savedState.markerBin;
        setFrequencies(savedState.frequencies, savedState.frequencyGroupIds);
        updatePlotRects();
        synchronized (this.spectrumLock) {
            this.spectrumValues = (float[]) savedState.spectrumValues.clone();
            float[] maxHold = savedState.maxHoldValues;
            this.maxHoldValues = maxHold == null ? null : (float[]) maxHold.clone();
        }
    }

    @Override // android.view.View
    protected Parcelable onSaveInstanceState() {
        SavedState savedState = new SavedState(super.onSaveInstanceState());
        savedState.xAxisMinLimit = this.xAxisMinLimit;
        savedState.xAxisMaxLimit = this.xAxisMaxLimit;
        savedState.xAxisMin = this.xAxisMin;
        savedState.xAxisMax = this.xAxisMax;
        savedState.logarithmicXAxis = this.logarithmicXAxis;
        savedState.yAxisMinLimit = this.yAxisMinLimit;
        savedState.yAxisMaxLimit = this.yAxisMaxLimit;
        savedState.yAxisMin = this.yAxisMin;
        savedState.yAxisMax = this.yAxisMax;
        savedState.waterfallHeightFraction = this.waterfallHeightFraction;
        savedState.frequencies = this.frequencies;
        savedState.frequencyGroupIds = this.frequencyGroupIds;
        synchronized (this.spectrumValues) {
            savedState.spectrumValues = (float[]) this.spectrumValues.clone();
            float[] maxHold = this.maxHoldValues;
            savedState.maxHoldValues = maxHold == null ? null : (float[]) maxHold.clone();
        }
        savedState.peakMarkerCount = this.peakMarkers.getCapacity();
        savedState.markerBin = this.markerBin;
        return savedState;
    }

    @Override // android.view.View
    protected void onSizeChanged(int width, int height, int oldWidth, int oldHeight) {
        super.onSizeChanged(width, height, oldWidth, oldHeight);
        Bitmap bitmap = this.backgroundBitmap;
        if (bitmap != null) {
            bitmap.recycle();
        }
        if (width <= 0 || height <= 0) {
            this.backgroundBitmap = null;
            this.backgroundCanvas = null;
        } else {
            this.backgroundBitmap =
                    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
            this.backgroundCanvas = new Canvas(this.backgroundBitmap);
            this.backgroundValid = false;
        }
        updatePlotRects();
    }

    @Override // android.view.View
    public boolean onTouchEvent(MotionEvent motionEvent) {
        this.dragDetector.onTouchEvent(motionEvent);
        this.scaleDetector.onTouchEvent(motionEvent);
        return true;
    }

    public void resetMaxHold() {
        synchronized (this.spectrumLock) {
            float[] maxHold = this.maxHoldValues;
            if (maxHold != null) {
                float[] spectrum = this.spectrumValues;
                System.arraycopy(spectrum, 0, maxHold, 0, spectrum.length);
            }
        }
        postInvalidate();
    }

    public void setGridMajorColor(int i) {
        this.gridStyle = new GridStyle(i, this.gridStyle.minorColor, this.gridStyle.getStrokeWidth());
        this.backgroundValid = false;
        postInvalidate();
    }

    public void setGridMinorColor(int i) {
        this.gridStyle = new GridStyle(this.gridStyle.majorColor, i, this.gridStyle.getStrokeWidth());
        this.backgroundValid = false;
        postInvalidate();
    }

    public void setMarkerBin(int bin) {
        if (bin >= -1) {
            float[] frequencies = this.frequencies;
            if (bin < frequencies.length) {
                if (this.markerBin == bin) {
                    return;
                }
                this.markerBin = bin;
                if (this.logarithmicXAxis && bin >= 0 && frequencies[bin] <= 0.0f) {
                    this.markerBin = -1;
                }
                if (this.markerBin < 0) {
                    secondaryMarkerBin = -1;
                    selectingSecondaryMarker = false;
                    markerLocked = false;
                }
                OnMarkerChangeListener listener = this.markerChangeListener;
                if (listener != null) {
                    listener.onMarkerChanged(this, this.markerBin);
                }
                postInvalidate();
                return;
            }
        }
        throw new IllegalArgumentException("out of range");
    }

    private void setSecondaryMarkerBin(int bin) {
        if (bin < 0 || bin >= frequencies.length) {
            throw new IllegalArgumentException("out of range");
        }
        secondaryMarkerBin = bin;
        postInvalidate();
    }

    public void setMarkerColor(int color) {
        this.markerStyle =
                new MarkerStyle(
                        this.markerStyle.radius, color, this.markerStyle.getStrokeWidth());
        postInvalidate();
    }

    public void setMarkerLabelTextColor(int color) {
        this.markerLabelStyle = new MarkerLabelStyle(color, this.markerLabelStyle.textSize);
        postInvalidate();
    }

    public void setMarkerLabelTextSize(float textSize) {
        if (textSize <= 0.0f) {
            throw new IllegalArgumentException("must be positive");
        }
        this.markerLabelStyle =
                new MarkerLabelStyle(this.markerLabelStyle.textColor, textSize);
        postInvalidate();
    }

    public void setMarkerStubTextColor(int color) {
        this.markerStubStyle = new MarkerStubStyle(color, this.markerStubStyle.textSize);
        postInvalidate();
    }

    public void setMarkerStubTextSize(float textSize) {
        if (textSize <= 0.0f) {
            throw new IllegalArgumentException("must be positive");
        }
        this.markerStubStyle =
                new MarkerStubStyle(this.markerStubStyle.textColor, textSize);
        postInvalidate();
    }

    public void setMaxHoldTraceEnabled(boolean enabled) {
        synchronized (this.spectrumLock) {
            if ((this.maxHoldValues != null) == enabled) {
                return;
            }
            this.maxHoldValues = enabled ? (float[]) this.spectrumValues.clone() : null;
            postInvalidate();
        }
    }

    public void setOnAxesChangedListener(OnAxesChangedListener listener) {
        this.axesChangedListener = listener;
    }

    public void setOnMarkerChangeListener(OnMarkerChangeListener listener) {
        this.markerChangeListener = listener;
    }

    public void setPeakMarkerColor(int color) {
        this.peakMarkerStyle =
                new MarkerStyle(
                        this.peakMarkerStyle.radius,
                        color,
                        this.peakMarkerStyle.getStrokeWidth());
        postInvalidate();
    }

    public void setPeakMarkerCount(int count) {
        if (count < 0) {
            throw new IllegalArgumentException("must be non-negative");
        }
        if (this.peakMarkers.getCapacity() == count) {
            return;
        }
        this.peakMarkers = new PeakBinCollector(count);
        postInvalidate();
    }

    public void setPeakMarkerLabelTextColor(int color) {
        this.peakLabelStyle = new MarkerLabelStyle(color, this.peakLabelStyle.textSize);
        postInvalidate();
    }

    public void setPeakMarkerLabelTextSize(float textSize) {
        if (textSize <= 0.0f) {
            throw new IllegalArgumentException("must be positive");
        }
        this.peakLabelStyle =
                new MarkerLabelStyle(this.peakLabelStyle.textColor, textSize);
        postInvalidate();
    }

    public void setPeakMarkerStubTextColor(int color) {
        this.peakStubStyle = new MarkerStubStyle(color, this.peakStubStyle.textSize);
        postInvalidate();
    }

    public void setPeakMarkerStubTextSize(float textSize) {
        if (textSize <= 0.0f) {
            throw new IllegalArgumentException("must be positive");
        }
        this.peakStubStyle =
                new MarkerStubStyle(this.peakStubStyle.textColor, textSize);
        postInvalidate();
    }

    public void setPeakSpectrumColor(int color) {
        this.peakTraceStyle = new LineStyle(color, this.peakTraceStyle.getStrokeWidth());
        postInvalidate();
    }

    public void setSpectrumColor(int color) {
        this.spectrumTraceStyle =
                new LineStyle(color, this.spectrumTraceStyle.getStrokeWidth());
        postInvalidate();
    }

    public void setStubTextColor(int color) {
        this.axisLabelStyle = new AxisLabelStyle(color, this.axisLabelStyle.textSize);
        this.backgroundValid = false;
        postInvalidate();
    }

    public void setStubTextSize(float textSize) {
        if (textSize <= 0.0f) {
            throw new IllegalArgumentException("must be positive");
        }
        this.axisLabelStyle = new AxisLabelStyle(this.axisLabelStyle.textColor, textSize);
        updatePlotRects();
        postInvalidate();
    }

    public void setWaterfallHeightFraction(float fraction) {
        if (fraction < 0.0f || fraction > 1.0f) {
            throw new IllegalArgumentException("must be in [0, 1]");
        }
        if (this.waterfallHeightFraction == fraction) {
            return;
        }
        this.waterfallHeightFraction = fraction;
        updatePlotRects();
        postInvalidate();
    }

    public void setXAxisScaleIsLog(boolean logarithmic) {
        if (logarithmic && this.xAxisMin <= 0.0f) {
            throw new IllegalArgumentException("invalid lower limit");
        }
        if (this.logarithmicXAxis == logarithmic) {
            return;
        }
        this.logarithmicXAxis = logarithmic;
        int markerBin = this.markerBin;
        if (logarithmic && markerBin >= 0 && this.frequencies[markerBin] <= 0.0f) {
            setMarkerBin(-1);
        }
        updatePlotRects();
        postInvalidate();
    }

    public void clearSpectrum() {
        synchronized (this.spectrumLock) {
            Arrays.fill(this.spectrumValues, Float.NEGATIVE_INFINITY);
        }
        postInvalidate();
    }

    public void setAxisLimits(
            float xMinLimit, float xMaxLimit, float yMinLimit, float yMaxLimit) {
        if (xMinLimit >= xMaxLimit) {
            throw new IllegalArgumentException("invalid span");
        }
        if (yMinLimit >= yMaxLimit) {
            throw new IllegalArgumentException("invalid span");
        }
        if (this.logarithmicXAxis && xMinLimit <= 0.0f) {
            throw new IllegalArgumentException("invalid lower limit");
        }
        this.xAxisMinLimit = xMinLimit;
        this.xAxisMaxLimit = xMaxLimit;
        this.xAxisMinLogLimit = (float) Math.log10(xMinLimit);
        float maxLogLimit = (float) Math.log10(this.xAxisMaxLimit);
        this.xAxisMaxLogLimit = maxLogLimit;
        if (this.xAxisMinLogLimit == maxLogLimit) {
            float nextMaxLogLimit =
                    Math.nextAfter(maxLogLimit, Double.POSITIVE_INFINITY);
            this.xAxisMaxLogLimit = nextMaxLogLimit;
            this.xAxisMaxLimit = (float) Math.pow(10.0d, nextMaxLogLimit);
        }
        this.yAxisMinLimit = yMinLimit;
        this.yAxisMaxLimit = yMaxLimit;
        setAxisRange(this.xAxisMin, this.xAxisMax, this.yAxisMin, this.yAxisMax);
    }

    public void setAxisRange(float xMin, float xMax, float yMin, float yMax) {
        setXAxisRange(xMin, xMax);
        setYAxisRange(yMin, yMax);
        this.backgroundValid = false;
        buildSpectrumSegments();
        buildWaterfallColumns();
        postInvalidate();
        OnAxesChangedListener listener = this.axesChangedListener;
        if (listener != null) {
            listener.onAxesChanged(this, this.xAxisMin, this.xAxisMax, this.yAxisMin, this.yAxisMax);
        }
    }

    public void setFrequencies(float[] frequencies, float[] groupIds) {
        if (frequencies == null) {
            throw new IllegalArgumentException("must not be null");
        }
        if (groupIds == null) {
            throw new IllegalArgumentException("must not be null");
        }
        if (frequencies.length != groupIds.length) {
            throw new IllegalArgumentException("must be of equal lengths");
        }
        if (Arrays.equals(this.frequencies, frequencies)
                && Arrays.equals(this.frequencyGroupIds, groupIds)) {
            return;
        }
        this.frequencies = frequencies;
        this.frequencyGroupIds = groupIds;
        synchronized (this.spectrumLock) {
            this.spectrumValues = new float[frequencies.length];
            clearSpectrum();
            if (this.maxHoldValues != null) {
                this.maxHoldValues = new float[this.spectrumValues.length];
            }
            resetMaxHold();
        }
        int markerBin = this.markerBin;
        if (markerBin >= frequencies.length) {
            setMarkerBin(-1);
        } else if (this.logarithmicXAxis
                && markerBin >= 0
                && frequencies[markerBin] <= 0.0f) {
            setMarkerBin(-1);
        }
        this.frequencyLabels = new String[frequencies.length];
        this.backgroundValid = false;
        buildSpectrumSegments();
        buildWaterfallColumns();
        postInvalidate();
    }

    public SpectrumView(Context context, AttributeSet attributeSet, int defStyleAttr) {
        super(context, attributeSet, defStyleAttr);
        this.xAxisMinLogLimit = 0.0f;
        this.xAxisMaxLogLimit = 1.0f;
        this.xAxisMinLimit = (float) Math.pow(10.0d, 0.0f);
        this.xAxisMaxLimit = (float) Math.pow(10.0d, this.xAxisMaxLogLimit);
        this.xAxisMinLog = 0.0f;
        this.xAxisMaxLog = 1.0f;
        this.xAxisMin = (float) Math.pow(10.0d, this.xAxisMinLogLimit);
        this.xAxisMax = (float) Math.pow(10.0d, this.xAxisMaxLogLimit);
        this.logarithmicXAxis = true;
        this.yAxisMinLimit = 0.0f;
        this.yAxisMaxLimit = 1.0f;
        this.yAxisMin = 0.0f;
        this.yAxisMax = 1.0f;
        this.frequencyFormat = new DecimalFormat();
        this.decibelFormat = new DecimalFormat();
        this.formatBuffer = new StringBuffer();
        this.spectrumLock = new Object();
        this.peakMarkers = new PeakBinCollector(0);
        this.markerBin = -1;
        this.secondaryMarkerBin = -1;
        this.waterfallLock = new Object();
        this.touchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
        this.dragDetector = new DragGestureDetector(context, this);
        this.scaleDetector = new ScaleGestureDetector(context, this);
        TypedArray attributes =
                context.obtainStyledAttributes(
                        attributeSet, SpectrumViewAttributes.SPECTRUM_VIEW_ATTRS, defStyleAttr, 0);
        Resources resources = getResources();
        float density = resources.getDisplayMetrics().density;
        float strokeWidth = Math.max(1.0f, density * 0.75f);
        this.gridStyle =
                new GridStyle(
                        attributes.getColor(14, resources.getColor(R.color.gray6)),
                        attributes.getColor(14, resources.getColor(R.color.gray3)),
                        strokeWidth);
        this.axisLabelStyle =
                new AxisLabelStyle(
                        attributes.getColor(14, resources.getColor(R.color.gray9)),
                        attributes.getDimension(15, 15.0f * density));
        float markerRadius = (int) ((density * 5.0f) + 0.5f);
        MarkerStyle peakMarkerStyle =
                new MarkerStyle(
                        markerRadius,
                        attributes.getColor(
                                7, resources.getColor(R.color.blue_ncsS1565B)),
                        strokeWidth);
        this.peakMarkerStyle = peakMarkerStyle;
        this.peakLabelStyle =
                new MarkerLabelStyle(
                        attributes.getColor(8, peakMarkerStyle.color),
                        attributes.getDimension(
                                9, this.axisLabelStyle.textSize * 0.75f));
        this.peakStubStyle =
                new MarkerStubStyle(
                        attributes.getColor(10, this.peakMarkerStyle.color),
                        attributes.getDimension(
                                11, this.axisLabelStyle.textSize * 0.75f));
        MarkerStyle markerStyle =
                new MarkerStyle(
                        markerRadius,
                        attributes.getColor(
                                2, resources.getColor(R.color.green_ncsS1565G)),
                        strokeWidth);
        this.markerStyle = markerStyle;
        this.markerLabelStyle =
                new MarkerLabelStyle(
                        attributes.getColor(3, markerStyle.color),
                        attributes.getDimension(
                                4, this.axisLabelStyle.textSize * 0.75f));
        this.markerStubStyle =
                new MarkerStubStyle(
                        attributes.getColor(5, this.markerStyle.color),
                        attributes.getDimension(
                                6, this.axisLabelStyle.textSize));
        this.spectrumTraceStyle =
                new LineStyle(
                        attributes.getColor(
                                13, resources.getColor(R.color.yellow_ncsS0580Y)),
                        strokeWidth);
        this.peakTraceStyle =
                new LineStyle(
                        attributes.getColor(
                                12, resources.getColor(R.color.red_ncsS1080R)),
                        strokeWidth);
        attributes.recycle();
        Paint paint = new Paint();
        this.markerInnerPaint = paint;
        paint.setAntiAlias(false);
        this.markerInnerPaint.setStrokeWidth(strokeWidth);
        this.markerInnerPaint.setStyle(Paint.Style.STROKE);
        this.markerInnerPaint.setColor(Color.argb(128, 0, 0, 0));
        Paint paint2 = new Paint();
        this.markerOuterPaint = paint2;
        paint2.setAntiAlias(false);
        this.markerOuterPaint.setStrokeWidth(strokeWidth);
        this.markerOuterPaint.setStyle(Paint.Style.STROKE);
        this.markerOuterPaint.setColor(Color.argb(128, 255, 255, 255));
        this.secondaryMarkerPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        this.secondaryMarkerPaint.setColor(Color.CYAN);
        this.secondaryMarkerPaint.setStrokeWidth(strokeWidth);
        this.secondaryMarkerPaint.setStyle(Paint.Style.STROKE);
        this.differenceTextPaint = new TextPaint(Paint.ANTI_ALIAS_FLAG);
        this.differenceTextPaint.setColor(Color.CYAN);
        this.differenceTextPaint.setTextSize(this.markerLabelStyle.textSize);
        this.differenceTextPaint.setTextAlign(Paint.Align.RIGHT);
        this.differenceOutlinePaint = new TextPaint(this.differenceTextPaint);
        this.differenceOutlinePaint.setColor(Color.BLACK);
        this.differenceOutlinePaint.setStyle(Paint.Style.FILL_AND_STROKE);
        this.differenceOutlinePaint.setStrokeWidth(this.differenceTextPaint.getTextSize() / 5.0f);
        setFrequencies(new float[]{0.0f, 1.0f}, new float[]{1.0f, 1.0f});
        updatePlotRects();
    }
}

