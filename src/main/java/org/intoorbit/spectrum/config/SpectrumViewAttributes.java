package org.intoorbit.spectrum.config;

import org.intoorbit.spectrum.R;

public final class SpectrumViewAttributes {
    public static final int[] SEEKBAR_ATTRS = {
            R.attr.denominator, R.attr.numeratorMax, R.attr.numeratorMin
    };

    public static final int[] SPECTRUM_VIEW_ATTRS = {
            R.attr.gridMajorColor, R.attr.gridMinorColor, R.attr.markerColor,
            R.attr.markerLabelTextColor, R.attr.markerLabelTextSize, R.attr.markerStubTextColor,
            R.attr.markerStubTextSize, R.attr.peakMarkerColor, R.attr.peakMarkerLabelTextColor,
            R.attr.peakMarkerLabelTextSize, R.attr.peakMarkerStubTextColor,
            R.attr.peakMarkerStubTextSize, R.attr.peakSpectrumColor, R.attr.spectrumColor,
            R.attr.stubTextColor, R.attr.stubTextSize
    };

    private SpectrumViewAttributes() {
    }
}
