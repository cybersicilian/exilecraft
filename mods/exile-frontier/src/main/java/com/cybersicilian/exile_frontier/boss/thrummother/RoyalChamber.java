package com.cybersicilian.exile_frontier.boss.thrummother;

import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The Royal Chamber's shape (docs/bosses/04-thrummother.md § Summon and arena, #2580), round its centre {@code c}: the
 * block a player stands in at the middle of the dance floor, so the floor is {@code c.y - 1}.
 * <ul>
 *   <li>A round room of radius {@link #R}, under a comb dome {@link #DOME} high at the centre and {@link #EAVES} at
 *   the wall ({@link #height}); the wall and dome shell are comb, two blocks thick.</li>
 *   <li>The floor is the dial: royal wax, the dance floor's disc to radius 4, glowing propolis rings at 4, 8 and 12
 *   and a spoke line every 30 degrees from the dance floor to the wall, spoke 0 north (-z).</li>
 *   <li>Six 2 x 2 comb pillars at radius 8 on the odd spokes; three smoke pots at radius 10 on spokes 0, 4 and 8
 *   ({@link #pot}); lit comb cells in the dome every 4 blocks ({@link #lights}).</li>
 *   <li>The Sealed Royal Comb, 3 x 5, in the north wall ({@link #comb}); a 3-wide tunnel out through the south wall,
 *   its door cells just inside the wall ({@link #door}).</li>
 * </ul>
 * {@link #build} lays it all; it stands alone in jungle and the Verdigris Wilds until the Waxen Hollow is built round
 * it (#53).
 */
public final class RoyalChamber {
    public static final int R = 16, DOME = 14, EAVES = 8, SHELL = 2, POT_R = 10, PILLAR_R = 8;
    static final int[] POT_SPOKES = {0, 4, 8};
    /** The comb's lowest middle cell sits this far north of the centre, in the wall. */
    static final int COMB_Z = 17, COMB_W = 1, COMB_H = 5;
    /** The tunnel's door cells, this far south of the centre; the tunnel runs on out past the wall. */
    static final int DOOR_Z = 17, TUNNEL_TO = 22, TUNNEL_H = 3;
    private static final int OUTER = R + SHELL + 1, FOOTING = 8;

    private RoyalChamber() {
    }

    /** The dome's underside at {@code r} blocks out: 14 at the centre, 8 at the wall. */
    static int height(double r) {
        double u = Math.min(r, R) / R;
        return (int) Math.round(DOME - (DOME - EAVES) * u * u);
    }

    /** The smoke pot on {@code spoke}, at radius 10. */
    static BlockPos pot(BlockPos c, int spoke) {
        Vec3 d = ThrumDance.along(spoke).scale(POT_R);
        return c.offset((int) Math.round(d.x), 0, (int) Math.round(d.z));
    }

    /** The Sealed Royal Comb's lowest middle cell. */
    static BlockPos comb(BlockPos c) {
        return c.offset(0, 0, -COMB_Z);
    }

    /** The centre a comb cell's chamber is built round: its lowest middle cell, 17 south. */
    static BlockPos centreFromComb(List<BlockPos> cells) {
        int minY = Integer.MAX_VALUE, sumX = 0, z = 0;
        for (BlockPos p : cells) {
            minY = Math.min(minY, p.getY());
            sumX += p.getX();
            z = p.getZ();
        }
        return new BlockPos(Math.round(sumX / (float) cells.size()), minY, z + COMB_Z);
    }

    /** The door's nine cells: 3 wide and 3 high, just inside the south wall. */
    static List<BlockPos> door(BlockPos c) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -1; dx <= 1; dx++) for (int dy = 0; dy < TUNNEL_H; dy++) out.add(c.offset(dx, dy, DOOR_Z));
        return out;
    }

    /** The dome's lit comb cells, found by looking (a chamber built by hand may place them as it likes). */
    static List<BlockPos> lights(ServerLevel level, BlockPos c) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-R, EAVES - 1, -R), c.offset(R, DOME + SHELL, R))) {
            if (level.getBlockState(p).getBlock() instanceof ThrumChamberBlocks.CombLight) out.add(p.immutable());
        }
        return out;
    }

    /**
     * Whether a lit pot's smoke column fills {@code at}, in the chamber round {@code c}: the queen's rule and the curtain's
     * drawing alike (the pots' state is in their blocks, so a client reads it too).
     */
    public static boolean smokeAt(net.minecraft.world.level.Level level, BlockPos c, Vec3 at) {
        if (at.y < c.getY() - 1.0 || at.y > c.getY() + DOME) return false;
        for (int spoke : POT_SPOKES) {
            BlockPos pot = pot(c, spoke);
            if (!ThrumChamberBlocks.SmokePot.lit(level.getBlockState(pot))) continue;
            if (Math.hypot(at.x - (pot.getX() + 0.5), at.z - (pot.getZ() + 0.5)) <= ThrumChamber.SMOKE) return true;
        }
        return false;
    }

    /** Whether {@code (dx, dz)} lies on the dial's lines: a ring at 4, 8 or 12, or a spoke from 4 out. */
    static boolean line(int dx, int dz) {
        double r = Math.hypot(dx, dz);
        for (int ring = 4; ring <= 12; ring += 4) if (Math.abs(r - ring) < 0.5) return true;
        if (r < 4.0) return false;
        double deg = Math.toDegrees(Math.atan2(dx, -dz));
        double off = Math.abs(deg / 30.0 - Math.round(deg / 30.0)) * Math.toRadians(30.0) * r;
        return off < 0.5;
    }

    /** Lays the whole chamber round {@code c} (a feature's region, or a GameTest's level). */
    public static void build(LevelAccessor level, BlockPos c) {
        BlockState air = Blocks.AIR.defaultBlockState(), wall = ThrumRegistry.COMB_WALL.get().defaultBlockState();
        BlockState wax = ThrumRegistry.ROYAL_WAX.get().defaultBlockState();
        BlockState glow = ThrumRegistry.GLOW_PROPOLIS.get().defaultBlockState();
        BlockState light = ThrumRegistry.COMB_LIGHT.get().defaultBlockState();
        for (int dx = -OUTER; dx <= OUTER; dx++) {
            for (int dz = -OUTER; dz <= OUTER; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > R + SHELL + 0.5) continue;
                for (int dy = -FOOTING; dy < -1; dy++) { // footings down to the ground
                    BlockPos p = c.offset(dx, dy, dz);
                    if (dy < -3 && !level.getBlockState(p).canBeReplaced()) continue;
                    set(level, p, wall);
                }
                boolean in = r <= R + 0.5;
                int top = height(r);
                set(level, c.offset(dx, -1, dz), !in ? wall : r < 4.0 ? wax : line(dx, dz) ? glow : wax);
                for (int dy = 0; dy <= top + SHELL; dy++) {
                    BlockState s;
                    if (in && dy < top) s = air;
                    else if (in && dy == top && dx % 4 == 0 && dz % 4 == 0 && r <= R - 2) s = light;
                    else s = wall;
                    set(level, c.offset(dx, dy, dz), s);
                }
            }
        }
        for (int s = 1; s < ThrumDance.SPOKES; s += 2) pillar(level, c, s, wall);
        for (int spoke : POT_SPOKES) set(level, pot(c, spoke), ThrumRegistry.SMOKE_POT.get().defaultBlockState());
        BlockState sealed = ThrumRegistry.SEALED_ROYAL_COMB.get().defaultBlockState();
        BlockPos comb = comb(c);
        for (int dx = -COMB_W; dx <= COMB_W; dx++) for (int dy = 0; dy < COMB_H; dy++) set(level, comb.offset(dx, dy, 0), sealed);
        for (int dx = -1; dx <= 1; dx++) { // the tunnel south, floored with comb
            for (int dz = R; dz <= TUNNEL_TO; dz++) {
                set(level, c.offset(dx, -1, dz), wall);
                for (int dy = 0; dy < TUNNEL_H; dy++) set(level, c.offset(dx, dy, dz), air);
            }
        }
    }

    /**
     * The arena back to how it was built (#2657): honeyed wax on the dial turns back to royal wax, the pots stand unlit
     * with their wicks grown, the door's soft wax goes and the dome's lights uncover. Her leash reset waits 2400 ticks
     * with nobody in the chamber for it; a new uncapping runs it at once.
     */
    static void resetArena(ServerLevel level, BlockPos c) {
        BlockState wax = ThrumRegistry.ROYAL_WAX.get().defaultBlockState();
        for (int dx = -R; dx <= R; dx++) {
            for (int dz = -R; dz <= R; dz++) {
                if (Math.hypot(dx, dz) > R + 0.5) continue;
                BlockPos p = c.offset(dx, -1, dz);
                if (level.getBlockState(p).is(ThrumRegistry.HONEYED_WAX.get())) level.setBlock(p, wax, Block.UPDATE_ALL);
            }
        }
        for (int spoke : POT_SPOKES) {
            BlockPos p = pot(c, spoke);
            if (level.getBlockState(p).getBlock() instanceof ThrumChamberBlocks.SmokePot) {
                level.setBlock(p, ThrumRegistry.SMOKE_POT.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        for (BlockPos p : door(c)) {
            if (level.getBlockState(p).is(ThrumRegistry.SOFT_WAX.get())) level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        }
        for (BlockPos p : lights(level, c)) {
            BlockState s = level.getBlockState(p);
            if (s.getValue(ThrumChamberBlocks.CombLight.COVERED)) level.setBlock(p, s.setValue(ThrumChamberBlocks.CombLight.COVERED, false), Block.UPDATE_ALL);
        }
    }

    /** A 2 x 2 comb pillar round the point 8 out on {@code spoke}, floor to dome. */
    private static void pillar(LevelAccessor level, BlockPos c, int spoke, BlockState wall) {
        Vec3 d = ThrumDance.along(spoke).scale(PILLAR_R);
        int x0 = (int) Math.floor(d.x + 0.5) - 1, z0 = (int) Math.floor(d.z + 0.5) - 1;
        for (int ix = 0; ix < 2; ix++) {
            for (int iz = 0; iz < 2; iz++) {
                int dx = x0 + ix, dz = z0 + iz, top = height(Math.hypot(dx, dz));
                for (int dy = 0; dy < top; dy++) set(level, c.offset(dx, dy, dz), wall);
            }
        }
    }

    private static void set(LevelAccessor level, BlockPos p, BlockState s) {
        if (level.getBlockState(p) != s) level.setBlock(p, s, Block.UPDATE_CLIENTS);
    }

    /**
     * The comb has hummed its 60 ticks: she crawls out of it (her reveal) and fights in its chamber. Nothing comes out
     * if a queen already lives there.
     */
    static void release(ServerLevel level, List<BlockPos> cells) {
        if (cells.isEmpty()) return;
        BlockPos c = centreFromComb(cells);
        Vec3 centre = Vec3.atBottomCenterOf(c);
        if (!level.getEntitiesOfClass(ThrummotherEntity.class, new AABB(centre, centre).inflate(R * 2.0), e -> e.isAlive()).isEmpty()) {
            return;
        }
        ThrummotherEntity queen = FrontierRegistries.THRUMMOTHER.get().create(level);
        if (queen == null) return;
        Vec3 mouth = centre.add(ThrumDance.along(0).scale(R - 3.0)); // on the floor at the comb's foot
        queen.moveTo(mouth.x, mouth.y, mouth.z, 0.0F, 0.0F); // facing south, into the room
        queen.setCentre(c);
        queen.chamber().open();
        queen.setPersistenceRequired();
        level.addFreshEntity(queen);
    }
}
