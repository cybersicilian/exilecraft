package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import net.minecraft.core.BlockPos;
import java.util.List;
import net.minecraft.core.NonNullList;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Kaleidoscope's stockpot carries toxin and contamination loads shared over its
 * servings, each bowl taken out a copy of it (#2811). A syrup's candied skewers are made fresh at each dip
 * ({@code getSyrupResult}): each carries one serving's share of the syrup's inputs (a serving an input, at most nine,
 * as the pot counts its dips) and the skewer's own loads (#2811).
 */
@Pseudo
@Mixin(targets = "com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.StockpotBlockEntity")
abstract class StockpotMealMixin extends BlockEntity {
    @Shadow private NonNullList<ItemStack> inputs;
    @Shadow private ItemStack result;
    private StockpotMealMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "setRecipe", at = @At("RETURN"), require = 0)
    private void exile$carryLoads(Level level, CallbackInfo ci) {
        if (level.isClientSide()) return;
        if (result.isEmpty()) return;
        GrownWhere.carryBatch(result, GrownWhere.total(inputs), result.getCount());
        LandContamination.carryBatch(result, LandContamination.total(inputs), result.getCount());
    }

    @Inject(method = "getSyrupResult", at = @At("RETURN"), require = 0)
    private void exile$syrupCarries(Level level, ItemStack carrier, CallbackInfoReturnable<ItemStack> cir) {
        ItemStack skewer = cir.getReturnValue();
        if (level.isClientSide() || skewer.isEmpty()) return;
        int dips = (int) Math.max(1, Math.min(9, inputs.stream().filter(s -> !s.isEmpty()).count()));
        ItemStack fruit = carrier.copyWithCount(1);
        Toxins.Load each = Toxins.Load.dish(List.of(GrownWhere.total(inputs)), dips).plus(GrownWhere.load(fruit));
        GrownWhere.carry(skewer, each, skewer.getCount());
        LandContamination.carryBatch(skewer, LandContamination.total(inputs) / dips + LandContamination.load(fruit), skewer.getCount());
    }

}
