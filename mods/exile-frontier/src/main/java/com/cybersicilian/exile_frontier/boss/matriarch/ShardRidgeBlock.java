package com.cybersicilian.exile_frontier.boss.matriarch;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A shardglass ridge (docs/bosses/03-splinter-matriarch.md § Snapping): where one of the Splinter Matriarch's strands
 * snaps, it whips down and lies along the floor and terraces under it as a line of these, one block high and wide,
 * skipping any block a player (or she) stands in. A ridge blocks her shards and her converge's lines, can be jumped,
 * and breaks in about half a second by hand; her shatter-run smashes through any it crosses. Nothing drops.
 *
 * <p>Ridges belong to her fight: each looks every {@link #CHECK} ticks for a living Matriarch within {@link #NEAR}
 * blocks, and with none crumbles, so a hollow is clear again once she is dead or gone.
 */
public class ShardRidgeBlock extends Block {
    public static final MapCodec<ShardRidgeBlock> CODEC = simpleCodec(ShardRidgeBlock::new);
    /** Ticks between a ridge's looks for her, and how far it looks. */
    static final int CHECK = 100;
    private static final double NEAR = 48.0;
    /** A fallen strand is sampled this often along its length, and looked under this far for a floor. */
    private static final double STEP = 0.5;
    private static final int DEPTH = 24;

    public ShardRidgeBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moving) {
        if (!old.is(this)) level.scheduleTick(pos, this, CHECK);
    }

    /** Still her fight: look again later. Over: crumble. */
    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (level.getEntitiesOfClass(SplinterMatriarchEntity.class, new AABB(pos).inflate(NEAR), SplinterMatriarchEntity::isAlive)
                .isEmpty()) {
            level.destroyBlock(pos, false);
        } else {
            level.scheduleTick(pos, this, CHECK);
        }
    }

    public static boolean is(BlockState state) {
        return state.getBlock() instanceof ShardRidgeBlock;
    }

    /**
     * Strand {@code s} has fallen: lays a ridge on the floor under every point of it, skipping blocks a player or she
     * stands in and anything already there. Returns where ridges went.
     */
    static List<BlockPos> lay(ServerLevel level, MatriarchWeb.Strand s, BlockState ridge) {
        AABB span = new AABB(s.low, s.high).minmax(new AABB(s.knot, s.knot)).inflate(2.0, DEPTH, 2.0);
        List<AABB> bodies = new ArrayList<>();
        for (Player p : level.getEntitiesOfClass(Player.class, span, p -> !p.isSpectator())) bodies.add(p.getBoundingBox());
        for (SplinterMatriarchEntity her : level.getEntitiesOfClass(SplinterMatriarchEntity.class, span)) {
            bodies.add(her.getBoundingBox());
        }
        Set<BlockPos> laid = new LinkedHashSet<>();
        double length = s.length();
        for (double d = 0; d <= length; d += STEP) {
            BlockPos at = floor(level, s.at(d));
            // A ridge is one block high: the strand is sampled twice or more over each column, and the second sample
            // found the ridge the first had just laid as its floor and laid another on top of it.
            if (at == null || laid.contains(at) || is(level.getBlockState(at.below()))) continue;
            if (!open(level, at) || occupied(at, bodies)) continue;
            level.setBlock(at, ridge, Block.UPDATE_ALL);
            laid.add(at);
        }
        if (!laid.isEmpty()) {
            Vec3 mid = s.at(length / 2);
            level.playSound(null, mid.x, mid.y, mid.z, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.HOSTILE, 3.0F, 0.7F);
        }
        return List.copyOf(laid);
    }

    /**
     * The open block resting on the first floor under {@code p} (a terrace, the hollow's floor), or null when there is
     * none within {@link #DEPTH} blocks or {@code p} is inside a block itself.
     */
    static @Nullable BlockPos floor(Level level, Vec3 p) {
        BlockPos.MutableBlockPos at = BlockPos.containing(p).mutable();
        if (solid(level, at)) return null;
        for (int i = 0; i < DEPTH; i++) {
            at.move(Direction.DOWN);
            if (solid(level, at)) return at.above().immutable();
        }
        return null;
    }

    /** The first ridge on the stretch {@code a} to {@code b}, or null when it is clear. */
    static @Nullable BlockPos across(Level level, Vec3 a, Vec3 b) {
        double length = a.distanceTo(b);
        BlockPos last = null;
        for (double d = 0; d <= length + 1.0E-6; d += 0.25) {
            BlockPos at = BlockPos.containing(length <= 0 ? a : a.lerp(b, Math.min(1.0, d / length)));
            if (at.equals(last)) continue;
            last = at;
            if (is(level.getBlockState(at))) return at;
        }
        return null;
    }

    /** Breaks every ridge on the stretch {@code a} to {@code b} (her shatter-run going through). How many broke. */
    static int smash(ServerLevel level, Vec3 a, Vec3 b) {
        int broke = 0;
        for (BlockPos at = across(level, a, b); at != null && broke < 16; at = across(level, a, b)) {
            level.destroyBlock(at, false);
            broke++;
        }
        return broke;
    }

    private static boolean solid(Level level, BlockPos at) {
        return !level.getBlockState(at).getCollisionShape(level, at).isEmpty();
    }

    private static boolean open(Level level, BlockPos at) {
        BlockState there = level.getBlockState(at);
        return there.isAir() || there.canBeReplaced() && there.getFluidState().isEmpty();
    }

    private static boolean occupied(BlockPos at, List<AABB> bodies) {
        AABB box = new AABB(at);
        for (AABB body : bodies) {
            if (body.intersects(box)) return true;
        }
        return false;
    }
}
