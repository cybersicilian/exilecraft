package com.cybersicilian.exile_frontier.boss.passive;

import com.cybersicilian.exile_frontier.boss.FrontierBoss;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Footprints: each time one of the boss's feet comes down on a new cell, the boss's own {@link Step} runs there (the
 * Regent lays molten slag, Kaplan's footprints burn). Its two feet sit either side of its facing, {@code gait} blocks
 * apart, so a wide body leaves two tracks; a narrow one ({@code gait} 0) leaves one. What a step lays is the boss's to
 * draw plainly and to clear ({@code FightBlocks.Laid}): this only finds the footfalls.
 */
public final class Wake implements Passive {
    /** What a footfall does, at the open cell over the floor it came down on. */
    @FunctionalInterface
    public interface Step {
        void step(ServerLevel level, BlockPos foot);
    }

    private final double gait;
    private final Step step;
    private final BlockPos[] last = new BlockPos[2];

    public Wake(double gait, Step step) {
        this.gait = gait;
        this.step = step;
    }

    @Override
    public void tick(FrontierBoss boss, ServerLevel level, Stance stance) {
        if (!boss.onGround() || boss.getDeltaMovement().horizontalDistanceSqr() < 1.0E-4) return;
        Vec3 side = Vec3.directionFromRotation(0.0F, boss.yBodyRot + 90.0F).scale(gait / 2.0);
        for (int foot = 0; foot < (gait > 0.0 ? 2 : 1); foot++) {
            Vec3 at = boss.position().add(foot == 0 ? side : side.reverse());
            BlockPos cell = BlockPos.containing(at.x, boss.getY() + 0.01, at.z);
            if (cell.equals(last[foot])) continue;
            last[foot] = cell;
            step.step(level, cell);
        }
    }

    /** A gait for a body {@code width} wide: its feet about two thirds of its width apart, none under one block. */
    public static double gaitFor(double width) {
        return width < 1.5 ? 0.0 : Mth.clamp(width * 0.6, 1.0, 6.0);
    }
}
