package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_frontier.boss.escapement.DialKeyholeBlock;
import com.cybersicilian.exile_frontier.boss.escapement.EscapementRegistry;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CopperBulbBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * The Great Dial as a place (#3459; docs/bosses/16-escapement.md § Summon and arena): the Stillwork's keeper hall at
 * the size the Escapement's fight is written for. The first hall was a 25 by 25 court like the other Reaches', which
 * the clock's rings (out to radius 24) do not fit. This is the dial:
 * <ul>
 *   <li>a round clock face of radius {@link #FACE}, plate in three rings (to {@link #INNER}, {@link #MIDDLE} and the
 *   rim) with a chased seam between each, the rings the clock turns under you;</li>
 *   <li>twelve hour marks of gold inlaid at the rim, twelve o'clock north and doubled, the hours clockwise;</li>
 *   <li>the arbor hub at the centre, radius {@link #HUB}, a half-step high on its Tensium dais, with the keyhole the
 *   Winding Key is wound in at its middle;</li>
 *   <li>twelve lamps set flush in the middle ring on the half hours, so the face is lit and nothing stands on it;</li>
 *   <li>a dome of {@link #RIBS} brass ribs from the rim to an open ring {@link #DOME} over the face, about eight
 *   blocks apart at the rim, so wings and gliders pass between them; a lantern hangs from every third;</li>
 *   <li>the Horologist's workshop alcove moved out past the rim, due north.</li>
 * </ul>
 * Nothing stands on the face but the hub. The plan's dial floats in open sky over a catch ring; this one is built on
 * the Stillwork's ground where the hall stood, and the clock's own catch ({@code GreatDial}) carries back whoever
 * falls where the outer ring has gone. A world whose first hall is already built gets the dial the next time its
 * hall is looked for ({@link #ensure}); an open arbor (a clock is out) is left alone until it closes.
 */
public final class StillworkDial {
    public static final int FACE = 24, HUB = 3, INNER = 10, MIDDLE = 17, DOME = 30, OCULUS = 4, RIBS = 18;
    static final int MARK_FROM = 20, MARK_TO = 22, LAMPS = 12;
    static final double LAMP_AT = 13.5;
    /** Set once the dial stands in a world (the first hall's flag is {@code reach/stillwork/hall_built}). */
    public static final String FLAG = "reach/stillwork/dial_built";

    private StillworkDial() {
    }

    /** Whether the column {@code dx}, {@code dz} from the centre is on the face. */
    public static boolean onFace(int dx, int dz) {
        return dx * dx + dz * dz <= FACE * FACE + FACE;
    }

    /** The column, from the centre block, at {@code radius} on the bearing {@code turn} (0 to 1, clockwise from north). */
    public static int[] at(double turn, double radius) {
        double a = turn * Math.PI * 2.0;
        return new int[]{(int) Math.floor(0.5 + Math.sin(a) * radius), (int) Math.floor(0.5 - Math.cos(a) * radius)};
    }

    /**
     * Whether {@code keyhole} is the Great Dial's own (Ian, 2026-12-13, #3453: the keyhole is the Dial's, and the
     * Winding Key turns nowhere else): this world's dial stands, and the keyhole sits in the hub's half-step of plate
     * on the Tensium dais. A keyhole set down anywhere else, or left in an older world's first court, is not.
     */
    public static boolean arbor(ServerLevel level, BlockPos keyhole) {
        if (!FoundryData.get(level.getServer()).hasFlag(FLAG)) return false;
        if (!level.getBlockState(keyhole.below()).is(ReachRegistry.TENSIUM_ORE.get())) return false;
        for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (!level.getBlockState(keyhole.relative(side)).is(Blocks.WAXED_CUT_COPPER_SLAB)) return false;
        }
        return true;
    }

    /** The seat of the Horologist, in the alcove north of the rim. */
    public static BlockPos seat(BlockPos center) {
        return center.offset(0, 1, -(FACE + 3));
    }

    /**
     * Builds the dial round {@code center} (the dais's middle block, in the floor) if this world does not have it yet,
     * and answers the resident's seat. An open arbor defers the build: the fight is on.
     */
    public static BlockPos ensure(ServerLevel level, BlockPos center) {
        FoundryData data = FoundryData.get(level.getServer());
        if (!data.hasFlag(FLAG)) {
            BlockState keyhole = level.getBlockState(center.above());
            boolean open = keyhole.getBlock() instanceof DialKeyholeBlock && keyhole.getValue(DialKeyholeBlock.OPEN);
            if (!open) {
                build(level, center);
                data.setFlag(FLAG);
                data.setFlag("reach/" + Reach.STILLWORK.id + "/hall_built");
            }
        }
        return seat(center);
    }

    /** Lays the dial round {@code center}, over whatever stood there (the first hall, in an older world). */
    public static void build(ServerLevel level, BlockPos center) {
        int flags = Block.UPDATE_CLIENTS;
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int dx = -FACE; dx <= FACE; dx++) {
            for (int dz = -FACE; dz <= FACE; dz++) {
                if (!onFace(dx, dz)) continue;
                level.setBlock(center.offset(dx, 0, dz), plate(Math.sqrt(dx * dx + dz * dz)).defaultBlockState(), flags);
                for (int dy = 1; dy <= DOME + 2; dy++) level.setBlock(center.offset(dx, dy, dz), air, flags);
            }
        }
        // The hub: the Tensium dais in the floor, a half-step of plate over it, the keyhole at its middle (#3453).
        for (int dx = -HUB; dx <= HUB; dx++) {
            for (int dz = -HUB; dz <= HUB; dz++) {
                if (dx * dx + dz * dz > HUB * HUB + HUB) continue;
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    level.setBlock(center.offset(dx, 0, dz), ReachRegistry.TENSIUM_ORE.get().defaultBlockState(), flags);
                }
                if (dx != 0 || dz != 0) level.setBlock(center.offset(dx, 1, dz), Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState(), flags);
            }
        }
        level.setBlock(center.above(), EscapementRegistry.DIAL_KEYHOLE.get().defaultBlockState(), flags);
        // The hour marks: three of gold along each hour's radial, twelve o'clock doubled.
        for (int hour = 0; hour < 12; hour++) {
            for (int r = MARK_FROM; r <= MARK_TO; r++) {
                int[] c = at(hour / 12.0, r);
                level.setBlock(center.offset(c[0], 0, c[1]), Blocks.GOLD_BLOCK.defaultBlockState(), flags);
                if (hour == 0) {
                    level.setBlock(center.offset(c[0] - 1, 0, c[1]), Blocks.GOLD_BLOCK.defaultBlockState(), flags);
                    level.setBlock(center.offset(c[0] + 1, 0, c[1]), Blocks.GOLD_BLOCK.defaultBlockState(), flags);
                }
            }
        }
        // Lamps flush in the middle ring, on the half hours.
        BlockState lamp = Blocks.WAXED_COPPER_BULB.defaultBlockState().setValue(CopperBulbBlock.LIT, true);
        for (int i = 0; i < LAMPS; i++) {
            int[] c = at((i + 0.5) / LAMPS, LAMP_AT);
            level.setBlock(center.offset(c[0], 0, c[1]), lamp, flags);
        }
        // The dome: ribs from the rim up to the open ring, a lantern under every third.
        for (int i = 0; i < RIBS; i++) {
            double turn = (i + 0.5) / RIBS;
            boolean hung = false;
            for (int k = 0; k <= 90; k++) {
                double t = k / 90.0 * Math.PI / 2.0;
                double r = OCULUS + (FACE - OCULUS) * Math.cos(t);
                int y = (int) Math.round(1 + (DOME - 1) * Math.sin(t));
                int[] c = at(turn, r);
                BlockPos rib = center.offset(c[0], y, c[1]);
                if (level.getBlockState(rib).isAir()) level.setBlock(rib, Blocks.WAXED_COPPER_BLOCK.defaultBlockState(), flags);
                if (i % 3 == 0 && !hung && y >= 12 && level.getBlockState(rib.below()).isAir()) {
                    level.setBlock(rib.below(), Blocks.LANTERN.defaultBlockState().setValue(LanternBlock.HANGING, true), flags);
                    hung = true;
                }
            }
        }
        for (int k = 0; k < 64; k++) { // the open ring at the top
            int[] c = at(k / 64.0, OCULUS);
            level.setBlock(center.offset(c[0], DOME, c[1]), Blocks.WAXED_CUT_COPPER.defaultBlockState(), flags);
        }
        alcove(level, center, flags);
        // An older world's Horologist sat where the inner ring now turns: to the new seat.
        BlockPos seat = seat(center);
        for (TownspersonEntity sitter : level.getEntitiesOfClass(TownspersonEntity.class,
                new AABB(center.offset(0, 1, -10)).inflate(3.0, 2.0, 3.0))) {
            sitter.teleportTo(seat.getX() + 0.5, seat.getY(), seat.getZ() + 0.5);
        }
    }

    /** The face's plate at {@code r} from the centre: three rings, a chased seam between each, a dark rim. */
    static Block plate(double r) {
        if (r > FACE - 1.0) return Blocks.POLISHED_DEEPSLATE;
        if (Math.abs(r - INNER) < 0.5 || Math.abs(r - MIDDLE) < 0.5) return Blocks.WAXED_CHISELED_COPPER;
        return r > INNER && r < MIDDLE ? Blocks.WAXED_EXPOSED_CUT_COPPER : Blocks.WAXED_CUT_COPPER;
    }

    /** The workshop alcove north of the rim: a floor, a back wall, a slab roof, two grates with lanterns. */
    private static void alcove(ServerLevel level, BlockPos center, int flags) {
        int near = -(FACE + 1), far = -(FACE + 5);
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = far; dz <= near; dz++) {
                level.setBlock(center.offset(dx, 0, dz), Blocks.DEEPSLATE_TILES.defaultBlockState(), flags);
                for (int dy = 1; dy <= 3; dy++) level.setBlock(center.offset(dx, dy, dz), Blocks.AIR.defaultBlockState(), flags);
                if (dz < near) level.setBlock(center.offset(dx, 4, dz), Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState(), flags);
            }
            for (int dy = 1; dy <= 3; dy++) level.setBlock(center.offset(dx, dy, far), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), flags);
        }
        for (int dx = -2; dx <= 2; dx += 4) {
            level.setBlock(center.offset(dx, 1, near - 1), Blocks.WAXED_COPPER_GRATE.defaultBlockState(), flags);
            level.setBlock(center.offset(dx, 2, near - 1), Blocks.LANTERN.defaultBlockState(), flags);
        }
    }
}
