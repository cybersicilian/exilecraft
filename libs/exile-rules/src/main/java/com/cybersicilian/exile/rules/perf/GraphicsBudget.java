package com.cybersicilian.exile.rules.perf;

import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/** Separate shader/visual quality from the world data that has to fit in RAM. */
public record GraphicsBudget(PerfTier quality, PerfTier world, boolean dedicated) {
    // Deliberately conservative. In particular, Radeon Graphics, Apple, Iris Xe and Arc iGPUs
    // cannot be treated as dedicated based on tier. A renderer name cannot tell us free VRAM.
    private static final Pattern CARD = Pattern.compile(
            "\\b(?:geforce\\s+(?:gtx|rtx)|radeon(?:\\(tm\\))?\\s+rx\\s+\\d{3,4}|arc(?:\\(tm\\))?\\s+[ab]\\d{3})\\b");

    public static boolean dedicated(String renderer) {
        String name = renderer.toLowerCase(Locale.ROOT);
        return CARD.matcher(name).find() && !name.contains("llvmpipe") && !name.contains("swiftshader");
    }

    public static PerfTier match(Detection rules, Hardware hw) {
        String name = hw.renderer().toLowerCase(Locale.ROOT);
        for (Detection.GpuRule rule : rules.gpus()) if (rule.matches(name)) return rule.tier();
        return null;
    }

    public static GraphicsBudget choose(Detection rules, Hardware hw, boolean compact) {
        PerfTier world = rules.pick(hw).tier();
        PerfTier gpu = match(rules, hw);
        boolean card = gpu != null && dedicated(hw.renderer());
        PerfTier quality = card ? gpu : compact ? PerfTier.LOW : world;
        // Do not automatically turn shaders on when the previous machine budget ruled them out.
        if (world != PerfTier.ULTRA || compact) quality = quality.min(PerfTier.HIGH);
        return new GraphicsBudget(quality, compact ? PerfTier.LOW : world, card);
    }

    public Detection.Verdict explain(Detection rules, Hardware hw) {
        var reasons = new java.util.ArrayList<>(rules.pick(hw).reasons());
        reasons.add("world " + world.id() + ", graphics " + quality.id()
                + (dedicated ? " (dedicated GPU hint)" : " (shared or unknown)"));
        return new Detection.Verdict(quality, List.copyOf(reasons));
    }
}
