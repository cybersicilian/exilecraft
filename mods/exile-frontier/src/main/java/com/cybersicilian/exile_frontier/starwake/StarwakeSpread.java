package com.cybersicilian.exile_frontier.starwake;

import com.cybersicilian.exile_frontier.dissonance.SourSpread;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;

/**
 * How the Starwake spreads (#2288; docs/progression/eldritch-end.md): the same contact-only block-tick rules as the
 * Dissonance ({@link SourSpread}), except the Starwake's data map ({@link StarwakeGround#WAKES_TO}) includes every
 * Dissonance ground block while the Dissonance's map never includes Starwake blocks, so the Starwake strictly beats
 * the Dissonance wherever the two fronts meet.
 *
 * <p>Stops completely when {@link StarwakeGround#SPREAD} is 0, stops at water and at blocks in
 * {@link StarwakeGround#HOLDS_STARWAKE} (which includes {@code #exile_frontier:holds_tune}), and is steered back to
 * healthy ground by the Harmonizer ({@link com.cybersicilian.exile_frontier.dissonance.Harmonizers#tune}).
 */
public final class StarwakeSpread {
    /** Cold glowing cyan motes (#5ef2ff) from the outside palette. */
    public static final DustParticleOptions CYAN = new DustParticleOptions(new Vector3f(0.37F, 0.95F, 1.0F), 0.85F);
    /** Chance (1 in N) that newly formed Starwake Crust sprouts a Starwake Tendril into open air above. */
    private static final int TENDRIL_ODDS = 8;

    private StarwakeSpread() {
    }

    /** Effective spread chance in 0..100 from {@link StarwakeGround#SPREAD}. */
    public static int effectiveChance(ServerLevel level) {
        int base = level.getGameRules().getInt(StarwakeGround.SPREAD);
        return Math.max(0, Math.min(100, base));
    }

    /** One random tick of the Starwake block at {@code from}. Returns whether it overtook a neighbour. */
    public static boolean from(ServerLevel level, BlockPos from, RandomSource random) {
        int chance = effectiveChance(level);
        if (chance <= 0 || random.nextInt(100) >= chance) return false;
        BlockPos to = from.relative(Direction.getRandom(random));
        if (!level.isLoaded(to)) return false;
        return wake(level, to, random);
    }

    /** Overtakes the block at {@code at} if the front may take it. Returns whether it did. */
    public static boolean wake(ServerLevel level, BlockPos at) {
        return wake(level, at, level.random);
    }

    /** Overtakes the block at {@code at} if the front may take it, occasionally sprouting a tendril above crust. */
    public static boolean wake(ServerLevel level, BlockPos at, RandomSource random) {
        BlockState current = level.getBlockState(at);
        Block woken = current.getBlockHolder().getData(StarwakeGround.WAKES_TO);
        if (woken == null || !SourSpread.exposed(level, at) || held(level, at)) return false;
        level.setBlock(at, woken.defaultBlockState(), Block.UPDATE_ALL);
        if (woken == StarwakeGround.STARWAKE_CRUST.get() && random.nextInt(TENDRIL_ODDS) == 0) {
            BlockPos above = at.above();
            if (level.getBlockState(above).isAir()) {
                level.setBlock(above, StarwakeGround.STARWAKE_TENDRIL.get().defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        level.sendParticles(CYAN, at.getX() + 0.5, at.getY() + 1.05, at.getZ() + 0.5, 3, 0.3, 0.08, 0.3, 0.02);
        return true;
    }

    /** Whether water or a ward block in {@link StarwakeGround#HOLDS_STARWAKE} touches {@code at}. */
    static boolean held(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            n.setWithOffset(at, d);
            if (level.getFluidState(n).is(FluidTags.WATER) || level.getBlockState(n).is(StarwakeGround.HOLDS_STARWAKE)) {
                return true;
            }
        }
        return false;
    }
}
