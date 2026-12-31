package com.cybersicilian.exile_core.mixin.compat.ars;

import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlock;
import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import com.hollingsworth.arsnouveau.common.items.summon_charms.WixieCharm;
import net.minecraft.server.level.ServerPlayer;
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
    @Inject(method = "useOn", at = @At("RETURN"))
    private void exile$owner(UseOnContext context, CallbackInfoReturnable<InteractionResult> result) {
        // A second charm can bind a workshop saved before ownership was recorded, without replacing its Wixie.
        if (context.getPlayer() instanceof ServerPlayer player
                && context.getLevel().getBlockEntity(context.getClickedPos()) instanceof WixieCauldronTile tile
                && (result.getReturnValue().consumesAction() || tile.hasWixie())
                && !tile.hasData(CompatAttachments.MACHINE_OWNER)) {
            tile.setData(CompatAttachments.MACHINE_OWNER, Characters.id(player));
            tile.setChanged();
        }
    }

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
