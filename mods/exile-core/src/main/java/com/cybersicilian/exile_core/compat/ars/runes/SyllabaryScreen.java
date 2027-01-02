package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Deque;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

import static com.cybersicilian.exile_core.ui.client.dusk.DuskArt.opaque;
import static com.cybersicilian.exile_core.compat.ars.runes.Syllabary.SIZE;

final class SyllabaryScreen extends Screen {
    private static final int RAIL = 128, GAP = 10, INK = 0x70f3df, WARNING = 0xffab82;
    // Native-scale stroke tools. Tooltips and narration supply their names.
    private static final int[] UNDO = {4, 6, 127, 6, 68, 64, 62};
    private static final int[] REDO = {16, 48, 127, 48, 17, 1, 62};
    private static final int[] CLEAR = {28, 127, 0, 42, 42, 42, 62};

    private record Draft(SyllabaryPacket.Open source, byte[] image) {}
    private static Draft draft;
    private final SyllabaryPacket.Open source;
    private final Deque<byte[]> undo = new ArrayDeque<>(), redo = new ArrayDeque<>();
    private final boolean bound;
    private byte[] image;
    private int left, top, scale, size, rail, last = -1, tool = -1, cursor = -1;
    private boolean replace, strokeSaved;
    private int heldActionKey = -1;
    private Action back, forward, clear, encode;
    private int cost;

    static void open(SyllabaryPacket.Open data) {
        Minecraft.getInstance().setScreen(new SyllabaryScreen(data));
    }

    private SyllabaryScreen(SyllabaryPacket.Open data) {
        super(Component.literal("Syllabary"));
        source = data;
        bound = Syllabary.price(source.pixels()) > 0;
        image = draft != null && draft.source.pos().equals(data.pos()) && draft.source.revision().equals(data.revision())
            ? draft.image.clone() : data.pixels().clone();
    }

    @Override protected void init() {
        scale = Math.clamp(Math.min((height - 56) / SIZE, (width - RAIL - GAP - 22) / SIZE), 5, 10);
        size = scale * SIZE;
        left = (width - size - GAP - RAIL) / 2;
        top = (height - size) / 2;
        rail = left + size + GAP;
        int row = top + size - 46;
        back = addRenderableWidget(new Action(rail, row, 39, "Undo", "Undo Stroke", UNDO, this::undo));
        forward = addRenderableWidget(new Action(rail + 42, row, 39, "Redo", "Redo Stroke", REDO, this::redo));
        clear = addRenderableWidget(new Action(rail + 84, row, 44, "Clear", "Clear Drawing", CLEAR, this::clear));
        encode = addRenderableWidget(new Action(rail, row + 23, RAIL, "Encode", "Encode the circle", null, this::encode));
        refresh();
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        draft = Arrays.equals(image, source.pixels()) ? null : new Draft(source, image.clone());
    }

    private int cell(double x, double y) {
        return x < left || y < top || x >= left + size || y >= top + size ? -1 :
            (int)((y - top) / scale) * SIZE + (int)((x - left) / scale);
    }

    private void remember() {
        undo.push(image.clone());
        if (undo.size() > 64) undo.removeLast();
        redo.clear();
        replace = false;
    }

