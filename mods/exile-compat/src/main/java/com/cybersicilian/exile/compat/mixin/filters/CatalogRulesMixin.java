package com.cybersicilian.exile.compat.mixin.filters;

import com.cybersicilian.exile.compat.filters.ItemRules;
import com.hollingsworth.arsnouveau.common.block.tile.RepositoryCatalogTile;
import com.simibubi.create.content.logistics.filter.FilterItem;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The catalog accepts only Ars scroll data. Store the real item and adapt it only when testing stock. */
@Pseudo
@Mixin(targets = "com.hollingsworth.arsnouveau.common.block.RepositoryCatalog", remap = false)
public abstract class CatalogRulesMixin {
    @Inject(method = "useItemOn", at = @At("HEAD"), cancellable = true)
    private void exile$swap(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                            InteractionHand hand, BlockHitResult hit, CallbackInfoReturnable<ItemInteractionResult> result) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof FilterItem)
                || !ItemRules.configured(stack) || !(level.getBlockEntity(pos) instanceof RepositoryCatalogTile tile)) return;
        if (!level.isClientSide()) {
            if (!player.mayBuild() || !level.mayInteract(player, pos)) return;
            ItemStack held = player.getItemInHand(hand);
            if (!ItemStack.isSameItemSameComponents(stack, held)) return;
            ItemStack old = tile.setNewScroll(held.split(1));
            tile.setChanged();
            if (held.isEmpty()) player.setItemInHand(hand, old);
            else if (!old.isEmpty() && !player.getInventory().add(old)) player.drop(old, false);
        }
        result.setReturnValue(ItemInteractionResult.SUCCESS);
    }
}
