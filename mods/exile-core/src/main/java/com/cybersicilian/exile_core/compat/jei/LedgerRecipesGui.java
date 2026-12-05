package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.ledger.client.LedgerRecipes;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.IRecipeManager;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Where a mod that asks JEI to show a recipe lands: the Ledger's recipe pages, over the screen it asked from. */
final class LedgerRecipesGui implements IRecipesGui {
    private final IRecipeManager recipes;

    LedgerRecipesGui(IRecipeManager recipes) { this.recipes = recipes; }

    private static Optional<JeiLibrary> library() { return RecipeBook.library() instanceof JeiLibrary l ? Optional.of(l) : Optional.empty(); }

    @Override
    public void show(List<IFocus<?>> focuses) {
        library().ifPresent(l -> focuses.stream().findFirst().ifPresent(f -> LedgerRecipes.show(l.thing(f.getTypedValue()),
                f.getRole() == RecipeIngredientRole.OUTPUT ? Look.MAKING : Look.USING)));
    }

    @Override
    public List<IFocus<?>> getFocuses() { return List.of(); }

    @Override
    public void showTypes(List<RecipeType<?>> types) {
        library().ifPresent(l -> LedgerRecipes.show(types.stream().map(recipes::getRecipeCategory).map(l::kind).toList()));
    }

    @Override
    public List<IRecipeCategory<?>> getRecipeCategories() { return List.of(); }

    @Override
    public Optional<IRecipeCategory<?>> getSelectedRecipeCategory() { return Optional.empty(); }

    @Override
    public boolean setRecipeCategory(RecipeType<?> type) {
        showTypes(List.of(type));
        return isOpen();
    }

    @Override
    public <T> void showRecipes(IRecipeCategory<T> category, List<T> shown, List<IFocus<?>> focuses) {
        library().ifPresent(l -> {
            PageKind kind = l.kind(category);
            LedgerRecipes.show(kind, shown.stream().map(r -> (Leaf) new JeiLeaf<>(l, category, r, focuses)).toList());
        });
    }

    @Override
    public int getPageIndex() { return 0; }

    @Override
    public int getPageCount() { return 1; }

    @Override
    public List<IRecipeLayoutDrawable<?>> getVisibleRecipeLayouts() { return List.of(); }

    @Override
    public <T> Optional<T> getIngredientUnderMouse(IIngredientType<T> type) {
        return library().flatMap(l -> Optional.ofNullable(LedgerRecipes.under()).flatMap(t -> JeiThing.typed(l.runtime().getIngredientManager(), t))
                .flatMap(typed -> typed.getIngredient(type)));
    }

    @Override
    public boolean isOpen() { return LedgerRecipes.open(); }

    @Override
    public Optional<Screen> getParentScreen() { return Optional.ofNullable(isOpen() ? LedgerRecipes.parent() : Minecraft.getInstance().screen); }
}
