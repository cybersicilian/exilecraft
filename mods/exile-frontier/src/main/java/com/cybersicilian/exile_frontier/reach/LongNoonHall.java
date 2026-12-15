package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.boss.prism.ChoirMirrorBlock;
import com.cybersicilian.exile_frontier.boss.prism.PrismRegistry;
import com.cybersicilian.exile_frontier.boss.prism.TuningStoneBlock;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Long Noon's keeper hall at the Glass Belfry's size (#3454; docs/bosses/19-prism-choir.md, "Summon and arena").
 * The first hall was a 25 by 25 court like the other three Reaches', which the Prism Choir's fight does not fit: its
 * inner mirrors rise at radius 11, where that court's columns stood, and its rim mirrors at radius 20, outside it.
 * This is the hall the fight is written for:
 * <ul>
 *   <li>a round floor of radius {@link #FLOOR}, calcite inside a rim of quartz brick, lit by sixteen lamps set in the
 *   floor (at radius {@link #LAMP_INNER} on the even bearings and {@link #LAMP_OUTER} on the odd, so no mirror ever
 *   stands on one);</li>
 *   <li>the dais of Prismium ore at its centre, with the tuning stone on it;</li>
 *   <li>eight reflector columns at radius {@link #COLUMNS}, on the odd bearings, behind where the rim mirrors rise:
 *   the compass points, and the south arch with them, stay open;</li>
 *   <li>a lattice of eight glass ribs from the columns up to an open oculus {@link #DOME} over the floor, which the
 *   Choir comes down through;</li>
 *   <li>the Lens-grinder's shaded alcove moved out past the rim, due north.</li>
 * </ul>
 * Nothing stands within the floor but the dais, so every mirror site is clear. A world whose first hall is already
 * built gets this one the next time a Mended Fork is used on its stone ({@link #ensure}); a stone holding a fork is
 * left alone until it lets go.
 */
public final class LongNoonHall {
    public static final int FLOOR = 24, COLUMNS = 23, DOME = 22, OCULUS = 4;
    static final int LAMP_INNER = 6, LAMP_OUTER = 16;
    /** Set once this hall stands in a world (the first hall's flag is {@code reach/long_noon/hall_built}). */
    public static final String FLAG = "reach/long_noon/belfry_built";

    private LongNoonHall() {
    }

    /** Whether the column {@code dx}, {@code dz} from the centre is on the round floor. */
    public static boolean onFloor(int dx, int dz) {
        return dx * dx + dz * dz <= FLOOR * FLOOR + FLOOR;
    }

    /**
     * The column, from the centre block, of sixteenth-turn bearing {@code sixteenth} at {@code radius}: the same
     * rounding the Belfry uses to stand a mirror, so a site here is where the fight will put one.
     */
    public static int[] site(int sixteenth, int radius) {
        Vec3 out = ChoirMirrorBlock.facing(sixteenth).scale(radius);
        return new int[]{(int) Math.floor(0.5 + out.x), (int) Math.floor(0.5 + out.z)};
    }

    /** The seat of the Lens-grinder, in the alcove north of the rim. */
    public static BlockPos seat(BlockPos center) {
        return center.offset(0, 1, -(FLOOR + 3));
    }

    /**
     * Builds the hall round {@code center} (the dais's middle block, in the floor) if this world does not have it yet,
     * and answers the resident's seat. A lodged fork defers the build: the fight is on.
     */
    public static BlockPos ensure(ServerLevel level, BlockPos center) {
        FoundryData data = FoundryData.get(level.getServer());
        if (!data.hasFlag(FLAG)) {
            BlockState stone = level.getBlockState(center.above());
            boolean lodged = stone.getBlock() instanceof TuningStoneBlock && stone.getValue(TuningStoneBlock.LODGED);
            if (!lodged) {
                build(level, center);
                data.setFlag(FLAG);
                data.setFlag("reach/" + Reach.LONG_NOON.id + "/hall_built");
            }
        }
        return seat(center);
    }

    /** Lays the hall round {@code center}, over whatever stood there (the first hall, in an older world). */
    public static void build(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        BlockState air = Blocks.AIR.defaultBlockState();
        BlockState kept = level.getBlockState(center.above()); // the stone as it is, if one stands: its rest is kept
        for (int dx = -FLOOR; dx <= FLOOR; dx++) {
            for (int dz = -FLOOR; dz <= FLOOR; dz++) {
                if (!onFloor(dx, dz)) continue;
                double r = Math.sqrt(dx * dx + dz * dz);
                Block floor = r > FLOOR - 1.5 ? Blocks.QUARTZ_BRICKS : r <= 3.5 ? Blocks.SMOOTH_QUARTZ : Blocks.CALCITE;
                level.setBlock(center.offset(dx, 0, dz), floor.defaultBlockState(), flags);
                for (int dy = 1; dy <= DOME + 2; dy++) level.setBlock(center.offset(dx, dy, dz), air, flags);
            }
        }
        // The dais and the tuning stone (#3199): a Mended Fork used on it calls the Prism Choir, which hangs over it.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                level.setBlock(center.offset(dx, 0, dz), ReachRegistry.PRISMIUM_ORE.get().defaultBlockState(), flags);
            }
        }
        level.setBlock(center.above(), kept.getBlock() instanceof TuningStoneBlock ? kept
                : PrismRegistry.TUNING_STONE.get().defaultBlockState(), flags);
        // Floor lamps: sea lanterns flush with the floor, inside and outside the inner mirrors' ring.
        for (int i = 0; i < 8; i++) {
            int[] in = site(i * 2, LAMP_INNER), out = site(i * 2 + 1, LAMP_OUTER);
            level.setBlock(center.offset(in[0], 0, in[1]), Blocks.SEA_LANTERN.defaultBlockState(), flags);
            level.setBlock(center.offset(out[0], 0, out[1]), Blocks.SEA_LANTERN.defaultBlockState(), flags);
        }
        // Eight reflector columns behind the rim mirrors' sites, and a glass rib from each up to the oculus.
        for (int i = 0; i < 8; i++) {
            int[] c = site(i * 2 + 1, COLUMNS);
            for (int dy = 1; dy <= 5; dy++) {
                level.setBlock(center.offset(c[0], dy, c[1]),
                        (dy % 2 == 0 ? Blocks.GLASS : Blocks.QUARTZ_PILLAR).defaultBlockState(), flags);
            }
            level.setBlock(center.offset(c[0], 6, c[1]), Blocks.END_ROD.defaultBlockState(), flags);
            Vec3 dir = ChoirMirrorBlock.facing(i * 2 + 1);
            for (int k = 0; k <= 60; k++) {
                double t = k / 60.0 * Math.PI / 2.0;
                double r = OCULUS + (COLUMNS - OCULUS) * Math.cos(t), y = 7 + (DOME - 7) * Math.sin(t);
                BlockPos rib = center.offset((int) Math.floor(0.5 + dir.x * r), (int) Math.round(y), (int) Math.floor(0.5 + dir.z * r));
                if (level.getBlockState(rib).isAir()) level.setBlock(rib, Blocks.GLASS.defaultBlockState(), flags);
            }
        }
        for (int k = 0; k < 64; k++) { // the oculus's ring
            double a = k * Math.PI / 32.0;
            BlockPos ring = center.offset((int) Math.floor(0.5 + Math.cos(a) * OCULUS), DOME, (int) Math.floor(0.5 + Math.sin(a) * OCULUS));
            level.setBlock(ring, Blocks.QUARTZ_BRICKS.defaultBlockState(), flags);
        }
        alcove(level, center, flags);
        // An older world's Lens-grinder sat where the north inner mirror now rises: to the new seat.
        BlockPos seat = seat(center);
        for (TownspersonEntity sitter : level.getEntitiesOfClass(TownspersonEntity.class,
                new AABB(center.offset(0, 1, -10)).inflate(3.0, 2.0, 3.0))) {
            sitter.teleportTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5);
        }
    }

    /** The shaded alcove north of the rim: a floor, a back wall, a slab roof, two panes of white glass with rods. */
    private static void alcove(ServerLevel level, BlockPos center, int flags) {
        int near = -(FLOOR + 1), far = -(FLOOR + 5);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = far; dz <= near; dz++) {
                level.setBlock(center.offset(dx, 0, dz), Blocks.QUARTZ_BRICKS.defaultBlockState(), flags);
                for (int dy = 1; dy <= 3; dy++) level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                if (dz < near) level.setBlock(center.offset(dx, 4, dz), Blocks.SMOOTH_QUARTZ_SLAB.defaultBlockState(), flags);
            }
            for (int dy = 1; dy <= 3; dy++) level.setBlock(center.offset(dx, dy, far), Blocks.QUARTZ_BRICKS.defaultBlockState(), flags);
        }
        for (int dx = -2; dx <= 2; dx += 4) {
            level.setBlock(center.offset(dx, 1, near - 1), Blocks.WHITE_STAINED_GLASS.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 2, near - 1), Blocks.END_ROD.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 3, near - 1), Blocks.QUARTZ_PILLAR.defaultBlockState(), flags);
        }
    }
}
