package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.food.Vessels;
import net.minecraft.core.BlockPos;
import java.util.List;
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
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The soft Cooking gate in Kaleidoscope's stockpot (#1085): when the lid goes on and the pot settles its recipe, a
 * recipe the stockpot's pacing keys name may botch for a cook below its level ({@link Vessels#botches}). The botch is
 * the pot's own failed dish: it simmers into suspicious stew, as when nothing matches. The cook is the stockpot's last
 * user ({@code exile_core:kitchen/vessels}). Only vanilla types are named; Pseudo, {@code require = 0}: skipped
 * without the mod. The settled result carries what its inputs carried, the toxin and contamination loads shared over its
 * servings, each bowl taken out a copy of it (#2811). A syrup's candied skewers are made fresh at each dip
 * ({@code getSyrupResult}): each carries one serving's share of the syrup's inputs (a serving an input, at most nine,
 * as the pot counts its dips) and the skewer's own loads (#2811).
 */
@Pseudo
@Mixin(targets = "com.github.ysbbbbbb.kaleidoscopecookery.blockentity.kitchen.StockpotBlockEntity")
abstract class StockpotBotchMixin extends BlockEntity {
    @Shadow private ResourceLocation recipeId;
    @Shadow private NonNullList<ItemStack> inputs;
    @Shadow private ItemStack result;
    @Shadow public abstract boolean hasLid();
    @org.spongepowered.asm.mixin.Unique private boolean exile$retry;

    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void exile$liftLid(Level world, CallbackInfo ci) {
        if (!exile$retry) return;
        if (hasLid()) ci.cancel();
        else exile$retry = false;
    }

    // The caller advances to cooking after setRecipe, then clears all inputs at the end of its timer.
    @Inject(method = "tick", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lcom/github/ysbbbbbb/kaleidoscopecookery/blockentity/kitchen/StockpotBlockEntity;setRecipe(Lnet/minecraft/world/level/Level;)V"),
            cancellable = true)
    private void exile$save(Level world, CallbackInfo ci) {
        if (exile$retry) ci.cancel();
    }

    private StockpotBotchMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Inject(method = "setRecipe", at = @At("RETURN"), require = 0)
    private void exile$botch(Level level, CallbackInfo ci) {
        if (level.isClientSide()) return;
        if (recipeId != null) {
            var outcome = Vessels.outcome(this,recipeId);
            if (outcome == Vessels.Outcome.SAVED) {
                exile$retry = true;
                recipeId = null;
                result = ItemStack.EMPTY;
                setChanged();
                return;
            }
            if (outcome == Vessels.Outcome.LOST) applySuspiciousRecipe();
        }
        // the servings carry what went in, botched or not: both loads shared over them (#2811)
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

    @Shadow
    private void applySuspiciousRecipe() { throw new AssertionError(); }
}
