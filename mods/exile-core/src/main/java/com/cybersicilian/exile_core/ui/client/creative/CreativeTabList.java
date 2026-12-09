package com.cybersicilian.exile_core.ui.client.creative;

import com.cybersicilian.exile.rules.text.Search;
import com.cybersicilian.exile_core.mixin.creative.CreativeScreenAccess;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.CreativeModeTab;
import net.neoforged.neoforge.client.event.ContainerScreenEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.gui.CreativeTabsScreenPage;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Every creative tab in one column left of the creative window, each one click away. With 400 mods the window's own
 * tab row pages ten at a time through some twenty pages; here they all stand in order, the open one lit, the wheel
 * scrolls them, and a find line at the top narrows them by name (Enter opens the first). Where the screen is too
 * narrow for names it shows icons only, named on hover; with no room at all it stays away. The find line and the
 * scroll are kept between openings. Opening a tab here also turns the window's tab row to that tab's page.
 */
public final class CreativeTabList {
    private static final int MAX_W = 124, NAMED_W = 72, ICON_W = 24, GAP = 4, PAD = 3, ROW = 18, FIELD = 14;
    /** The tab rows above and below the window (and NeoForge's page buttons over the top one). */
    private static final int ABOVE = 28, BELOW = 28;
    private static final Component HINT = Component.translatableWithFallback("exile_core.creative.find_tab", "Find a tab…");

    private static String filter = "";
    private static int scroll;
    @Nullable
    private static Open open;

    private CreativeTabList() {}

    private record Box(int x, int y, int w, int h) {
        boolean has(double mx, double my) { return mx >= x && mx < x + w && my >= y && my < y + h; }
    }

    /** The list on the creative screen that is open now. */
    private static final class Open {
        final CreativeModeInventoryScreen screen;
        final Box box;
        @Nullable final EditBox field;
        List<CreativeModeTab> all = List.of(), shown = List.of();

        Open(CreativeModeInventoryScreen screen, Box box, @Nullable EditBox field) {
            this.screen = screen;
            this.box = box;
            this.field = field;
        }

        int rowsTop() { return box.y + PAD + (field != null ? FIELD + 2 : 0); }

        int rowsFit() { return Math.max(0, (box.y + box.h - PAD - rowsTop()) / ROW); }

        @Nullable
        CreativeModeTab rowAt(double mx, double my) {
            if (!box.has(mx, my) || my < rowsTop()) return null;
            int i = scroll + (int) ((my - rowsTop()) / ROW);
            return i < shown.size() && i - scroll < rowsFit() ? shown.get(i) : null;
        }

        boolean fieldHas(double mx, double my) {
            return field != null && mx >= box.x + PAD && mx < box.x + box.w - PAD && my >= box.y + PAD && my < box.y + PAD + FIELD;
        }

        void refilter() {
            all = ((CreativeScreenAccess) screen).exile$pages().stream().flatMap(p -> p.getVisibleTabs().stream()).toList();
            Search s = Search.of(filter);
            shown = s.empty() ? all : all.stream().filter(t -> s.finds(t.getDisplayName().getString())).toList();
            clamp();
        }

        void clamp() { scroll = Math.max(0, Math.min(scroll, shown.size() - rowsFit())); }

        /** Scrolls just far enough that the open tab is in view. */
        void reveal() {
            int i = shown.indexOf(CreativeScreenAccess.exile$selectedTab());
            if (i < 0) return;
            if (i < scroll) scroll = i;
            else if (i >= scroll + rowsFit()) scroll = i - rowsFit() + 1;
            clamp();
        }
    }

