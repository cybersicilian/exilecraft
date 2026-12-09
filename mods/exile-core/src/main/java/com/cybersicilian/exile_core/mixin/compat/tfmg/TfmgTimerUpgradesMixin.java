package com.cybersicilian.exile_core.mixin.compat.tfmg;

import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import java.util.Collection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * TFMG's coke oven, blast furnace and distillation tower read machine upgrades (#2408): each counts {@code timer} up to
 * its recipe's {@code recipeDuration}, so when a tick advanced the timer, speed upgrades add the extra fraction of a
 * step (1 / workTime − 1, carried between ticks), stopping one short so TFMG still finishes the recipe itself.
 * Upgrades count set against the block entity that runs the recipe (the oven's controller, the furnace's output, the
 * tower's controller): its block grown by one. Core quality falls back to Act 1's grade (the coke oven is Act 1).
 * Each of the three is its own {@link MachineUpgradeHost} (the seam, #2406), kept in an {@link UpgradeWatch}.
 * Pseudo, by name: Exile Core has no TFMG dependency; {@code require = 0} so a changed TFMG only loses the upgrades.
 */
@Pseudo
@Mixin(targets = {
        "com.drmangotea.tfmg.content.machinery.metallurgy.coke_oven.CokeOvenBlockEntity",
        "com.drmangotea.tfmg.content.machinery.metallurgy.blast_furnace.BlastFurnaceOutputBlockEntity",
        "com.drmangotea.tfmg.content.machinery.oil_processing.distillation_tower.controller.DistillationControllerBlockEntity"
}, remap = false)
abstract class TfmgTimerUpgradesMixin extends BlockEntity implements MachineUpgradeHost {
    private TfmgTimerUpgradesMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Shadow(remap = false)
    int timer;
    @Shadow(remap = false)
    protected int recipeDuration;

    @Unique
    private final UpgradeWatch exile$watch = new UpgradeWatch();
    @Unique
    private int exile$before;
    @Unique
    private double exile$carry;

    /** The block that runs the recipe, grown by one. */
    @Override
    public Collection<BlockPos> upgradeFootprint() { return MachineUpgradeHost.shell(getBlockPos(), getBlockPos()); }

    /** The coke oven is an Act 1 build. */
    @Override
    public int upgradeAct() { return 1; }

    @Inject(method = "tick", at = @At("HEAD"), require = 0, remap = false)
    private void exile$before(CallbackInfo ci) {
        exile$before = timer;
    }

    @Inject(method = "tick", at = @At("RETURN"), require = 0, remap = false)
    private void exile$speed(CallbackInfo ci) {
        if (!(level instanceof ServerLevel sl) || timer <= exile$before || recipeDuration <= 0) return;
        UpgradeStats s = exile$watch.refresh(sl, this);
        if (s.count() == 0 || s.workTime() >= 1) return;
        exile$carry += (timer - exile$before) * (1 / s.workTime() - 1);
        int extra = (int) exile$carry;
        if (extra <= 0 || timer >= recipeDuration - 1) return;
        exile$carry -= extra;
        timer = Math.min(timer + extra, recipeDuration - 1);
        setChanged();
    }
}
