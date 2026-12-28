package com.cybersicilian.exile.rules.perf;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class PerfRulesTest {
    static final Detection DETECTION = new Detection(List.of(
            new Detection.GpuRule("llvmpipe|softpipe|microsoft basic", PerfTier.LOW),
            new Detection.GpuRule("apple m\\d+ (max|ultra)", PerfTier.ULTRA),
            new Detection.GpuRule("apple m\\d+ pro", PerfTier.HIGH),
            new Detection.GpuRule("apple m\\d+", PerfTier.MEDIUM),
            new Detection.GpuRule("rtx\\s*\\d0[7-9]0", PerfTier.ULTRA),
            new Detection.GpuRule("intel.*(uhd|hd) graphics", PerfTier.LOW)),
            PerfTier.MEDIUM, new Detection.Caps(6, 6000, 12000, 0));

    static Hardware hw(String renderer) {
        return new Hardware(renderer, "", 12, 8192, 32768, 1920 * 1080);
    }

    @Test
    void gpuDecidesTheTierFirstRuleWins() {
        assertEquals(PerfTier.ULTRA, DETECTION.pick(hw("Apple M5 Max")).tier());
        assertEquals(PerfTier.HIGH, DETECTION.pick(hw("Apple M3 Pro")).tier());
        assertEquals(PerfTier.MEDIUM, DETECTION.pick(hw("Apple M2")).tier());
        assertEquals(PerfTier.ULTRA, DETECTION.pick(hw("NVIDIA GeForce RTX 4070/PCIe/SSE2")).tier());
        assertEquals(PerfTier.LOW, DETECTION.pick(hw("Intel(R) UHD Graphics 620")).tier());
        assertEquals(PerfTier.LOW, DETECTION.pick(hw("llvmpipe (LLVM 15.0.7, 256 bits)")).tier());
    }

    @Test
    void unknownGpuGetsTheSafeMiddle() {
        Detection.Verdict v = DETECTION.pick(hw("Some Future GPU 9000"));
        assertEquals(PerfTier.MEDIUM, v.tier());
        assertTrue(v.reasons().get(0).startsWith("GPU not recognised"));
    }

    @Test
    void theRestOfTheMachineOnlyLowers() {
        assertEquals(PerfTier.MEDIUM, DETECTION.pick(new Hardware("Apple M5 Max", "", 4, 8192, 32768, 0)).tier());
        assertEquals(PerfTier.MEDIUM, DETECTION.pick(new Hardware("Apple M5 Max", "", 12, 4096, 32768, 0)).tier());
        assertEquals(PerfTier.MEDIUM, DETECTION.pick(new Hardware("Apple M5 Max", "", 12, 8192, 8192, 0)).tier());
        // A cap never raises: a weak GPU stays low however big the rest is.
        assertEquals(PerfTier.LOW, DETECTION.pick(new Hardware("Intel HD Graphics 4000", "", 2, 1024, 4096, 0)).tier());
        // Unknown numbers (0) are not held against the machine.
        assertEquals(PerfTier.ULTRA, DETECTION.pick(new Hardware("Apple M5 Max", "", 0, 0, 0, 0)).tier());
    }

    @Test
    void bigFramebufferCapsShadersOnly() {
        Detection d = new Detection(DETECTION.gpus(), PerfTier.MEDIUM, new Detection.Caps(0, 0, 0, 8_000_000));
        assertEquals(PerfTier.HIGH, d.pick(new Hardware("Apple M5 Max", "", 12, 8192, 32768, 3840L * 2160)).tier());
        assertEquals(PerfTier.HIGH, d.pick(new Hardware("Apple M3 Pro", "", 12, 8192, 32768, 3840L * 2160)).tier());
    }

    @Test
    void tierOrder() {
        assertEquals(PerfTier.HIGH, PerfTier.ULTRA.down());
        assertEquals(PerfTier.LOW, PerfTier.LOW.down());
        assertEquals(PerfTier.MEDIUM, PerfTier.HIGH.min(PerfTier.MEDIUM));
        assertEquals(PerfTier.ULTRA, PerfTier.byId("ultra"));
    }

    static final long MS = 1_000_000L;

    /** Feeds a number of seconds of frames at a steady fps; true if the watch asked to step down. */
    static boolean run(FpsWatch w, double fps, double seconds, boolean eligible, double floor) {
        long frame = (long) (1e9 / fps);
        boolean down = false;
        for (long t = 0; t < seconds * 1e9; t += frame) down |= w.onFrame(frame, eligible, floor);
        return down;
    }

    @Test
    void sustainedLowFpsStepsDownAfterWarmupAndTwoWindows() {
        FpsWatch w = new FpsWatch(FpsWatch.Settings.DEFAULTS);
        assertFalse(run(w, 20, 60, true, 40), "warm-up never judges");
        assertFalse(run(w, 20, 30, true, 40), "one bad window is a strike, not a step");
        assertEquals(1, w.strikes());
        assertTrue(run(w, 20, 30.1, true, 40));
        assertEquals(0, w.strikes(), "starts over after stepping down");
    }

    @Test
    void ineligibleFramesNeverCount() {
        FpsWatch w = new FpsWatch(FpsWatch.Settings.DEFAULTS);
        assertFalse(run(w, 5, 600, false, 40));
    }

    @Test
    void aGoodWindowClearsStrikesAndHitchesDoNotCount() {
        FpsWatch w = new FpsWatch(FpsWatch.Settings.DEFAULTS);
        run(w, 60, 60, true, 40);
        run(w, 20, 30, true, 40);
        assertEquals(1, w.strikes());
        run(w, 60, 30, true, 40);
        assertEquals(0, w.strikes());
        // 60 fps with a 2-second hitch every few seconds: the median holds.
        for (int i = 0; i < 20; i++) {
            assertFalse(run(w, 60, 5, true, 40));
            assertFalse(w.onFrame(2000 * MS, true, 40));
        }
    }

    @Test
    void readsLiveFloorOnlyAtWindowBoundaries() {
        var watch = new FpsWatch(FpsWatch.Settings.DEFAULTS);
        var reads = new java.util.concurrent.atomic.AtomicInteger();
        java.util.function.DoubleSupplier floor = () -> reads.incrementAndGet() == 2 ? 99 : 101;
        for (int i = 0; i < 12_000; i++) assertFalse(watch.onFrame(10 * MS, false, floor));
        assertFalse(watch.onFrame(0, true, floor));
        for (int i = 1; i <= 18_000; i++) {
            assertEquals(i == 18_000, watch.onFrame(10 * MS, true, floor));
            assertEquals(Math.max(0, i - 6000) / 3000, reads.get());
        }
        assertEquals(100, watch.lastMedianFps());
        assertEquals(0, watch.strikes());
    }

    @Test
    void shorterWindowsIgnoreTheTailOfThePreviousWindow() {
        var watch = new FpsWatch(new FpsWatch.Settings(0, 1, 2));
        assertFalse(run(watch, 100, 1, true, 5));
        assertEquals(100, watch.lastMedianFps());
        for (int i = 0; i < 4; i++) assertFalse(watch.onFrame(250 * MS, true, () -> 5));
        assertEquals(4, watch.lastMedianFps());
        assertEquals(1, watch.strikes());
    }

    @Test
    void floorRespectsFpsLimit() {
        assertEquals(40, FpsWatch.floorUnder(40, 0));
        assertEquals(25.5, FpsWatch.floorUnder(40, 30), 1e-9);
        assertEquals(40, FpsWatch.floorUnder(40, 60));
    }
}
