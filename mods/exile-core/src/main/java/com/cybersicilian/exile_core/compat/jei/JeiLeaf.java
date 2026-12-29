package com.cybersicilian.exile_core.compat.jei;

import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.Known;
import com.cybersicilian.exile_core.recipes.Leaf;
import com.cybersicilian.exile_core.recipes.PageKind;
import com.cybersicilian.exile_core.recipes.Things;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.drawable.IScalableDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.gui.inputs.RecipeSlotUnderMouse;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.runtime.IJeiKeyMapping;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

/** One of another mod's recipes, laid out by its own JEI category and drawn on the Ledger's paper. */
final class JeiLeaf<R> implements Leaf {
    /** The page is the recipe's background. */
    private static final IScalableDrawable BARE = (g, x, y, w, h) -> { };

    private final JeiLibrary library;
    private final IRecipeCategory<R> category;
    private final R recipe;
    private final List<IFocus<?>> focus;
    private IRecipeLayoutDrawable<R> layout;
    private boolean failed;
    private List<Things> inputs, outputs, catalysts;
    private int ticked = -1, generation = Catalogue.generation();
    private final boolean enchantments;

    JeiLeaf(JeiLibrary library, IRecipeCategory<R> category, R recipe, List<IFocus<?>> focus) {
        this.library = library;
        this.category = category;
        this.enchantments = EnchantmentExamples.KIND.equals(category.getRecipeType().getUid());
        this.recipe = recipe;
        this.focus = focus;
    }

    private void refresh() {
        if (generation == Catalogue.generation()) return;
        generation = Catalogue.generation();
        layout = null;
        failed = false;
        inputs = outputs = catalysts = null;
        ticked = -1;
    }

    private IRecipeLayoutDrawable<R> build() {
        return library.runtime().getRecipeManager().createRecipeLayoutDrawable(category, recipe,
                library.runtime().getJeiHelpers().getFocusFactory().createFocusGroup(focus), BARE, 0).orElse(null);
    }

    private IRecipeLayoutDrawable<R> layout() {
        refresh();
        if (layout == null && !failed) {
            layout = enchantments ? EnchantmentExamples.layout(this::build) : build();
            failed = layout == null;
        }
        return layout;
    }

