package com.cybersicilian.exile_wilderness.world.island;

import com.cybersicilian.exile_wilderness.world.landmark.Placer;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * What stands on a floating island (docs/welkin.md, "What stands on the islands"). Each island's JSON lists the kinds
 * it may get with weights ({@code hut.buildings}); one is drawn per island. Every kind holds the island's chest (the
 * sky chest on the Welkin's), and each has one verb of its own. A kind is sited one of three ways: on a level pad, on
 * a lake's shore, or on a lake's bed.
 */
public enum IslandBuilding implements StringRepresentable {
    /** The artificer order's lookout: a hall and a tower climbed to a railed deck. Verb: keep watch. */
    LOOKOUT_AERIE("lookout_aerie", Siting.PAD, 4, 16, Aerie::lookout),
    /** The same lookout in ruin: the hall roofless, the tower fallen across the grass. Verb: search the rubble. */
    FALLEN_AERIE("fallen_aerie", Siting.PAD, 4, 6, Aerie::fallen),
    /** The order's stable for sky horses, with pegasi still in two stalls. Verb: tame. */
    PEGASUS_MEWS("pegasus_mews", Siting.PAD, 5, 9, SkyBuildings::mews),
    /** A copper-framed glasshouse gone wild, its seed store intact. Verb: gather. */
    GLASSHOUSE("glasshouse", Siting.PAD, 4, 9, SkyBuildings::glasshouse),
    /** An Artificer airship come down on the island: ribs, torn envelope, spilled cargo. Verb: salvage. */
    AIRSHIP_WRECK("airship_wreck", Siting.PAD, 6, 9, AirshipWreck::build),
    /** A glowstone portal frame on a pale dais, a few blocks fallen out. Verb: mend (and open the Aether). */
    AETHER_GATE("aether_gate", Siting.PAD, 4, 8, SkyBuildings::aetherGate),
    /** A boathouse on stilts in a sky lake with a jetty to the shore and a fisher's tackle. Verb: fish. */
    BOATHOUSE("boathouse", Siting.SHORE, 3, 7, LakeBuildings::boathouse),
    /** A glass dome sunk on a sky lake's bed, dry inside. Verb: dive. */
    DROWNED_DOME("drowned_dome", Siting.LAKE_BED, 3, 1, LakeBuildings::dome),
    /** A skrythe's nest of torn-up logs with the wyvern at home and its hoard under the lining. Verb: raid. */
    WYVERN_ROOST("wyvern_roost", Siting.PAD, 7, 4, WyvernRoost::build),
    /** An Aviari loft: a round windspar tower entered only by flight-holes high up, nests and the chest inside. Verb: reach. */
    AVIARI_LOFT("aviari_loft", Siting.PAD, 5, 17, AviariBuildings::loft),
    /** An Aviari wind shrine: a ring of tall poles hung with bells, chimes and lanterns round a dais. Verb: ring. */
    WIND_SHRINE("wind_shrine", Siting.PAD, 5, 11, AviariBuildings::windShrine),
    /** An Aviari fledging ledge: a deck on tall posts with a plank run out over nothing, hay below. Verb: leap. */
    FLEDGING_LEDGE("fledging_ledge", Siting.PAD, 6, 13, AviariBuildings::fledgingLedge),
    /** Aviari sky biers: their dead laid on platforms on tall poles, the grave goods on the tallest. Verb: pay respects. */
    SKY_BIER("sky_bier", Siting.PAD, 5, 12, AviariBuildings::skyBier),
    /** An Aviari watch spire: one tall mast with a crow's nest and a signal deck with a brazier on top. Verb: signal. */
    WATCH_SPIRE("watch_spire", Siting.PAD, 4, 26, AviariTowers::watchSpire),
    /** Aviari twin towers of unlike heights joined high up by a railless rope bridge. Verb: cross. */
    TWIN_TOWERS("twin_towers", Siting.PAD, 8, 19, AviariTowers::twinTowers),
    /** An Aviari tiered roost: a mast with five open rings of perches, narrowing as they climb. Verb: perch. */
    TIERED_ROOST("tiered_roost", Siting.PAD, 6, 24, AviariTowers::tieredRoost),
    /** An Aviari granary on four long legs, its only opening a hatch under the thatch. Verb: gather. */
    STILT_GRANARY("stilt_granary", Siting.PAD, 4, 15, AviariTowers::stiltGranary),
    /** An Aviari wind wheel: a tapering tower with a four-armed wheel of sails and an open lantern room. Verb: read the wind. */
    WIND_WHEEL("wind_wheel", Siting.PAD, 6, 20, AviariTowers::windWheel),
    /**
     * The Fortress of Solitude (docs/places/fortress-of-solitude.md): the Dread Lich's fortress, which is its whole
     * island: an outer curtain at the rim, an inner ward with his lieutenants' three ranges, the keep. Verb: storm.
     */
    FORTRESS_OF_SOLITUDE("fortress_of_solitude", Siting.CROWN, FortressOfSolitude.HALF, FortressOfSolitude.HEIGHT,
            FortressOfSolitude.REACH, FortressOfSolitude::build);

