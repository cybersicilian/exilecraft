package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Roster;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * The character slots under a world or server in its list (docs/characters.md § The door): one card per slot, the
 * character's face, name and level, or an empty slot for a new one. A click on a card joins as that character, so the
 * world or server itself needs no click. The list's rows are {@link #EXTRA} taller to hold the strip under the
 * vanilla lines; the one awake last has a gold frame (a plain join, the play arrow or a double click, wakes them).
 *
 * <p>Each list entry keeps one of these ({@code WorldListEntrySlotsMixin}, {@code ServerEntrySlotsMixin}): it is drawn
 * where the row was last drawn, and a click is tested against the same place.
 */
public final class SlotStrip {
    /** Pixels added to a list row for the strip; a row's own content stays in its first 32. */
    public static final int EXTRA = 24;
    private static final int TOP = 34, H = 22, GAP = 4, FACE = 18;
    private static final int FILL = 0x60000000, EDGE = 0xFF5A5A5A, HOVER = 0xFFFFFFFF, GREY = 0xFFA0A0A0, AWAKE = 0xFFE3B341;

    private int left, top, width;
    private boolean drawn;

    /** Draws a save's slots in its row, which the list drew at ({@code left}, {@code top}), {@code width} across. */
    public void render(GuiGraphics g, LevelSummary save, int left, int top, int width, int mx, int my, Screen screen) {
        if (!save.primaryActionActive()) {
            drawn = false;
            return;
        }
        render(g, DoorSlots.world(save), left, top, width, mx, my, screen);
    }

    /** Draws a server's slots, as it last told us. */
    public void render(GuiGraphics g, ServerData server, int left, int top, int width, int mx, int my, Screen screen) {
        render(g, DoorSlots.server(server), left, top, width, mx, my, screen);
    }

    /** Whether a click on a save's row hit a slot; if so, the choice is made ready for the join the caller starts. */
    public boolean click(LevelSummary save, double mx, double my) { return click(DoorSlots.world(save), mx, my); }

    public boolean click(ServerData server, double mx, double my) { return click(DoorSlots.server(server), mx, my); }

    /** Forgets any choice and re-reads saves: called as either list opens. */
    public static void listOpened() { DoorSlots.reset(); }

    private void render(GuiGraphics g, DoorSlots.View v, int left, int top, int width, int mx, int my, Screen screen) {
        this.left = left;
        this.top = top + TOP;
        this.width = width;
        drawn = true;
        Font font = Minecraft.getInstance().font;
        int hovered = slotAt(v, mx, my);
        for (int i = 0; i < v.slots(); i++) {
            int x = x(v, i), w = cardWidth(v);
            boolean awake = i < v.cards().size() && v.cards().get(i).line().id().equals(v.awake());
            g.fill(x, this.top, x + w, this.top + H, FILL);
            g.renderOutline(x, this.top, w, H, i == hovered ? HOVER : awake ? AWAKE : EDGE);
            if (i < v.cards().size()) card(g, font, v.cards().get(i), x, w);
            else empty(g, font, x, w);
        }
        if (hovered >= 0) screen.setTooltipForNextRenderPass(tooltip(font, v, hovered));
    }

    private void card(GuiGraphics g, Font font, DoorSlots.Card c, int x, int w) {
        Roster.Sleeper s = c.line();
        Figure.face(g, s.look(), s.species(), x + 2, top + 2, FACE);
        int tx = x + FACE + 5, tw = w - FACE - 7;
        String name = s.created() ? s.name() : Component.translatable("exile_core.door.unmade").getString();
        g.drawString(font, font.plainSubstrByWidth(name, tw), tx, top + 3, s.created() ? 0xFFFFFFFF : GREY, false);
        g.drawString(font, font.plainSubstrByWidth(Component.translatable("exile_core.door.level_short", s.level()).getString(), tw),
                tx, top + 12, GREY, false);
    }

    private void empty(GuiGraphics g, Font font, int x, int w) {
        g.renderOutline(x + 2, top + 2, FACE, FACE, EDGE);
        g.drawCenteredString(font, "+", x + 2 + FACE / 2, top + 7, GREY);
        String text = Component.translatable("exile_core.door.new").getString();
        g.drawString(font, font.plainSubstrByWidth(text, w - FACE - 7), x + FACE + 5, top + 7, GREY, false);
    }

    private static List<FormattedCharSequence> tooltip(Font font, DoorSlots.View v, int i) {
        List<FormattedCharSequence> lines = new ArrayList<>();
        if (i >= v.cards().size()) {
            lines.add(Component.translatable(v.known() ? "exile_core.door.new" : "exile_core.door.first_visit").getVisualOrderText());
            return lines;
        }
        DoorSlots.Card c = v.cards().get(i);
        Roster.Sleeper s = c.line();
        if (!s.created()) {
            lines.add(Component.translatable("exile_core.door.unmade_tip").getVisualOrderText());
            return lines;
        }
        lines.add(Component.literal(s.name()).getVisualOrderText());
        String species = c.speciesName().isEmpty() ? s.species() : c.speciesName();
        lines.add(Component.translatable(c.backgroundName().isEmpty() ? "exile_core.door.who" : "exile_core.door.who_bg",
                s.level(), species, c.backgroundName()).withStyle(st -> st.withColor(GREY)).getVisualOrderText());
        String last = s.id().equals(v.awake()) ? Component.translatable("exile_core.door.last_played").getString()
                : RegisterScreen.ago(s.lastAwake());
        lines.add(Component.literal(last).withStyle(st -> st.withColor(GREY)).getVisualOrderText());
        return lines;
    }

    private boolean click(DoorSlots.View v, double mx, double my) {
        int i = slotAt(v, mx, my);
        if (i < 0) return false;
        DoorSlots.choose(v.choice(i));
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        return true;
    }

    private int slotAt(DoorSlots.View v, double mx, double my) {
        if (!drawn || my < top || my >= top + H) return -1;
        for (int i = 0; i < v.slots(); i++) {
            int x = x(v, i);
            if (mx >= x && mx < x + cardWidth(v)) return i;
        }
        return -1;
    }

    private int cardWidth(DoorSlots.View v) {
        int n = Math.max(DoorSlots.View.DEFAULT_SLOTS, v.slots());
        return (width - GAP * (n - 1)) / n;
    }

    private int x(DoorSlots.View v, int i) { return left + i * (cardWidth(v) + GAP); }
}
