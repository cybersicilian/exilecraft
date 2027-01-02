package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile_core.ui.client.IconLine;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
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

    private record Page(String id, String label, CardGlyph icon, int order, Supplier<Either<FormattedText, TooltipComponent>> line,
                        IntPredicate key) {}
    private static final class Sections {
        Page primary = page("exile_core.card.details", "Details", CardGlyph.DETAILS, 0, null, code -> false);
        final Map<CardTopic, CardRows> topics = new EnumMap<>(CardTopic.class);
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
            if (visible.isEmpty() || e.getScreen().getFocused() instanceof EditBox) return;
            int code = e.getKeyCode();
            if (code == GLFW.GLFW_KEY_LEFT || code == GLFW.GLFW_KEY_RIGHT) {
                if (visible.size() < 2) return;
                turn(code == GLFW.GLFW_KEY_LEFT ? -1 : 1);
            } else if (!visible.get(index).key.test(code)) return;
            e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseScrolled.Pre e) -> {
            if (visible.size() < 2 || !Screen.hasShiftDown()) return;
            double delta = e.getScrollDeltaY() != 0 ? e.getScrollDeltaY() : e.getScrollDeltaX();
            if (delta == 0) return;
            turn(delta < 0 ? 1 : -1);
            e.setCanceled(true);
        });
    }

    private static void turn(int delta) {
        index = Math.floorMod(index + delta, visible.size());
        Page current = visible.get(index);
        selected = current.id;
        Minecraft.getInstance().getNarrator().sayNow(Component.literal(current.label));
    }

    private static Page page(String id, String fallback, CardGlyph icon, int order,
                             Supplier<Either<FormattedText, TooltipComponent>> line, IntPredicate key) {
        return new Page(id, Component.translatableWithFallback(id, fallback).getString(), icon, order, line, key);
    }

    /** Name the ordinary item information. Unclaimed lines stay here, including other mods' descriptions. */
    public static void primary(GatherComponents e, String id, String fallback) {
        primary(e, id, fallback, CardGlyph.DETAILS);
    }

    public static void primary(GatherComponents e, String id, String fallback, CardGlyph icon) {
        collected.computeIfAbsent(e, ignored -> new Sections()).primary = page(id, fallback, icon, 0, null, code -> false);
    }

    public static void add(GatherComponents e, String id, String fallback, int order,
                           Supplier<Either<FormattedText, TooltipComponent>> line, IntPredicate key) {
        add(e, id, fallback, CardGlyph.DETAILS, order, line, key);
    }

    public static void add(GatherComponents e, String id, String fallback, CardGlyph icon, int order,
                           Supplier<Either<FormattedText, TooltipComponent>> line, IntPredicate key) {
        collected.computeIfAbsent(e, ignored -> new Sections()).extra.add(page(id, fallback, icon, order, line, key));
    }

    private static final Map<CardTopic, Integer> offsets = new EnumMap<>(CardTopic.class);

    public static void fact(GatherComponents e, CardTopic topic, String label, String value) {
        if (value.isBlank()) return;
        collected.computeIfAbsent(e, ignored -> new Sections()).topics
                .computeIfAbsent(topic, t -> new CardRows(t, offsets)).add(label, value);
    }

    static void arrange(GatherComponents e) {
        if (GearCompare.comparing()) {
            // The comparison is another gather inside this draw. Preserve its chemistry and our cursor.
            var side = collected.remove(e);
            if (side != null) for (Page p : side.extra) e.getTooltipElements().add(p.line.get());
            return;
        }
        if (e.getTooltipElements().isEmpty()) return;
        ItemTopics.gather(e);
        Sections sections = collected.remove(e);
        var lines = e.getTooltipElements();
        if (sections == null) return;
        sections.topics.forEach((topic, rows) -> sections.extra.add(page(topic.key, topic.label, topic.icon,
                40 + topic.ordinal(), rows::line, rows::key)));
        var pages = sections.extra;
        if (lines.stream().skip(1).anyMatch(line ->
                line.map(text -> !text.getString().isBlank(), component -> true))) pages.add(sections.primary);
        if (pages.isEmpty()) return;
        pages.sort(Comparator.comparingInt(Page::order));
        if (!ItemStack.matches(e.getItemStack(), item)) {
            offsets.clear();
            item = e.getItemStack().copy();
            selected = "";
        }
        index = 0;
        for (int i = 0; i < pages.size(); i++) if (pages.get(i).id.equals(selected)) index = i;
        Page current = pages.get(index);
        selected = current.id;
        if (current.line != null) {
            lines.subList(1, lines.size()).clear();
            lines.add(current.line.get());
        }
        if (pages.size() == 1) {
            visible = pages;
            lines.add(1, Either.right(new IconLine(List.of(new Tabs(pages, 0, IconLine.words())))));
            return;
        }
        visible = pages;
        var tabs = new Tabs(pages, index, IconLine.words());
        lines.add(1, Either.right(new IconLine(List.of(tabs))));
    }

    /** Keep the active tab in view even with every topic present. Alt expands the visible names. */
    private record Tabs(List<Page> pages, int active, boolean words) implements IconLine.Piece {
        private static final int CELL = CardGlyph.SIZE + 8;

        @Override public int height() { return 20; }

        private TabWindow window(Font font) {
            int limit = Math.min(270, Minecraft.getInstance().getWindow().getGuiScaledWidth() - 40);
            int caption = pages.stream().mapToInt(p -> font.width(p.label)).max().orElse(0);
            int available = limit - font.width("←→") - 8 - (words ? 0 : 7 + caption);
            return TabWindow.fit(pages.size(), active, available, i -> words ? font.width(pages.get(i).label) + 9 : CELL);
        }

        @Override public int width(Font font) {
            if (pages.size() == 1) return CELL + font.width(pages.getFirst().label);
            int width = window(font).width() + font.width("←→") + 8;
            return words ? width : width + 7 + pages.stream().mapToInt(p -> font.width(p.label)).max().orElse(0);
        }

        @Override public void draw(GuiGraphics g, Font font, int x, int y) {
            if (pages.size() == 1) {
                pages.getFirst().icon.draw(g, x, y + 2);
                g.drawString(font, pages.getFirst().label, x + CELL, y + 4, Dusk.GILT_HI, false);
                return;
            }
            var range = window(font);
            g.drawString(font, "←", x, y + 4, Dusk.GILT_HI, false);
            x += font.width("←") + 4;
            for (int i = range.first(); i < range.end(); i++) {
                Page page = pages.get(i);
                int width = words ? font.width(page.label) + 9 : CELL;
                if (i == active) {
                    g.fill(x, y, x + width, y + 16, DuskArt.opaque(Dusk.BUTTON_LIT));
                    g.fill(x, y + 15, x + width, y + 16, DuskArt.opaque(Dusk.GILT_HI));
                }
                if (words) g.drawString(font, page.label, x + 5, y + 4, i == active ? Dusk.GILT_HI : Dusk.TEXT, false);
                else page.icon.draw(g, x + 4, y + 2);
                x += width;
            }
            g.drawString(font, "→", x + 4, y + 4, Dusk.GILT_HI, false);
            if (!words) g.drawString(font, pages.get(active).label, x + 11 + font.width("→"), y + 4, Dusk.GILT_HI, false);
        }
    }
}
