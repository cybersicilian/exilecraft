package com.cybersicilian.exile_legends.raids.roles;

import com.cybersicilian.exile.rules.defence.Assault;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

/**
 * A sapper's march (docs/invasions-and-defense.md: it digs under the wall through blocks softer than stone bricks): stuck
 * at a wall, it tunnels by exile-rules' {@link Assault#sap}: straight through what is soft, down beside what is hard, along
 * under it and up past it. A footing of {@code Front.DEEP} hard blocks, or water or lava, stops it. Each block takes
 * {@link Assault#digTicks} and shows its cracks. Obeys mob griefing.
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
        if (dug < need) return;
        level.destroyBlockProgress(mob.getId(), p, -1);
        level.destroyBlock(p, true, mob);
        digging = null;
    }

    private void quit(ServerLevel level) {
        if (digging != null) level.destroyBlockProgress(mob.getId(), digging, -1);
        digging = null;
    }
}
