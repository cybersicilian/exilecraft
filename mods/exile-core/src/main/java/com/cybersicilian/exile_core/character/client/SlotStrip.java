package com.cybersicilian.exile_core.character.client;

import com.cybersicilian.exile.rules.character.Roster;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.storage.LevelSummary;
import org.jetbrains.annotations.Nullable;

/**
 * The character slots under a world or server in its list (docs/characters.md § The door): one card per slot, the
 * character standing, with its name and level, or an empty slot for a new one. A click on a card joins as that
 * character, so the world or server itself needs no click. The list's rows are {@link #EXTRA} taller to hold the strip
 * under the vanilla lines; the one awake last has a gold frame (a plain join, the play arrow or a double click, wakes
 * them). A card's × asks Delete or Keep in the card itself; a deleted character leaves the list at once and the place
 * at the next join ({@link DoorSlots#retire}).
 *
 * <p>Each list entry keeps one of these ({@code WorldListEntrySlotsMixin}, {@code ServerEntrySlotsMixin}): it is drawn
 * where the row was last drawn, and a click is tested against the same place.
 */
public final class SlotStrip {
    /** What a click on a row did: nothing of the strip's, a slot chosen (the caller joins), or the strip's own. */
    public enum Click { NONE, JOIN, HANDLED }

    /** Pixels added to a list row for the strip; a row's own content stays in its first 32. */
    public static final int EXTRA = 42;
    private static final int TOP = 34, H = 40, GAP = 4, FIG = 22, CROSS = 9, BUTTON = 16;
    private static final int FILL = 0x60000000, EDGE = 0xFF5A5A5A, HOVER = 0xFFFFFFFF, GREY = 0xFFA0A0A0, AWAKE = 0xFFE3B341,
            WHITE = 0xFFFFFFFF, DANGER_FILL = 0x80380000, DANGER = 0xFFD0503C, DANGER_TEXT = 0xFFFF7060;
    private static final ResourceLocation BUTTON_SPRITE = ResourceLocation.withDefaultNamespace("widget/button"),
            BUTTON_LIT = ResourceLocation.withDefaultNamespace("widget/button_highlighted");

    /** The card waiting for Delete or Keep: its place and character, one in all the lists at a time. */
    private static @Nullable String armedPlace;
    private static @Nullable UUID armedId;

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

    /** What a left click on a save's row does; a chosen slot is made ready for the join the caller starts. */
    public Click click(LevelSummary save, double mx, double my) { return click(DoorSlots.world(save), mx, my); }

    public Click click(ServerData server, double mx, double my) { return click(DoorSlots.server(server), mx, my); }

    /** Forgets any choice or pending delete and re-reads saves: called as either list opens. */
    public static void listOpened() {
        disarm();
        DoorSlots.reset();
    }

    private void render(GuiGraphics g, DoorSlots.View v, int left, int top, int width, int mx, int my, Screen screen) {
        this.left = left;
        this.top = top + TOP;
        this.width = width;
        drawn = true;
        Font font = Minecraft.getInstance().font;
        int hovered = slotAt(v, mx, my);
        List<FormattedCharSequence> tip = null;
        for (int i = 0; i < v.slots(); i++) {
            int x = x(v, i), w = cardWidth(v);
            boolean lit = i == hovered;
            if (v.pending()) {   // the save's register is still being read off the render thread
                frame(g, x, w, FILL, EDGE);
                String dots = "…";
                g.drawString(font, dots, x + (w - font.width(dots)) / 2, this.top + (H - 8) / 2, GREY, false);
                continue;
            }
            if (i >= v.cards().size()) {
                frame(g, x, w, FILL, lit ? HOVER : EDGE);
                empty(g, font, x, w, lit, v.known());
                if (lit) tip = List.of(Component.translatable(v.known() ? "exile_core.door.new_tip" : "exile_core.door.first_visit")
                        .getVisualOrderText());
                continue;
            }
            DoorSlots.Card c = v.cards().get(i);
            if (armed(v, c)) {
                frame(g, x, w, DANGER_FILL, DANGER);
                if (confirm(g, font, c.line(), x, w, mx, my)) tip = warning(font, c.line());
                continue;
            }
            boolean awake = c.line().id().equals(v.awake());
            boolean onCross = lit && onCross(x, w, mx, my);
            frame(g, x, w, FILL, lit ? HOVER : awake ? AWAKE : EDGE);
            card(g, font, c, x, w);
            if (lit) cross(g, x, w, onCross);
            if (lit) tip = onCross ? List.of(Component.translatable("exile_core.door.delete").getVisualOrderText()) : tooltip(v, c);
        }
        if (tip != null) screen.setTooltipForNextRenderPass(tip);
    }

