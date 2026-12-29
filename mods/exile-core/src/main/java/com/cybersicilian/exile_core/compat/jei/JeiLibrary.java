package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.RecipeBook;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.recipes.Things;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import javax.annotation.Nullable;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.common.ingredients.itemStacks.TypedItemStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.core.registries.BuiltInRegistries;

/** What other mods have told JEI, as the Ledger reads it. */
final class JeiLibrary implements RecipeBook.Library, Catalogue.Provider {
    private final IJeiRuntime jei;
    private final Map<RecipeType<?>, PageKind> kinds = new HashMap<>();
    private final Map<PageKind, IRecipeCategory<?>> categories = new HashMap<>();
    private final Map<PageKind, List<Things>> makers = new HashMap<>();

    JeiLibrary(IJeiRuntime jei) {
        this.jei = jei;
        jei.getRecipeManager().createRecipeCategoryLookup().get().forEach(this::kind);
    }

    IJeiRuntime runtime() { return jei; }

    Thing thing(ITypedIngredient<?> typed) { return JeiThing.of(jei.getIngredientManager(), typed); }

    PageKind kind(IRecipeCategory<?> category) {
        PageKind kind = kinds.computeIfAbsent(category.getRecipeType(), t -> new PageKind(t.getUid(), category.getTitle(), icon(category)));
        categories.putIfAbsent(kind, category);
        return kind;
    }

    private PageKind.Icon icon(IRecipeCategory<?> category) {
        IDrawable icon = category.getIcon();
        if (icon != null) return (g, x, y) -> icon.draw(g, x + (16 - icon.getWidth()) / 2, y + (16 - icon.getHeight()) / 2);
        return (g, x, y) -> makers(kinds.get(category.getRecipeType())).stream().findFirst().ifPresent(m -> m.first().draw(g, x, y));
    }

    private List<IFocus<?>> focus(Thing t, Look look) {
        Optional<? extends ITypedIngredient<?>> typed = JeiThing.typed(jei.getIngredientManager(), t);
        if (typed.isEmpty()) return List.of();
        List<IFocus<?>> out = new ArrayList<>();
        for (RecipeIngredientRole role : look == Look.MAKING ? List.of(RecipeIngredientRole.OUTPUT)
                : List.of(RecipeIngredientRole.INPUT, RecipeIngredientRole.CATALYST)) {
            out.add(jei.getJeiHelpers().getFocusFactory().createFocus(role, typed.get()));
        }
        return out;
    }

    @Override
    public Collection<PageKind> kinds(@Nullable Thing t, Look look) {
        var lookup = jei.getRecipeManager().createRecipeCategoryLookup();
        if (t != null) {
            List<IFocus<?>> focus = focus(t, look);
            if (focus.isEmpty()) return List.of();
            lookup = lookup.limitFocus(focus);
        }
        return lookup.get().map(this::kind).toList();
    }

    @Override
    public List<Leaf> leaves(PageKind kind, @Nullable Thing t, Look look) {
        IRecipeCategory<?> category = categories.get(kind);
        return category == null ? List.of() : leaves(category, t, look);
    }

    private <R> List<Leaf> leaves(IRecipeCategory<R> category, @Nullable Thing t, Look look) {
        List<IFocus<?>> focus = t == null ? List.of() : focus(t, look);
        if (t != null && focus.isEmpty()) return List.of();
        Stream<R> recipes = jei.getRecipeManager().createRecipeLookup(category.getRecipeType()).limitFocus(focus).get();
        return recipes.map(r -> (Leaf) new JeiLeaf<>(this, category, r, focus)).toList();
    }

    @Override
    public List<Things> makers(PageKind kind) {
        return makers.computeIfAbsent(kind, k -> {
            IRecipeCategory<?> category = categories.get(k);
            if (category == null) return List.of();
            return jei.getRecipeManager().createRecipeCatalystLookup(category.getRecipeType()).get().map(c -> Things.of(thing(c))).toList();
        });
    }

    @Override
    public List<Thing> everything() {
        List<Thing> out = new ArrayList<>();
        for (IIngredientType<?> type : jei.getIngredientManager().getRegisteredIngredientTypes()) add(type, out);
        return out;
    }

