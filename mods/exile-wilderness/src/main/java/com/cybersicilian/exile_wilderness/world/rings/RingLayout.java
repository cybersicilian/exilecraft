package com.cybersicilian.exile_wilderness.world.rings;

import com.cybersicilian.exile_wilderness.world.rock.CountryRock;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.ToDoubleFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;

/**
 * The resolved ring layout for one world: rings of land and mountain biomes around the Sunken Foundry, on cells laid
 * on the overworld's sphere (RingCells) that carry the ring borders and the replacements, and anchor cells that
 * guarantee each ring's gating biomes appear.
 */
public final class RingLayout extends RingCells {
    /**
     * One ring: its outer radius in blocks, the land and mountain biomes it introduces, and the ones it guarantees
     * (anchor cells). Only a biome that gates content (a boss, a landmark's site, a material found nowhere else) needs
     * a guarantee; the rest appear wherever the climate map puts them, and may not appear at all inside the border.
     */
    public record Ring(String name, int outer, List<Holder<Biome>> land, List<Holder<Biome>> mountain,
                       List<Holder<Biome>> guaranteed) {
    }

    final List<Ring> rings;
    /** For ring k: every biome a ring up to k introduces, plus unlisted biomes once k reaches unlistedFrom. */
    final List<Set<Holder<Biome>>> allowed = new ArrayList<>();
    final Set<Holder<Biome>> listed = new HashSet<>();
    /** Every ring's guaranteed biomes: the ones that gate content, so they never appear before their ring. */
    final Set<Holder<Biome>> gating = new HashSet<>();
    /**
     * Biomes the pack has taken out of the overworld (the ring data's {@code retired}): swapped for a climate stand-in
     * in every ring, like a gating biome that no ring allows. Mushroom fields went this way when the Foxfire Hollows
     * took their place underground (docs/biomes.md).
     */
    final Set<Holder<Biome>> retired = new HashSet<>();
    /**
     * Biomes folded into a near-twin (the ring data's {@code merged}, loser to survivor; docs/biome-audit.md,
     * "Consolidation"): wherever the climate map says the loser, the rings read the survivor, and every rule above
     * then applies to the survivor. A loser is also retired, so it is never a stand-in or a slot's sharer. Its
     * registry entry stays, so ground already generated as it still loads.
     */
    final Map<Holder<Biome>, Holder<Biome>> merged = new HashMap<>();
    final int unlistedFrom;
    final int anchorsPerBiome;
    /** Cell key -> the guaranteed biome that cell shows. */
    final Map<Long, Anchor> anchors = new HashMap<>();
    /** Anchors that no cell's climate suited, so they cover their cell regardless (logged by RingInstaller). */
    final List<Anchor> forced = new ArrayList<>();

    /**
     * A guaranteed biome's cell. It takes the columns of its own kind whose climate it fits; a forced anchor (no cell in
     * its ring suited it, so it went to the nearest miss) takes every column of its kind that doesn't break snow.
     */
    public record Anchor(Holder<Biome> biome, boolean forced) {
    }

    /** How well a cell's natural ground suits a biome: the share of its sampled columns the biome fits, 0 to 1. */
    @FunctionalInterface
    public interface Suitability {
        double of(long cell, Holder<Biome> biome);
    }

    /** Below this share a cell doesn't suit a guaranteed biome. */
    static final double SUITS = 0.2;

    /**
     * Slot sharing (docs/biome-expansion.md, ring data {@code slot_sharing}): a column's climate slot is shared
     * by up to {@code most} biomes its ring allows within {@code reach} of the slot's own biome (ClimateMatch), one of
     * them per ecoregion of about {@code ecoregionSize} blocks. {@code most} 1 turns it off.
     */
    public record Sharing(int ecoregionSize, double reach, int most) {
        public static final Sharing OFF = new Sharing(640, 0, 1);
    }

    final Sharing sharing;
    private volatile CountryRock rock = CountryRock.NONE;

    /** The rock each region stands on (#1775). */
    public CountryRock rock() {
        return rock;
    }

    void setRock(CountryRock rock) {
        this.rock = rock;
    }

    /** Candidate columns for a named biome. Use the same five probes as RingNiches.cells.
     * Only a part of an anchor may actually carry its biome, so callers still check the surface. */
    public List<BlockPos> anchorProbes(ResourceKey<Biome> biome) {
        List<BlockPos> probes = new ArrayList<>();
        for (var entry : anchors.entrySet()) {
            if (!entry.getValue().biome().is(biome)) continue;
            double[] c = centre(entry.getKey());
            var mid = new BlockPos((int) c[0], 80, (int) c[1]);
            int q = cellSize / 4;
            probes.addAll(List.of(mid, mid.north(q), mid.east(q), mid.south(q), mid.west(q)));
        }
        return probes;
    }

    /** The rings, centre out (read-only). */
    public List<Ring> rings() {
        return java.util.Collections.unmodifiableList(rings);
    }

    RingLayout(long seed, int cellSize, int warp, double sphereRadius, int unlistedFrom, int anchorsPerBiome,
            List<Ring> rings) {
        this(seed, cellSize, warp, sphereRadius, unlistedFrom, anchorsPerBiome, rings, Sharing.OFF);
    }

    RingLayout(long seed, int cellSize, int warp, double sphereRadius, int unlistedFrom, int anchorsPerBiome,
            List<Ring> rings, Sharing sharing) {
        super(seed, cellSize, warp, sphereRadius, rings.stream().map(Ring::name).toList(),
                rings.stream().mapToInt(Ring::outer).toArray(), sharing.ecoregionSize());
        this.rings = List.copyOf(rings);
        this.unlistedFrom = unlistedFrom;
        this.anchorsPerBiome = anchorsPerBiome;
        this.sharing = sharing;
        Set<Holder<Biome>> soFar = new HashSet<>();
        for (Ring r : rings) {
            soFar.addAll(r.land());
            soFar.addAll(r.mountain());
            allowed.add(Set.copyOf(soFar));
            gating.addAll(r.guaranteed());
        }
        listed.addAll(soFar);
    }

    /**
     * Sites each ring's guaranteed biomes in the cells of that ring whose climate and ground suit them best, spread
     * apart round the ring on the ball. A biome no cell suits is forced onto its best cell, so the guarantee always
     * holds. Every cell is the same area of ball, so the outer rings hold fewer cells than their map area suggests;
     * each still has many to spare for its anchors (RingCellsTest).
     */
    void placeAnchors(Suitability fit) {
        for (int k = 0; k < rings.size(); k++) {
            Ring r = rings.get(k);
            if (r.guaranteed().isEmpty()) {
                continue;
            }
            List<Long> cells = cellsInRing(k);
            double apart = anchorSpacing(k, anchorsPerBiome);
            for (Holder<Biome> b : r.guaranteed()) {
                int salt = b.unwrapKey().map(key -> key.location().toString().hashCode()).orElse(0);
                List<Long> free = cells.stream().filter(c -> !anchors.containsKey(c)).toList();
                // A small per-seed jitter, so equally good cells take turns between seeds.
                ToDoubleFunction<Long> score = c -> fit.of(c, b) + 0.05 * unit(c, salt);
                List<Long> chosen = spread(free, score, anchorsPerBiome, apart, SUITS);
                if (chosen.isEmpty() && !free.isEmpty()) {
                    Anchor a = new Anchor(b, true); // no cell suits it: the best of the misses
                    anchors.put(spread(free, score, 1, 0, Double.NEGATIVE_INFINITY).get(0), a);
                    forced.add(a);
                }
                chosen.forEach(c -> anchors.put(c, new Anchor(b, false)));
            }
        }
    }
}
