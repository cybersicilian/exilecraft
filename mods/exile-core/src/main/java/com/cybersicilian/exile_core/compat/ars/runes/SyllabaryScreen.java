package com.cybersicilian.exile_core.compat.ars.runes;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

final class SyllabaryScreen extends Screen {
    private record Draft(SyllabaryPacket.Open source, byte[] image) {}
    private static Draft draft;
    private final SyllabaryPacket.Open source;
    private final Deque<byte[]> undo = new ArrayDeque<>();
    private byte[] image;
    private int left, top, scale, size, last = -1, tool = -1, cursor = -1;
    private boolean replace;

    static void open(SyllabaryPacket.Open data) {
        Minecraft.getInstance().setScreen(new SyllabaryScreen(data));
    }

    private SyllabaryScreen(SyllabaryPacket.Open data) {
        super(Component.literal("Syllabary"));
        source = data;
        image = draft != null && draft.source.pos().equals(data.pos()) && draft.source.revision().equals(data.revision())
            ? draft.image.clone() : data.pixels().clone();
    }

    @Override protected void init() {
        scale = Math.clamp(Math.min((height - 48) / 32, (width - 146) / 32), 3, 9);
        size = scale * 32;
        left = (width - size - 142) / 2;
        top = (height - size) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void removed() {
        draft = Arrays.equals(image, source.pixels()) ? null : new Draft(source, image.clone());
    }

    private int cell(double x, double y) {
        return x < left || y < top || x >= left + size || y >= top + size ? -1 :
            (int)((y - top) / scale) * 32 + (int)((x - left) / scale);
    }

    private void remember() {
        undo.push(image.clone());
        if (undo.size() > 64) undo.removeLast();
        replace = false;
    }

    private void paint(int index) {
        if (index < 0) { last = -1; return; }
        int from = last < 0 ? index : last;
        int dx = index % 32 - from % 32, dy = index / 32 - from / 32;
        int length = Math.max(1, Math.max(Math.abs(dx), Math.abs(dy)));
        for (int i = 0; i <= length; i++) {
            int bit = from + Math.round((float)dx * i / length) + 32 * Math.round((float)dy * i / length);
            if (tool == 0) image[bit >> 3] |= (byte)(1 << (bit & 7));
            else image[bit >> 3] &= (byte)~(1 << (bit & 7));
        }
        last = index;
    }

    private void undo() {
        if (!undo.isEmpty()) image = undo.pop();
        replace = false;
    }

    private boolean ready() {
        int cost = Syllabary.price(image);
        return cost > 0 && cost <= source.ink() && (!Arrays.equals(source.pixels(), image)
            || source.status().equals("Circle changed"));
    }

    private void encode() {
        if (!ready()) return;
        if (Syllabary.price(source.pixels()) != 0 && !replace) {
            replace = true;
            return;
        }
        PacketDistributor.sendToServer(new SyllabaryPacket.Encode(source.pos(), source.revision(), image.clone()));
        onClose();
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        int at = cell(x, y);
        if (at >= 0 && button < 2) {
            remember();
            tool = button;
            cursor = at;
            paint(at);
            return true;
        }
        if (button == 0 && x >= left + size + 14 && x < left + size + 138) {
            if (y >= top + size - 21 && y < top + size) encode();
            else if (y >= top + size - 43 && y < top + size - 24) {
                if (x < left + size + 76) undo();
                else { remember(); Arrays.fill(image, (byte)0); }
            }
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (button != tool) return false;
        paint(cell(x, y));
        if (last >= 0) cursor = last;
        return true;
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        last = tool = -1;
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (key == GLFW.GLFW_KEY_Z && hasControlDown()) { undo(); return true; }
        if (key == GLFW.GLFW_KEY_ENTER) { encode(); return true; }
        if (key >= GLFW.GLFW_KEY_RIGHT && key <= GLFW.GLFW_KEY_UP) {
            if (cursor < 0) cursor = 0;
            int x = cursor % 32, y = cursor / 32;
            if (key == GLFW.GLFW_KEY_LEFT) x--;
            if (key == GLFW.GLFW_KEY_RIGHT) x++;
            if (key == GLFW.GLFW_KEY_UP) y--;
            if (key == GLFW.GLFW_KEY_DOWN) y++;
            cursor = Math.clamp(x, 0, 31) + Math.clamp(y, 0, 31) * 32;
            return true;
        }
        if (key == GLFW.GLFW_KEY_SPACE || key == GLFW.GLFW_KEY_BACKSPACE) {
            remember();
            if (cursor < 0) cursor = 0;
            tool = key == GLFW.GLFW_KEY_SPACE ? 0 : 1;
            paint(cursor);
            last = tool = -1;
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    private void button(GuiGraphics g, int x, int y, int w, String label, boolean active, int mx, int my) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 19;
        g.fill(x, y, x + w, y + 19, !active ? 0xff222831 : hover ? 0xff236764 : 0xff30434b);
        g.drawCenteredString(font, label, x + w / 2, y + 6, active ? 0xffe5fffa : 0xff8b959e);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        int x = left + size + 14, bottom = top + size;
        g.fill(0, 0, width, height, 0x99060a10);
        g.fill(left - 10, top - 23, x + 134, bottom + 23, 0xff161c25);
        g.fill(left - 10, top - 23, x + 134, top - 22, 0xffbd975c);
        g.drawString(font, title, left, top - 16, 0xffffdd97);
        g.drawString(font, "32 × 32", left + size - 37, top - 16, 0xff9bb5be);
        g.fill(left, top, left + size, bottom, 0xff0b141c);
        for (int i = 0; i <= 32; i++) {
            int u = i * scale, line = i % 8 == 0 ? 0xff42606a : 0xff1d303a;
            g.fill(left + u, top, left + u + 1, bottom + 1, line);
            g.fill(left, top + u, left + size + 1, top + u + 1, line);
        }
        int preview = x + 46;
        g.fill(preview - 2, top - 2, preview + 34, top + 34, 0xff0b141c);
        for (int i = 0; i < 1024; i++) if (Syllabary.pixel(image, i)) {
            int px = left + i % 32 * scale, py = top + i / 32 * scale;
            g.fill(px, py, px + scale, py + scale, 0xff6af2e1);
            g.fill(preview + i % 32, top + i / 32, preview + i % 32 + 1, top + i / 32 + 1, 0xff6af2e1);
        }
        int hover = cell(mx, my);
        int selected = hover >= 0 ? hover : cursor;
        if (selected >= 0) g.renderOutline(left + selected % 32 * scale, top + selected / 32 * scale, scale, scale, 0xffffdd97);
        int cost = Syllabary.price(image);
        g.drawString(font, "Ink   " + cost + " / " + source.ink(), x, top + 41, cost > source.ink() ? 0xffff907a : 0xffffdd97);
        g.drawString(font, source.charge() + " R   ·   " + (16 << source.tier()) + " m", x, top + 54, 0xffb0d9dc);
        g.drawString(font, (1 << source.tier()) + " R / 10 s", x, top + 67, 0xffb0d9dc);
        if (size >= 145) {
            g.drawString(font, "Left   Draw", x, top + 88, 0xffb7c2c9);
            g.drawString(font, "Right   Erase", x, top + 100, 0xffb7c2c9);
        }
        button(g, x, bottom - 43, 60, "Undo", !undo.isEmpty(), mx, my);
        button(g, x + 64, bottom - 43, 60, "Clear", cost > 0, mx, my);
        button(g, x, bottom - 21, 124, replace ? "Replace Binding" : "Encode", ready(), mx, my);
        String status = replace ? "Existing copies will go dark." : source.status();
        g.drawString(font, font.plainSubstrByWidth(status, size + 138), left, bottom + 8, 0xffb0d9dc);
    }
}
