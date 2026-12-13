package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The Reaches' Keeper Halls (#3299, #3300; docs/progression/acts/act-10-reaches.md § The build spec):
 * each Reach builds one Keeper's Hall — the boss arena where its stranded resident sits until the keeper falls.
 * Built once per world when the first player arrives, at a deterministic offset from the landing lodestone.
 */
public final class ReachHalls {
    public static final int HALL_DISTANCE = 128;

    private ReachHalls() {}

    /**
     * Ensures the Reach's Keeper Hall exists (once per world) and returns the resident's seat position inside it.
     */
    public static BlockPos ensureHall(ServerLevel level, Reach reach, BlockPos landing) {
        int cx = landing.getX() + HALL_DISTANCE;
        int cz = landing.getZ();
        level.getChunk(cx >> 4, cz >> 4);
        int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, cx, cz) - 1;
        BlockPos center = settled(level, reach, new BlockPos(cx, Math.max(60, gy), cz));
        // The Long Noon's hall is the Glass Belfry: larger, its seat past the rim, and rebuilt once over the first (#3454).
        if (reach == Reach.LONG_NOON) return LongNoonHall.ensure(level, center);
        // The Stillwork's hall is the Great Dial: the clock's own size, rebuilt once over the first (#3459).
        if (reach == Reach.STILLWORK) return StillworkDial.ensure(level, center);

