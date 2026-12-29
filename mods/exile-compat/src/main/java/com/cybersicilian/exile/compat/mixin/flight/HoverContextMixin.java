package com.cybersicilian.exile.compat.mixin.flight;

import com.cybersicilian.exile.compat.flight.HoverContext;
import com.cybersicilian.exile_core.gadget.Aloft;
import dev.ryanhcode.sable.companion.SableCompanion;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

/** FlightLib 4.0.36 creates a context for each findJetpack. Never store a support height on the shared item. */
@Pseudo
@Mixin(targets = "com.possible_triangle.flightlib.api.IJetpack$Context", remap = false)
public abstract class HoverContextMixin implements HoverContext {
    @Shadow @Final private LivingEntity entity;
    @Unique private double exile$headroom;

    @Override public boolean exile$descending() { return entity.isShiftKeyDown(); }
    @Override public double exile$room() { return exile$headroom; }

    @Override public boolean exile$canUseBuilderPack() {
        exile$headroom = 0;
        if (entity.isPassenger() || entity.isFallFlying() || !Aloft.worn(entity).isEmpty()) return false;
        if (entity.isUnderWater() && entity.isSwimming()) return true;
        var level = entity.level();
        var feet = entity.position();
        if (!level.hasChunkAt(entity.blockPosition())) return false;
        // Level.clip includes Sable sublevels. The hit and its face are local to the struck deck.
        var hit = level.clip(new ClipContext(feet.add(0, 1e-5, 0), feet.add(0, -LIMIT, 0),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        if (hit.getType() != HitResult.Type.BLOCK || hit.isInside() || hit.getDirection() != Direction.UP) return false;
        var pos = hit.getBlockPos();
        if (!level.hasChunkAt(pos) || !level.getBlockState(pos).isFaceSturdy(level, pos, Direction.UP)) return false;
        var world = SableCompanion.INSTANCE.projectOutOfSubLevel(level, hit.getLocation());
        exile$headroom = HoverContext.remaining(feet.y, world.y);
        return exile$headroom > 0;
    }
}
