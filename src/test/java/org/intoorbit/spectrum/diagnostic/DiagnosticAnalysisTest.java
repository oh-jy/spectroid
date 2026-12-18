package org.intoorbit.spectrum.diagnostic;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class DiagnosticAnalysisTest {
    @Test
    public void tooFewFramesAreReportedAsInsufficient() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 100.0f, 200.0f, 400.0f};
        float[] spectrum = {-100.0f, -30.0f, -80.0f, -80.0f};

        analysis.addFrame(frequencies, spectrum, 1L);
        DiagnosticAnalysis.Summary summary = analysis.buildSummary();

        assertEquals(DiagnosticAnalysis.ResultLevel.INSUFFICIENT_DATA, summary.level);
        assertTrue(summary.missing.contains("not_enough_valid_frames"));
    }

    @Test
    public void stableToneWithHarmonicsIsSummarizedAsNarrowband() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 100.0f, 200.0f, 300.0f, 400.0f, 800.0f, 1200.0f};
        for (int frame = 0; frame < 20; frame++) {
            float[] spectrum = {-100.0f, -25.0f, -40.0f, -80.0f, -45.0f, -80.0f, -80.0f};
            analysis.addFrame(frequencies, spectrum, frame * 20L);
        }

        DiagnosticAnalysis.Summary summary = analysis.buildSummary();

        assertEquals(
                DiagnosticAnalysis.ResultLevel.STABLE_NARROWBAND_WITH_HARMONICS,
                summary.level);
        assertTrue(summary.facts.toString().contains("peak_hz"));
    }

    @Test
    public void changingPeaksAreNotTreatedAsStableNarrowband() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 100.0f, 200.0f, 300.0f, 400.0f, 800.0f, 1200.0f};
        for (int frame = 0; frame < 20; frame++) {
            float[] spectrum = {-100.0f, -80.0f, -25.0f, -80.0f, -80.0f, -80.0f, -80.0f};
            if (frame >= 10) {
                spectrum[3] = -25.0f;
                spectrum[2] = -80.0f;
            }
            analysis.addFrame(frequencies, spectrum, frame * 20L);
        }

        DiagnosticAnalysis.Summary summary = analysis.buildSummary();

        assertTrue(summary.level != DiagnosticAnalysis.ResultLevel.STABLE_NARROWBAND);
        assertTrue(summary.level != DiagnosticAnalysis.ResultLevel.STABLE_NARROWBAND_WITH_HARMONICS);
    }

    @Test
    public void quietStableSignalIsNotBroadband() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 100.0f, 200.0f, 400.0f};
        float[] spectrum = {-100.0f, -82.0f, -84.0f, -86.0f};
        for (int frame = 0; frame < 20; frame++) {
            analysis.addFrame(frequencies, spectrum, frame * 20L);
        }

        DiagnosticAnalysis.Summary summary = analysis.buildSummary();

        assertEquals(DiagnosticAnalysis.ResultLevel.QUIET_STABLE, summary.level);
        assertTrue(summary.evidence.toString().contains("candidate:quiet_background"));
    }

    @Test
    public void unstableSignalDoesNotDefaultToBroadband() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 100.0f, 200.0f, 400.0f};
        for (int frame = 0; frame < 20; frame++) {
            float[] spectrum = {-100.0f, -80.0f, -80.0f, -80.0f};
            spectrum[frame % 2 == 0 ? 1 : 3] = -35.0f;
            float[] alternatingFrequencies = frame % 2 == 0
                    ? frequencies
                    : new float[] {0.0f, 90.0f, 200.0f, 400.0f};
            analysis.addFrame(alternatingFrequencies, spectrum, frame * 20L);
        }

        DiagnosticAnalysis.Summary summary = analysis.buildSummary();

        assertEquals(DiagnosticAnalysis.ResultLevel.UNSTABLE_SIGNAL, summary.level);
        assertTrue(summary.evidence.toString().contains("candidate:unstable_or_short_event"));
    }

    @Test
    public void stableFiftyHertzPeakGetsFrequencyCandidate() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 50.0f, 100.0f, 150.0f, 200.0f, 400.0f, 800.0f};
        for (int frame = 0; frame < 20; frame++) {
            float[] spectrum = {-100.0f, -30.0f, -80.0f, -80.0f, -80.0f, -80.0f, -80.0f};
            analysis.addFrame(frequencies, spectrum, frame * 20L);
        }

        DiagnosticAnalysis.Summary summary = analysis.buildSummary();
        assertTrue(summary.evidence.toString().contains("candidate:aquarium_pump_or_fan"));
    }

    @Test
    public void stableAirConditionerFrequencyGroupGetsCandidate() {
        DiagnosticAnalysis analysis = new DiagnosticAnalysis();
        float[] frequencies = {0.0f, 47.0f, 94.0f, 141.0f, 188.0f, 300.0f, 600.0f};
        for (int frame = 0; frame < 20; frame++) {
            float[] spectrum = {-100.0f, -30.0f, -50.0f, -80.0f, -60.0f, -80.0f, -80.0f};
            analysis.addFrame(frequencies, spectrum, frame * 20L);
        }

        DiagnosticAnalysis.Summary summary = analysis.buildSummary();
        assertTrue(summary.evidence.toString().contains("candidate:air_conditioner_outdoor"));
    }
}