    /** Reads what the recipe takes and gives, once; the layout itself is let go until the leaf is drawn. */
    private void read() {
        refresh();
        if (inputs != null) return;
        boolean held = layout != null;
        inputs = new ArrayList<>();
        outputs = new ArrayList<>();
        catalysts = new ArrayList<>();
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null) return;
        for (IRecipeSlotView slot : l.getRecipeSlotsView().getSlotViews()) {
            // UEI advertises applicability as INPUT for lookup. These are examples, never a bill of materials.
            if (enchantments && slot.getSlotName().filter("applicable_slots"::equals).isPresent()) continue;
            Things t = things(slot);
            if (t.isEmpty()) continue;
            if (slot.getRole() == RecipeIngredientRole.INPUT) inputs.add(t);
            else if (slot.getRole() == RecipeIngredientRole.OUTPUT) outputs.add(t);
            else if (slot.getRole() == RecipeIngredientRole.CATALYST) catalysts.add(t);
        }
        if (!held) layout = null;
    }

    private Things things(IRecipeSlotView slot) {
        var options = slot.getAllIngredients().map(library::thing).toList();
        return options.isEmpty() ? Things.EMPTY : new Things(options, options.get(0).amount());
    }

    @Override
    public PageKind kind() { return library.kind(category); }

    @Override
    public ResourceLocation id() { return category.getRegistryName(recipe); }

    @Override
    public boolean plans() { return !enchantments && Leaf.super.plans(); }

    @Override
    public List<Things> inputs() {
        read();
        return inputs;
    }

    @Override
    public List<Things> outputs() {
        read();
        return outputs;
    }

    @Override
    public List<Things> catalysts() {
        read();
        return catalysts;
    }

    @Override
    public int width() { return category.getWidth(); }

    @Override
    public int height() { return category.getHeight(); }

    @Override
    public void draw(GuiGraphics g, Font font, int mx, int my) {
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null) return;
        int now = Minecraft.getInstance().gui.getGuiTicks();
        if (now != ticked) {
            l.tick();
            if (Known.on() && !Known.previewing()) project(l);
        }
        ticked = now;
        l.setPosition(0, 0);
        l.drawRecipe(g, mx, my);
    }

    /** JEI refreshes overrides when the cycle advances. Leave the recipe and its transfer data intact. */
    private void project(IRecipeLayoutDrawable<R> view) {
        for (IRecipeSlotView slot : view.getRecipeSlotsView().getSlotViews()) {
            if (!(slot instanceof IRecipeSlotDrawable drawable)) continue;
            var shown = slot.getDisplayedIngredients().toList();
            var met = shown.stream().filter(t -> Known.visible(library.thing(t))).toList();
            if (met.size() == shown.size()) continue;
            drawable.clearDisplayOverrides();
            var override = drawable.createDisplayOverrides();
            if (!met.isEmpty()) override.addTypedIngredients(met);
        }
    }

    @Override
    public Spot at(double mx, double my) {
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null) return null;
        l.setPosition(0, 0);
        RecipeSlotUnderMouse under = l.getSlotUnderMouse(mx, my).orElse(null);
        if (under == null) return null;
        IRecipeSlotDrawable slot = under.slot();
        ITypedIngredient<?> shown = slot.getDisplayedIngredient().orElse(null);
        if (shown == null) return null;
        Rect2i at = slot.getAreaIncludingBackground();
        var thing = library.thing(shown);
        if (!Known.previewing() && !Known.visible(thing)) return null;
        return new Spot(things(slot).displayed(), thing, at.getX() + under.offset().x(), at.getY() + under.offset().y(), at.getWidth(), at.getHeight());
    }

    @Override
    public void tip(GuiGraphics g, Font font, int mx, int my, int x, int y) {
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null) return;
        l.setPosition(x - mx, y - my);
        l.drawOverlays(g, x, y);
        l.setPosition(0, 0);
    }

    @Override
    public boolean clicked(double mx, double my, int button) {
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null) return false;
        l.setPosition(0, 0);
        l.getInputHandler().handleInput(mx, my, new Press(button, true));
        return l.getInputHandler().handleInput(mx, my, new Press(button, false));
    }

    @Override
    public boolean scrolled(double mx, double my, double dy) {
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null) return false;
        l.setPosition(0, 0);
        return l.getInputHandler().handleMouseScrolled(mx, my, 0, dy);
    }

    /** A mouse button, as JEI hears of one: first pressed (a try), then let go. */
    private record Press(int button, boolean isSimulate) implements IJeiUserInput {
        @Override
        public InputConstants.Key getKey() { return InputConstants.Type.MOUSE.getOrCreate(button); }

        @Override
        public int getModifiers() {
            return (Screen.hasShiftDown() ? 1 : 0) | (Screen.hasControlDown() ? 2 : 0) | (Screen.hasAltDown() ? 4 : 0);
        }

        @Override
        public boolean is(KeyMapping key) { return key.isActiveAndMatches(getKey()); }

        @Override
        public boolean is(IJeiKeyMapping key) { return key.isActiveAndMatches(getKey()); }
    }

    // ---- laying it out on an open screen -----------------------------------------------------------------------

    @Override
    public Fill fill(AbstractContainerScreen<?> screen) {
        IRecipeLayoutDrawable<R> l = layout();
        if (l == null || library.runtime().getRecipeTransferManager().getRecipeTransferHandler(screen.getMenu(), category).isEmpty()) return null;
        Optional<IRecipeTransferError> error = transfer(screen, l, false, false);
        if (error.isPresent() && error.get().getType() == IRecipeTransferError.Type.INTERNAL) return null;
        return new Laying(screen, l, error.orElse(null));
    }

    private <R2> Optional<IRecipeTransferError> transfer(AbstractContainerScreen<?> screen, IRecipeLayoutDrawable<R2> l, boolean most, boolean go) {
        return library.runtime().getRecipeTransferManager().transferRecipe(screen, l, Minecraft.getInstance().player, most, go);
    }

    private final class Laying implements Fill {
        private final AbstractContainerScreen<?> screen;
        private final IRecipeLayoutDrawable<R> l;
        private final IRecipeTransferError error;

        Laying(AbstractContainerScreen<?> screen, IRecipeLayoutDrawable<R> l, IRecipeTransferError error) {
            this.screen = screen;
            this.l = l;
            this.error = error;
        }

        @Override
        public boolean ready() { return error == null || error.getType().allowsTransfer; }

        @Override
        public List<Component> why() {
            if (error == null) return List.of();
            Lines lines = new Lines();
            error.getTooltip(lines);
            return lines.toLegacyToComponents();
        }

        @Override
        public void mark(GuiGraphics g, int mx, int my) {
            if (error != null) error.showError(g, mx, my, l.getRecipeSlotsView(), 0, 0);
        }

        @Override
        public void go(boolean most) { transfer(screen, l, most, true); }
    }

    /** A tooltip's words. */
    private static final class Lines implements ITooltipBuilder {
        private final List<Either<FormattedText, TooltipComponent>> lines = new ArrayList<>();

        @Override
        public void add(FormattedText text) { lines.add(Either.left(text)); }

        @Override
        public void addAll(Collection<? extends FormattedText> text) { text.forEach(this::add); }

        @Override
        public void add(TooltipComponent component) { lines.add(Either.right(component)); }

        @Override
        public void addKeyUsageComponent(String key, IJeiKeyMapping mapping) {}

        @Override
        public void setIngredient(ITypedIngredient<?> typed) {}

        @Override
        public void clearIngredient() {}

        @Override
        public List<Either<FormattedText, TooltipComponent>> getLines() { return lines; }

        @Override
        @Deprecated
        public List<Component> toLegacyToComponents() {
            return lines.stream().flatMap(e -> e.left().stream()).map(t -> t instanceof Component c ? c : Component.literal(t.getString())).toList();
        }

        @Override
        @Deprecated
        public void removeAll(List<Component> gone) { lines.removeIf(e -> e.left().filter(gone::contains).isPresent()); }
    }
}
