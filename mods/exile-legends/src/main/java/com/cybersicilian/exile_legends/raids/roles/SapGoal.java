package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.Assault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A sapper's march (docs/invasions-and-defense.md: it digs under the wall through blocks softer than stone bricks): stuck
 * at a wall, it tunnels by exile-rules' {@link Assault#sap}: straight through what is soft, down beside what is hard, along
 * under it and up past it. A footing of {@code Front.DEEP} hard blocks, or water or lava, stops it. Each block takes
 * {@link Assault#digTicks}, shows its cracks and sounds; under the ground, dust rises over the tunnel. Each block dug
 * is told to {@link RaiderRoles#onDig} listeners. Obeys mob griefing.
 */
final class SapGoal extends MarchGoal {
    private BlockPos digging;
    private int dug;
    /** The height it stood at when it stuck: how deep it has gone is counted from here. */
    private int from = Integer.MIN_VALUE;

    SapGoal(Mob mob) {
        super(mob);
    }

    @Override
    void stuck(BlockPos h) {
        if (!(mob.level() instanceof ServerLevel level) || !EventHooks.canEntityGrief(level, mob)) return;
        BlockPos feet = mob.blockPosition();
        if (from == Integer.MIN_VALUE) from = feet.getY();
        BlockPos front = feet.relative(Direction.getNearest(h.getX() + 0.5 - mob.getX(), 0, h.getZ() + 0.5 - mob.getZ()));
        Assault.Ahead a = new Assault.Ahead(open(level, front), soft(level, front), open(level, front.above()),
                soft(level, front.above()), open(level, front.above(2)), open(level, feet.above(2)), from - feet.getY());
        switch (Assault.sap(a)) {
            case WALK -> {
                quit(level);
                press(front, 1.0);
            }
            case FEET -> dig(level, front);
            case HEAD -> dig(level, front.above());
            case DOWN -> dig(level, feet.below());
            case STUCK -> quit(level);
        }
    }

    @Override
    void freed() {
        from = Integer.MIN_VALUE;
        if (mob.level() instanceof ServerLevel level) quit(level);
    }

    private static boolean open(ServerLevel level, BlockPos p) {
        return level.getBlockState(p).getCollisionShape(level, p).isEmpty();
    }

    private static boolean soft(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return !open(level, p) && Assault.saps(s.getDestroySpeed(level, p), s.getBlock().getExplosionResistance(),
                !s.getFluidState().isEmpty());
    }

    /** One tick's digging at {@code p}: the cracks grow, and the block goes when its time is up. */
    private void dig(ServerLevel level, BlockPos p) {
        if (!p.equals(digging)) {
            quit(level);
            digging = p.immutable();
            dug = 0;
        }
        int need = Assault.digTicks(level.getBlockState(p).getDestroySpeed(level, p));
        mob.getLookControl().setLookAt(Vec3.atCenterOf(p));
        if (++dug % 5 == 0) mob.swing(InteractionHand.MAIN_HAND);
        level.destroyBlockProgress(mob.getId(), p, Math.min(9, dug * 10 / need));
        if (dug % 4 == 0) {
            SoundType sound = level.getBlockState(p).getSoundType(level, p, mob);
            level.playSound(null, p, sound.getHitSound(), SoundSource.HOSTILE, 0.6F, 0.7F);
        }
        if (dug % 20 == 0) rumble(level, p);
        if (dug < need) return;
        level.destroyBlockProgress(mob.getId(), p, -1);
        level.destroyBlock(p, true, mob);
        digging = null;
        RaiderRoles.dug(level, p, mob);
    }

    /**
     * Under the ground, the dig shows up top: a low rumble and the ground's dust kicked up over the tunnel, so a
     * defender who looks can see where it runs (the listening drum hears it from further).
     */
    private void rumble(ServerLevel level, BlockPos p) {
        int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ());
        if (top <= p.getY() + 1) return;
        BlockPos ground = new BlockPos(p.getX(), top - 1, p.getZ());
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(ground)),
                p.getX() + 0.5, top + 0.1, p.getZ() + 0.5, 8, 0.4, 0.05, 0.4, 0.02);
        level.playSound(null, ground, SoundEvents.GRAVEL_HIT, SoundSource.HOSTILE, 0.5F, 0.5F);
    }

    private void quit(ServerLevel level) {
        if (digging != null) level.destroyBlockProgress(mob.getId(), digging, -1);
        digging = null;
    }
}