    public static final Codec<IslandBuilding> CODEC = StringRepresentable.fromEnum(IslandBuilding::values);

    /** How a kind finds its spot on the island. */
    enum Siting {
        /** A level pad well inside the rim, away from the lake; the ground blends into it. */
        PAD,
        /**
         * The whole top of the island, at its middle: the island is levelled under the building, which may reach to
         * the rim and past it on its own footing. Always fits, so it asks nothing of the island but its size.
         */
        CROWN,
        /** Over a lake's water near its shore, facing the shore, away from the stream. */
        SHORE,
        /** On a lake's bed at its middle; needs a lake 4 deep. */
        LAKE_BED
    }

    /** Lays a building's blocks; called once per chunk the island touches, deterministic in its random source. */
    interface Builder {
        void build(Placer pl, RandomSource rnd, Site site);
    }

    final String id;
    final Siting siting;
    /** Half its width with eaves (the pad is a block wider). */
    final int half;
    /** Its height over its floor, finial included. */
    final int height;
    /**
     * How far from the island's middle the kind builds on rock of its own, past the island (the fortress's castles on
     * their islets); 0 for a kind that keeps to its pad. The island's box is widened to hold it.
     */
    final int reach;
    final Builder builder;

    IslandBuilding(String id, Siting siting, int half, int height, Builder builder) {
        this(id, siting, half, height, 0, builder);
    }

    IslandBuilding(String id, Siting siting, int half, int height, int reach, Builder builder) {
        this.id = id;
        this.siting = siting;
        this.half = half;
        this.height = height;
        this.reach = reach;
        this.builder = builder;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    /** The tallest kind's height, which every island leaves room for under the build limit. */
    static int tallest() {
        int h = 0;
        for (IslandBuilding b : values()) {
            h = Math.max(h, b.height);
        }
        return h;
    }

    /** The kind saved under this id, or null for a cut kind (the climbers' scaffold), whose island then stands bare. */
    static IslandBuilding byId(String id) {
        if (id.isEmpty()) {
            return LOOKOUT_AERIE; // saves from before the kinds were drawn hold the aerie
        }
        for (IslandBuilding b : values()) {
            if (b.id.equals(id)) {
                return b;
            }
        }
        return null;
    }

    /** Lays the island's building for the chunk being generated. */
    static void place(WorldGenLevel level, ChunkGenerator generator, BoundingBox chunkBox, IslandPlan plan,
                      IslandShape shape) {
        IslandPlan.Hut hut = plan.hut();
        IslandBuilding kind = hut.kind();
        int base = switch (kind.siting) {
            case PAD, CROWN -> shape.padTop();
            case SHORE -> 0;
            case LAKE_BED -> -shape.water(hut.dx(), hut.dz()) + 1; // on the bed, under the water
        };
        BlockPos origin = plan.origin().offset(hut.dx(), base, hut.dz());
        Placer pl = new Placer(level, generator, chunkBox, origin, hut.facing());
        kind.builder.build(pl, RandomSource.create(plan.seed() ^ 0xAE21EL), new Site(plan, shape, hut.loot(), pl, base));
    }

    /**
     * What a builder may ask of the island, in its own local frame: the ground's height and the water's depth under
     * a local column (heights from the building's floor), and the island's chest.
     */
    record Site(IslandPlan plan, IslandShape shape, ResourceKey<LootTable> loot, Placer pl, int base) {
        /** Whether a local column is on the island. */
        boolean inside(int x, int z) {
            BlockPos w = pl.world(x, 0, z);
            return shape.inside(w.getX() - plan.origin().getX(), w.getZ() - plan.origin().getZ());
        }

        /** The island's top under a local column, from the building's floor (the first block above it is top + 1). */
        int top(int x, int z) {
            BlockPos w = pl.world(x, 0, z);
            return shape.top(w.getX() - plan.origin().getX(), w.getZ() - plan.origin().getZ()) - base;
        }

        /** How deep the water stands in a local column (0 on dry ground or off the island). */
        int water(int x, int z) {
            BlockPos w = pl.world(x, 0, z);
            int dx = w.getX() - plan.origin().getX();
            int dz = w.getZ() - plan.origin().getZ();
            return shape.inside(dx, dz) ? shape.water(dx, dz) : 0;
        }
    }
}
