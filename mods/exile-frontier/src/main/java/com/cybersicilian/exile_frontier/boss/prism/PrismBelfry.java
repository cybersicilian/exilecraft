package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jetbrains.annotations.Nullable;

/**
 * The Glass Belfry's working parts (docs/bosses/19-prism-choir.md, "Summon and arena", #3101): the eight inner mirrors
 * at radius {@link #INNER} on the compass and diagonal bearings, the eight rim mirrors at {@link #RIM} offset half a
 * step (they rise at the phase 2 transition), each homed to face the centre; the Facet Fall's shards; and the floor
 * drawing of a beam's path in its bell's tint. Every block it lays goes when the fight ends ({@link FightBlocks.Laid}).
 *
 * <p><b>Placed blocks</b> (#3199): a block a player sets on the Belfry floor during the fight clouds over
 * ({@link #placed}). It blocks one beam and shatters, or shatters by itself after {@link #CLOUD_TICKS}; shattering
 * breaks it and drops it, so a one-use shield costs time and no blocks.
 */
final class PrismBelfry {
    static final int INNER = 11, RIM = 20;
    static final int SHARD_TICKS = 400;
    /** A placed block stands this long, and counts as on the Belfry floor within this far of its centre. */
    static final int CLOUD_TICKS = 100;
    static final double FLOOR = 24.0;
    /** The eight bells' tints, their beams' colours (plan § Texture), and the heart's white. */
    static final int[] TINTS = {0xF4C6CF, 0xF6DDB0, 0xF2F0B8, 0xC8EBD2, 0xC6E2F2, 0xDCCCF0, 0xF7D2BE, 0xE8E4DA};
    static final int WHITE = 0xFFFFFF;

