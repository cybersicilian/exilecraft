package com.cybersicilian.exile_legends.raids.roles;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * A climber's march (docs/invasions-and-defense.md: it climbs any wall face; it can't climb past an overhang): stuck at a
 * wall, it presses on at its heading and climbs the face it presses against, as a spider does, whatever mob it is. A lip
 * at the top is a ceiling it can't climb past, so it hangs under it. It is heard and seen climbing: claws scraping the
 * face, and grit falling from it.
 */
final class ClimbGoal extends MarchGoal {
    /** How fast it climbs: a spider's pace. */
    static final double CLIMB = 0.2;
    /** Ticks between scrapes. */
    static final int SCRAPE = 6;

    ClimbGoal(Mob mob) {
        super(mob);
    }

    @Override
    void stuck(BlockPos h) {
        press(h, 1.0);
        if (!mob.horizontalCollision) return;
        Vec3 v = mob.getDeltaMovement();
        mob.setDeltaMovement(v.x, CLIMB, v.z);
        mob.resetFallDistance();
        if (mob.tickCount % SCRAPE == 0 && mob.level() instanceof ServerLevel level) scrape(level, h);
    }

    /** The face it climbs: a scrape in the block's own sound, and grit off it. */
    private void scrape(ServerLevel level, BlockPos h) {
        Direction toward = Direction.getNearest(h.getX() + 0.5 - mob.getX(), 0, h.getZ() + 0.5 - mob.getZ());
        BlockPos face = BlockPos.containing(mob.getX(), mob.getY() + mob.getBbHeight() / 2, mob.getZ()).relative(toward);
        BlockState s = level.getBlockState(face);
        if (s.isAir()) return;
        level.playSound(null, face, s.getSoundType(level, face, mob).getHitSound(), SoundSource.HOSTILE, 0.5F, 1.4F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, s), mob.getX() + toward.getStepX() * 0.4,
                mob.getY() + mob.getBbHeight() / 2, mob.getZ() + toward.getStepZ() * 0.4, 4, 0.15, 0.3, 0.15, 0.05);
    }
}
