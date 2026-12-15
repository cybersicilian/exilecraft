package com.cybersicilian.exile_wilderness.world.thanok;

import static com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan.*;

import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.thanok.MinesOfThanok.Mason;
import com.cybersicilian.exile_wilderness.world.wonder.WonderBlocks;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The Galleries (docs/places/mines-of-thanok.md § The parts): three levels of mine cut into the cavern's east wall.
 * Each level is an adit running east with a rail down it and timber sets every fourth block, and three pairs of
 * drifts off it that end in a face or an old store. The lowest opens on the cavern floor; the upper two are reached
 * by a timber gantry with a ladder, and a plank walk from it to the wall. The old drifts are the place's dungeon: what
 * the miners hid is in their stores, and the terrain's own caves that the adits cut are the back ways in.
 */
final class ThanokGalleries {
    private static final BlockState PLANK = Blocks.DARK_OAK_PLANKS.defaultBlockState();
    private static final BlockState LOG = Blocks.DARK_OAK_LOG.defaultBlockState();
    private static final BlockState POST = Blocks.DARK_OAK_FENCE.defaultBlockState();
    static final String LOOT = "exile_wilderness:chests/thanok/gallery";
    /** Drifts leave the adit at these x, {@link #DRIFT} blocks each way. */
    static final int[] DRIFTS = {186, 204, 222};
    static final int DRIFT = 12;
    /** The gantry's ladder stands here, west of the adits' mouths. */
    static final int GANTRY_X = 168;

    private ThanokGalleries() {
    }

    /** A level's adit runs along this z: the three are side by side, so no level lies over another's mouth. */
    static int aditZ(int tier) {
        return (tier - 1) * 22;
    }

    static int tierY(int tier) {
        return FLOOR + tier * TIER_RISE;
    }

    static void build(Mason m) {
        KeepCanvas c = m.canvas();
        for (int tier = 0; tier < TIERS; tier++) {
            int y = tierY(tier);
            int az = aditZ(tier);
            for (int x = Math.max(GALLERY_X, m.x0()); x <= Math.min(GALLERY_END, m.x1()); x++) {
                adit(c, x, y, az);
            }
            for (int dx : DRIFTS) {
                for (int side : new int[] {-1, 1}) {
                    drift(m, dx, y, az, side, tier);
                }
            }
            if (tier > 0) {
                gantry(c, y, az);
            }
        }
        // The gang at the adits' mouths.
        c.set(GANTRY_X - 4, FLOOR, 4, WonderBlocks.state(ThanokForgeFloor.SHACKLE, Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState()));
        for (int i = 0; i < 3; i++) {
            WonderBlocks.station(m.level(), m.box(), m.world(GANTRY_X - 5 + i, FLOOR, 6), ThanokForgeFloor.BONDSMAN, 90f);
        }
        WonderBlocks.station(m.level(), m.box(), m.world(GANTRY_X - 8, FLOOR, 2), ThanokForgeFloor.OVERSEER, 270f);
    }

    /** One block's length of adit: three wide, four high, floored, with a rail and, every fourth block, a timber set. */
    private static void adit(KeepCanvas c, int x, int y, int az) {
        boolean set = Math.floorMod(x, 4) == 0;
        for (int dz = -1; dz <= 1; dz++) {
            BlockState below = c.get(x, y - 1, az + dz);
            if (below.isAir() || !below.getFluidState().isEmpty()) {
                c.set(x, y - 1, az + dz, PLANK); // a plank walk wherever the rock gives out
            }
            for (int h = 0; h < 4; h++) {
                BlockState s = KeepCanvas.AIR;
                if (set && dz != 0 && h < 3) {
                    s = POST;
                } else if (set && h == 3) {
                    s = KeepCanvas.axis(LOG, Direction.Axis.Z);
                }
                c.set(x, y + h, az + dz, s);
            }
        }
        c.set(x, y, az, Blocks.RAIL.defaultBlockState());
        if (Math.floorMod(x, 8) == 2) {
            c.set(x, y + 3, az, ThanokForgeFloor.LANTERN);
        }
    }

    /** A drift off the adit: three wide, three high, ending in an old store (a find) or a bare face. */
    private static void drift(Mason m, int dx, int y, int az, int side, int tier) {
        KeepCanvas c = m.canvas();
        for (int k = 2; k <= DRIFT; k++) {
            int z = az + side * k;
            for (int w = -1; w <= 1; w++) {
                BlockState below = c.get(dx + w, y - 1, z);
                if (below.isAir() || !below.getFluidState().isEmpty()) {
                    c.set(dx + w, y - 1, z, PLANK);
                }
                for (int h = 0; h < 3; h++) {
                    c.set(dx + w, y + h, z, KeepCanvas.AIR);
                }
            }
            if (k % 5 == 0) {
                c.set(dx - 1, y, z, POST);
                c.set(dx + 1, y, z, POST);
                c.set(dx - 1, y + 1, z, POST);
                c.set(dx + 1, y + 1, z, POST);
                for (int w = -1; w <= 1; w++) {
                    c.set(dx + w, y + 2, z, KeepCanvas.axis(LOG, Direction.Axis.X));
                }
            }
        }
        int end = az + side * DRIFT;
        if (Math.floorMod(WonderBlocks.hash(dx, tier, side), 3) != 0) {
            BlockState barrel = Blocks.BARREL.defaultBlockState().setValue(BlockStateProperties.FACING, Direction.UP);
            WonderBlocks.loot(m.level(), m.box(), m.world(dx, y, end), barrel, LOOT, m.seed());
            c.set(dx + 1, y, end, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
        }
        c.set(dx - 1, y + 1, end, Blocks.SOUL_LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, false));
        c.set(dx - 1, y, end, Blocks.COBBLED_DEEPSLATE.defaultBlockState());
    }

    /** The gantry to an upper level: a ladder up a timber post from the floor, and a plank walk east to the adit. */
    private static void gantry(KeepCanvas c, int y, int az) {
        BlockState ladder = Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.WEST);
        for (int h = FLOOR; h < y; h++) {
            c.set(GANTRY_X, h, az, LOG);
            c.set(GANTRY_X - 1, h, az, ladder);
        }
        for (int x = GANTRY_X - 1; x < GALLERY_X; x++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (x == GANTRY_X - 1 && dz == 0) {
                    continue; // the ladder comes up through the walk
                }
                c.set(x, y - 1, az + dz, PLANK);
                if (dz != 0 && x >= GANTRY_X) {
                    c.set(x, y, az + dz, POST);
                }
            }
        }
        c.set(GANTRY_X - 2, y - 1, az, PLANK);
    }
}
