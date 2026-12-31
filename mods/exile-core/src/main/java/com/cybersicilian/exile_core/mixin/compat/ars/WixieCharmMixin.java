package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.hollingsworth.arsnouveau.common.items.summon_charms.WixieCharm;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The pack's iron pot replaces vanilla's. Ars handles charm consumption and the summoning animation. */
@Mixin(value = WixieCharm.class, remap = false)
abstract class WixieCharmMixin {
    @Inject(method = "useOnBlock", at = @At("HEAD"), cancellable = true)
    private void exile$bindIronPot(UseOnContext context, Level level, BlockPos pos,
                                   CallbackInfoReturnable<InteractionResult> result) {
        if (!(level.getBlockState(pos).getBlock() instanceof AlchemistCauldronBlock pot)
                || pot.vessel() != AlchemistCauldronBlock.IRON) return;
        if (!(level.getBlockEntity(pos) instanceof AlchemistCauldronBlockEntity contents)
                || contents.hasLiquid() || contents.bottling() || !contents.chalk().isEmpty()) {
            result.setReturnValue(InteractionResult.FAIL);
            return;
        }
        result.setReturnValue(level.setBlockAndUpdate(pos, BlockRegistry.WIXIE_CAULDRON.defaultBlockState())
                ? InteractionResult.SUCCESS : InteractionResult.FAIL);
    }
}
