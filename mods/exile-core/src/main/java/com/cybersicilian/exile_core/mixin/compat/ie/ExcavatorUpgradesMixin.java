package com.cybersicilian.exile_core.mixin.compat.ie;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.api.multiblocks.blocks.registry.MultiblockBlockEntityMaster;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.BucketWheelLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.ExcavatorLogic;
import blusunrize.immersiveengineering.common.config.IEServerConfig;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.compat.ie.IeUpgrades;
import net.minecraft.server.level.ServerLevel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Immersive Engineering's excavator reads machine upgrades (#2407). It has no process counter: it digs a bucket each
 * time the wheel's rotation passes a bucket's window (the last 5° of every 45°), and draws its power every tick it runs.
 * So speed turns the wheel faster ({@code 1 / workTime − 1} more of IE's {@code excavator_speed} a tick, capped below
 * the 5° window so no bucket is skipped), and efficiency scales the power a tick draws (a speed upgrade's own fuel cost
 * raises it). Footprint: the excavator's 3×3×6 from the template's origin, through the {@code MachineUpgradeHost} seam at
 * Act 6 ({@link IeUpgrades}). The logic is shared by every excavator, so the reading is kept against each one's state.
 * The client turns its wheel at IE's own speed between syncs; the server's wheel, which digs, is sent every two
 * seconds while it runs faster. Applied only with IE; {@code require = 0}.
 */
@Mixin(value = ExcavatorLogic.class, remap = false)
abstract class ExcavatorUpgradesMixin {
    /** Most degrees a tick may turn the wheel, inside the 5° window a bucket digs in. */
    @Unique
    private static final float EXILE$MAX_STEP = 4.5f;

    /** The stats for this tick (the server ticks one excavator at a time). */
    @Unique
    private UpgradeStats exile$stats = UpgradeStats.NONE;

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void exile$read(IMultiblockContext<ExcavatorLogic.State> ctx, CallbackInfo ci) {
        exile$stats = ctx.getLevel().getRawLevel() instanceof ServerLevel level
                ? IeUpgrades.read(ctx.getState(), level, ctx.getLevel(), 3, 3, 6, IeUpgrades.EXCAVATOR_ACT)
                : UpgradeStats.NONE;
    }

    /** A nonempty bucket has discharged into the output or dropped its load. */
    @Inject(method = "tickServer", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lblusunrize/immersiveengineering/common/util/DroppingMultiblockOutput;insertOrDrop(Lnet/minecraft/world/item/ItemStack;Lblusunrize/immersiveengineering/api/multiblocks/blocks/env/IMultiblockLevel;)V"))
    private void exile$extracted(IMultiblockContext<ExcavatorLogic.State> ctx, CallbackInfo ci) {
        WorkEvidence.nearby(ctx.getLevel().getRawLevel(), ctx.getLevel().getAbsoluteOrigin(), "excavated");
    }

    /** The power a tick draws, under efficiency (both IE's check and its draw). */
    @ModifyArg(method = "tickServer", require = 0, index = 0, at = @At(value = "INVOKE",
            target = "Lblusunrize/immersiveengineering/api/energy/MutableEnergyStorage;extractEnergy(IZ)I"))
    private int exile$draw(int base) { return IeUpgrades.fuel(exile$stats, base); }

    /** While it digs, speed turns the wheel further. */
    @Inject(method = "tickServer", at = @At("RETURN"), require = 0)
    private void exile$turn(IMultiblockContext<ExcavatorLogic.State> ctx, CallbackInfo ci) {
        double share = IeUpgrades.extraShare(exile$stats);
        if (share <= 0 || !ctx.getState().isActive()) return;
        if (!(ctx.getLevel().getBlockEntity(ExcavatorLogic.WHEEL_CENTER) instanceof MultiblockBlockEntityMaster<?> wheelBe)
                || !(wheelBe.getHelper().getState() instanceof BucketWheelLogic.State wheel) || !wheel.active) return;
        float speed = IEServerConfig.MACHINES.excavator_speed.get().floatValue();
        float extra = Math.min((float) (speed * share), Math.max(0f, EXILE$MAX_STEP - speed));
        if (extra <= 0) return;
        wheel.rotation = (wheel.rotation + extra) % 360f;
        if (ctx.getLevel().getRawLevel().getGameTime() % 40 == 0) {
            IMultiblockContext<?> wheelCtx = wheelBe.getHelper().getContext();
            if (wheelCtx != null) wheelCtx.markDirtyAndSync();
        }
    }
}
