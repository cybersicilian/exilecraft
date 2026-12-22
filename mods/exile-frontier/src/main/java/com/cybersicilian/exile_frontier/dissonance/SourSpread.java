package com.cybersicilian.exile_frontier.dissonance;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * How the Dissonance spreads (#3003, #3296; problems.json {@code dissonance-front}, Ian kept contact spread in #1183):
 * by contact only. A random tick of a sour block, with the {@link SourGround#SPREAD} game rule's chance (multiplied by
 * {@link #SEAL_MULT} once the Act 8 Seal breaks, {@link #SEAL_FLAG}), looks at one face neighbour and sours it when all
 * of these hold:
 * <ul>
 *   <li>it has a sour form in the {@link SourGround#SOURS_TO} data map (soil and natural stone, never a built block);</li>
 *   <li>it shows a face to open air or a plant, so the front crawls over the land's skin and a cave's walls and does
 *       not eat down through solid rock (a buried block sours only once it is dug open);</li>
 *   <li>no water touches it (a stream, a river or a flooded trench);</li>
 *   <li>no block in {@link SourGround#HOLDS_TUNE} touches it (bellbronze edging set in a line, a planted chime lily on
 *       it).</li>
 * </ul>
 * An air gap needs no rule: air has no sour form and the next ground does not touch. Purifying the ground back is
 * {@link Harmonizers#tune}.
 */
public final class SourSpread {
    /** The Act 8 Seal-broken flag (same flag read by {@link Shardlings} and variant rules). */
    public static final String SEAL_FLAG = "killed/minecraft:ender_dragon";
    /** Spread multiplier once the Seal breaks (problems.json dissonance-front, #3296). */
    static final int SEAL_MULT = 3;

    private SourSpread() {
    }

    /** Whether the Act 8 Seal has broken in this world. */
    public static boolean sealBroken(ServerLevel level) {
        var server = level.getServer();
        return FoundryData.get(server).hasFlag(SEAL_FLAG) || SettlementData.get(server).hasFlag(SEAL_FLAG);
    }

    /** Effective spread chance in 0..100: base game rule, scaled by {@link #SEAL_MULT} after the Seal breaks. */
    public static int effectiveChance(ServerLevel level) {
        int base = level.getGameRules().getInt(SourGround.SPREAD);
        if (base <= 0) return 0;
        return sealBroken(level) ? (int) Math.min(100L, (long) base * SEAL_MULT) : Math.min(100, base);
    }

    /** One random tick of the sour block at {@code from}. Returns whether it soured a neighbour. */
    public static boolean from(ServerLevel level, BlockPos from, RandomSource random) {
        int chance = effectiveChance(level);
        if (chance <= 0 || random.nextInt(100) >= chance) return false;
        BlockPos to = from.relative(Direction.getRandom(random));
        if (!level.isLoaded(to)) return false;
        return sour(level, to);
    }

    /** Sours the block at {@code at} if the front may take it (the rules above). Returns whether it did. */
    public static boolean sour(ServerLevel level, BlockPos at) {
        BlockState healthy = level.getBlockState(at);
        Block sour = healthy.getBlockHolder().getData(SourGround.SOURS_TO);
        if (sour == null || !exposed(level, at) || held(level, at)) return false;
        level.setBlock(at, sour.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.WITCH, at.getX() + 0.5, at.getY() + 1.05, at.getZ() + 0.5, 2, 0.3, 0.05, 0.3, 0.0);
        return true;
    }

    /** Whether the block shows a face to air or to something that is not a full solid block (a plant, a path). */
    public static boolean exposed(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            BlockState s = level.getBlockState(n.setWithOffset(at, d));
            if (s.isAir() || (!s.isSolidRender(level, n) && s.getFluidState().isEmpty())) return true;
        }
        return false;
    }

    /** Whether water or a tune-keeping block touches it. */
    static boolean held(ServerLevel level, BlockPos at) {
        BlockPos.MutableBlockPos n = new BlockPos.MutableBlockPos();
        for (Direction d : Direction.values()) {
            n.setWithOffset(at, d);
            if (level.getFluidState(n).is(FluidTags.WATER) || level.getBlockState(n).is(SourGround.HOLDS_TUNE)) return true;
        }
        return false;
    }
}
