package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.recipes.Query;
import com.cybersicilian.exile_core.purse.client.PurseClient;
import com.cybersicilian.exile_core.recipes.Catalogue;
import com.cybersicilian.exile_core.recipes.Catalogue.Entry;
import com.cybersicilian.exile_core.recipes.Jotter;
import com.cybersicilian.exile_core.recipes.RecipeBook.Look;
import com.cybersicilian.exile_core.recipes.Thing;
import com.cybersicilian.exile_core.storage.nearby.client.NearbyPanel;
import com.cybersicilian.exile_core.ui.client.BuffTray;
import com.cybersicilian.exile_core.ui.client.InventoryViews;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.util.List;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** The Ledger's item index beside the player's inventory. Only an explicit lookup opens the book and releases JEI. */
final class InventoryCatalogue {
    private static InventoryCatalogue open;
    private static final CatalogueCursor cursor = new CatalogueCursor();
    private static boolean marked, collapsed;
    private static String words = "";
    private static Catalogue.Sift scan;
    private static Predicate<Entry> filters;
    private static List<Thing> bookmarks;
    private static List<Entry> markedRows;

    private final AbstractContainerScreen<?> screen;
    private final EditBox field;
    private CatalogueLayout layout;
    private List<Entry> results = List.of();
    private int first, generation = -1, pressed = -1;
    private boolean complete;