    /** Client side; call it during client setup. */
    public static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Init.Post e) -> {
            open = e.getScreen() instanceof CreativeModeInventoryScreen s ? place(s) : null;
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Closing e) -> { if (on(e.getScreen()) != null) open = null; });
        NeoForge.EVENT_BUS.addListener((ContainerScreenEvent.Render.Background e) -> {
            Open o = on(e.getContainerScreen());
            if (o != null) draw(o, e.getGuiGraphics(), e.getMouseX(), e.getMouseY());
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Post e) -> {
            Open o = on(e.getScreen());
            if (o != null) nameOnHover(o, e.getGuiGraphics(), e.getMouseX(), e.getMouseY());
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
            Open o = on(e.getScreen());
            if (o != null && click(o, e.getMouseX(), e.getMouseY(), e.getButton())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseScrolled.Pre e) -> {
            Open o = on(e.getScreen());
            if (o == null || !o.box.has(e.getMouseX(), e.getMouseY())) return;
            scroll -= (int) Math.signum(e.getScrollDeltaY()) * 3;
            o.clamp();
            e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            Open o = on(e.getScreen());
            if (o != null && typing(o) && key(o, e.getKeyCode(), e.getScanCode(), e.getModifiers())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.CharacterTyped.Pre e) -> {
            Open o = on(e.getScreen());
            if (o != null && typing(o)) {
                o.field.charTyped(e.getCodePoint(), e.getModifiers());
                e.setCanceled(true);
            }
        });
    }

    /** Where the list's left edge is on this screen, for what else pins left of the window; the window's own without one. */
    public static int left(Screen s, int otherwise) {
        Open o = on(s);
        return o == null ? otherwise : Math.min(otherwise, o.box.x);
    }

    @Nullable
    private static Open on(Screen s) { return open != null && open.screen == s ? open : null; }

    private static boolean typing(Open o) { return o.field != null && o.field.isFocused(); }

    @Nullable
    private static Open place(CreativeModeInventoryScreen s) {
        int right = s.getGuiLeft() - GAP, room = Math.min(MAX_W, right - GAP);
        if (room < ICON_W) return null;
        boolean named = room >= NAMED_W;
        int w = named ? room : ICON_W;
        int top = Math.max(2, s.getGuiTop() - ABOVE), bottom = Math.min(s.height - 2, s.getGuiTop() + s.getYSize() + BELOW);
        Box box = new Box(right - w, top, w, bottom - top);
        EditBox field = null;
        if (named) {
            Font font = Minecraft.getInstance().font;
            field = new EditBox(font, box.x + PAD + 4, box.y + PAD + 3, box.w - 2 * PAD - 8, FIELD - 4, HINT);
            field.setBordered(false);
            field.setMaxLength(40);
            field.setTextColor(0xFF000000 | Dusk.TEXT);
            field.setHint(HINT.copy().withColor(Dusk.MUTED));
            field.setValue(filter);
        }
        Open o = new Open(s, box, field);
        if (field != null) field.setResponder(t -> {
            if (t.equals(filter)) return;
            filter = t;
            scroll = 0;
            o.refilter();
        });
        o.refilter();
        o.reveal();
        return o;
    }

    private static void draw(Open o, GuiGraphics g, int mx, int my) {
        Box b = o.box;
        g.fill(b.x - 1, b.y - 1, b.x + b.w + 1, b.y + b.h + 1, 0xFF000000 | Dusk.EDGE);
        g.fill(b.x, b.y, b.x + b.w, b.y + b.h, 0xFF000000 | Dusk.LINE);
        g.fill(b.x + 1, b.y + 1, b.x + b.w - 1, b.y + b.h - 1, 0xFF000000 | Dusk.PANEL);
        if (o.field != null) {
            int fy = b.y + PAD;
            g.fill(b.x + PAD, fy, b.x + b.w - PAD, fy + FIELD, 0xFF000000 | (o.field.isFocused() ? Dusk.GILT_DIM : Dusk.SLOT_EDGE));
            g.fill(b.x + PAD + 1, fy + 1, b.x + b.w - PAD - 1, fy + FIELD - 1, 0xFF000000 | Dusk.SLOT);
            o.field.render(g, mx, my, 0);
        }
        Font font = Minecraft.getInstance().font;
        CreativeModeTab lit = CreativeScreenAccess.exile$selectedTab(), hovered = o.rowAt(mx, my);
        int fit = o.rowsFit(), y = o.rowsTop();
        for (int i = scroll; i < o.shown.size() && i < scroll + fit; i++, y += ROW) {
            CreativeModeTab t = o.shown.get(i);
            if (t == lit) g.fill(b.x + 2, y, b.x + b.w - 2, y + ROW, 0xFF000000 | Dusk.SLOT_HI);
            else if (t == hovered) g.fill(b.x + 2, y, b.x + b.w - 2, y + ROW, 0xFF000000 | Dusk.BUTTON);
            if (t == lit) g.fill(b.x + 2, y, b.x + 3, y + ROW, 0xFF000000 | Dusk.GILT);
            g.renderItem(t.getIconItem(), b.x + 4, y + 1);
            if (o.field != null) {
                int room = b.w - 26 - PAD - (o.shown.size() > fit ? 3 : 0);
                g.drawString(font, trimmed(font, t.getDisplayName().getString(), room), b.x + 23, y + 5,
                        0xFF000000 | (t == lit ? Dusk.GILT_HI : t == hovered ? Dusk.TEXT : Dusk.MUTED), false);
            }
        }
        if (o.shown.size() > fit && fit > 0) {   // the scroll bar
            int top = o.rowsTop(), h = fit * ROW, knob = Math.max(8, h * fit / o.shown.size());
            int at = top + (h - knob) * scroll / Math.max(1, o.shown.size() - fit);
            g.fill(b.x + b.w - 3, top, b.x + b.w - 2, top + h, 0xFF000000 | Dusk.SLOT_EDGE);
            g.fill(b.x + b.w - 4, at, b.x + b.w - 1, at + knob, 0xFF000000 | Dusk.GILT_DIM);
        }
        if (o.shown.isEmpty()) g.drawString(font, "-", b.x + b.w / 2 - 2, o.rowsTop() + 5, 0xFF000000 | Dusk.MUTED, false);
    }

    /** A row's full name when it is cut short or shown as an icon only. */
    private static void nameOnHover(Open o, GuiGraphics g, int mx, int my) {
        CreativeModeTab t = o.rowAt(mx, my);
        if (t == null) return;
        Font font = Minecraft.getInstance().font;
        String name = t.getDisplayName().getString();
        if (o.field == null || font.width(name) > o.box.w - 26 - PAD) g.renderTooltip(font, t.getDisplayName(), mx, my);
    }

    private static String trimmed(Font font, String s, int room) {
        if (font.width(s) <= room) return s;
        return font.plainSubstrByWidth(s, Math.max(0, room - font.width("…"))) + "…";
    }

    private static boolean click(Open o, double mx, double my, int button) {
        boolean inField = o.fieldHas(mx, my);
        if (o.field != null) {
            o.field.setFocused(inField);
            if (inField && button == GLFW.GLFW_MOUSE_BUTTON_RIGHT) o.field.setValue("");
            else if (inField) o.field.mouseClicked(mx, my, button);
        }
        if (!o.box.has(mx, my)) return false;
        CreativeModeTab t = o.rowAt(mx, my);
        if (t != null && button == GLFW.GLFW_MOUSE_BUTTON_LEFT) choose(o, t);
        return true;   // the list is not the window: a click on it never reaches the slots behind
    }

    private static boolean key(Open o, int keyCode, int scanCode, int modifiers) {
        EditBox f = o.field;
        if (keyCode == GLFW.GLFW_KEY_ESCAPE) {
            f.setFocused(false);
        } else if (keyCode == GLFW.GLFW_KEY_ENTER || keyCode == GLFW.GLFW_KEY_KP_ENTER) {
            if (!o.shown.isEmpty()) choose(o, o.shown.get(0));
            f.setFocused(false);
        } else {
            f.keyPressed(keyCode, scanCode, modifiers);
        }
        return true;   // while finding a tab every key is the line's (E, numbers and Q too)
    }

    private static void choose(Open o, CreativeModeTab t) {
        CreativeScreenAccess a = (CreativeScreenAccess) o.screen;
        for (CreativeTabsScreenPage p : a.exile$pages()) {
            if (p.getVisibleTabs().contains(t)) {
                o.screen.setCurrentPage(p);
                break;
            }
        }
        a.exile$selectTab(t);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }
}