    private void frame(GuiGraphics g, int x, int w, int fill, int edge) {
        g.fill(x, top, x + w, top + H, fill);
        g.renderOutline(x, top, w, H, edge);
    }

    /** A kept character: standing at the left, its name in up to two lines beside it and its level under. */
    private void card(GuiGraphics g, Font font, DoorSlots.Card c, int x, int w) {
        Roster.Sleeper s = c.line();
        Figure.standing(g, s.look(), s.species(), c.clothes(), x + 1, top + 1, FIG, H - 2);
        int tx = x + FIG + 3, tw = w - FIG - 3 - CROSS;
        String name = s.created() ? s.name() : Component.translatable("exile_core.door.unmade").getString();
        int color = s.created() ? WHITE : GREY, y = top + 4;
        for (String line : twoLines(font, name, tw)) {
            g.drawString(font, line, tx, y, color, false);
            y += 9;
        }
        g.drawString(font, fit(font, Component.translatable("exile_core.door.level_short", s.level()).getString(), tw),
                tx, top + H - 11, GREY, false);
    }

    private void empty(GuiGraphics g, Font font, int x, int w, boolean lit, boolean known) {
        String text = known ? "+ " + Component.translatable("exile_core.door.new").getString()
                : Component.translatable("exile_core.door.first_visit_label").getString();
        text = fit(font, text, w - 6);
        g.drawString(font, text, x + (w - font.width(text)) / 2, top + (H - 8) / 2, lit ? WHITE : GREY, false);
    }

    /** The × in a hovered card's top-right corner: a 5 px cross, red under the pointer. */
    private void cross(GuiGraphics g, int x, int w, boolean lit) {
        int cx = x + w - CROSS + 1, cy = top + 3, color = lit ? DANGER_TEXT : GREY;
        for (int i = 0; i < 5; i++) {
            g.fill(cx + i, cy + i, cx + i + 1, cy + i + 1, color);
            g.fill(cx + 4 - i, cy + i, cx + 5 - i, cy + i + 1, color);
        }
    }

    /** An armed card: the name, then Delete and Keep. True while the pointer is on Delete. */
    private boolean confirm(GuiGraphics g, Font font, Roster.Sleeper s, int x, int w, int mx, int my) {
        String name = fit(font, displayName(s), w - 6);
        g.drawString(font, name, x + (w - font.width(name)) / 2, top + 6, WHITE, false);
        boolean onDelete = onButton(x, w, 0, mx, my), onKeep = onButton(x, w, 1, mx, my);
        button(g, font, x, w, 0, Component.translatable("exile_core.door.delete").getString(), DANGER_TEXT, onDelete);
        button(g, font, x, w, 1, Component.translatable("exile_core.door.keep").getString(), WHITE, onKeep);
        return onDelete;
    }

    private void button(GuiGraphics g, Font font, int x, int w, int which, String label, int color, boolean lit) {
        int bx = buttonX(x, w, which), bw = buttonWidth(w), by = buttonY();
        g.blitSprite(lit ? BUTTON_LIT : BUTTON_SPRITE, bx, by, bw, BUTTON);
        String text = fit(font, label, bw - 4);
        g.drawString(font, text, bx + (bw - font.width(text)) / 2, by + (BUTTON - 8) / 2, color, true);
    }

