package com.cybersicilian.exile_core.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.TrialSpawnerBlockEntity;
import net.minecraft.world.level.block.entity.trialspawner.TrialSpawnerState;

/**
 * Trial spawners run finite waves (#2504, #21; rule 5 "finite early"), the trial chambers' side of
 * {@link DrySpawners}. Vanilla resets a trial spawner after its cooldown (30 minutes) and runs it again forever, a
 * mob farm with a vault reward on a timer. Here each block counts the trials it has run (a wave cleared: the move to
 * {@link TrialSpawnerState#WAITING_FOR_REWARD_EJECTION}) in its block entity's persistent data; once it has run
 * {@link FiniteWorldTable.TrialLimit#maxTrials()}, it pays that last reward and then stays in
 * {@link TrialSpawnerState#COOLDOWN} for good: no reset, and no Bad Omen re-trigger, since its server tick stops there.
 * The hooks are {@code mixin/world/TrialSpawnerCountMixin} (counts) and {@code TrialSpawnerSpentMixin} (holds).
 */
public final class DryTrialSpawners {
    static final String TRIALS = "exile_core:trials";

    private DryTrialSpawners() {}

    /** The state hook: a trial spawner moving to {@code next}; counts a cleared wave. */
    public static void onState(TrialSpawnerBlockEntity spawner, Level level, TrialSpawnerState next) {
        if (level.isClientSide() || next != TrialSpawnerState.WAITING_FOR_REWARD_EJECTION) return;
        if (!FiniteWorldTable.INSTANCE.trialSpawners().enabled()) return;
        CompoundTag data = spawner.getPersistentData();
        data.putInt(TRIALS, data.getInt(TRIALS) + 1);
        if (spent(spawner) && level instanceof ServerLevel server) {
            BlockPos pos = spawner.getBlockPos();
            server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 12, 0.3, 0.3, 0.3, 0.01);
            server.playSound(null, pos, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 0.8f, 0.6f);
        }
    }

    /** Whether this trial spawner has run all its trials. */
    public static boolean spent(TrialSpawnerBlockEntity spawner) {
        FiniteWorldTable.TrialLimit limit = FiniteWorldTable.INSTANCE.trialSpawners();
        return limit.enabled() && spawner.getPersistentData().getInt(TRIALS) >= limit.maxTrials();
    }

    /** The tick hook: true when a spent spawner sits in cooldown and must not tick on (it stays there). */
    public static boolean holds(TrialSpawnerBlockEntity spawner) {
        return spawner.getState() == TrialSpawnerState.COOLDOWN && spent(spawner);
    }

    /** Trials this spawner has left, or -1 when the rule is off. */
    public static int left(TrialSpawnerBlockEntity spawner) {
        FiniteWorldTable.TrialLimit limit = FiniteWorldTable.INSTANCE.trialSpawners();
        return limit.enabled() ? Math.max(0, limit.maxTrials() - spawner.getPersistentData().getInt(TRIALS)) : -1;
    }
}
