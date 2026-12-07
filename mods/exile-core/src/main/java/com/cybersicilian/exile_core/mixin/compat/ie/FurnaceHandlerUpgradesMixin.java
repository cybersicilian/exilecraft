package com.cybersicilian.exile_core.mixin.compat.ie;

import blusunrize.immersiveengineering.api.crafting.IESerializableRecipe;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockContext;
import blusunrize.immersiveengineering.api.multiblocks.blocks.env.IMultiblockLevel;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.AdvBlastFurnaceLogic;
import blusunrize.immersiveengineering.common.blocks.multiblocks.logic.FurnaceHandler;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.upgrade.MachineUpgrades;
import com.cybersicilian.exile_core.multiblock.upgrade.UpgradeWatch;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Immersive Engineering's kept furnaces read machine upgrades (#2407, docs/plans/multiblock-upgrades.md): the coke oven,
 * the blast furnace and the improved blast furnace share {@link FurnaceHandler}. Each tick starts by re-reading the
 * upgrades against the furnace's blocks (every {@link UpgradeWatch#PERIOD} ticks; 3×3×3 from the template's origin,
 * 3×4×3 for the improved blast furnace); speed scales a recipe's time and efficiency stretches each fuel item's burn.
 * Their core quality falls back to Act 4's grade (IE's coke oven is an Act 4 build). Applied only with IE
 * ({@code CompatMixinPlugin}); {@code require = 0} so a changed IE only loses the upgrades.
 */
@Mixin(value = FurnaceHandler.class, remap = false)
abstract class FurnaceHandlerUpgradesMixin {
    @Unique
    private static final int ACT = 4;

    @Unique
    private final UpgradeWatch exile$watch = new UpgradeWatch(MachineUpgrades.DEFAULT_SLOTS, ACT);

    /** The stats for this tick: read at the head of {@code tickServer}, used by the two hooks below. */
    @Unique
    private UpgradeStats exile$stats = UpgradeStats.NONE;

    @Inject(method = "tickServer", at = @At("HEAD"), require = 0)
    private void exile$readUpgrades(IMultiblockContext<?> ctx, CallbackInfoReturnable<Boolean> cir) {
        IMultiblockLevel mb = ctx.getLevel();
        if (!(mb.getRawLevel() instanceof ServerLevel level)) return;
        int height = ctx.getState() instanceof AdvBlastFurnaceLogic.State ? 4 : 3;
        exile$stats = exile$watch.refresh(level, () -> exile$footprint(mb, height));
    }

    @Unique
    private static List<BlockPos> exile$footprint(IMultiblockLevel mb, int height) {
        List<BlockPos> out = new ArrayList<>(9 * height);
        for (int x = 0; x < 3; x++) for (int y = 0; y < height; y++) for (int z = 0; z < 3; z++) out.add(mb.toAbsolute(new BlockPos(x, y, z)));
        return out;
    }

    /** A recipe's time under the furnace's speed upgrades. */
    @Inject(method = "getProcessTime", at = @At("RETURN"), cancellable = true, require = 0)
    private void exile$upgradedTime(IESerializableRecipe recipe, CallbackInfoReturnable<Integer> cir) {
        if (exile$stats.count() > 0) cir.setReturnValue(exile$stats.ticks(cir.getReturnValueI()));
    }

    /** A fuel item's burn under the furnace's efficiency upgrades (less fuel per job is a longer burn). */
    @Redirect(method = "tickServer", require = 0, at = @At(value = "INVOKE",
            target = "Lblusunrize/immersiveengineering/common/blocks/multiblocks/logic/FurnaceHandler$IFurnaceEnvironment;getBurnTimeOf(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/item/ItemStack;)I"))
    private int exile$upgradedBurn(FurnaceHandler.IFurnaceEnvironment<?> env, Level level, ItemStack fuel) {
        int base = env.getBurnTimeOf(level, fuel);
        if (exile$stats.count() == 0 || base <= 0) return base;
        return Math.max(1, (int) Math.round(base / exile$stats.fuel()));
    }
}
