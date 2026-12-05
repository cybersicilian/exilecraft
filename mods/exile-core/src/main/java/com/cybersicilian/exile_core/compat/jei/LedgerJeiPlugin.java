package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Subtypes;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.ingredients.IIngredientHelper;
import mezz.jei.api.ingredients.subtypes.ISubtypeInterpreter;
import mezz.jei.api.ingredients.subtypes.UidContext;
import mezz.jei.api.registration.IRuntimeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IJeiFeatures;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * The Ledger is the pack's recipe viewer, and JEI the library other mods tell their recipes to (#1758): its own lists,
 * screens, bookmarks and search index are never built ({@link IJeiFeatures#disableJeiGui}), and what it has been told is
 * read by {@link JeiLibrary}. A mod that asks JEI to show a recipe gets the Ledger ({@link LedgerRecipesGui}).
 */
@JeiPlugin
public final class LedgerJeiPlugin implements IModPlugin {
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "ledger");

    @Override
    public ResourceLocation getPluginUid() { return UID; }

    @Override
    public void configureJei(IJeiFeatures features) { features.disableJeiGui(); }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        Subtypes.each((item, variant) -> registration.registerSubtypeInterpreter(item, new ISubtypeInterpreter<ItemStack>() {
            @Override
            public Object getSubtypeData(ItemStack stack, UidContext context) { return variant.apply(stack); }

            @Override
            @Deprecated
            public String getLegacyStringSubtypeInfo(ItemStack stack, UidContext context) { return variant.apply(stack); }
        }));
    }

    @Override
    public void registerRuntime(IRuntimeRegistration registration) {
        registration.setRecipesGui(new LedgerRecipesGui(registration.getRecipeManager()));
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        IIngredientHelper<ItemStack> items = runtime.getIngredientManager().getIngredientHelper(VanillaTypes.ITEM_STACK);
        Subtypes.others(stack -> items.hasSubtypes(stack) ? items.getUid(stack, UidContext.Recipe).toString() : "");
        RecipeBook.library(new JeiLibrary(runtime));
    }

    @Override
    public void onRuntimeUnavailable() {
        Subtypes.others(stack -> "");
        RecipeBook.library(null);
    }
}
