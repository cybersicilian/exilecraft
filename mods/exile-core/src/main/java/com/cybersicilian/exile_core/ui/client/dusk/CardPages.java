package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile_core.ui.client.IconLine;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.tooltip.TooltipComponent;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderTooltipEvent.GatherComponents;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/** Sections are contributed while gathering a rendered tooltip, before compacting its visible page. */
public final class CardPages {
    private CardPages() {}

    private record Page(String id, String label, int order, Supplier<Either<FormattedText, TooltipComponent>> line,
                        IntPredicate key) {}
    private static final class Sections {
        Page primary = page("exile_core.card.details", "Details", 0, null, code -> false);
        final List<Page> extra = new ArrayList<>();
    }
    private static final Map<GatherComponents, Sections> collected = new WeakHashMap<>();
    private static ItemStack item = ItemStack.EMPTY;
    private static String selected = "";
    private static List<Page> visible = List.of();
    private static int index;

    static void init() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Render.Pre e) -> visible = List.of());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Closing e) -> {
            visible = List.of();
            item = ItemStack.EMPTY;
            selected = "";
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.KeyPressed.Pre e) -> {
            if (visible.isEmpty() || IconLine.words() || e.getScreen().getFocused() instanceof EditBox) return;
            int code = e.getKeyCode();
            if (code == GLFW.GLFW_KEY_LEFT || code == GLFW.GLFW_KEY_RIGHT) {
                turn(code == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            } else if (!visible.get(index).key.test(code)) return;
            e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseScrolled.Pre e) -> {
            if (visible.isEmpty() || IconLine.words() || !Screen.hasShiftDown()) return;
            double delta = e.getScrollDeltaY() != 0 ? e.getScrollDeltaY() : e.getScrollDeltaX();
            if (delta == 0) return;
            turn(delta < 0 ? 1 : -1);
            e.setCanceled(true);
        });
    }

    private static void turn(int delta) {
        index = Math.floorMod(index + delta, visible.size());
        selected = visible.get(index).id;
    }

    private static Page page(String id, String fallback, int order,
                             Supplier<Either<FormattedText, TooltipComponent>> line, IntPredicate key) {
        return new Page(id, Component.translatableWithFallback(id, fallback).getString(), order, line, key);
    }

    /** Name the ordinary item information. Unclaimed lines stay here, including other mods' descriptions. */
    public static void primary(GatherComponents e, String id, String fallback) {
        collected.computeIfAbsent(e, ignored -> new Sections()).primary = page(id, fallback, 0, null, code -> false);
    }

    public static void add(GatherComponents e, String id, String fallback, int order,
                           Supplier<Either<FormattedText, TooltipComponent>> line, IntPredicate key) {
        collected.computeIfAbsent(e, ignored -> new Sections()).extra.add(page(id, fallback, order, line, key));
    }

    static void arrange(GatherComponents e) {
        Sections sections = collected.remove(e);
        var lines = e.getTooltipElements();
        if (sections == null || lines.isEmpty()) return;
        var pages = sections.extra;
        if (lines.size() > 1) pages.add(sections.primary);
        if (pages.isEmpty()) return;
        pages.sort(Comparator.comparingInt(Page::order));
        if (!ItemStack.matches(e.getItemStack(), item)) {
            item = e.getItemStack().copy();
            selected = "";
        }
        index = 0;
        for (int i = 0; i < pages.size(); i++) if (pages.get(i).id.equals(selected)) index = i;
        Page current = pages.get(index);
        if (pages.size() > 1) selected = current.id;
        if (current.line != null) {
            lines.subList(1, lines.size()).clear();
            lines.add(current.line.get());
        }
        if (pages.size() == 1) {
            visible = List.of();
            return;
        }
        visible = pages;
        var tabs = new Tabs(pages.stream().map(Page::label).toList(), index);
        lines.add(1, Either.right(new IconLine(List.of(tabs))));
    }

    private record Tabs(List<String> names, int active) implements IconLine.Piece {
        @Override public int height() { return 16; }
        @Override public int width(Font font) {
            int width = font.width("←→") + 8;
            for (String label : names) width += font.width(label) + 9;
            return width;
        }
        @Override public void draw(GuiGraphics g, Font font, int x, int y) {
            g.drawString(font, "←", x, y + 1, Dusk.GILT_HI, false);
            x += font.width("←") + 4;
            for (int i = 0; i < names.size(); i++) {
                int width = font.width(names.get(i)) + 9;
                if (i == active) {
                    g.fill(x, y - 1, x + width, y + 11, 0x34C9A45A);
                    g.fill(x, y + 10, x + width, y + 11, 0xFF000000 | Dusk.GILT_HI);
                }
                g.drawString(font, names.get(i), x + 5, y + 1, i == active ? Dusk.GILT_HI : Dusk.TEXT, false);
                x += width;
            }
            g.drawString(font, "→", x + 4, y + 1, Dusk.GILT_HI, false);
        }
    }
}
