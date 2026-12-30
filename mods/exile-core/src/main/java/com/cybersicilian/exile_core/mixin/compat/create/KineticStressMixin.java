package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.boost.MachineBoosts;
import com.cybersicilian.exile_core.compat.CreateBreaks;
import com.cybersicilian.exile_core.compat.DriveReadings;
import com.cybersicilian.exile_core.compat.FlickerSettle;
import com.simibubi.create.content.kinetics.base.IRotate;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Create's kinetic block entities, server side only ({@link CreateBreaks} answers false on the client). Applied only
 * with Create loaded.
 * <ul>
 *   <li>Overclock (#1274): an overclocked block's stress impact is twice Create's. Covers every machine that uses
 *       {@code KineticBlockEntity}'s own {@code calculateStressApplied} (or calls it); an override that skips it is not
 *       doubled.</li>
 *   <li>Drive shards and echo cores (#1116): a boosted block's stress impact is Create's times the boost's power
 *       ({@link MachineBoosts}), on top of Overclock's doubling; both read as one upgrade reading,
 *       {@code MachineUpgrades.stats} (#2490 M2).</li>
 *   <li>Kick Start (#1280): while its network is kicked, a member hears the network's capacity as at least its stress,
 *       so it isn't overstressed. The capacity is what it saves and sends, so the client agrees.</li>
 *   <li>Jiggle the Handle (#1280): {@link FlickerSettle} clears the flicker tally.</li>
 *   <li>Grinding Gears (#2421): a block falling overstressed tells {@code skills.superskill.GrindingGears}.</li>
 * </ul>
 */
@Mixin(value = KineticBlockEntity.class, remap = false)
abstract class KineticStressMixin implements FlickerSettle, DriveReadings {
    @org.spongepowered.asm.mixin.Unique private long exile$crankUntil;

    @Override
    public boolean exile$crank() {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (self.getLevel() == null || self.getLevel().isClientSide || self.getSpeed() != 0 || self.isOverStressed()
                || self.getGeneratedSpeed() != 0 || self.hasSource()) return false;
        float impact = self.calculateStressApplied();
        if (impact <= 0 || impact > 4) return false;
        exile$crankUntil = self.getLevel().getGameTime() + 40;
        self.onSpeedChanged(0);
        return true;
    }

    @Inject(method = "getSpeed", at = @At("RETURN"), cancellable = true)
    private void exile$turnByHand(CallbackInfoReturnable<Float> cir) {
        if (exile$crankUntil == 0) return;
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (cir.getReturnValueF() != 0 || overStressed || self.hasSource() || self.getLevel() == null
                || self.getLevel().getGameTime() >= exile$crankUntil) {
            exile$crankUntil = 0;
            return;
        }
        cir.setReturnValue(16F);
    }

    @Shadow protected float capacity;
    @Shadow protected float stress;

    @Override public float exile$stress() { return stress; }
    @Override public float exile$capacity() { return capacity; }
    @Override public float exile$speed() { return ((KineticBlockEntity) (Object) this).getSpeed(); }
    @Override public boolean exile$overloaded() { return ((KineticBlockEntity) (Object) this).isOverStressed(); }

    @Shadow protected float lastStressApplied;
    @Shadow private int flickerTally;
    @Shadow protected boolean overStressed;

    @Inject(method = "calculateStressApplied", at = @At("RETURN"), cancellable = true)
    private void exile$overclock(CallbackInfoReturnable<Float> cir) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        // Drive shards, echo cores (#1116) and Overclock (#1274) as one upgrade reading (#2490 M2).
        double factor = com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades.stats(self).draw();
        if (factor == 1) return;
        lastStressApplied = (float) (cir.getReturnValueF() * factor);
        cir.setReturnValue(lastStressApplied);
    }

    @Inject(method = "updateFromNetwork", at = @At("HEAD"), cancellable = true)
    private void exile$kickStart(float maxStress, float currentStress, int networkSize, CallbackInfo ci) {
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (maxStress >= currentStress || !CreateBreaks.kicked(self.getLevel(), self.network)) return;
        ci.cancel();
        self.updateFromNetwork(currentStress, currentStress, networkSize);
    }

    /** Grinding Gears (#2421): the block is about to fall overstressed (Create's own test), and Kick Start isn't holding it. */
    @Inject(method = "updateFromNetwork", at = @At("HEAD"))
    private void exile$grindingGears(float maxStress, float currentStress, int networkSize, CallbackInfo ci) {
        if (overStressed || maxStress >= currentStress || !IRotate.StressImpact.isEnabled()) return;
        KineticBlockEntity self = (KineticBlockEntity) (Object) this;
        if (CreateBreaks.kicked(self.getLevel(), self.network)) return;
        com.cybersicilian.exile_core.skills.superskill.GrindingGears.stalled(self.getLevel(), self.getBlockPos(), self.network);
    }

    @Override
    public void exile$settleFlicker() { flickerTally = 0; }
}
