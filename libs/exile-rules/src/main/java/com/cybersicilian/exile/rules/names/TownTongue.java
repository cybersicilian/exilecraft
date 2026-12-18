package com.cybersicilian.exile.rules.names;

import java.util.List;
import java.util.SplittableRandom;
import java.util.UUID;

/**
 * Pure linguistic geography for towns and townsfolk (docs/plans/town-npc-life.md, #2277):
 * <ul>
 *   <li>Each town takes a home tongue from its locale on the globe (region band × world seed).</li>
 *   <li>Near the pods and along main roads most folk also speak common with a light dialect; farther out or isolated
 *       across water, fewer speak common and their dialect swaps a higher share of words for the home tongue.</li>
 *   <li>Foreign-born townsfolk (migrants, traders) keep their birth tongue and speak it directly to a listener who
 *       knows it ({@link Fluency#FLUENT}); a small share of elders speak only the old home tongue.</li>
 * </ul>
 * Pure Java (no Minecraft types) so tested directly in JUnit.
 */
public final class TownTongue {
    /** Width of one regional linguistic band on the globe, in blocks. */
    public static final int REGION_SPAN = 2048;
    /** Distance inside which towns near the pods stay mostly common-speaking. */
    public static final double NEAR_ORIGIN = 600.0;
    /** Distance by which isolation reaches its full weight. */
    public static final double FAR_ORIGIN = 6000.0;
    /** Common fluency below which a townsperson speaks only their home/birth tongue (elders / monolinguals). */
    public static final double MONOLINGUAL = 0.25;
    /** Common fluency at or above which a townsperson is bilingual and can act as an interpreter. */
    public static final double BILINGUAL = 0.65;

    /** One townsperson's speech profile when addressing a listener. */
    public record Profile(String tongue, double commonFluency, double dialectMix) {
        /** True when this speaker can interpret between their tongue and common. */
        public boolean bilingual() {
            return !tongue.isEmpty() && commonFluency >= BILINGUAL;
        }
    }

    private TownTongue() {}

    /**
     * The ids a town may take as its home tongue, sorted: the regional tongues ({@link Tongue#towns}), so a player
     * among towns meets a handful of languages and not every one in the pack (Ian, 2026-12-18). With none marked,
     * every tongue, so a pack that marks nothing keeps its towns speaking.
     */
    public static List<String> regional(java.util.Collection<Tongue> tongues) {
        List<String> marked = tongues.stream().filter(Tongue::towns).map(Tongue::id).sorted().toList();
        return marked.isEmpty() ? tongues.stream().map(Tongue::id).sorted().toList() : marked;
    }

    /**
     * Deterministically picks a town's home tongue from its locale (2048-block region band × world seed).
     * Returns {@code ""} if {@code available} is empty.
     */
    public static String pickLocale(long worldSeed, int blockX, int blockZ, List<String> available) {
        if (available.isEmpty()) return "";
        int rx = Math.floorDiv(blockX, REGION_SPAN);
        int rz = Math.floorDiv(blockZ, REGION_SPAN);
        long h = worldSeed ^ (rx * 0x9E3779B97F4A7C15L) ^ (rz * 0xBF58476D1CE4E5B9L);
        SplittableRandom r = new SplittableRandom(h);
        return available.get(r.nextInt(available.size()));
    }

    /**
     * Share of a town's folk who also speak common (0.15 to 0.95): high near the pods and along well-linked roads,
     * falling smoothly with distance, lack of road links, and sea crossings.
     */
    public static double commonShare(double distanceFromOrigin, int landRoadLinks, boolean seaSeparated) {
        double distNorm = clamp((distanceFromOrigin - NEAR_ORIGIN) / (FAR_ORIGIN - NEAR_ORIGIN));
        double base = 0.92 - 0.58 * distNorm;
        double roadBonus = Math.min(0.14, Math.max(0, landRoadLinks) * 0.05);
        double isolationPenalty = landRoadLinks <= 0 ? 0.12 : 0.0;
        double seaPenalty = seaSeparated ? 0.15 : 0.0;
        return Math.max(0.15, Math.min(0.95, base + roadBonus - isolationPenalty - seaPenalty));
    }

    /**
     * Dialect word-swap rate (0.04 to 0.72) when speaking common: a nearby town reads almost whole; a far, isolated
     * town swaps a large share of words for its home tongue's words.
     */
    public static double dialectMix(double commonShare) {
        return Math.max(0.04, Math.min(0.72, (1.0 - clamp(commonShare)) * 0.80));
    }

    /**
     * Draws one townsperson's common fluency (0 to 1) from their UUID and their town's {@code commonShare}.
     * Roughly {@code (1 - commonShare) * 0.5} of folk (including elders) fall below {@link #MONOLINGUAL}.
     */
    public static double personCommonFluency(UUID personId, double commonShare) {
        SplittableRandom r = new SplittableRandom(personId.getMostSignificantBits() ^ personId.getLeastSignificantBits());
        double roll = r.nextDouble();
        double monoShare = Math.max(0.03, (1.0 - clamp(commonShare)) * 0.55);
        if (roll < monoShare) return r.nextDouble() * (MONOLINGUAL - 0.05);
        return MONOLINGUAL + r.nextDouble() * (1.0 - MONOLINGUAL);
    }

    /**
     * Effective share of a spoken line the listener understands (0 to 1):
     * <ul>
     *   <li>If an interpreter is active, returns 1.0.</li>
     *   <li>If the speaker is foreign-born and the listener is fluent ({@code >= Fluency.FLUENT}) in their birth
     *       tongue, or the speaker does not speak common ({@code commonFluency < MONOLINGUAL}), the line is spoken in
     *       their tongue directly and comprehension is {@code listenerKnown}.</li>
     *   <li>Otherwise the speaker speaks dialect-mixed common: plain words plus the share of swapped home-tongue words
     *       the listener knows: {@code 1 - dialectMix * (1 - listenerKnown)}.</li>
     * </ul>
     */
    public static double effectiveKnown(double listenerKnown, double speakerCommon, double dialectMix,
                                        boolean foreignBorn, boolean hasInterpreter) {
        if (hasInterpreter) return 1.0;
        double lk = clamp(listenerKnown);
        if (speakerCommon < MONOLINGUAL) return lk;
        if (foreignBorn && lk >= Fluency.FLUENT) return lk;
        double mix = foreignBorn ? Math.min(0.80, dialectMix + 0.15) : dialectMix;
        return clamp(1.0 - clamp(mix) * (1.0 - lk));
    }

    /** Whether this speaker addresses this listener directly in their own tongue rather than dialect common. */
    public static boolean speaksOwnTongue(double listenerKnown, double speakerCommon, boolean foreignBorn) {
        return speakerCommon < MONOLINGUAL || (foreignBorn && listenerKnown >= Fluency.FLUENT);
    }

    private static double clamp(double v) {
        return Math.max(0.0, Math.min(1.0, v));
    }
}