    private static List<FormattedCharSequence> tooltip(DoorSlots.View v, DoorSlots.Card c) {
        List<FormattedCharSequence> lines = new ArrayList<>();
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

    private static List<FormattedCharSequence> warning(Font font, Roster.Sleeper s) {
        return font.split(Component.translatable("exile_core.door.delete_warning", displayName(s)), 200);
    }

    private Click click(DoorSlots.View v, double mx, double my) {
        int i = slotAt(v, mx, my);
        DoorSlots.Card c = i >= 0 && i < v.cards().size() ? v.cards().get(i) : null;
        if (c != null && armed(v, c)) {
            int x = x(v, i), w = cardWidth(v);
            if (onButton(x, w, 0, mx, my)) DoorSlots.retire(v, c.line().id());
            disarm();
            sound();
            return Click.HANDLED;   // Delete, Keep, or anywhere else on the card: never a join from here
        }
        disarm();
        if (i < 0) return Click.NONE;
        if (v.pending()) return Click.HANDLED;   // nothing confirmed to choose yet: never a join on a guess
        sound();
        if (c != null && onCross(x(v, i), cardWidth(v), mx, my)) {
            armedPlace = v.place();
            armedId = c.line().id();
            return Click.HANDLED;
        }
        DoorSlots.choose(v.choice(i));
        return Click.JOIN;
    }

    private static void disarm() {
        armedPlace = null;
        armedId = null;
    }

    private static boolean armed(DoorSlots.View v, DoorSlots.Card c) {
        return v.place().equals(armedPlace) && c.line().id().equals(armedId);
    }

    private static void sound() {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
    }

    private static String displayName(Roster.Sleeper s) {
        return s.created() ? s.name() : Component.translatable("exile_core.door.unmade").getString();
    }

    /** A name in at most two lines of {@code width}: broken between words where it can be, cut short with … past that. */
    static List<String> twoLines(Font font, String name, int width) {
        if (font.width(name) <= width) return List.of(name);
        String[] words = name.split(" ");
        StringBuilder first = new StringBuilder();
        int used = 0;
        while (used < words.length) {
            String next = first.isEmpty() ? words[used] : first + " " + words[used];
            if (font.width(next) > width) break;
            first.setLength(0);
            first.append(next);
            used++;
        }
        if (first.isEmpty()) {   // the first word alone is too wide: break inside it
            String head = font.plainSubstrByWidth(name, width);
            return List.of(head, fit(font, name.substring(head.length()).strip(), width));
        }
        String rest = String.join(" ", Arrays.copyOfRange(words, used, words.length));
        return List.of(first.toString(), fit(font, rest, width));
    }

    /** The text, or as much as fits in {@code width} with … after it. */
    static String fit(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - font.width("…")).strip() + "…";
    }

    private int slotAt(DoorSlots.View v, double mx, double my) {
        if (!drawn || my < top || my >= top + H) return -1;
        for (int i = 0; i < v.slots(); i++) {
            int x = x(v, i);
            if (mx >= x && mx < x + cardWidth(v)) return i;
        }
        return -1;
    }

    private boolean onCross(int x, int w, double mx, double my) {
        return mx >= x + w - CROSS - 1 && mx < x + w && my >= top && my < top + CROSS + 2;
    }

    private boolean onButton(int x, int w, int which, double mx, double my) {
        int bx = buttonX(x, w, which);
        return mx >= bx && mx < bx + buttonWidth(w) && my >= buttonY() && my < buttonY() + BUTTON;
    }

    private static int buttonWidth(int w) { return (w - 9) / 2; }

    private static int buttonX(int x, int w, int which) { return x + 3 + which * (buttonWidth(w) + 3); }

    private int buttonY() { return top + H - BUTTON - 4; }

    private int cardWidth(DoorSlots.View v) {
        int n = Math.max(DoorSlots.View.DEFAULT_SLOTS, v.slots());
        return (width - GAP * (n - 1)) / n;
    }

    private int x(DoorSlots.View v, int i) { return left + i * (cardWidth(v) + GAP); }
}
