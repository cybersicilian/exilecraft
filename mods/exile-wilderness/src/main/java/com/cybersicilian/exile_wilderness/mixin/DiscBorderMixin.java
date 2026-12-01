package com.cybersicilian.exile_wilderness.mixin;

import com.cybersicilian.exile_wilderness.world.border.DiscBorder;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.border.WorldBorder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Makes a border with the disc on (DiscBorder) answer for its inscribed circle: in-bounds checks (block use and
 * placement, spawning, portal searches), the distance to the edge (border damage and warning) and the clamp a portal
 * exit or a teleport is pulled back by. Allocation-free: these are asked often.
 *
 * <p>The disc only narrows vanilla's square. Where vanilla's own geometry puts a point outside the square but the
 * answer says inside, another mod widened it (Sable keeps its ship plots some 20 million blocks out, in every level)
 * and the answer is left as it came.
 */
@Mixin(WorldBorder.class)
public abstract class DiscBorderMixin implements DiscBorder {
    @Unique
    private volatile boolean exile$disc;

    @Override
    public void exile$setDisc(boolean disc) {
        this.exile$disc = disc;
    }

    @Override
    public boolean exile$disc() {
        return exile$disc;
    }

    @ModifyReturnValue(method = "isWithinBounds(DDD)Z", at = @At("RETURN"))
    private boolean exile$withinDisc(boolean square, double x, double z, double margin) {
        if (!square || !exile$disc || !exile$inSquare(x, z, margin)) {
            return square;
        }
        return DiscBorder.inside((WorldBorder) (Object) this, x, z) + margin > 0;
    }

    @ModifyReturnValue(method = "getDistanceToBorder(DD)D", at = @At("RETURN"))
    private double exile$distanceToDisc(double square, double x, double z) {
        return exile$disc && exile$inSquare(x, z, 0)
                ? Math.min(square, DiscBorder.inside((WorldBorder) (Object) this, x, z)) : square;
    }

    @ModifyReturnValue(method = "clampToBounds(DDD)Lnet/minecraft/core/BlockPos;", at = @At("RETURN"))
    private BlockPos exile$clampToDisc(BlockPos square, double x, double y, double z) {
        WorldBorder self = (WorldBorder) (Object) this;
        if (!exile$disc || !exile$inSquare(square.getX() + 0.5, square.getZ() + 0.5, 0)) {
            return square;
        }
        double cx = self.getCenterX();
        double cz = self.getCenterZ();
        double dx = square.getX() + 0.5 - cx;
        double dz = square.getZ() + 0.5 - cz;
        double d = Math.sqrt(dx * dx + dz * dz);
        double r = self.getSize() / 2 - 1.5;
        if (d <= r || d == 0) {
            return square;
        }
        double k = Math.max(0, r) / d;
        return BlockPos.containing(cx + dx * k, y, cz + dz * k);
    }

    /** Vanilla's own square test, whatever the answer says. */
    @Unique
    private boolean exile$inSquare(double x, double z, double margin) {
        WorldBorder self = (WorldBorder) (Object) this;
        return x >= self.getMinX() - margin && x < self.getMaxX() + margin
                && z >= self.getMinZ() - margin && z < self.getMaxZ() + margin;
    }
}
