package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import com.cybersicilian.exile_core.food.campfire.CampfireStage;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The burn stage ({@link CampfireStage}) in the particles, on top of the stage's model and light: a roaring fire
 * throws extra flames, sparks and smoke; a steady one the odd flame; low embers a small flame now and then; a dying
 * one only a thin wisp of smoke and a red ember; a doused one steams hard for half a minute after it was put out,
 * thinning over two minutes to the odd wisp and drip. Out and laid fires are still. Client side (animateTick only
 * runs there); vanilla's own column of smoke is thinned by {@code CampfireSmokeMixin}.
 */
@Mixin(CampfireBlock.class)
abstract class CampfireFlamesMixin {
    @Inject(method = "animateTick", at = @At("TAIL"))
    private void exile$flames(BlockState state, Level level, BlockPos pos, RandomSource random, CallbackInfo ci) {
        int stage = CampfireStage.of(state);
        if (stage < 0) return;
        double x = pos.getX() + 0.5, y = pos.getY() + 0.4, z = pos.getZ() + 0.5;
        boolean lit = state.getValue(CampfireBlock.LIT);
        if (!lit) {
            if (stage == FireRules.STAGE_DOUSED && !CampfireStage.waterlogged(state)) steam(state, level, pos, random);
            return;
        }
        switch (stage) {
            case FireRules.STAGE_ROARING -> {
                for (int i = 0; i < 3; i++) {
                    level.addParticle(ParticleTypes.FLAME, x + (random.nextDouble() - 0.5) * 0.5, y + random.nextDouble() * 0.3,
                            z + (random.nextDouble() - 0.5) * 0.5, 0, 0.02 + random.nextDouble() * 0.03, 0);
                }
                if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.LAVA, x, y, z, 0, 0, 0);
                if (random.nextInt(2) == 0) CampfireBlock.makeParticles(level, pos, state.getValue(CampfireBlock.SIGNAL_FIRE), false);
            }
            case FireRules.STAGE_STEADY -> {
                if (random.nextInt(2) == 0) {
                    level.addParticle(ParticleTypes.FLAME, x + (random.nextDouble() - 0.5) * 0.4, y + random.nextDouble() * 0.2,
                            z + (random.nextDouble() - 0.5) * 0.4, 0, 0.015, 0);
                }
            }
            case FireRules.STAGE_LOW -> {
                if (random.nextInt(3) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.4, pos.getY() + 0.2,
                            z + (random.nextDouble() - 0.5) * 0.4, 0, 0.01, 0);
                }
            }
            case FireRules.STAGE_DYING -> {
                level.addParticle(ParticleTypes.SMOKE, x + (random.nextDouble() - 0.5) * 0.2, pos.getY() + 0.25,
                        z + (random.nextDouble() - 0.5) * 0.2, 0, 0.015, 0);
                if (random.nextInt(4) == 0) {
                    level.addParticle(ParticleTypes.SMALL_FLAME, x + (random.nextDouble() - 0.5) * 0.3, pos.getY() + 0.12,
                            z + (random.nextDouble() - 0.5) * 0.3, 0, 0.003, 0);
                }
            }
            default -> { }
        }
    }

    /** Wet, hot logs: thick steam right after, thinning to a wisp and a drip after two minutes. */
    private static void steam(BlockState state, Level level, BlockPos pos, RandomSource random) {
        long since = Long.MAX_VALUE;
        if (level.getBlockEntity(pos) instanceof CampfireBlockEntity be) {
            long at = CampfireFuel.of(be).exile$dousedAt();
            if (at > 0) since = Math.max(0, level.getGameTime() - at);
        }
        double x = pos.getX() + 0.5, z = pos.getZ() + 0.5;
        int puffs = since < 600 ? 4 : since < 2400 ? 2 : random.nextInt(3) == 0 ? 1 : 0;
        for (int i = 0; i < puffs; i++) {
            level.addParticle(ParticleTypes.WHITE_SMOKE, x + (random.nextDouble() - 0.5) * 0.6, pos.getY() + 0.3,
                    z + (random.nextDouble() - 0.5) * 0.6, 0, 0.03 + random.nextDouble() * 0.03, 0);
        }
        if (since < 600) {
            CampfireBlock.makeParticles(level, pos, state.getValue(CampfireBlock.SIGNAL_FIRE), true);
            level.addParticle(ParticleTypes.LARGE_SMOKE, x, pos.getY() + 0.4, z, 0, 0.05, 0);
        }
        if (random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_WATER, x + (random.nextDouble() - 0.5) * 0.7, pos.getY() + 0.35,
                    z + (random.nextDouble() - 0.5) * 0.7, 0, 0, 0);
        }
    }
}
