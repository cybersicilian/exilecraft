package com.cybersicilian.exile_core.recipes;

import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

/**
 * One recipe as the Ledger pastes it in, whoever wrote it: the pack's own pages ({@link com.cybersicilian.exile_core.recipes.page.Page})
 * and other mods' ({@code compat/jei}). Places and the mouse are measured from its top left corner.
 */
public interface Leaf {
    PageKind kind();

    /** The recipe's id, or null when its mod gives it none: then it cannot be kept on the Plan. */
    @Nullable
    ResourceLocation id();

    List<Things> inputs();

    List<Things> outputs();

    /** What it needs and does not use up. */
    List<Things> catalysts();

    int width();

    int height();

    void draw(GuiGraphics g, Font font, int mx, int my);

    /** The place under the mouse, or null. */
    @Nullable
    Spot at(double mx, double my);

    /** Draws the tooltip under the mouse, at the screen's own size; {@code mx, my} are on the leaf and {@code x, y} on the screen. */
    void tip(GuiGraphics g, Font font, int mx, int my, int x, int y);

    default void tick() {}

    /** The leaf's own buttons and scrolls; true when it took the click. */
    default boolean clicked(double mx, double my, int button) { return false; }

    default boolean scrolled(double mx, double my, double dy) { return false; }

    /** Whether the Plan can count with it: it uses things up and makes others. */
    default boolean plans() { return id() != null && !inputs().isEmpty() && !outputs().isEmpty(); }

    /** Laying its things out on an open screen, or null when that screen does not make it. */
    @Nullable
    default Fill fill(AbstractContainerScreen<?> screen) { return null; }

    /** A thing on the leaf and the box it is drawn in. */
    record Spot(Things things, Thing thing, int x, int y, int w, int h) {}

    /** Whether the things are there to lay out, what is missing when they are not, and doing it. */
    interface Fill {
        boolean ready();

        /** Why not, or a word of warning when it is ready all the same. */
        List<Component> why();

        /** Marks what is missing on the leaf, drawn over it. */
        default void mark(GuiGraphics g, int mx, int my) {}

        /** Lays them out; {@code most}: as many as there are. */
        void go(boolean most);
    }
}