    private <T> void add(IIngredientType<T> type, List<Thing> to) {
        for (ITypedIngredient<T> typed : jei.getIngredientManager().getAllTypedIngredients(type)) {
            if (jei.getJeiHelpers().getIngredientVisibility().isIngredientVisible(typed)) to.add(thing(typed));
        }
    }

    @Override
    public java.util.Iterator<Thing> everythingIterator() {
        return jei.getIngredientManager().getRegisteredIngredientTypes().stream()
                .flatMap(this::visibleThings).iterator();
    }

    @Override
    public Iterator<? extends Catalogue.Candidate> candidates() {
        var manager = jei.getIngredientManager();
        return Catalogue.grouped(manager.getRegisteredIngredientTypes(),
                type -> manager.getAllTypedIngredients(type), typed -> new Pending(this, typed));
    }

    private record Pending(JeiLibrary source, ITypedIngredient<?> typed) implements Catalogue.Candidate {
        @Override public net.minecraft.resources.ResourceLocation discoveryItem() {
            return typed instanceof TypedItemStack item
                    ? BuiltInRegistries.ITEM.getKey(item.getBaseIngredient(VanillaTypes.ITEM_STACK)) : null;
        }

        @Override public boolean discovered() {
            // The pinned JEI item wrappers read the holder without constructing a stack.
            return !Known.on() || !(typed instanceof TypedItemStack item)
                    || Known.knowsItem(BuiltInRegistries.ITEM.getKey(item.getBaseIngredient(VanillaTypes.ITEM_STACK)));
        }

        @Override public Thing visible() {
            return source.jei.getJeiHelpers().getIngredientVisibility().isIngredientVisible(typed)
                    ? source.thing(typed) : null;
        }
    }

    private <T> Stream<Thing> visibleThings(IIngredientType<T> type) {
        return jei.getIngredientManager().getAllTypedIngredients(type).stream()
                .filter(typed -> jei.getJeiHelpers().getIngredientVisibility().isIngredientVisible(typed))
                .map(this::thing);
    }

    @Override
    public Thing byKey(String key) {
        return jei.getIngredientManager().getRegisteredIngredientTypes().stream().filter(t -> key.startsWith(t.getUid() + ":"))
                .findFirst().flatMap(t -> jei.getIngredientManager().getTypedIngredientByUid(t, key.substring(t.getUid().length() + 1)))
                .map(t -> thing(t)).orElse(null);
    }

    // ---- other mods' screens -----------------------------------------------------------------------------------

    @Override
    public Thing under(Screen screen, double mx, double my) {
        return jei.getScreenHelper().getClickableIngredientUnderMouse(screen, mx, my).findFirst().map(c -> thing(c.getTypedIngredient())).orElse(null);
    }

    @Override
    public boolean crafts(AbstractContainerScreen<?> screen) {
        return jei.getRecipeManager().createRecipeCategoryLookup().get().anyMatch(c -> c.getRecipeType().equals(RecipeTypes.CRAFTING)
                && jei.getRecipeTransferManager().getRecipeTransferHandler(screen.getMenu(), c).isPresent());
    }

    @Override
    public List<RecipeBook.Target> targets(Screen screen, Thing t) {
        Optional<? extends ITypedIngredient<?>> typed = JeiThing.typed(jei.getIngredientManager(), t);
        return typed.isEmpty() ? List.of() : targets(screen, typed.get());
    }

    private <S extends Screen, T> List<RecipeBook.Target> targets(S screen, ITypedIngredient<T> typed) {
        List<RecipeBook.Target> out = new ArrayList<>();
        List<IGhostIngredientHandler<S>> handlers = jei.getScreenHelper().getGhostIngredientHandlers(screen);
        for (IGhostIngredientHandler<S> handler : handlers) {
            for (IGhostIngredientHandler.Target<T> target : handler.getTargetsTyped(screen, typed, true)) {
                Rect2i area = target.getArea();
                out.add(new RecipeBook.Target(area.getX(), area.getY(), area.getWidth(), area.getHeight(), () -> {
                    target.accept(typed.getIngredient());
                    handler.onComplete();
                }));
            }
        }
        return out;
    }
}
