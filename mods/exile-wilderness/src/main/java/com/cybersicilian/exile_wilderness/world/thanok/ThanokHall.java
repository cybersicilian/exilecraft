package com.cybersicilian.exile_wilderness.world.thanok;

import static com.cybersicilian.exile_wilderness.world.thanok.ThanokPlan.*;

import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.world.capital.Capitals;
import com.cybersicilian.exile_wilderness.world.keep.KeepCanvas;
import com.cybersicilian.exile_wilderness.world.thanok.MinesOfThanok.Mason;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * The Gilded Hall (docs/places/mines-of-thanok.md § The parts): the overseers' black and gold hall on the spur the
 * terrain raises against the cavern's north wall, and the causeway of stairs up to its gate. The hall, its wall and
 * towers, the counting house, the collar forge and the cells are planned and furnished by the capitals' planner from
 * the style {@code thanok_hall} (rooms are data: {@code exile/quarters/thanok_hall.json}). Under the winch in the
 * shaft house a lined shaft goes down toward the Hearth: the way Thanok's iron leaves for Kaplan's keep (#1944).
 */
final class ThanokHall {
    static final String STYLE = "thanok_hall";
    /** The decor role of the shaft's winch in the style's rooms. */
    static final String WINCH = "winch";
    private static final BlockState GILT = Blocks.GILDED_BLACKSTONE.defaultBlockState();

    private ThanokHall() {
    }

    static void build(Mason m) {
        KeepCanvas c = m.canvas();
        causeway(c, m);
        BlockPos ground = m.world(0, HALL_Y, HALL_Z);
        Capitals.lay(m.level(), m.box(), ground, STYLE, m.seed());
        shaft(c, m, ground);
    }

    /**
     * The causeway: stairs five wide from the floor at {@link ThanokPlan#CAUSEWAY_FOOT} up to the spur's edge, a block
     * a step, between walls with gilt posts; cut clear through the spur's talus, then level to the hall's gate.
     */
    private static void causeway(KeepCanvas c, Mason m) {
        BlockState stair = Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.NORTH);
        int gate = HALL_Z + 34;
        for (int z = Math.max(gate, m.z0()); z <= Math.min(CAUSEWAY_FOOT, m.z1()); z++) {
            // The step's top: the floor at the foot, one higher each block north, the hall's ground past the edge.
            int feet = Math.min(HALL_Y, FLOOR + (CAUSEWAY_FOOT - z));
            boolean climbing = z >= SPUR.maxZ() && z < CAUSEWAY_FOOT;
            for (int x = -CAUSEWAY_HALF - 1; x <= CAUSEWAY_HALF + 1; x++) {
                boolean side = Math.abs(x) == CAUSEWAY_HALF + 1;
                for (int y = feet - 4; y < feet - 1; y++) {
                    c.set(x, y, z, ThanokForgeFloor.CUT_BRICK);
                }
                if (side) {
                    c.set(x, feet - 1, z, ThanokForgeFloor.CUT_BRICK);
                    c.set(x, feet, z, Math.floorMod(z, 6) == 0 ? GILT : ThanokForgeFloor.CUT_WALL);
                    if (Math.floorMod(z, 6) == 0) {
                        c.set(x, feet + 1, z, Blocks.SOUL_LANTERN.defaultBlockState());
                    }
                } else {
                    c.set(x, feet - 1, z, climbing ? stair : ThanokForgeFloor.CUT);
                    for (int y = feet; y < feet + 5; y++) {
                        c.set(x, y, z, KeepCanvas.AIR);
                    }
                }
            }
        }
    }

    /** The shaft under the winch: three by three, lined, a chain down its middle, as deep as the world lets it go. */
    private static void shaft(KeepCanvas c, Mason m, BlockPos ground) {
        CityPlan plan = Capitals.planOf(STYLE, m.seed());
        if (plan == null) {
            return;
        }
        for (CityPlan.Building b : plan.buildings()) {
            for (CityPlan.Room r : b.rooms()) {
                for (CityPlan.Fit f : r.fits()) {
                    if (!WINCH.equals(f.role()) || r.floor() != 0) {
                        continue;
                    }
                    int x = f.x();
                    int z = HALL_Z + f.z();
                    int top = HALL_Y + b.floorY() - 1;
                    for (int dx = -2; dx <= 2; dx++) {
                        for (int dz = -2; dz <= 2; dz++) {
                            boolean open = Math.abs(dx) <= 1 && Math.abs(dz) <= 1;
                            boolean mid = dx == 0 && dz == 0;
                            for (int y = CHANNEL_BED - 3; y <= top; y++) {
                                if (y == top && mid) {
                                    continue; // the winch stands on the shaft's cap
                                }
                                BlockState s = !open ? ThanokForgeFloor.BRICK : y == top ? ThanokForgeFloor.BARS
                                        : mid ? ThanokForgeFloor.CHAIN : KeepCanvas.AIR;
                                c.set(x + dx, y, z + dz, s);
                            }
                        }
                    }
                    return;
                }
            }
        }
    }
}
