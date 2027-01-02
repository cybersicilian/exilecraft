package com.cybersicilian.exile_core.ui.client;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToIntFunction;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.Rect2i;

/**
 * Which screens are the player's own inventory: vanilla's, and any screen that stands in for it (Exile's inventory, a
 * worn backpack's). What belongs on the inventory (the name plate, the nearby-storage sheet, the hand grid's
 * inlay) asks here, so it follows whichever view is open. A view may keep a strip right of its panel for its own
 * controls or slots (a worn backpack's settings tabs, the vanity strip; {@link #right}), so what pins beside it starts
 * past that; may keep a column left of it (the accessories; {@link #left}); may reach above its {@code getGuiTop} (a worn
 * backpack's body band), so what pins to its top asks {@link #top}; and says how far left of an accessory slot its
 * show/hide eye stands ({@link #eyeInset}): outside the column's frame, or in a gutter inside it.
 */
public final class InventoryViews {
    private record View(Predicate<Screen> test, int rightInset, int eyeInset, int topInset, ToIntFunction<Screen> left,
                        Function<Screen, Shelf> shelf) {}

    /** The first free pixel under the cosmetics strip, after any controls alongside the lower inventory. */
    public record Shelf(int x, int y) {
        public static Shelf below(Rect2i strip, int reserved) {
            return new Shelf(strip.getX() + reserved, strip.getY() + strip.getHeight());
        }
    }

    private static final List<View> VIEWS = new CopyOnWriteArrayList<>(List.of(new View(s -> s instanceof InventoryScreen, 0, 0, 0, InventoryViews::guiLeft, s -> null)));

    private InventoryViews() {}

    /** Adds a screen that stands in for the inventory. Client side; call it during client setup. */
    public static void register(Predicate<Screen> view) { register(view, 0, 0, 0, InventoryViews::guiLeft); }

    /**
     * The same, with {@code rightInset} pixels right of the panel taken by the view's own controls, an accessory's
     * eye {@code eyeInset} pixels further left of its slot than touching, {@code topInset} pixels of the view above its
     * {@code getGuiTop}, and its own column reaching left to {@code left}, in screen pixels.
     */
    public static void register(Predicate<Screen> view, int rightInset, int eyeInset, int topInset, ToIntFunction<Screen> left) {
        register(view, rightInset, eyeInset, topInset, left, s -> null);
    }

    public static void register(Predicate<Screen> view, int rightInset, int eyeInset, int topInset,
            ToIntFunction<Screen> left, Function<Screen, Shelf> shelf) {
        VIEWS.add(new View(view, rightInset, eyeInset, topInset, left, shelf));
    }

    public static Shelf shelf(Screen screen) {
        View v = view(screen);
        return v == null ? null : v.shelf().apply(screen);
    }

    /** The screen as an inventory view, or null when it isn't one. */
    public static AbstractContainerScreen<?> of(Screen screen) {
        return view(screen) == null ? null : (AbstractContainerScreen<?>) screen;
    }

    /** Where the view and its own controls end on the right, in screen pixels. */
    public static int right(AbstractContainerScreen<?> s) {
        View v = view(s);
        return s.getGuiLeft() + s.getXSize() + (v == null ? 0 : v.rightInset());
    }

    private static int guiLeft(Screen s) { return ((AbstractContainerScreen<?>) s).getGuiLeft(); }

    /** Where the view and its own column start on the left, in screen pixels. */
    public static int left(AbstractContainerScreen<?> s) {
        View v = view(s);
        return v == null ? s.getGuiLeft() : v.left().applyAsInt(s);
    }

    /** Where the view's panel starts at the top, in screen pixels. */
    public static int top(AbstractContainerScreen<?> s) {
        View v = view(s);
        return s.getGuiTop() - (v == null ? 0 : v.topInset());
    }

    /** How much further left of its slot than touching an accessory's eye stands. */
    public static int eyeInset(AbstractContainerScreen<?> s) {
        View v = view(s);
        return v == null ? 0 : v.eyeInset();
    }

    private static View view(Screen screen) {
        if (!(screen instanceof AbstractContainerScreen<?>)) return null;
        for (View v : VIEWS) if (v.test().test(screen)) return v;
        return null;
    }
}
