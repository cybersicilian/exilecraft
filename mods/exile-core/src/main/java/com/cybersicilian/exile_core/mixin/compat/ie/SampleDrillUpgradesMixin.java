package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.common.blocks.metal.SampleDrillBlockEntity;
import blusunrize.immersiveengineering.common.config.IEServerConfig;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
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
 * step is left to IE so it still finishes the sample its own way. Footprint: the drill's three blocks. Act 4's grade
 * when no core stands in it. Applied only with IE; {@code require = 0}.
 */
@Mixin(value = SampleDrillBlockEntity.class, remap = false)
abstract class SampleDrillUpgradesMixin extends BlockEntity {
    private SampleDrillUpgradesMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Shadow
    public int process;

    @Unique
    private final UpgradeWatch exile$watch = new UpgradeWatch(MachineUpgrades.DEFAULT_SLOTS, 4);
    @Unique
    private int exile$before;
    @Unique
    private double exile$carry;

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void exile$before(CallbackInfo ci) {
        exile$before = process;
    }

    @Inject(method = "tickServer", at = @At("RETURN"), require = 0)
    private void exile$speed(CallbackInfo ci) {
        if (!(level instanceof ServerLevel sl) || process <= exile$before) return;
        BlockPos at = getBlockPos();
        UpgradeStats s = exile$watch.refresh(sl, () -> List.of(at, at.above(), at.above(2)));
        if (s.count() == 0 || s.workTime() >= 1) return;
        exile$carry += (process - exile$before) * (1 / s.workTime() - 1);
        int extra = (int) exile$carry;
        if (extra <= 0) return;
        exile$carry -= extra;
        int last = IEServerConfig.MACHINES.coredrill_time.get() - 1;
        if (process >= last) return;
        process = Math.min(process + extra, last);
        setChanged();
    }
}
