package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.boss.selenarch.StarwatchDish;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import org.jetbrains.annotations.Nullable;

/**
 * The Surveyor's report test (#1164): <b>a live transmitter reaches a live dish</b>. It is a condition, not a key, so
 * every road that breaks one of its parts answers it: kill the Surveyor or cut its mast (the transmitter), mine the
 * gimbal (the dish), jam it with a redstone signal, or put a block between them. Checked every tick of its run and of
 * its send; the first part that fails is the answer.
 */
public final class SurveyorLink {
    /** How far the mast reaches a dish, in blocks. */
    public static final double RANGE = 24.0;

    /** What the test found. */
    public enum Link {
        /** Transmitter and dish both live, in range, with a clear line: the report goes through. */
        REACHES,
        /** The mast is cut: nothing left to send with. */
        MAST_CUT,
        /** It knows no dish. */
        NO_DISH,
        /** The dish is too far (or its ground not loaded). */
        OUT_OF_RANGE,
        /** The gimbal is gone. */
        BROKEN,
        /** A redstone signal feeds the dish noise. */
        JAMMED,
        /** A block stands in the line. */
        BLOCKED
    }

    private SurveyorLink() {
    }

    /** The test from a mast tip at {@code from} ({@code mastUp} false: cut) to the dish at {@code dish}. */
    public static Link test(Level level, Vec3 from, boolean mastUp, @Nullable BlockPos dish) {
        if (!mastUp) return Link.MAST_CUT;
        if (dish == null) return Link.NO_DISH;
        Vec3 to = Vec3.atCenterOf(dish);
        if (!level.isLoaded(dish) || from.distanceToSqr(to) > RANGE * RANGE) return Link.OUT_OF_RANGE;
        if (!StarwatchDish.live(level, dish)) return Link.BROKEN;
        if (StarwatchDish.jammed(level, dish)) return Link.JAMMED;
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
                CollisionContext.empty()));
        if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(dish)) return Link.BLOCKED;
        return Link.REACHES;
    }
}
