package com.cybersicilian.exile_core.ledger.client;

import java.util.List;
import java.util.Map;

/** Standalone regression check: run with assertions enabled. */
public final class FrameVariantSelectionTest {
    private record Frame(String id, String contents) {}

    public static void main(String[] args) {
        Frame summary = new Frame("personal", "summary");
        Frame loaded = new Frame("personal", "32 cells");
        assert !summary.equals(loaded);
        assert FrameVariantSelection.find(List.of(summary), Map.of(), loaded, Frame::id)
                .equals(new FrameVariantSelection.Match(0, false));
        assert FrameVariantSelection.find(List.<Frame>of(), Map.of(), loaded, Frame::id) == null;
        Frame small = new Frame("small", "summary"), large = new Frame("large", "summary");
        Frame mirror = new Frame("large_mirrored", "summary");
        var sizes = List.of(small, large);
        var mirrors = Map.of("large", mirror);
        assert FrameVariantSelection.find(sizes, mirrors, new Frame("large_mirrored", "loaded"), Frame::id)
                .equals(new FrameVariantSelection.Match(1, true));
        assert FrameVariantSelection.find(sizes, mirrors, small, Frame::id)
                .equals(new FrameVariantSelection.Match(0, false));
        assert FrameVariantSelection.find(List.of(small), mirrors, mirror, Frame::id) == null;
    }
}
