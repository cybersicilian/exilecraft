package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.food.Vessels;
import com.cybersicilian.exile_core.food.DishIngredients;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemStackHandler;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * A cooking pot meal trains Cooking (#497), as the keg's batches do ({@link KegFermentingMixin}). Farmer's Delight's
 * {@code processCooking} returns true when a meal finishes. Read its recipe argument directly. Farmer's Delight
 * records counts by recipe ID but its {@code getRecipeUsed()} returns null. Credit the last player who
 * used the pot. Preserve ingredients, toxin and contamination shares for the finished servings.
 */
@Pseudo
@Mixin(targets = "vectorwing.farmersdelight.common.block.entity.CookingPotBlockEntity")
abstract class CookingPotMealMixin extends BlockEntity {
    private CookingPotMealMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** The toxin load of one batch's ingredients (one item from each ingredient slot), read before the pot uses them. */
    @Unique
    private Toxins.Load exile$taint = Toxins.Load.NONE;

    /** The contamination load of the same batch, and the meal slot's count before it (#2797). */
    @Unique
    private double exile$load;
    @Unique
    private int exile$mealBefore;
    @Unique private net.minecraft.nbt.ListTag exile$ingredients;

    /**
     * Hot and clean, tainted and clean meals of a kind still share the meal slot (both loads pool, #2797, #2811) instead
     * of stalling the pot.
     */
    @WrapOperation(method = {"canCook", "processCooking"}, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean exile$sameButLoad(ItemStack a, ItemStack b, Operation<Boolean> same) {
        return same.call(DishIngredients.withoutRecipe(GrownWhere.unloaded(a)),
                DishIngredients.withoutRecipe(GrownWhere.unloaded(b)));
    }

    /** The meal moving on into the output slot merges with what lies there whatever their loads; both are levelled first (#2811). */
    @WrapOperation(method = {"moveMealToOutput", "useStoredContainersOnMeal"}, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean exile$mergesButLoad(ItemStack a, ItemStack b, Operation<Boolean> same) {
        boolean merges = same.call(GrownWhere.unloaded(a), GrownWhere.unloaded(b));
        if (merges && level != null && !level.isClientSide()) GrownWhere.level(a, b);
        return merges;
    }

    // cookTime has reset, but the new meal, its container and the ingredients have not moved.
    @Inject(method = "processCooking", at = @At(value = "INVOKE",
            target = "Lvectorwing/farmersdelight/common/crafting/CookingPotRecipe;getOutputContainer()Lnet/minecraft/world/item/ItemStack;"))
    private void exile$readTaint(CallbackInfoReturnable<Boolean> cir) {
        if (level == null || level.isClientSide()) return;
        List<ItemStack> one = new ArrayList<>();
        IItemHandler inv = getInventory();
        for (int i = 0; i < INGREDIENT_SLOTS && i < inv.getSlots(); i++) {
            ItemStack s = inv.getStackInSlot(i);
            if (!s.isEmpty()) one.add(s.copyWithCount(1));
        }
        exile$ingredients = DishIngredients.collect(one);
        exile$taint = GrownWhere.total(one);
        exile$load = LandContamination.total(one);   // and its contamination load (#2797)
        exile$mealBefore = getMeal().getCount();
    }

    @Inject(method = "processCooking", at = @At("RETURN"), require = 0)
    private void exile$mealCooked(CallbackInfoReturnable<Boolean> cir, @Local(argsOnly = true) RecipeHolder<?> recipe) {
        if (!cir.getReturnValueZ() || level == null || level.isClientSide()) return;
        ItemStack meal = recipe.value().getResultItem(level.registryAccess());
        int made = getMeal().getCount() - exile$mealBefore;
        if (made > 0 && exile$ingredients != null) DishIngredients.pool(getMeal(),exile$ingredients);
        GrownWhere.carryBatch(getMeal(), exile$taint, made);   // tainted ingredients taint the meal, pooled (#2456, #2811)
        LandContamination.carryBatch(getMeal(), exile$load, made);   // hot ones load it (#2797)
        Vessels.batchDone(this, meal);
        com.cybersicilian.exile_core.food.CookingPerks.bigPot(this, getMeal(), made);   // Big Pot (#2421)
    }

    /** Farmer's Delight's pot: six ingredient slots first, then the meal display, container and output. */
    @Unique
    private static final int INGREDIENT_SLOTS = 6;

    @Shadow
    public abstract ItemStack getMeal();

    @Shadow
    public abstract ItemStackHandler getInventory();
}
