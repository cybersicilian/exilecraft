package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.kitchen.SurfaceWork;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * A dish cooked on top of Farmer's Delight's stove is cooked like one from any station (#3327; {@link StoveMealMixin}
 * is Farm &amp; Charm's stove, another block). The stove's cooking lives in its base class: {@code cookAndOutputItems()}
 * walks the six slots and drops each finished dish through {@code ItemUtils.spawnItemEntity}, naming no player. The
 * walk is a hot pass ({@link SurfaceWork#beginHot}); each slot's stack read during it is the raw item of the dish
 * dropped next, so {@link FarmersItemDropMixin} stamps that dish with the raw item's loads and pays the last player to
 * use the stove (block tag {@code exile_core:kitchen/vessels}). Pseudo and {@code require = 0}: skipped without
 * Farmer's Delight; a renamed method only loses the stamp and the XP.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.AbstractStoveBlockEntity")
abstract class FarmersStoveDishMixin extends BlockEntity {
    private FarmersStoveDishMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "cookAndOutputItems", at = @At("HEAD"), require = 0)
    private void exile$cookBegins(CallbackInfo ci) { SurfaceWork.beginHot(this); }

    @WrapOperation(method = "cookAndOutputItems", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/neoforged/neoforge/items/ItemStackHandler;getStackInSlot(I)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$rawOnTheStove(ItemStackHandler items, int slot, Operation<ItemStack> get) {
        ItemStack raw = get.call(items, slot);
        SurfaceWork.cooking(raw);
        return raw;
    }

    @Inject(method = "cookAndOutputItems", at = @At("RETURN"), require = 0)
    private void exile$cookEnds(CallbackInfo ci) { SurfaceWork.endHot(); }
}
