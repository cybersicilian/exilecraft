package com.cybersicilian.exile_frontier.boss.anu;

import com.cybersicilian.exile_frontier.boss.anu.WeighingAltarBlock.Pan;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Weighing Hall (docs/bosses/27-anu.md § Summon and arena, #3099): Anu's sunken pyramid in a Soul Sand Valley,
 * built by {@code tools/structures/weighing_hall.py} as the jigsaw structure {@code exile_frontier:weighing_hall}.
 * This class mirrors its plan (change both together) and, once found from its altar ({@link #at}), is what the fight
 * asks about its ground.
 *
 * <p>Plan frame: blocks from the altar, +z into the hall (the altar's facing), +x to its left hand as it looks down
 * the hall, heights over the floor's first air layer. The hall's long axis is x = {@link #AXIS}, between two cells, so
 * the plan mirrors about it.
 *
 * <ul>
 *   <li><b>The altar's pan</b> ({@link #pan}) holds the Canopic Heart: set there it sinks, the floor seal cracks
 *   ({@link #crack}) and he rises ({@link #wake}); it comes back to the pan on a reset and is gone on a kill
 *   ({@link #rest}).</li>
 *   <li><b>The forty-two Assessors</b> ({@link #assessors}) are numbered round the walls from the door: the Last
 *   Weighing lights their eyes in that order ({@link #light}), and the count lit is the tell.</li>
 *   <li><b>The six rib pillars</b> are the only cover; Bone Revival raises its raptor from one ({@link #pillarNear}).
 *   </li>
 *   <li><b>The walls</b> are where the embalmed climb out ({@link #wall}), and the door in the south wall is what
 *   Hollow's linen curtain shuts ({@link #pastDoor}).</li>
 * </ul>
 */
final class AnuHall {
    /** The plan's figures, as {@code weighing_hall.py} has them. */
    static final int WEST = -22, EAST = 21, NORTH = -3, SOUTH = 40, HIGH = 14, WALL = 2, PLINTH = 2, ASSESSORS = 42;
    static final int[][] PILLARS = {{-9, 5}, {8, 5}, {-9, 18}, {8, 18}, {-9, 32}, {8, 32}};
    static final int[] NORTH_ROW = {-20, -17, -14, -11, -8, -5, 4, 7, 10, 13, 16, 19};
    static final int SEAL_W = -3, SEAL_E = 2, SEAL_N = 4, SEAL_S = 9;
    /** The hall's long axis, its middle along it, and the seal's, in plan blocks. */
    static final double AXIS = -0.5, MID = 18.5, SEAL = 6.5;
    /** How far in from a wall the embalmed climb out, and no second Anu within this of the hall. */
    static final double CLIMB_IN = 1.5, ALONE = 64.0;

    private final BlockPos altar;
    private final Direction into, east;

    private AnuHall(BlockPos altar, Direction into) {
        this.altar = altar.immutable();
        this.into = into;
        this.east = into.getCounterClockWise();
    }

    /** The hall whose altar stands at {@code altar}, or null when that block is no altar. */
    static @Nullable AnuHall at(Level level, BlockPos altar) {
        BlockState state = level.getBlockState(altar);
        if (!state.is(AnuRegistry.WEIGHING_ALTAR.get())) return null;
        return new AnuHall(altar, state.getValue(WeighingAltarBlock.FACING));
    }

    // ---- its frame ----

    BlockPos altar() {
        return altar;
    }

    /** A plan cell, turned and placed. */
    BlockPos cell(int x, int up, int z) {
        return altar.relative(east, x).above(up).relative(into, z);
    }

    /** A plan point (a cell's middle is its whole numbers), turned and placed. */
    Vec3 point(double x, double up, double z) {
        Vec3 c = Vec3.atBottomCenterOf(altar);
        return new Vec3(c.x + east.getStepX() * x + into.getStepX() * z, c.y + up,
                c.z + east.getStepZ() * x + into.getStepZ() * z);
    }

    /** A place's plan coordinates: across the hall (x) and down it (z). */
    private double[] plan(Vec3 at) {
        Vec3 c = Vec3.atBottomCenterOf(altar);
        double dx = at.x - c.x, dz = at.z - c.z;
        return new double[] {dx * east.getStepX() + dz * east.getStepZ(), dx * into.getStepX() + dz * into.getStepZ()};
    }

    /** The middle of the hall's floor. */
    Vec3 centre() {
        return point(AXIS, 0.0, MID);
    }

    /** The cell his leash is measured from. */
    BlockPos centreCell() {
        return cell(0, 0, 18);
    }

    /** The middle of the floor seal before the altar, where he rises. */
    Vec3 seal() {
        return point(AXIS, 0.0, SEAL);
    }

    /** The height of the floor's first air layer. */
    double floorY() {
        return altar.getY();
    }

    /** Which way the hall runs from its altar: the way he faces as he rises. */
    Direction into() {
        return into;
    }

    /** Whether {@code at} is inside the hall: between its walls, from its floor to its ceiling. */
    boolean holds(Vec3 at) {
        double[] p = plan(at);
        double up = at.y - floorY();
        return p[0] >= WEST - 0.5 && p[0] <= EAST + 0.5 && p[1] >= NORTH - 0.5 && p[1] <= SOUTH + 0.5 && up >= -0.5 && up <= HIGH;
    }

    /** Whether the block at {@code pos} is the hall's ground: inside it, or in its floor, walls or ceiling. */
    boolean ground(BlockPos pos) {
        double[] p = plan(Vec3.atBottomCenterOf(pos));
        int up = pos.getY() - altar.getY();
        return p[0] >= WEST - WALL - 0.5 && p[0] <= EAST + WALL + 0.5 && p[1] >= NORTH - WALL - 0.5 && p[1] <= SOUTH + WALL + 0.5
                && up >= -2 && up <= HIGH + 1;
    }

    /** The hall and its walls as a box, for finding who and what is in it. */
    AABB bounds() {
        Vec3 a = point(WEST - WALL - 0.5, -2.0, NORTH - WALL - 0.5), b = point(EAST + WALL + 0.5, HIGH + 2.0, SOUTH + WALL + 0.5);
        return new AABB(a, b);
    }

    // ---- the Assessors ----

    /** The Assessors' cells, in the order their eyes light: up the west wall from the door, the north wall, the east. */
    List<BlockPos> assessors() {
        List<BlockPos> out = new ArrayList<>(ASSESSORS);
        for (int z = SOUTH; z > NORTH; z -= 3) out.add(cell(WEST, PLINTH, z));
        for (int x : NORTH_ROW) out.add(cell(x, PLINTH, NORTH));
        for (int z = NORTH + 1; z <= SOUTH; z += 3) out.add(cell(EAST, PLINTH, z));
        return out;
    }

    /** The first {@code count} Assessors' eyes are lit and the rest dark. Returns the cell of the last one lit, if any. */
    @Nullable BlockPos light(ServerLevel level, int count) {
        List<BlockPos> all = assessors();
        BlockPos last = null;
        for (int i = 0; i < all.size(); i++) {
            boolean lit = i < count;
            BlockState state = level.getBlockState(all.get(i));
            if (!(state.getBlock() instanceof AssessorBlock)) continue;
            if (lit) last = all.get(i);
            if (state.getValue(AssessorBlock.LIT) != lit) {
                level.setBlock(all.get(i), state.setValue(AssessorBlock.LIT, lit), Block.UPDATE_CLIENTS);
            }
        }
        return last;
    }

    /** Every Assessor's eyes go dark. */
    void dark(ServerLevel level) {
        light(level, 0);
    }

    /** How many Assessors' eyes are lit now. */
    int lit(Level level) {
        int n = 0;
        for (BlockPos p : assessors()) {
            BlockState state = level.getBlockState(p);
            if (state.getBlock() instanceof AssessorBlock && state.getValue(AssessorBlock.LIT)) n++;
        }
        return n;
    }

    // ---- the altar's pan and the floor seal ----

    /** Where the heart is, by the altar; null when the altar is gone. */
    @Nullable Pan pan(Level level) {
        BlockState state = level.getBlockState(altar);
        return state.getBlock() instanceof WeighingAltarBlock ? state.getValue(WeighingAltarBlock.PAN) : null;
    }

    void pan(ServerLevel level, Pan pan) {
        BlockState state = level.getBlockState(altar);
        if (state.getBlock() instanceof WeighingAltarBlock && state.getValue(WeighingAltarBlock.PAN) != pan) {
            level.setBlock(altar, state.setValue(WeighingAltarBlock.PAN, pan), Block.UPDATE_CLIENTS);
        }
    }

    /** The floor seal before the altar cracks as he rises, and is whole again once he is gone. */
    void crack(ServerLevel level, boolean cracked) {
        BlockState whole = Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
        BlockState broken = Blocks.CRACKED_POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
        for (int x = SEAL_W; x <= SEAL_E; x++) {
            for (int z = SEAL_N; z <= SEAL_S; z++) {
                BlockPos p = cell(x, -1, z);
                BlockState now = level.getBlockState(p);
                if (now.is(cracked ? whole.getBlock() : broken.getBlock())) {
                    level.setBlock(p, cracked ? broken : whole, Block.UPDATE_CLIENTS);
                }
            }
        }
    }

    /**
     * The heart's pan sinks, the seal cracks, and Anu rises out of the floor before the altar, facing down his hall:
     * the summon. Null when he is already up here.
     */
    @Nullable AnuEntity wake(ServerLevel level, Player by) {
        if (!level.getEntitiesOfClass(AnuEntity.class, bounds().inflate(ALONE), LivingEntity::isAlive).isEmpty()) return null;
        AnuEntity anu = FrontierRegistries.ANU.get().create(level);
        if (anu == null) return null;
        Vec3 at = seal();
        float yaw = into.toYRot();
        anu.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        anu.setYHeadRot(yaw);
        anu.setYBodyRot(yaw);
        anu.bind(this);
        anu.setPersistenceRequired();
        if (!by.isCreative() && !by.isSpectator()) anu.setTarget(by);
        level.addFreshEntity(anu);
        anu.reveal(); // his reveal and the rise clip: bandages first, out of the cracked seal
        pan(level, Pan.SUNK);
        crack(level, true);
        dark(level);
        level.playSound(null, altar, SoundEvents.CHAIN_FALL, SoundSource.BLOCKS, 2.0F, 0.5F);
        level.playSound(null, BlockPos.containing(at), SoundEvents.DEEPSLATE_BREAK, SoundSource.HOSTILE, 3.0F, 0.5F);
        level.sendParticles(AnuRig.fx(AnuRig.P_ASH), at.x, at.y + 0.2, at.z, 60, 2.5, 0.2, 2.5, 0.03);
        return anu;
    }

    /**
     * He is gone from the hall: the seal is whole and the Assessors dark. {@code heartBack} on a reset (the hall
     * emptied and he sank), when the heart returns to the pan; on his death the pan is bare.
     */
    void rest(ServerLevel level, boolean heartBack) {
        pan(level, heartBack ? Pan.HEART : Pan.EMPTY);
        crack(level, false);
        dark(level);
    }

    // ---- where things rise ----

    /**
     * The spot at the foot of the walls that lies from the hall's middle toward {@code toward}: where one of the
     * embalmed climbs out of the floor.
     */
    Vec3 wall(Vec3 toward) {
        double[] p = plan(toward);
        double dx = p[0] - AXIS, dz = p[1] - MID;
        double halfX = (EAST - WEST + 1) / 2.0 - CLIMB_IN, halfZ = (SOUTH - NORTH + 1) / 2.0 - CLIMB_IN;
        if (Math.abs(dx) < 1.0E-3 && Math.abs(dz) < 1.0E-3) dz = 1.0;
        double scale = Math.min(halfX / Math.max(Math.abs(dx), 1.0E-3), halfZ / Math.max(Math.abs(dz), 1.0E-3));
        return point(AXIS + dx * scale, 0.0, MID + dz * scale);
    }

    /** The floor beside the rib pillar nearest {@code to}, on the side that faces them: where a fossil is raised. */
    Vec3 pillarNear(Vec3 to) {
        double[] p = plan(to);
        int[] best = PILLARS[0];
        double bestD = Double.MAX_VALUE;
        for (int[] pillar : PILLARS) {
            double d = Mth.square(pillar[0] - p[0]) + Mth.square(pillar[1] - p[1]);
            if (d < bestD) {
                bestD = d;
                best = pillar;
            }
        }
        double dx = p[0] - best[0], dz = p[1] - best[1];
        double len = Math.max(Math.sqrt(dx * dx + dz * dz), 1.0E-3);
        // A pillar is three across: two and a half out from its middle clears its face and its corners' reach.
        double x = Mth.clamp(best[0] + dx / len * 2.5, WEST + 1.0, EAST - 1.0);
        double z = Mth.clamp(best[1] + dz / len * 2.5, NORTH + 1.0, SOUTH - 1.0);
        return point(x, 0.0, z);
    }

    /** Whether {@code at} has left the hall by its door: past the south wall's inner face, in the doorway or beyond. */
    boolean pastDoor(Vec3 at) {
        double[] p = plan(at);
        double up = at.y - floorY();
        return p[1] > SOUTH + 0.5 && p[1] < SOUTH + WALL + 3.0 && Math.abs(p[0] - AXIS) <= 3.0 && up >= -0.5 && up <= 5.0;
    }

    /** A step back into the hall from its door. */
    Vec3 inward() {
        return new Vec3(-into.getStepX(), 0.0, -into.getStepZ());
    }

    /** The middle of the doorway's inner face, where Hollow's curtain hangs. */
    Vec3 door() {
        return point(AXIS, 0.0, SOUTH + 0.5);
    }

    // ---- saved with Anu ----

    void save(CompoundTag tag) {
        CompoundTag t = new CompoundTag();
        t.putLong("Altar", altar.asLong());
        t.putInt("Into", into.get2DDataValue());
        tag.put("Hall", t);
    }

    static @Nullable AnuHall load(CompoundTag tag) {
        if (!tag.contains("Hall")) return null;
        CompoundTag t = tag.getCompound("Hall");
        return new AnuHall(BlockPos.of(t.getLong("Altar")), Direction.from2DDataValue(t.getInt("Into")));
    }
}
