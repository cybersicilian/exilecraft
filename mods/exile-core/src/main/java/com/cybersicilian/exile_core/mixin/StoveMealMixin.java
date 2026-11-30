package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.food.Vessels;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The soft Cooking gate on Farm & Charm's stove (#1085), as on the Farmer's Delight pot: a dish the pacing keys name
 * (Candlelight's stove dishes, fine dining) may botch for a cook below its level as it leaves the stove; the dish is
 * taken back from the output slot, its ingredients spent. The stove's {@code craft} takes the mod's own recipe class,
 * so the dish is read from the output slot (before and after) and its recipe found by result
 * ({@link Vessels#machineRecipe}). Only vanilla types are named; Pseudo, {@code require = 0}: skipped without the mod.
 */
@Pseudo
@Mixin(targets = "net.satisfy.farm_and_charm.core.block.entity.StoveBlockEntity")
abstract class StoveMealMixin extends BlockEntity {
    private static final ResourceLocation STOVE = ResourceLocation.fromNamespaceAndPath("farm_and_charm", "stove");

    private StoveMealMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "craft", at = @At("HEAD"), require = 0)
    private void exile$outputBefore(CallbackInfo ci, @Share("before") LocalRef<ItemStack> before) {
        if ((Object) this instanceof Container c) before.set(c.getItem(0).copy());
    }

    @Inject(method = "craft", at = @At("RETURN"), require = 0)
    private void exile$dishMade(CallbackInfo ci, @Share("before") LocalRef<ItemStack> before) {
        if (level == null || level.isClientSide() || before.get() == null || !((Object) this instanceof Container c)) return;
        ItemStack out = c.getItem(0);
        ItemStack was = before.get();
        int made = out.getCount() - (ItemStack.isSameItem(out, was) ? was.getCount() : 0);
        if (made <= 0) return;
        ResourceLocation recipe = Vessels.machineRecipe(level, STOVE, out);
        if (recipe != null && Vessels.botches(this, recipe)) out.shrink(made);
    }
}
