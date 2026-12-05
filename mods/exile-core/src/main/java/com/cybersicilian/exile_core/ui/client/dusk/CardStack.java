package com.cybersicilian.exile_core.ui.client.dusk;

import com.cybersicilian.exile_core.mixin.dusk.TextTooltipAccessor;
import com.cybersicilian.exile_core.ui.client.IconLine;
import com.cybersicilian.exile_core.ui.client.dusk.DuskCard.Card;
import com.mojang.datafixers.util.Either;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTextTooltip;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Vector2ic;

/**
 * Cards within cards. Holding Alt, which shows a card's icons as words, also keeps the card where it is: the pointer can
 * go onto it, and an underlined word ({@link Glossary}, or any text with a hover of its own) opens a card about that
 * word, and so on. Letting go of Alt puts them all away.
 */
public final class CardStack {
    private static final int DEEPEST = 8, WIDTH = 180, STEP = 400, OFF = 7;

    /** A card held open, and the hover that opened it (null for the first, which the screen showed). */
    private record Held(Card card, @Nullable HoverEvent from) {}

    private static final List<Held> HELD = new ArrayList<>();

    private CardStack() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, CardStack::link);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, CardStack::hold);
        NeoForge.EVENT_BUS.addListener(CardStack::draw);
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Closing e) -> HELD.clear());
        NeoForge.EVENT_BUS.addListener((ScreenEvent.MouseButtonPressed.Pre e) -> {
            if (over(e.getMouseX(), e.getMouseY()) >= 0) e.setCanceled(true);   // a card hides what is under it
        });
    }

    private static void link(RenderTooltipEvent.GatherComponents e) {
        if (!IconLine.words()) return;
        e.getTooltipElements().replaceAll(line -> line.left().isPresent() && line.left().get() instanceof Component c
                ? Either.left(Glossary.link(c)) : line);
    }

    private static void hold(RenderTooltipEvent.Pre e) {
        if (!HELD.isEmpty()) {
            e.setCanceled(true);
            return;
        }
        if (!IconLine.words() || Minecraft.getInstance().screen == null || e.getComponents().isEmpty()) return;
        Card c = Card.of(e.getFont(), e.getComponents(), e.getItemStack());
        Vector2ic at = e.getTooltipPositioner().positionTooltip(e.getScreenWidth(), e.getScreenHeight(), e.getX(), e.getY(), c.w(), c.h());
        HELD.add(new Held(c.at(at.x(), at.y()), null));
        e.setCanceled(true);
    }

    private static void draw(ScreenEvent.Render.Post e) {
        if (HELD.isEmpty()) return;
        if (!IconLine.words()) {
            HELD.clear();
            return;
        }
        GuiGraphics g = e.getGuiGraphics();
        Font font = Minecraft.getInstance().font;
        follow(g, font, e.getMouseX(), e.getMouseY());
        for (int i = 0; i < HELD.size(); i++) {
            g.pose().pushPose();
            g.pose().translate(0, 0, i * STEP);
            HELD.get(i).card().draw(g, font);
            g.pose().popPose();
        }
    }

    /** Opens the card for the word under the pointer, in place of any opened from the same card before. */
    private static void follow(GuiGraphics g, Font font, int mx, int my) {
        int i = over(mx, my);
        if (i < 0 || i + 1 >= DEEPEST) return;
        Style style = styleAt(HELD.get(i).card(), font, mx, my);
        HoverEvent h = style == null ? null : style.getHoverEvent();
        if (h == null || i + 1 < HELD.size() && h.equals(HELD.get(i + 1).from())) return;
        Card c = about(font, h, mx, g.guiWidth(), g.guiHeight());
        if (c == null) return;
        while (HELD.size() > i + 1) HELD.removeLast();
        HELD.add(new Held(c.within(mx + OFF, my + OFF, g.guiWidth(), g.guiHeight()), h));
    }

    @Nullable
    private static Card about(Font font, HoverEvent h, int mx, int screenW, int screenH) {
        HoverEvent.ItemStackInfo item = h.getValue(HoverEvent.Action.SHOW_ITEM);
        if (item != null) {
            ItemStack stack = item.getItemStack();
            return Card.of(font, ClientHooks.gatherTooltipComponents(stack, Screen.getTooltipFromItem(Minecraft.getInstance(), stack),
                    stack.getTooltipImage(), mx, screenW, screenH, font), stack);
        }
        Component text = h.getValue(HoverEvent.Action.SHOW_TEXT);
        if (text == null) return null;
        List<ClientTooltipComponent> lines = font.split(Glossary.card(text), WIDTH).stream().map(ClientTooltipComponent::create).toList();
        return lines.isEmpty() ? null : Card.of(font, lines, ItemStack.EMPTY);
    }

    /** The topmost held card under the point, or -1. */
    private static int over(double mx, double my) {
        for (int i = HELD.size() - 1; i >= 0; i--) if (HELD.get(i).card().over(mx, my)) return i;
        return -1;
    }

    @Nullable
    private static Style styleAt(Card c, Font font, int mx, int my) {
        int y = c.y();
        for (int i = 0; i < c.lines().size(); i++) {
            ClientTooltipComponent line = c.lines().get(i);
            if (my >= y && my < y + line.getHeight()) {
                return line instanceof ClientTextTooltip && mx >= c.x()
                        ? font.getSplitter().componentStyleAtWidth(((TextTooltipAccessor) line).exile$text(), mx - c.x()) : null;
            }
            y += line.getHeight() + (i == 0 ? 2 : 0);
        }
        return null;
    }
}
