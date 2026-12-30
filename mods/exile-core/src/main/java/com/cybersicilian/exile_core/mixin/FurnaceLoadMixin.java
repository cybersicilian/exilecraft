package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.Cooking;
import com.cybersicilian.exile_core.food.FurnaceFlavor;
import com.cybersicilian.exile_core.food.DishIngredients;
import com.cybersicilian.exile_core.food.FoodStacks;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Smelting keeps the contamination load (#2797): what the input item carried goes onto what it cooks into, pooled over
 * the output stack ({@link LandContamination#carryBatch}), so a hot potato bakes into a hot baked potato. The furnace's
 * "same as my output?" checks ignore the load, so hot and clean food of a kind still share the output slot instead of
 * stalling the furnace. The toxin load ({@link GrownWhere}) is kept and pooled the same way (#2811), and the input's
 * flavor is tallied for the dish's grade ({@link FurnaceFlavor}, #3032). Covers every
 * furnace, smoker and blast furnace built on vanilla's (the vanilla ones are retired,
 * {@link RetiredFurnaceMixin}, but other mods' subclasses work).
 */
@Mixin(AbstractFurnaceBlockEntity.class)
abstract class FurnaceLoadMixin {
    /** The input item's load and the output count as {@code burn} starts (server thread only, never reentrant). */
    @Unique
    private static double exile$inLoad;
    @Unique
    private static Toxins.Load exile$inTaint = Toxins.Load.NONE;
    @Unique
    private static int exile$outBefore;
    @Unique
    private static boolean exile$inFlavoured;
    @Unique private static net.minecraft.world.item.Item exile$ingredient;

    @WrapOperation(method = {"canBurn", "burn"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private static boolean exile$sameButLoad(ItemStack a, ItemStack b, Operation<Boolean> same) {
        return same.call(DishIngredients.withoutRecipe(GrownWhere.unloaded(a)), DishIngredients.withoutRecipe(GrownWhere.unloaded(b)));   // both loads (#2797, #2811)
    }

    @Inject(method = "burn", at = @At("HEAD"))
    private static void exile$readLoad(RegistryAccess access, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inv,
                                       int max, AbstractFurnaceBlockEntity furnace, CallbackInfoReturnable<Boolean> cir) {
        exile$inLoad = LandContamination.load(inv.get(0));
        exile$inTaint = GrownWhere.load(inv.get(0));
        exile$outBefore = inv.get(2).getCount();
        exile$ingredient = inv.get(0).getItem();
        exile$inFlavoured = Cooking.flavoured(inv.get(0));
    }

    @Inject(method = "burn", at = @At("RETURN"))
    private static void exile$carryLoad(RegistryAccess access, @Nullable RecipeHolder<?> recipe, NonNullList<ItemStack> inv,
                                        int max, AbstractFurnaceBlockEntity furnace, CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ()) return;
        ItemStack out = inv.get(2);
        int made = out.getCount() - exile$outBefore;
        LandContamination.carryBatch(out, exile$inLoad, made);
        GrownWhere.carryBatch(out, exile$inTaint, made);   // one input item's toxin load, pooled (#2811)
        var food = FoodStacks.food(out);
        if (made>0 && food!=null && food.tier().isDish())
            DishIngredients.pool(out,DishIngredients.collect(java.util.List.of(new ItemStack(exile$ingredient))));
        FurnaceFlavor.smelted(furnace, exile$inFlavoured, made, exile$outBefore == 0);   // its flavor, tallied (#3032)
    }
}
