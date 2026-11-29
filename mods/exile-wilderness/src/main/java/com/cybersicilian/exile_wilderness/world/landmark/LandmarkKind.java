package com.cybersicilian.exile_wilderness.world.landmark;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * The landmark kinds. Each has the culture that built it (its names come from that culture's syllables), how its
 * title reads, how far it reaches from its origin, and the builder that lays its blocks. The roster is in
 * docs/worldgen.md, "Landmarks"; a kind joins this list when it is built.
 */
public enum LandmarkKind {
    OBSERVATORY("observatory", LandmarkNames.Culture.STARWATCH, List.of("%s Observatory", "The Observatory at %s", "%s Starwatch"),
            16, 14, 26, 0, ObservatoryBuilder::build),

    // Vanilla's structures, rebuilt (docs/worldgen.md, "Vanilla structures, rebuilt"; #157). Each replaces one
    // vanilla structure set, which this mod's data switches off.
    /** Replaces the swamp hut: a hedge alchemist's stilt house over the water, with her cauldron and her notes. */
    HEDGE_HUT("hedge_hut", LandmarkNames.Culture.SETTLER, List.of("The Hedge House at %s", "%s Stilt House", "The Hedgewife's Hut at %s"),
            8, 12, 12, 4, HedgeHutBuilder::build),
    /** Replaces the ruined portal: an Artificer attempt to open the way below without the Foundry, which failed. */
    FAILED_GATE("failed_gate", LandmarkNames.Culture.ARTIFICER, List.of("The Failed Gate of %s", "%s Gate", "The Broken Gate at %s"),
            10, 8, 14, 0, FailedGateBuilder::build),
    /** Replaces the pillager outpost: a Hollowed watchtower, its sigil, its tents and its captive. */
    HOLLOWED_WATCH("hollowed_watch", LandmarkNames.Culture.HOLLOWED, List.of("%s Watch", "The Hollowed Watch at %s", "Watchtower of %s"),
            13, 10, 26, 0, HollowedWatchBuilder::build),
    /** Replaces the desert pyramid: an Artificer reliquary half drowned in sand, its vault sealed with a trap. */
    RELIQUARY("reliquary", LandmarkNames.Culture.ARTIFICER, List.of("Reliquary of %s", "The Sand Reliquary at %s", "%s Tomb"),
            13, 16, 14, 0, ReliquaryBuilder::build),
    /** Replaces the igloo: a trapper's lodge sunk in the snow, with a cold cellar under the floor. */
    TRAPPER_LODGE("trapper_lodge", LandmarkNames.Culture.SETTLER, List.of("%s Lodge", "The Trapper's Lodge at %s", "%s Fur Post"),
            9, 10, 10, 0, TrapperLodgeBuilder::build);

    /** Lays the blocks. Called once per chunk the landmark touches; must be deterministic in its random source. */
    public interface Builder {
        void build(LandmarkPiece piece, Placer placer, RandomSource rnd);
    }

    final String id;
    final LandmarkNames.Culture culture;
    final List<String> titles;
    final int reach;
    final int below;
    final int above;
    /** How deep the water may stand over the ground where it's built (0: dry ground only; a stilt house allows some). */
    final int wetDepth;
    final Builder builder;

    LandmarkKind(String id, LandmarkNames.Culture culture, List<String> titles, int reach, int below, int above, int wetDepth,
                 Builder builder) {
        this.id = id;
        this.culture = culture;
        this.titles = titles;
        this.reach = reach;
        this.below = below;
        this.above = above;
        this.wetDepth = wetDepth;
        this.builder = builder;
    }

    BoundingBox box(BlockPos o) {
        return new BoundingBox(o.getX() - reach, o.getY() - below, o.getZ() - reach, o.getX() + reach, o.getY() + above, o.getZ() + reach);
    }

    public String id() {
        return id;
    }

    static LandmarkKind byId(String id) {
        for (LandmarkKind k : values()) {
            if (k.id.equals(id)) {
                return k;
            }
        }
        return null;
    }
}
