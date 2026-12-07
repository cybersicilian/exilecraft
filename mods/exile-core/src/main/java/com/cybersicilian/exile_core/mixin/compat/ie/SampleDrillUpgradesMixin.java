package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.blocks.metal.SampleDrillBlockEntity;
import blusunrize.immersiveengineering.common.config.IEServerConfig;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.api.MachineUpgradeHost;
import com.cybersicilian.exile_core.compat.ie.IeUpgrades;
import java.util.Collection;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Immersive Engineering's sample drill reads machine upgrades (#2407): when a tick advanced its core, speed upgrades add
 * the extra fraction of a step (1 / workTime − 1, carried over between ticks), so a sample comes up sooner; the last
 * step is left to IE so it still finishes the sample its own way. The drill is its own {@link MachineUpgradeHost} (the
 * seam, read through {@link IeUpgrades}): its three blocks, Act 4's grade when no core stands in them. Applied only with
 * IE; {@code require = 0}.
 */
@Mixin(value = SampleDrillBlockEntity.class, remap = false)
abstract class SampleDrillUpgradesMixin extends BlockEntity implements MachineUpgradeHost {
    private SampleDrillUpgradesMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Shadow
    public int process;

    @Unique
    private int exile$before;

    /** The drill's three blocks. */
    @Override
    public Collection<BlockPos> upgradeFootprint() { return List.of(getBlockPos(), getBlockPos().above(), getBlockPos().above(2)); }

    @Override
    public int upgradeAct() { return IeUpgrades.DRILL_ACT; }

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void exile$before(CallbackInfo ci) {
        exile$before = process;
    }

    @Inject(method = "tickServer", at = @At("RETURN"), require = 0)
    private void exile$speed(CallbackInfo ci) {
        if (!(level instanceof ServerLevel sl) || process <= exile$before) return;
        UpgradeStats s = IeUpgrades.read(this, sl, this);
        int extra = IeUpgrades.extraSteps(this, s, process - exile$before);
        if (extra <= 0) return;
        int last = IEServerConfig.MACHINES.coredrill_time.get() - 1;
        if (process >= last) return;
        process = Math.min(process + extra, last);
        setChanged();
    }
}