    private final List<BlockPos> inner = new ArrayList<>();
    private final List<BlockPos> rim = new ArrayList<>();
    private final FightBlocks.Laid laid = new FightBlocks.Laid((level, pos, early) -> {
        if (level.getBlockState(pos).getBlock() instanceof ChoirMirrorBlock
                || level.getBlockState(pos).is(PrismRegistry.PRISM_SHARD.get())) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    });
    /** The blocks players have placed since the fight began: clouded, each good for one beam. */
    private final FightBlocks.Laid clouded = new FightBlocks.Laid((level, pos, early) -> {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.getBlock() instanceof ChoirMirrorBlock || state.is(PrismRegistry.PRISM_SHARD.get())
                || state.getBlock() instanceof TuningStoneBlock) {
            return;
        }
        level.destroyBlock(pos, true); // it shatters, and drops as the block it was
    });
    private @Nullable Vec3 centre;
    private int mirrorY;

    boolean raised() {
        return centre != null;
    }

    Vec3 centre() {
        return centre;
    }

    /** The y of its mirror blocks: one over the floor. */
    int mirrorY() {
        return mirrorY;
    }

    List<BlockPos> inner() {
        return inner;
    }

    List<BlockPos> rim() {
        return rim;
    }

    /** Every standing mirror, inner first. */
    List<BlockPos> mirrors() {
        List<BlockPos> all = new ArrayList<>(inner);
        all.addAll(rim);
        return all;
    }

    /** The inner mirrors rise round {@code centre} (its floor at {@code floorY}): the fight begins. */
    void raise(ServerLevel level, Vec3 centre, int floorY) {
        this.centre = new Vec3(centre.x, floorY + 1, centre.z);
        mirrorY = floorY + 1;
        inner.clear();
        for (int i = 0; i < 8; i++) inner.add(place(level, i * 2, INNER));
        level.playSound(null, BlockPos.containing(centre), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.HOSTILE, 3.0F, 0.6F);
    }

    /** Phase 2's transition: the rim mirrors grind up, and every shard shatters. */
    void raiseRim(ServerLevel level) {
        if (centre == null || !rim.isEmpty()) return;
        for (int i = 0; i < 8; i++) rim.add(place(level, i * 2 + 1, RIM));
        clearShards(level);
    }

    /** A mirror at sixteenth {@code at} of a turn and {@code radius} from the centre, facing it (its home). */
    private BlockPos place(ServerLevel level, int at, int radius) {
        Vec3 out = ChoirMirrorBlock.facing(at).scale(radius);
        BlockPos pos = BlockPos.containing(centre.x + out.x, mirrorY, centre.z + out.z);
        int home = Mth.positiveModulo(at + 8, 16); // facing back in
        laid.place(level, pos, PrismRegistry.CHOIR_MIRROR.get().defaultBlockState()
                .setValue(ChoirMirrorBlock.BEARING, home).setValue(ChoirMirrorBlock.AT_HOME, true), Long.MAX_VALUE);
        if (level.getBlockEntity(pos) instanceof ChoirMirrorBlockEntity mirror) mirror.home(home);
        return pos.immutable();
    }

    /** Knocks mirror {@code pos} {@code steps} clicks off its home (a hymn's tell), its queue cleared. */
    void knock(ServerLevel level, BlockPos pos, int steps) {
        BlockState state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChoirMirrorBlock) || !(level.getBlockEntity(pos) instanceof ChoirMirrorBlockEntity m)) {
            return;
        }
        m.clearQueue();
        m.set(level, state, Mth.positiveModulo(state.getValue(ChoirMirrorBlock.BEARING) + steps * ChoirMirrorBlock.CLICK, 16));
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.HOSTILE, 1.5F, 0.7F);
    }

    /** Whether mirror {@code pos} faces home now. */
    boolean home(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ChoirMirrorBlock && state.getValue(ChoirMirrorBlock.AT_HOME);
    }

    /** Locks or frees mirror {@code pos}: a pane under a beam can't be turned. */
    void lock(ServerLevel level, BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChoirMirrorBlock && state.getValue(ChoirMirrorBlock.LOCKED) != on) {
            level.setBlock(pos, state.setValue(ChoirMirrorBlock.LOCKED, on), 3);
        }
    }

    /** Fogs or clears mirror {@code pos} (an echo bell clings to it, or lets go). */
    static void fog(ServerLevel level, BlockPos pos, boolean on) {
        BlockState state = level.getBlockState(pos);
        if (state.getBlock() instanceof ChoirMirrorBlock && state.getValue(ChoirMirrorBlock.FOGGED) != on) {
            level.setBlock(pos, state.setValue(ChoirMirrorBlock.FOGGED, on), 3);
        }
    }

    /** Whether mirror {@code pos} is fogged: it returns nothing, so no hymn sings at it. */
    static boolean fogged(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof ChoirMirrorBlock && state.getValue(ChoirMirrorBlock.FOGGED);
    }

    /** Where a beam meets mirror {@code pos}: its pane's centre. */
    Vec3 pane(BlockPos pos) {
        return Vec3.atBottomCenterOf(pos).add(0.0, LightBeam.PANE_UP, 0.0);
    }

    /** The inner mirror nearest the flat bearing from the centre to {@code at}. */
    BlockPos innerToward(Vec3 at) {
        int s = ChoirMirrorBlock.bearingOf(at.subtract(centre));
        return inner.get(Mth.positiveModulo(Math.round(s / 2.0F), 8));
    }

    /** The rim mirror across the Belfry from {@code from}. */
    @Nullable BlockPos rimAcross(BlockPos from) {
        if (rim.isEmpty()) return null;
        Vec3 away = centre.subtract(Vec3.atCenterOf(from));
        BlockPos best = null;
        double bestDot = -2.0;
        for (BlockPos r : rim) {
            Vec3 to = Vec3.atCenterOf(r).subtract(centre);
            double d = new Vec3(to.x, 0, to.z).normalize().dot(new Vec3(away.x, 0, away.z).normalize());
            if (d > bestDot) {
                bestDot = d;
                best = r;
            }
        }
        return best;
    }

    /** A fallen facet at {@code pos}, for {@link #SHARD_TICKS}. */
    void shard(ServerLevel level, BlockPos pos) {
        if (!level.getBlockState(pos).isAir()) return;
        laid.place(level, pos, PrismRegistry.PRISM_SHARD.get().defaultBlockState(), level.getGameTime() + SHARD_TICKS);
    }

    /** A shard that blocked a beam shatters, and so does a clouded placed block: each stops one beam. */
    void shatter(ServerLevel level, BlockPos pos) {
        if (level.getBlockState(pos).is(PrismRegistry.PRISM_SHARD.get())) {
            laid.undo(level, pos);
            level.playSound(null, pos, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.HOSTILE, 1.0F, 1.3F);
        } else if (clouded.undo(level, pos)) {
            level.playSound(null, pos, SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 1.0F, 0.8F);
        }
    }

    /** Whether {@code pos} is on the Belfry floor of a fight that is on: where a placed block clouds. */
    boolean onFloor(BlockPos pos) {
        return centre != null && onFloor(centre, mirrorY, pos);
    }

    /** The floor as plain numbers: within {@link #FLOOR} of the centre, from the mirrors' height to the dome. */
    static boolean onFloor(Vec3 centre, int mirrorY, BlockPos pos) {
        double dx = pos.getX() + 0.5 - centre.x, dz = pos.getZ() + 0.5 - centre.z;
        return dx * dx + dz * dz <= FLOOR * FLOOR && pos.getY() >= mirrorY - 1 && pos.getY() <= mirrorY + 24;
    }

    /** A player set a block at {@code pos}: it clouds, to stop one beam or go in {@link #CLOUD_TICKS}. */
    void placed(ServerLevel level, BlockPos pos) {
        if (!onFloor(pos)) return;
        clouded.lay(pos, level.getGameTime() + CLOUD_TICKS);
        level.sendParticles(PrismChoirRig.FROST, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 12, 0.4, 0.4, 0.4, 0.0);
    }

    /** Whether the block at {@code pos} is a clouded placed one. */
    boolean clouded(BlockPos pos) {
        return clouded.has(pos);
    }

    void clearShards(ServerLevel level) {
        for (BlockPos p : List.copyOf(laid.positions())) {
            if (level.getBlockState(p).is(PrismRegistry.PRISM_SHARD.get())) laid.undo(level, p);
        }
    }

    void tick(ServerLevel level) {
        laid.tick(level);
        clouded.tick(level);
        if (clouded.isEmpty() || level.getGameTime() % 10 != 0) return;
        for (BlockPos p : clouded.positions()) { // the cloud over each: white breath on its faces
            level.sendParticles(PrismChoirRig.FROST, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 3, 0.45, 0.45, 0.45, 0.0);
        }
    }

    /** The fight is over: every mirror and shard goes. */
    void lower(ServerLevel level) {
        laid.undoAll(level);
        clouded.undoAll(level);
        inner.clear();
        rim.clear();
        centre = null;
    }

    /** Draws a traced beam's path in {@code tint}: dotted while told ({@code solid} false), solid while it fires. */
    static void draw(ServerLevel level, LightBeam.Trace trace, int tint, boolean solid) {
        DustParticleOptions dust = new DustParticleOptions(new Vector3f((tint >> 16 & 255) / 255.0F,
                (tint >> 8 & 255) / 255.0F, (tint & 255) / 255.0F), solid ? 1.6F : 1.0F);
        List<Vec3> pts = trace.points();
        for (int i = 0; i + 1 < pts.size(); i++) {
            Vec3 a = pts.get(i), b = pts.get(i + 1);
            int n = (int) Math.ceil(a.distanceTo(b) * (solid ? 3.0 : 1.5));
            for (int k = 0; k <= n; k++) {
                if (!solid && k % 2 == 1) continue;
                Vec3 p = a.lerp(b, n == 0 ? 0.0 : k / (double) n);
                level.sendParticles(dust, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
        }
    }

    void save(CompoundTag tag) {
        laid.save(tag, "Belfry");
        clouded.save(tag, "BelfryClouded");
        if (centre == null) return;
        tag.putDouble("BelfryX", centre.x);
        tag.putDouble("BelfryZ", centre.z);
        tag.putInt("BelfryY", mirrorY);
        tag.putLongArray("BelfryInner", inner.stream().mapToLong(BlockPos::asLong).toArray());
        tag.putLongArray("BelfryRim", rim.stream().mapToLong(BlockPos::asLong).toArray());
    }

    void load(CompoundTag tag) {
        laid.load(tag, "Belfry");
        clouded.load(tag, "BelfryClouded");
        if (!tag.contains("BelfryX")) return;
        mirrorY = tag.getInt("BelfryY");
        centre = new Vec3(tag.getDouble("BelfryX"), mirrorY, tag.getDouble("BelfryZ"));
        inner.clear();
        rim.clear();
        for (long p : tag.getLongArray("BelfryInner")) inner.add(BlockPos.of(p));
        for (long p : tag.getLongArray("BelfryRim")) rim.add(BlockPos.of(p));
    }
}
