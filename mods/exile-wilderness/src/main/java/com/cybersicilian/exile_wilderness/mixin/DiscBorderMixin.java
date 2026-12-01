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
        return square && (!exile$disc || DiscBorder.inside((WorldBorder) (Object) this, x, z) + margin > 0);
    }

    @ModifyReturnValue(method = "getDistanceToBorder(DD)D", at = @At("RETURN"))
    private double exile$distanceToDisc(double square, double x, double z) {
        return exile$disc ? Math.min(square, DiscBorder.inside((WorldBorder) (Object) this, x, z)) : square;
    }

    @ModifyReturnValue(method = "clampToBounds(DDD)Lnet/minecraft/core/BlockPos;", at = @At("RETURN"))
    private BlockPos exile$clampToDisc(BlockPos square, double x, double y, double z) {
        WorldBorder self = (WorldBorder) (Object) this;
        if (!exile$disc) {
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
}
