package com.cybersicilian.terramity.entity.boss;

import com.cybersicilian.terramity.util.Delayed;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * An expanding ring along the floor, Terramity's {@code GobWaveEffect} and {@code SuperSnifferWaveEffect} in one: ring
 * r (2 to {@code maxRadius}) fires {@code r × ticksPerRadius} ticks after the call; each cell on it throws a sweep,
 * heaves its floor block up to land back again, and knocks up whatever stands there with {@code damage}. Jumping the
 * ring as it passes dodges it.
 * <p>
 * Fixed from upstream: the heave keeps the block's state, honours the {@code mobGriefing} game rule, and leaves alone
 * unbreakable blocks, block entities and fluids.
 */
public final class Shockwave {
    private Shockwave() {}

    /**
     * @param centre         the floor cell under the blow (upstream: the boss's feet, one block down)
     * @param damage         a source for each hit, made fresh per entity (fall damage for Gob, generic for the Ultra Sniffer)
     * @param spared         entities the ring never touches (the boss and its kind)
     */
    public static void ring(ServerLevel level, BlockPos centre, int maxRadius, int ticksPerRadius, float amount,
                            java.util.function.Supplier<DamageSource> damage, Predicate<LivingEntity> spared) {
        for (int r = 2; r <= maxRadius; r++) {
            List<BlockPos> cells = cells(centre, r);
            Delayed.after(r * ticksPerRadius, () -> true, () -> {
                for (BlockPos pos : cells) hit(level, pos, amount, damage, spared);
            });
        }
    }

    static List<BlockPos> cells(BlockPos centre, int r) {
        List<BlockPos> out = new ArrayList<>();
        for (int dx = -r - 1; dx <= r + 1; dx++) {
            for (int dz = -r - 1; dz <= r + 1; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d >= r - 0.5 && d <= r + 0.5) out.add(centre.offset(dx, 0, dz));
            }
        }
        return out;
    }

    private static void hit(ServerLevel level, BlockPos pos, float amount, java.util.function.Supplier<DamageSource> damage,
                            Predicate<LivingEntity> spared) {
        level.sendParticles(ParticleTypes.SWEEP_ATTACK, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 1, 0, 0, 0, 0);
        BlockState state = level.getBlockState(pos);
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && heaves(level, pos, state)) {
            FallingBlockEntity heave = FallingBlockEntity.fall(level, pos, state);
            heave.setDeltaMovement(0, 0.2, 0);
            heave.dropItem = false;
        }
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(pos).inflate(0.5), e -> !spared.test(e))) {
            e.hurt(damage.get(), amount);
            Vec3 v = e.getDeltaMovement();
            e.setDeltaMovement(v.x, 0.8, v.z);
            e.hurtMarked = true;
        }
    }

    private static boolean heaves(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.isAir() && state.getFluidState().isEmpty() && !state.hasBlockEntity()
                && state.getDestroySpeed(level, pos) >= 0 && level.getBlockState(pos.above()).isAir();
    }
}
