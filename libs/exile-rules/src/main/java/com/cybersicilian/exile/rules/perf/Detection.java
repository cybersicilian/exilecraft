package com.cybersicilian.exile.rules.perf;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Picks a starting graphics tier from the hardware alone. The GPU decides the tier: the first {@link GpuRule} whose
 * pattern finds a match in the renderer string (lower-cased) gives it; no match gives {@link #unknownGpu}. Then the
 * rest of the machine can only lower it ({@link Caps}): few CPU threads, a small heap, little memory or a very large
 * framebuffer. The fps watch ({@link FpsWatch}) corrects a wrong guess once the player is in a world.
 *
 * <p>The rules and caps are data (Exile Core's {@code perf/profiles.json}), so a new GPU line is a JSON edit.
 */
public record Detection(List<GpuRule> gpus, PerfTier unknownGpu, Caps caps) {
    /** A regular expression over the lower-cased GL renderer string, and the tier that GPU earns. */
    public record GpuRule(String pattern, PerfTier tier) {
        boolean matches(String renderer) {
            return Pattern.compile(pattern).matcher(renderer).find();
        }
    }

    /**
     * Ceilings set by the rest of the machine. A field of 0 turns its check off.
     *
     * @param highMinThreads   fewer CPU threads than this caps the tier at MEDIUM (chunk meshing and the integrated
     *                         server share the CPU)
     * @param highMinHeapMb    a smaller heap than this caps at MEDIUM (render distance costs heap)
     * @param highMinRamMb     less physical memory than this caps at MEDIUM
     * @param ultraMaxPixels   a larger framebuffer than this caps at HIGH (shaders cost per pixel)
     */
    public record Caps(int highMinThreads, long highMinHeapMb, long highMinRamMb, long ultraMaxPixels) {
        public static final Caps NONE = new Caps(0, 0, 0, 0);
    }

    /** The tier picked and every reason, in order, for the log and the {@code /perf} command. */
    public record Verdict(PerfTier tier, List<String> reasons) {}

    public Verdict pick(Hardware hw) {
        List<String> reasons = new ArrayList<>();
        String renderer = hw.renderer().toLowerCase(Locale.ROOT);
        PerfTier tier = unknownGpu;
        GpuRule hit = null;
        for (GpuRule r : gpus) {
            if (r.matches(renderer)) {
                hit = r;
                tier = r.tier();
                break;
            }
        }
        reasons.add(hit == null ? "GPU not recognised: " + tier.id() : "GPU matches '" + hit.pattern() + "': " + tier.id());
        if (caps.highMinThreads() > 0 && hw.cpuThreads() > 0 && hw.cpuThreads() < caps.highMinThreads()) {
            tier = cap(tier, PerfTier.MEDIUM, hw.cpuThreads() + " CPU threads", reasons);
        }
        if (caps.highMinHeapMb() > 0 && hw.maxHeapMb() > 0 && hw.maxHeapMb() < caps.highMinHeapMb()) {
            tier = cap(tier, PerfTier.MEDIUM, hw.maxHeapMb() + " MB heap", reasons);
        }
        if (caps.highMinRamMb() > 0 && hw.totalRamMb() > 0 && hw.totalRamMb() < caps.highMinRamMb()) {
            tier = cap(tier, PerfTier.MEDIUM, hw.totalRamMb() + " MB RAM", reasons);
        }
        if (caps.ultraMaxPixels() > 0 && hw.framebufferPixels() > caps.ultraMaxPixels()) {
            tier = cap(tier, PerfTier.HIGH, hw.framebufferPixels() + " px framebuffer", reasons);
        }
        return new Verdict(tier, List.copyOf(reasons));
    }

    private static PerfTier cap(PerfTier tier, PerfTier ceiling, String why, List<String> reasons) {
        if (tier.ordinal() <= ceiling.ordinal()) return tier;
        reasons.add(why + ": capped at " + ceiling.id());
        return ceiling;
    }
}