        FoundryData data = FoundryData.get(level.getServer());
        String flag = "reach/" + reach.id + "/hall_built";
        if (!data.hasFlag(flag)) {
            switch (reach) {
                case STRIKEFIELDS -> buildStrikefieldsHall(level, center);
                case LONG_NOON -> buildLongNoonHall(level, center);
                case GLASSMELT -> buildGlassmeltHall(level, center);
                case STILLWORK -> StillworkDial.build(level, center);
            }
            data.setFlag(flag);
        }
        // The keeper's call (#3459): set once, in a new hall and in one an older world already built.
        String call = "reach/" + reach.id + "/call_set";
        if (!data.hasFlag(call)) {
            if (reach == Reach.STRIKEFIELDS) setMasterSwitch(level, center);
            if (reach == Reach.GLASSMELT) buildCastingPier(level, center);
            data.setFlag(call);
        }
        // The Spire Forest's pools (Ian, 2026-12-13, #3453): part of the Strikefields hall, not dug by the Tyrant's wheel.
        if (reach == Reach.STRIKEFIELDS
                && !data.hasFlag(com.cybersicilian.exile_frontier.boss.tyrant.SpireForestPools.FLAG)) {
            com.cybersicilian.exile_frontier.boss.tyrant.SpireForestPools.lay(level, center);
            data.setFlag(com.cybersicilian.exile_frontier.boss.tyrant.SpireForestPools.FLAG);
        }
        return center.offset(0, 1, -10);
    }

    /**
     * A built hall's centre is its dais's middle block, in the floor. The heightmap finds the top of whatever stands
     * on the dais (a keyhole, a tuning stone, a plinth and its rod), so once a hall is built its centre is looked for
     * down that column by the dais's ore, and a later visit lands on the same block the first one built round (#3459).
     */
    static BlockPos settled(ServerLevel level, Reach reach, BlockPos top) {
        if (!FoundryData.get(level.getServer()).hasFlag("reach/" + reach.id + "/hall_built")) return top;
        Block dais = switch (reach) {
            case STRIKEFIELDS -> ReachRegistry.FULGURIUM_ORE.get();
            case LONG_NOON -> ReachRegistry.PRISMIUM_ORE.get();
            case GLASSMELT -> ReachRegistry.PYRRHIUM_ORE.get();
            case STILLWORK -> ReachRegistry.TENSIUM_ORE.get();
        };
        for (int down = 0; down <= DAIS_DEPTH; down++) {
            if (level.getBlockState(top.below(down)).is(dais)) return top.below(down);
        }
        return top;
    }

    /** How far under the top of a hall's centre column its dais may lie: under the Arc Tyrant's raised throne at most. */
    static final int DAIS_DEPTH = 64;

    /** How far south of the Glassmelt hall's hearth the Casting Stone stands: the Wyrm's basin is centred on the hearth. */
    public static final int PIER = com.cybersicilian.exile_frontier.boss.wyrm.CastingStoneBlock.CAST;

    /**
     * The Arc Tyrant's call (#3459; docs/bosses/18-arc-tyrant.md § Summon and arena): the Master Switch against the
     * south face of the Strikefields hall's discharge plinth, which is the throne's foot.
     */
    public static void setMasterSwitch(ServerLevel level, BlockPos center) {
        level.setBlock(center.offset(0, 1, 1),
                com.cybersicilian.exile_frontier.boss.tyrant.TyrantRegistry.MASTER_SWITCH.get().defaultBlockState()
                        .setValue(com.cybersicilian.exile_frontier.boss.tyrant.MasterSwitchBlock.FACING,
                                net.minecraft.core.Direction.SOUTH), Block.UPDATE_CLIENTS);
    }

    /**
     * The Crucible Wyrm's call (#3459; docs/bosses/17-crucible-wyrm.md § Summon and arena): a basalt pier three wide
     * from the Glassmelt hall's south rim out to the Strand's edge, {@link #PIER} blocks from the hearth, with the
     * Casting Stone at its end facing back over the hearth and the stone's rod (a chain on a post) beside it. A lure
     * cast from the stone lands on the hearth, so the basin is centred there.
     */
    public static void buildCastingPier(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        for (int dz = 13; dz <= PIER + 1; dz++) {
            for (int dx = -1; dx <= 1; dx++) {
                level.setBlock(center.offset(dx, 0, dz), (dx == 0 ? Blocks.POLISHED_BASALT : Blocks.SMOOTH_BASALT).defaultBlockState(), flags);
                for (int dy = 1; dy <= 4; dy++) level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
            }
        }
        // The way out of the hall onto the pier: the south column and the rim behind it make way.
        for (int dy = 1; dy <= 7; dy++) level.setBlock(center.offset(0, dy, 11), Blocks.AIR.defaultBlockState(), flags);
        level.setBlock(center.offset(0, 1, PIER),
                com.cybersicilian.exile_frontier.boss.wyrm.WyrmRegistry.CASTING_STONE.get().defaultBlockState()
                        .setValue(com.cybersicilian.exile_frontier.boss.wyrm.CastingStoneBlock.FACING,
                                net.minecraft.core.Direction.NORTH), flags);
        level.setBlock(center.offset(1, 1, PIER), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), flags);
        level.setBlock(center.offset(1, 2, PIER), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), flags);
        level.setBlock(center.offset(1, 3, PIER), Blocks.CHAIN.defaultBlockState(), flags);
        level.setBlock(center.offset(-1, 1, PIER), Blocks.SHROOMLIGHT.defaultBlockState(), flags);
    }

    /**
     * Builds the Escapement's first Keeper Hall in the Stillwork (#3302; the Great Dial, {@link StillworkDial}, is
     * built over it now, #3459): a 25x25 deepslate and waxed-copper horology court
     * ringed by eight brass-and-gold pendulum columns, a central Tensium Ore escapement dais, and a quiet north
     * workshop alcove seating the Horologist.
     */
    public static void buildStillworkHall(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                boolean rim = Math.abs(dx) == 12 || Math.abs(dz) == 12;
                boolean innerRing = Math.abs(dx) <= 3 && Math.abs(dz) <= 3;
                Block floor = rim ? Blocks.POLISHED_DEEPSLATE
                        : (innerRing ? Blocks.WAXED_CUT_COPPER : Blocks.DEEPSLATE_TILES);
                level.setBlock(center.offset(dx, 0, dz), floor.defaultBlockState(), flags);
                for (int dy = 1; dy <= 10; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
        // Central Tensium Ore escapement dais
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(center.offset(dx, 0, dz), ReachRegistry.TENSIUM_ORE.get().defaultBlockState(), flags);
            }
        }
        // No keyhole here: the arbor's keyhole is the Great Dial's alone (Ian, 2026-12-13, #3453; StillworkDial.build).

        // Eight pendulum pillars around the perimeter
        int[][] pillars = {{-11, -11}, {0, -11}, {11, -11}, {-11, 0}, {11, 0}, {-11, 11}, {0, 11}, {11, 11}};
        for (int[] p : pillars) {
            int sx = p[0], sz = p[1];
            for (int dy = 1; dy <= 6; dy++) {
                Block b = (dy % 2 == 0) ? Blocks.WAXED_CUT_COPPER : Blocks.DEEPSLATE_BRICKS;
                level.setBlock(center.offset(sx, dy, sz), b.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(sx, 7, sz), Blocks.LANTERN.defaultBlockState(), flags);
        }

        // Quiet north horology alcove for the Horologist
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -12; dz <= -9; dz++) {
                level.setBlock(center.offset(dx, 4, dz), Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(dx, 1, -12), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 2, -12), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 3, -12), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), flags);
        }
        level.setBlock(center.offset(-2, 1, -9), Blocks.WAXED_COPPER_GRATE.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 1, -9), Blocks.WAXED_COPPER_GRATE.defaultBlockState(), flags);
        level.setBlock(center.offset(-2, 2, -9), Blocks.LANTERN.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 2, -9), Blocks.LANTERN.defaultBlockState(), flags);
    }

    /**
     * Builds the Crucible Wyrm's Keeper Hall in the Glassmelt (#3301): a 25x25 basalt and polished blackstone kiln
     * court ringed by eight red-glass furnace stacks, a central Pyrrhium Ore hearth, and a blue-ice cooled north
     * alcove seating the Glassblower.
     */
    public static void buildGlassmeltHall(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                boolean rim = Math.abs(dx) == 12 || Math.abs(dz) == 12;
                boolean innerRing = Math.abs(dx) <= 3 && Math.abs(dz) <= 3;
                Block floor = rim ? Blocks.POLISHED_BLACKSTONE_BRICKS
                        : (innerRing ? Blocks.SMOOTH_BASALT : Blocks.BLACKSTONE);
                level.setBlock(center.offset(dx, 0, dz), floor.defaultBlockState(), flags);
                for (int dy = 1; dy <= 10; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
        // Central Pyrrhium Ore crucible hearth
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(center.offset(dx, 0, dz), ReachRegistry.PYRRHIUM_ORE.get().defaultBlockState(), flags);
            }
        }
        level.setBlock(center.offset(0, 1, 0), Blocks.MAGMA_BLOCK.defaultBlockState(), flags);

        // Eight kiln-glass furnace stacks around the perimeter
        int[][] stacks = {{-11, -11}, {0, -11}, {11, -11}, {-11, 0}, {11, 0}, {-11, 11}, {0, 11}, {11, 11}};
        for (int[] s : stacks) {
            int sx = s[0], sz = s[1];
            for (int dy = 1; dy <= 6; dy++) {
                Block b = (dy % 2 == 0) ? Blocks.RED_STAINED_GLASS : Blocks.POLISHED_BASALT;
                level.setBlock(center.offset(sx, dy, sz), b.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(sx, 7, sz), Blocks.SHROOMLIGHT.defaultBlockState(), flags);
        }

        // Cooled north alcove for the Glassblower
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -12; dz <= -9; dz++) {
                level.setBlock(center.offset(dx, 4, dz), Blocks.POLISHED_BLACKSTONE_SLAB.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(dx, 1, -12), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 2, -12), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 3, -12), Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState(), flags);
        }
        level.setBlock(center.offset(-2, 1, -9), Blocks.BLUE_ICE.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 1, -9), Blocks.BLUE_ICE.defaultBlockState(), flags);
        level.setBlock(center.offset(-2, 2, -9), Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 2, -9), Blocks.ORANGE_STAINED_GLASS.defaultBlockState(), flags);
    }

    /**
     * Builds the Prism Choir's Keeper Hall in the Long Noon (#3300), at the Glass Belfry's size (#3454): a round floor
     * of radius 24 with the tuning stone on its Prismium dais, eight reflector columns and a glass lattice at the rim,
     * and the Lens-grinder's alcove north of it. See {@link LongNoonHall}.
     */
    public static void buildLongNoonHall(ServerLevel level, BlockPos center) {
        LongNoonHall.build(level, center);
    }

    /**
     * Builds the Arc Tyrant's Keeper Hall in the Strikefields (#3299): a 25x25 oxidized-copper and tuff arena ringed
     * by eight lightning-rod spires, a central Fulgurium-inlaid discharge plinth, and a roofed insulated north alcove
     * for the Lineman.
     */
    public static void buildStrikefieldsHall(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        // 25x25 floor & open air dome
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                boolean rim = Math.abs(dx) == 12 || Math.abs(dz) == 12;
                boolean innerRing = Math.abs(dx) <= 3 && Math.abs(dz) <= 3;
                Block floor = rim ? Blocks.POLISHED_TUFF
                        : (innerRing ? Blocks.OXIDIZED_CUT_COPPER : Blocks.TUFF_BRICKS);
                level.setBlock(center.offset(dx, 0, dz), floor.defaultBlockState(), flags);
                for (int dy = 1; dy <= 10; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
        // Central discharge plinth with Fulgurium Ore foundation
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(center.offset(dx, 0, dz), ReachRegistry.FULGURIUM_ORE.get().defaultBlockState(), flags);
            }
        }
        level.setBlock(center.offset(0, 1, 0), Blocks.COPPER_BLOCK.defaultBlockState(), flags);
        level.setBlock(center.offset(0, 2, 0), Blocks.LIGHTNING_ROD.defaultBlockState(), flags);

        // Eight perimeter copper-and-lightning-rod spires
        int[][] spires = {{-11, -11}, {0, -11}, {11, -11}, {-11, 0}, {11, 0}, {-11, 11}, {0, 11}, {11, 11}};
        for (int[] sp : spires) {
            int sx = sp[0], sz = sp[1];
            for (int dy = 1; dy <= 6; dy++) {
                Block b = (dy % 2 == 0) ? Blocks.OXIDIZED_COPPER : Blocks.CUT_COPPER;
                level.setBlock(center.offset(sx, dy, sz), b.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(sx, 7, sz), Blocks.LIGHTNING_ROD.defaultBlockState(), flags);
        }

        // Sheltered insulated alcove on the north side for the Lineman
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -12; dz <= -9; dz++) {
                level.setBlock(center.offset(dx, 4, dz), Blocks.WAXED_OXIDIZED_CUT_COPPER_SLAB.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(dx, 1, -12), Blocks.TUFF_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 2, -12), Blocks.TUFF_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 3, -12), Blocks.TUFF_BRICKS.defaultBlockState(), flags);
        }
        level.setBlock(center.offset(-2, 1, -9), Blocks.COPPER_GRATE.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 1, -9), Blocks.COPPER_GRATE.defaultBlockState(), flags);
        level.setBlock(center.offset(-2, 2, -9), Blocks.COPPER_BULB.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 2, -9), Blocks.COPPER_BULB.defaultBlockState(), flags);
    }
}
