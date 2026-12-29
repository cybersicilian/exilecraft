package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile_core.compat.astikor.CartLoad;
import net.minecraft.world.phys.Vec3;
import com.cybersicilian.exile_core.compat.astikor.CargoHolds;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import com.jusipat.astikorcartsredux.entity.HandCartEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A load drags on whoever draws the cart: taken off the one who lets go, put on the one who takes hold. A person
 * drawing it also pays calories for the ground covered, summed each tick and charged once a second (#912). Also lets
 * townsfolk ({@link PathfinderMob}) pull a {@link HandCartEntity} on town errands (#1859).
 */
@Mixin(value = AbstractDrawnEntity.class, remap = false)
abstract class DrawnPullMixin {
    @Unique
    private double exile$hauled;
    @Unique private Vec3 exile$loadedAt;
    @Unique private java.util.UUID exile$hauler;

    /** Astikor's hand cart normally accepts only players; allow townsfolk on yard errands to pull one (#1859). */
    @Inject(method = "canBePulledBy", at = @At("HEAD"), cancellable = true)
    private void exile$allowTownsfolkHandCart(Entity entity, CallbackInfoReturnable<Boolean> cir) {
        AbstractDrawnEntity self = (AbstractDrawnEntity) (Object) this;
        if (self instanceof HandCartEntity && entity instanceof PathfinderMob mob
                && (self.getPulling() == null || !self.getPulling().isAlive())
                && !self.hasPassenger(mob)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "setPulling", at = @At("HEAD"))
    private void exile$letGo(Entity next, CallbackInfo ci) {
        Entity now = ((AbstractDrawnEntity) (Object) this).pulling;
        if (now != null && now != next) CargoHolds.release(now);
    }

    @Inject(method = "setPulling", at = @At("TAIL"))
    private void exile$takeHold(Entity next, CallbackInfo ci) {
        exile$loadedAt = null;
        CargoHolds.drag((AbstractDrawnEntity) (Object) this);
    }

    /** At every return: the wheelbarrow's own pulled tick skips Astikor's, but the entity tick runs for all. */
    @Inject(method = "tick", at = @At("RETURN"))
    private void exile$haul(CallbackInfo ci) {
        AbstractDrawnEntity self = (AbstractDrawnEntity) (Object) this;
        if (self.level().isClientSide()) return;
        Entity puller = self.getPulling();
        Entity driver = puller;
        if (puller != null && !(puller instanceof ServerPlayer)) driver = puller.getControllingPassenger();
        if (!(driver instanceof ServerPlayer hauler) || !(self instanceof CartLoad load) || load.exile$load() <= 0) {
            exile$loadedAt = null;
        } else if (exile$loadedAt == null || !hauler.getUUID().equals(exile$hauler)) {
            exile$loadedAt = self.position();
            exile$hauler = hauler.getUUID();
        } else if (self.tickCount % 10 == 0 && self.position().subtract(exile$loadedAt).horizontalDistanceSqr() >= 256) {
            WorkEvidence.credit(hauler, "haul");
            exile$loadedAt = self.position();
        }
        if (!(puller instanceof ServerPlayer player)) {
            exile$hauled = 0;
            return;
        }
        exile$hauled += Math.hypot(self.getX() - self.xo, self.getZ() - self.zo);
        if (self.tickCount % 20 != 0) return;
        CargoHolds.haul(player, self, exile$hauled);
        exile$hauled = 0;
    }
}
