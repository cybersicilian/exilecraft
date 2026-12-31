package com.cybersicilian.exile_core.mixin.compat.astikor;

import com.cybersicilian.exile_core.compat.astikor.CargoHolds;
import com.cybersicilian.exile_core.compat.astikor.CartLoad;
import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.jusipat.astikorcartsredux.entity.AbstractDrawnEntity;
import com.jusipat.astikorcartsredux.entity.HandCartEntity;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Apply drag to the current puller. Charge a player for horizontal distance once per second and
 * whenever the load or puller changes (#912, #3774). Townsfolk can draw hand carts on errands (#1859).
 */
@Mixin(value = AbstractDrawnEntity.class, remap = false)
abstract class DrawnPullMixin implements CartLoad.Travel {
    @Unique private double exile$hauled;
    @Unique private Vec3 exile$drawnAt;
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

    // A second player may try to take an occupied cart. Only a real change ends a trip.
    @Inject(method = "setPulling", at = @At("HEAD"))
    private void exile$beforeHitch(Entity next, CallbackInfo ci, @Share("oldPuller") LocalRef<Entity> before) {
        before.set(((AbstractDrawnEntity) (Object) this).getPulling());
    }

    @Inject(method = "setPulling", at = @At("RETURN"))
    private void exile$afterHitch(Entity next, CallbackInfo ci, @Share("oldPuller") LocalRef<Entity> before) {
        AbstractDrawnEntity self = (AbstractDrawnEntity) (Object) this;
        Entity old = before.get();
        Entity current = self.getPulling();
        if (old == current || self.level().isClientSide()) return;
        if (old instanceof ServerPlayer player) exile$measure(self, player, true);
        if (old != null) CargoHolds.release(old);
        exile$hauled = 0;
        exile$drawnAt = current instanceof ServerPlayer ? self.position() : null;
        exile$loadedAt = null;
        CargoHolds.drag(self);
    }

    @Override
    public void exile$settleHaul() {
        AbstractDrawnEntity self = (AbstractDrawnEntity) (Object) this;
        if (self.getPulling() instanceof ServerPlayer player) exile$measure(self, player, true);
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
        if (puller instanceof ServerPlayer player) exile$measure(self, player, self.tickCount % 20 == 0);
    }

    /**
     * Astikor moves the cart in pulledTick, outside its entity tick. By the time we sample it,
     * vanilla can already have reset xo and zo. Measure successive horizontal positions instead.
     * Settle on release as well, so a short trip belongs to the player who drew the cart.
     */
    @Unique
    private void exile$measure(AbstractDrawnEntity self, ServerPlayer player, boolean settle) {
        Vec3 here = self.position();
        if (exile$drawnAt != null && here != exile$drawnAt) {
            exile$hauled += Math.hypot(here.x - exile$drawnAt.x, here.z - exile$drawnAt.z);
        }
        exile$drawnAt = here;
        if (settle && exile$hauled > 0) {
            CargoHolds.haul(player, self, exile$hauled);
            exile$hauled = 0;
        }
    }
}
