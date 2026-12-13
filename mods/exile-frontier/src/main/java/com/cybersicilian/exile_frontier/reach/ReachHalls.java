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
        BlockPos center = new BlockPos(cx, Math.max(60, gy), cz);

        FoundryData data = FoundryData.get(level.getServer());
        String flag = "reach/" + reach.id + "/hall_built";
        if (!data.hasFlag(flag)) {
            switch (reach) {
                case STRIKEFIELDS -> buildStrikefieldsHall(level, center);
                case LONG_NOON -> buildLongNoonHall(level, center);
                case GLASSMELT -> buildGlassmeltHall(level, center);
                case STILLWORK -> buildStillworkHall(level, center);
            }
            data.setFlag(flag);
        }
        return center.offset(0, 1, -10);
    }

    /**
     * Builds the Escapement's Keeper Hall in the Stillwork (#3302): a 25x25 deepslate and waxed-copper horology court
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
        level.setBlock(center.offset(0, 1, 0), Blocks.CHISELED_COPPER.defaultBlockState(), flags);
        level.setBlock(center.offset(0, 2, 0), Blocks.GOLD_BLOCK.defaultBlockState(), flags);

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
     * Builds the Prism Choir's Keeper Hall in the Long Noon (#3300): a 25x25 quartz and calcite mirror court ringed
     * by eight glass-and-end-rod reflector columns, a central Prismium Ore choir dais with the tuning stone, and a shaded north alcove
     * seating the Lens-grinder.
     */
    public static void buildLongNoonHall(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        for (int dx = -12; dx <= 12; dx++) {
            for (int dz = -12; dz <= 12; dz++) {
                boolean rim = Math.abs(dx) == 12 || Math.abs(dz) == 12;
                boolean innerRing = Math.abs(dx) <= 3 && Math.abs(dz) <= 3;
                Block floor = rim ? Blocks.QUARTZ_BRICKS
                        : (innerRing ? Blocks.SMOOTH_QUARTZ : Blocks.CALCITE);
                level.setBlock(center.offset(dx, 0, dz), floor.defaultBlockState(), flags);
                for (int dy = 1; dy <= 10; dy++) {
                    level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                }
            }
        }
        // Central Prismium Ore choir dais holding the tuning stone
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(center.offset(dx, 0, dz), ReachRegistry.PRISMIUM_ORE.get().defaultBlockState(), flags);
            }
        }
        // The tuning stone (#3199): a Mended Fork used on it calls the Prism Choir, which hangs over it. Nothing
        // stands on the stone: the Choir comes down where the beacon reflector stood.
        level.setBlock(center.offset(0, 1, 0),
                com.cybersicilian.exile_frontier.boss.prism.PrismRegistry.TUNING_STONE.get().defaultBlockState(), flags);

        // Eight reflector columns around the perimeter
        int[][] cols = {{-11, -11}, {0, -11}, {11, -11}, {-11, 0}, {11, 0}, {-11, 11}, {0, 11}, {11, 11}};
        for (int[] c : cols) {
            int sx = c[0], sz = c[1];
            for (int dy = 1; dy <= 5; dy++) {
                Block b = (dy % 2 == 0) ? Blocks.GLASS : Blocks.QUARTZ_PILLAR;
                level.setBlock(center.offset(sx, dy, sz), b.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(sx, 6, sz), Blocks.END_ROD.defaultBlockState(), flags);
        }

        // Shaded north alcove for the Lens-grinder
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -12; dz <= -9; dz++) {
                level.setBlock(center.offset(dx, 4, dz), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), flags);
            }
            level.setBlock(center.offset(dx, 1, -12), Blocks.QUARTZ_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 2, -12), Blocks.QUARTZ_BRICKS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 3, -12), Blocks.QUARTZ_BRICKS.defaultBlockState(), flags);
        }
        level.setBlock(center.offset(-2, 1, -9), Blocks.WHITE_STAINED_GLASS.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 1, -9), Blocks.WHITE_STAINED_GLASS.defaultBlockState(), flags);
        level.setBlock(center.offset(-2, 2, -9), Blocks.END_ROD.defaultBlockState(), flags);
        level.setBlock(center.offset(2, 2, -9), Blocks.END_ROD.defaultBlockState(), flags);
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