    static void init() {
        var bus = NeoForge.EVENT_BUS;
        bus.addListener((ScreenEvent.Init.Post e) -> {
            var s = InventoryViews.of(e.getScreen());
            if (s == null) return;
            boolean focused = on(s) && open.field.isFocused();
            open = new InventoryCatalogue(s);
            e.addListener(open.field);
            if (focused && open.field.visible) s.setFocused(open.field);
        });
        bus.addListener((ScreenEvent.Closing e) -> {
            if (on(e.getScreen())) {
                cursor.deselect();
                open = null;
            }
        });
        bus.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            open = null;
            scan = null;
            filters = null;
            bookmarks = null;
            markedRows = null;
            marked = collapsed = false;
            cursor.reset();
        });
        bus.addListener((ContainerScreenEvent.Render.Background e) -> {
            if (on(e.getContainerScreen())) open.draw(e);
        });
        bus.addListener((ScreenEvent.Render.Post e) -> {
            if (on(e.getScreen()) && open.layout != null && open.emptyHand()) {
                CatalogueInk.tooltip(e.getGuiGraphics(), open.layout, e.getMouseX(), e.getMouseY(),
                        open.at(e.getMouseX(), e.getMouseY()), marked);
            }
        });
        bus.addListener(EventPriority.HIGH, (ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (on(e.getScreen()) && open.click(e.getMouseX(), e.getMouseY(), e.getButton())) e.setCanceled(true);
        });
        // Outside the menu a release alone can drop the carried stack. Pair only our own presses.
        bus.addListener((ScreenEvent.MouseButtonReleased.Pre e) -> {
            if (on(e.getScreen()) && open.pressed == e.getButton()) {
                open.pressed = -1;
                e.setCanceled(true);
            }
        });
        bus.addListener((ScreenEvent.MouseScrolled.Pre e) -> {
            if (!on(e.getScreen()) || !open.field.visible
                    || open.layout.hit(e.getMouseX(), e.getMouseY()) == CatalogueLayout.Part.OUTSIDE) return;
            cursor.scroll(open.layout, open.results.size(), -(int) Math.signum(e.getScrollDeltaY()) * 2);
            e.setCanceled(true);
        });
        bus.addListener(EventPriority.HIGH, (ScreenEvent.KeyPressed.Pre e) -> {
            if (on(e.getScreen()) && open.key(e)) e.setCanceled(true);
        });
    }

    private InventoryCatalogue(AbstractContainerScreen<?> screen) {
        this.screen = screen;
        field = new EditBox(Minecraft.getInstance().font, 0, 0, 60, 10, CataloguePage.tr("search"));
        field.setBordered(false);
        field.setTextColor(0xFF000000 | Dusk.TEXT);
        field.setHint(CataloguePage.tr("sidebar.search").withColor(Dusk.MUTED));
        field.setMaxLength(CataloguePage.MAX_QUERY);
        field.setValue(LedgerRecipes.search());
        field.setResponder(value -> {
            CataloguePage.search().edit(value);
            if (!value.equals(words)) invalidate();
        });
        place();
    }

    private static boolean on(Screen s) { return open != null && open.screen == s; }

    static boolean folded(Screen screen) { return on(screen) && collapsed; }

    private boolean emptyHand() { return screen.getMenu().getCarried().isEmpty(); }

    private void place() {
        int left = PurseClient.edge(screen), right = NearbyPanel.right(screen);
        var buffs = BuffTray.area(screen);
        if (buffs != null) {
            if (buffs.getX() + buffs.getWidth() <= left) left = buffs.getX();
            if (buffs.getX() >= right) right = buffs.getX() + buffs.getWidth();
        }
        layout = CatalogueLayout.fit(screen.width, screen.height, left, right,
                InventoryViews.top(screen), screen.getGuiTop() + screen.getYSize());
        if (collapsed && layout != null) layout = layout.fold();
        field.visible = layout != null && layout.capacity() > 0;
        if (field.visible) {
            field.setX(layout.x() + 8);
            field.setY(layout.y() + 21);
            field.setWidth(layout.width() - 26);
        } else if (field.isFocused()) screen.setFocused(null);
    }

    private void invalidate() {
        words = LedgerRecipes.search();
        scan = null;
        results = List.of();
        cursor.reset();
    }

    private void draw(ContainerScreenEvent.Render.Background e) {
        place();
        if (layout == null) return;
        if (layout.tab()) {
            CatalogueInk.tab(e.getGuiGraphics(), layout, e.getMouseX(), e.getMouseY());
            return;
        }
        if (layout.collapsed()) {
            CatalogueInk.header(e.getGuiGraphics(), layout, marked, e.getMouseX(), e.getMouseY());
            return;
        }
        if (!field.getValue().equals(LedgerRecipes.search())) field.setValue(LedgerRecipes.search());
        Predicate<Entry> selected = CataloguePage.filters();
        if (!words.equals(field.getValue()) || selected != filters) {
            filters = selected;
            invalidate();
        }
        var frame = new CatalogueFrame(Util::getNanos);
        List<Entry> source = marked ? marks() : frame.step(900_000, Catalogue::all);
        if (scan == null || !scan.over(source)) scan = new Catalogue.Sift(source, Query.of(words), filters);
        results = frame.step(900_000, scan::found);
        generation = Catalogue.generation();
        complete = results == source ? marked || Catalogue.ready() : scan.done();
        first = cursor.start(layout, results.size(), complete);
        CatalogueInk.draw(e.getGuiGraphics(), layout, results, first, cursor, marked, complete,
                field, e.getMouseX(), e.getMouseY());
    }

    private static List<Entry> marks() {
        var current = Jotter.marks();
        if (current != bookmarks) {
            bookmarks = current;
            markedRows = current.stream().map(Catalogue::words).toList();
        }
        return markedRows;
    }

    @Nullable
    static Thing under(Screen screen, double x, double y) { return on(screen) ? open.at(x, y) : null; }

    @Nullable
    private Thing at(double x, double y) {
        if (layout == null || layout.capacity() == 0 || generation != Catalogue.generation()) return null;
        int cell = layout.cell(x, y);
        return cell < 0 || first + cell >= results.size() ? null : results.get(first + cell).thing;
    }

    private boolean click(double x, double y, int button) {
        pressed = -1;
        if (layout == null) return false;
        var part = layout.hit(x, y);
        if (part != CatalogueLayout.Part.SEARCH && part != CatalogueLayout.Part.FILTER && field.isFocused()) screen.setFocused(null);
        if (part != CatalogueLayout.Part.OUTSIDE && screen.getFocused() instanceof EditBox other && other != field) {
            screen.setFocused(null);
        }
        cursor.deselect();
        if (part == CatalogueLayout.Part.OUTSIDE) return false;
        pressed = button;
        if (!emptyHand()) return true;
        switch (part) {
            case FOLD -> {
                collapsed = !collapsed;
                place();
                Minecraft.getInstance().getNarrator().sayNow(CataloguePage.tr(collapsed ? "sidebar.closed" : "sidebar.restored"));
            }
            case BOOK -> LedgerRecipes.catalogue();
            case MARKS -> {
                marked = !marked;
                invalidate();
            }
            case FILTER -> {
                Minecraft.getInstance().getNarrator().sayNow(InventoryFilters.RECIPES.toggle(layout.filter(x, y)));
                invalidate();
            }
            case CLEAR, SEARCH -> {
                screen.setFocused(field);
                if (part == CatalogueLayout.Part.CLEAR || button == 1) {
                    CataloguePage.search().find("");
                    field.setValue("");
                    invalidate();
                } else field.mouseClicked(x, y, button);
            }
            case PREVIOUS, NEXT -> cursor.scroll(layout, results.size(),
                    part == CatalogueLayout.Part.PREVIOUS ? -layout.rows() : layout.rows());
            case CELL -> {
                Thing t = at(x, y);
                if (t != null && button == 2) Jotter.mark(t);
                else if (t != null && (button == 0 || button == 1)) LedgerRecipes.show(t, button == 0 ? Look.MAKING : Look.USING);
            }
            default -> {}
        }
        return true;
    }

    private boolean key(ScreenEvent.KeyPressed.Pre e) {
        int key = e.getKeyCode();
        if (key == GLFW.GLFW_KEY_F && Screen.hasControlDown()) {
            cursor.deselect();
            if (collapsed) {
                collapsed = false;
                place();
            }
            if (!field.visible) {
                LedgerRecipes.catalogue();
                CataloguePage.search().focus(true);
            } else {
                screen.setFocused(field);
                field.moveCursorToEnd(false);
                field.setHighlightPos(0);
            }
            return true;
        }
        if (!field.isFocused()) return false;
        if (key == GLFW.GLFW_KEY_TAB) {
            cursor.deselect();
            return false;   // normal widget traversal
        }
        int cols = layout.columns();
        switch (key) {
            case GLFW.GLFW_KEY_ESCAPE -> {
                cursor.deselect();
                screen.setFocused(null);
            }
            case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> {
                if (!emptyHand() || generation != Catalogue.generation() || results.isEmpty()) return true;
                int index = cursor.selected() < 0 ? first : cursor.selected();
                if (index < results.size()) LedgerRecipes.show(results.get(index).thing, Screen.hasShiftDown() ? Look.USING : Look.MAKING);
            }
            case GLFW.GLFW_KEY_DOWN -> move(cols);
            case GLFW.GLFW_KEY_UP -> move(-cols);
            case GLFW.GLFW_KEY_PAGE_DOWN -> move(layout.capacity());
            case GLFW.GLFW_KEY_PAGE_UP -> move(-layout.capacity());
            default -> {
                if (cursor.selected() >= 0 && (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_RIGHT)) {
                    move(key == GLFW.GLFW_KEY_LEFT ? -1 : 1);
                } else field.keyPressed(key, e.getScanCode(), e.getModifiers());
            }
        }
        return true;
    }

    private void move(int by) {
        if (generation != Catalogue.generation() || results.isEmpty()) return;
        cursor.move(layout, results.size(), by);
        Minecraft.getInstance().getNarrator().sayNow(results.get(cursor.selected()).thing.name());
    }
}
