package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.food.Vessels;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The soft Cooking gate in Kaleidoscope's stockpot (#1085): when the lid goes on and the pot settles its recipe, a
 * recipe the stockpot's pacing keys name may botch for a cook below its level ({@link Vessels#botches}). The botch is
 * the pot's own failed dish: it simmers into suspicious stew, as when nothing matches. The cook is the stockpot's last
 * user ({@code exile_core:kitchen/vessels}). Only vanilla types are named; Pseudo, {@code require = 0}: skipped
 * without the mod. The settled result carries what its inputs carried, the toxin and contamination loads shared over its
 * servings, each bowl taken out a copy of it (#2811).
 */
@Pseudo
@Mixin(targets = "com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.StockpotBlockEntity")
abstract class StockpotBotchMixin extends BlockEntity {
    @Shadow private ResourceLocation recipeId;
    @Shadow private NonNullList<ItemStack> inputs;
    @Shadow private ItemStack result;

    private StockpotBotchMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "setRecipe", at = @At("RETURN"), require = 0)
    private void exile$botch(Level level, CallbackInfo ci) {
        if (level.isClientSide()) return;
        if (recipeId != null && Vessels.botches(this, recipeId)) applySuspiciousRecipe();
        // the servings carry what went in, botched or not: both loads shared over them (#2811)
        GrownWhere.carryBatch(result, GrownWhere.total(inputs), result.getCount());
        LandContamination.carryBatch(result, LandContamination.total(inputs), result.getCount());
    }

    @Shadow
    private void applySuspiciousRecipe() { throw new AssertionError(); }
}
