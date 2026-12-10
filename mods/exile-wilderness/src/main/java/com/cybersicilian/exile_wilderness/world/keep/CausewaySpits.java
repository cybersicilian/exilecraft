package com.cybersicilian.exile_wilderness.world.keep;

import com.cybersicilian.exile_wilderness.world.globe.GlobeLayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Causeway's spits (#1944, docs/bosses/23-kaplan.md): vents in the lava sea beside the Causeway that jet on a beat,
 * danger on the approach and never on the fight floor ({@link KeepPlan#SPITS}). Each gives an honest tell first:
 * {@link #TELL} ticks of bubbling, lava popping at the surface and smoke rising past the parapet with a hiss. Then it
 * jets for {@link #JET} ticks, a column of fire from the lava to {@link #JET_TOP} above the deck: anything in the
 * column burns and is hurt hard, and anyone on the deck within {@link #SPATTER} blocks of it is spattered and set
 * alight. The deck's middle lanes stay clear, so a group that reads the tell walks through. The spits ripple along
 * the Causeway, each {@link #OFFSET} ticks after the last, every {@link #BEAT} ticks, while a player is near.
 */
public final class CausewaySpits {
    static final int BEAT = 120;
    static final int TELL = 20;
    static final int JET = 30;
    static final int OFFSET = 30;
    /** How high the jet stands above walk level (y 0). */
    static final int JET_TOP = 6;
    /** How far from the jet's column, across the deck, the spatter reaches. */
    static final double SPATTER = 4.0;
    /** A spit runs only while a player is this near it. */
    static final double NEAR = 64.0;
    /** How often, in ticks, a jet hurts what it holds. */
    private static final int HURT_EVERY = 10;

    private CausewaySpits() {
    }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != GlobeLayers.CORE || level.players().isEmpty()) {
            return;
        }
        long time = level.getGameTime();
        for (int i = 0; i < KeepPlan.SPITS.length; i++) {
            int phase = (int) Math.floorMod(time - (long) i * OFFSET, (long) BEAT);
            if (phase >= TELL + JET) {
                continue;
            }
            int[] at = KeepPlan.SPITS[i];
            BlockPos vent = new BlockPos(at[0], KeepPlan.LAVA_TOP, at[1]);
            if (!level.isLoaded(vent) || !playerNear(level, vent) || !level.getFluidState(vent).is(FluidTags.LAVA)) {
                continue; // no one by, or no keep here (the lava is its own sea's)
            }
            if (phase < TELL) {
                bubble(level, vent, phase);
            } else {
                jet(level, vent, phase - TELL);
            }
        }
    }

    private static boolean playerNear(ServerLevel level, BlockPos vent) {
        for (ServerPlayer player : level.players()) {
            double dx = player.getX() - vent.getX(), dz = player.getZ() - vent.getZ();
            if (!player.isSpectator() && dx * dx + dz * dz <= NEAR * NEAR) {
                return true;
            }
        }
        return false;
    }

    /** The tell: lava popping at the vent, smoke rising past the deck, a hiss at its start and halfway. */
    private static void bubble(ServerLevel level, BlockPos vent, int tick) {
        double x = vent.getX() + 0.5, z = vent.getZ() + 0.5;
        if (tick % 4 == 0) {
            level.sendParticles(ParticleTypes.LAVA, x, vent.getY() + 1.0, z, 4, 0.6, 0.1, 0.6, 0.0);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, x, 1.0, z, 3, 0.5, 0.4, 0.5, 0.02);
        }
        if (tick == 0 || tick == TELL / 2) {
            level.playSound(null, x, 1.0, z, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, 2.5F, 0.6F);
            level.playSound(null, x, 1.0, z, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.5F, 0.5F);
        }
    }

    /** The jet: a column of fire from the lava to above the deck, burning what it holds and spattering the deck. */
    private static void jet(ServerLevel level, BlockPos vent, int tick) {
        double x = vent.getX() + 0.5, z = vent.getZ() + 0.5;
        if (tick == 0) {
            level.playSound(null, x, 1.0, z, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 3.0F, 0.5F);
            level.playSound(null, x, 1.0, z, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 3.0F, 0.6F);
        }
        if (tick % 2 == 0) {
            for (int y = vent.getY(); y <= JET_TOP; y += 2) {
                level.sendParticles(ParticleTypes.FLAME, x, y, z, 3, 0.35, 0.6, 0.35, 0.02);
            }
            level.sendParticles(ParticleTypes.LAVA, x, JET_TOP, z, 2, 0.4, 0.2, 0.4, 0.0);
        }
        if (tick % HURT_EVERY != 0) {
            return;
        }
        AABB column = new AABB(vent.getX() - 1, vent.getY(), vent.getZ() - 1, vent.getX() + 2, JET_TOP + 1, vent.getZ() + 2);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, column)) {
            e.igniteForSeconds(5.0F);
            e.hurt(level.damageSources().lava(), 6.0F);
        }
        AABB deck = new AABB(x - SPATTER, -1.0, z - SPATTER, x + SPATTER, 4.0, z + SPATTER);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, deck, t -> !column.intersects(t.getBoundingBox()))) {
            e.igniteForSeconds(3.0F);
            e.hurt(level.damageSources().inFire(), 2.0F);
        }
    }
}