    private void paint(int index) {
        if (index < 0) { last = -1; return; }
        int from = last < 0 ? index : last;
        int dx = index % SIZE - from % SIZE, dy = index / SIZE - from / SIZE;
        int length = Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)));
        for (int i = 0; i <= length; i++) {
            int bit = from + Math.round((float)dx * i / length) + SIZE * Math.round((float)dy * i / length);
            if (Syllabary.pixel(image, bit) == (tool == 0)) continue;
            if (!strokeSaved) {
                remember();
                strokeSaved = true;
            }
            if (tool == 0) image[bit >> 3] |= (byte)(1 << (bit & 7));
            else image[bit >> 3] &= (byte)~(1 << (bit & 7));
        }
        last = cursor = index;
        refresh();
    }

    private void undo() {
        if (undo.isEmpty()) return;
        redo.push(image);
        image = undo.pop();
        edited();
    }

    private void redo() {
        if (redo.isEmpty()) return;
        undo.push(image);
        image = redo.pop();
        edited();
    }

    private void clear() {
        remember();
        image = new byte[Syllabary.BYTES];
        edited();
    }

    private void edited() {
        replace = false;
        last = tool = -1;
        refresh();
    }

    private String hint() {
        if (replace) return "Old copies will stop working. Esc cancels.";
        if (!source.canBind()) return source.status();
        if (cost == 0) return "Draw a rune to encode the circle.";
        if (cost > source.ink()) return "Add " + (cost - source.ink()) + " Resonant Ink to the desk.";
        if (!encode.active) return "Use paper on the desk to copy this rune.";
        return bound ? "Re-encode to review the replacement." : "Press Enter to encode.";
    }

    private void refresh() {
        cost = Syllabary.price(image);
        back.active = !undo.isEmpty();
        forward.active = !redo.isEmpty();
        clear.active = cost > 0;
        encode.active = source.canBind() && cost > 0 && cost <= source.ink()
            && (source.changed() || !Arrays.equals(source.pixels(), image));
        String verb = replace ? "Replace" : bound ? "Re-encode" : "Encode";
        encode.setMessage(Component.literal(verb + "  ·  " + cost + " Ink"));
        encode.setTooltip(Tooltip.create(Component.literal(encode.active && !replace
            ? "Enter · " + (bound ? "Review replacement" : "Encode this rune") : hint())));
    }

    private void encode() {
        if (!encode.active || tool != -1) return;
        if (bound && !replace) {
            replace = true;
            refresh();
            return;
        }
        PacketDistributor.sendToServer(new SyllabaryPacket.Encode(source.pos(), source.revision(), image.clone()));
        onClose();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int at = cell(x, y);
        if (at >= 0 && button < 2) {
            setFocused(null);
            strokeSaved = false;
            tool = button;
            last = -1;
            paint(at);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (tool < 0 || button != tool) return super.mouseDragged(x, y, button, dx, dy);
        paint(cell(x, y));
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == tool) {
            last = tool = -1;
            return true;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_ESCAPE && replace) { edited(); return true; }
        if (tool != -1) return super.keyPressed(key, scan, modifiers);
        if (hasControlDown() && key == GLFW.GLFW_KEY_Z) {
            if (hasShiftDown()) redo(); else undo();
            return true;
        }
        if (hasControlDown() && key == GLFW.GLFW_KEY_Y) { redo(); return true; }
        boolean enter = key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER;
        if (enter || key == GLFW.GLFW_KEY_SPACE && getFocused() != null) {
            if (heldActionKey == key) return true;
            heldActionKey = key;
            if (enter && getFocused() == null) { encode(); return true; }
        }
        if (key >= GLFW.GLFW_KEY_RIGHT && key <= GLFW.GLFW_KEY_UP) {
            setFocused(null);
            if (cursor < 0) cursor = 0;
            int x = cursor % SIZE, y = cursor / SIZE;
            if (key == GLFW.GLFW_KEY_LEFT) x--;
            if (key == GLFW.GLFW_KEY_RIGHT) x++;
            if (key == GLFW.GLFW_KEY_UP) y--;
            if (key == GLFW.GLFW_KEY_DOWN) y++;
            cursor = Math.clamp(x, 0, SIZE - 1) + Math.clamp(y, 0, SIZE - 1) * SIZE;
            return true;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE || key == GLFW.GLFW_KEY_SPACE && getFocused() == null) {
            if (cursor < 0) cursor = 0;
            if (Syllabary.pixel(image, cursor) == (key == GLFW.GLFW_KEY_SPACE)) return true;
            strokeSaved = false;
            tool = key == GLFW.GLFW_KEY_SPACE ? 0 : 1;
            paint(cursor);
            last = tool = -1;
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean keyReleased(int key, int scan, int modifiers) {
        if (key == heldActionKey) heldActionKey = -1;
        return super.keyReleased(key, scan, modifiers);
    }

    private final class Action extends AbstractButton {
        private final Runnable action;
        private final int[] glyph;

        Action(int x, int y, int width, String name, String help, int[] glyph, Runnable action) {
            super(x, y, width, 20, Component.literal(name));
            this.action = action;
            this.glyph = glyph;
            setTooltip(Tooltip.create(Component.literal(help)));
        }

        @Override public void onPress() { action.run(); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }

        @Override protected void renderWidget(GuiGraphics g, int mx, int my, float dt) {
            int x = getX(), y = getY(), w = getWidth();
            boolean hot = isHoveredOrFocused();
            boolean primary = this == encode && active;
            int face = primary ? (replace ? WARNING : hot ? Dusk.GILT_HI : Dusk.GILT)
                    : !active ? Dusk.SLOT : hot ? Dusk.BUTTON_LIT : Dusk.BUTTON;
            int text = primary ? Dusk.SLOT : !active ? Dusk.MUTED : hot ? Dusk.GILT_HI : Dusk.TEXT;
            g.fill(x, y, x + w, y + 20, opaque(face));
            DuskArt.box(g, x, y, w, 20, opaque(hot ? Dusk.GILT_HI : primary ? Dusk.GILT : Dusk.SLOT_EDGE));
            if (glyph != null) DuskArt.bitmap(g, x + (w - 7) / 2, y + 6, glyph, 7, 7, opaque(text));
            else g.drawString(font, getMessage(), x + (w - font.width(getMessage())) / 2, y + 6, text, false);
        }
    }

    private void board(GuiGraphics g, int selected) {
        int right = left + size, bottom = top + size;
        g.fill(left, top, right, bottom, 0xff101517);
        for (int i = 0; i <= SIZE; i++) {
            int u = i * scale;
            int line = i == 16 ? 0xff677675 : i % 8 == 0 ? 0xff455454 : 0xff233032;
            g.fill(left + u, top, left + u + 1, bottom + 1, line);
            g.fill(left, top + u, right + 1, top + u + 1, line);
        }
        for (int i = 0; i < SIZE * SIZE; i++) if (Syllabary.pixel(image, i)) {
            int px = left + i % SIZE * scale, py = top + i / SIZE * scale;
            g.fill(px, py, px + scale, py + scale, opaque(INK));
        }
        if (selected < 0) return;
        int px = left + selected % SIZE * scale, py = top + selected / SIZE * scale;
        g.renderOutline(px, py, scale, scale, opaque(Dusk.EDGE));
        g.renderOutline(px - 1, py - 1, scale + 2, scale + 2, opaque(Dusk.GILT_HI));
        g.fill(px, top - 4, px + scale, top - 2, opaque(Dusk.GILT_HI));
        g.fill(left - 4, py, left - 2, py + scale, opaque(Dusk.GILT_HI));
    }

    private int zoom() { return !bound && size >= 224 ? 2 : 1; }

    private void preview(GuiGraphics g, int x, String name, byte[] drawing, int tint) {
        g.drawString(font, name, x - font.width(name) / 2, top, Dusk.TEXT, false);
        int zoom = zoom();
        int side = SIZE * zoom, y = top + 14;
        DuskArt.slot(g, x - side / 2 - 2, y - 2, side + 4, side + 4);
        for (int i = 0; i < SIZE * SIZE; i++) if (Syllabary.pixel(drawing, i)) {
            int px = x - side / 2 + i % SIZE * zoom, py = y + i / SIZE * zoom;
            g.fill(px, py, px + zoom, py + zoom, opaque(tint));
        }
    }

    private void fact(GuiGraphics g, int y, String label, String value, int color) {
        g.drawString(font, label, rail, y, Dusk.TEXT, false);
        g.drawString(font, value, rail + RAIL - font.width(value), y, color, false);
    }

    @Override public void renderBackground(GuiGraphics g, int mx, int my, float dt) {
        g.fill(0, 0, width, height, 0xb0080604);
        int bottom = top + size, right = rail + RAIL;
        DuskArt.panel(g, left - 11, top - 27, right - left + 22, size + 54, 255);
        g.drawString(font, title, left, top - 17, Dusk.GILT_HI, false);
        String dimension = "32 × 32";
        g.drawString(font, dimension, left + size - font.width(dimension), top - 17, Dusk.TEXT, false);
        String binding = source.status();
        int statusColor = !source.canBind() || source.changed() ? WARNING : Dusk.GILT_HI;
        g.drawString(font, font.plainSubstrByWidth(binding, RAIL), rail, top - 17, statusColor, false);
        int hover = minecraft.getLastInputType().isKeyboard() ? -1 : cell(mx, my);
        board(g, hover >= 0 ? hover : cursor);
        int zoom = zoom();
        if (bound) {
            preview(g, rail + 31, "Bound", source.pixels(), Dusk.GILT_HI);
            preview(g, rail + 97, "Draft", image, INK);
            DuskArt.diamond(g, rail + 64, top + 30, 2, opaque(Dusk.GILT));
        } else {
            preview(g, rail + 64, "Preview", image, INK);
        }
        int y = top + 22 + SIZE * zoom;
        int gap = Math.clamp((bottom - 69 - y) / 4, 13, 22);
        g.renderItem(Runes.INK.get().getDefaultInstance(), rail - 2, y - 4);
        g.drawString(font, "Ink in well", rail + 17, y, Dusk.TEXT, false);
        String amount = source.ink() + " / 64";
        g.drawString(font, amount, rail + RAIL - font.width(amount), y, cost > source.ink() ? WARNING : Dusk.GILT_HI, false);
        fact(g, y + gap, "Range", (16 << source.tier()) + " m", Dusk.TEXT);
        fact(g, y + gap * 2, "Resonance", source.charge() + " R", Dusk.TEXT);
        fact(g, y + gap * 3, "Upkeep", (1 << source.tier()) + " R / 10 s", Dusk.TEXT);
        if (size >= 192) {
            DuskArt.rule(g, rail, y + 4 * gap, RAIL);
            g.drawString(font, "Left", rail, y + 4 * gap + 6, Dusk.GILT_HI, false);
            g.drawString(font, "Draw", rail + 27, y + 4 * gap + 6, Dusk.TEXT, false);
            g.drawString(font, "Right", rail + 63, y + 4 * gap + 6, Dusk.GILT_HI, false);
            g.drawString(font, "Erase", rail + 96, y + 4 * gap + 6, Dusk.TEXT, false);
        }
        String cue = size < 192 && cost == 0 && source.canBind() ? "Left to draw, right to erase." : hint();
        g.drawString(font, font.plainSubstrByWidth(cue, right - left), left, bottom + 9,
                replace || cost > source.ink() || !source.canBind() ? WARNING : Dusk.TEXT, false);
    }
}
