package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/**
 * Every key binding as a list on a Ledger page, grouped by category: click one and press its new key (or a mouse
 * button; Escape leaves it unbound; a modifier pressed alone binds the modifier), right-click puts it back as it came.
 * Keys bound twice are written in red. Typing while the page is open pencils a filter under the heading (the arrow
 * keys still turn pages); the wheel scrolls the list.
 */
final class KeysPage {
    private static final int ROW = 10;

    private record Line(KeyMapping key, int y) {}

    private final List<Line> lines = new ArrayList<>();
    private String filter = "";
    private int scroll;
    private KeyMapping choosing;
    private InputConstants.Key heldModifier = InputConstants.UNKNOWN;
    private int listTop, listBottom, x, resetY;

    void draw(LedgerCtx c, int x) {
        this.x = x;
        int y = c.top();
        c.header(tr("settings.keys_list"), x);
        y += 18;
        Component find = filter.isEmpty() ? tr("settings.keys_find") : Component.literal(filter + "_");
        c.text(find, x, y, filter.isEmpty() ? FADED : INK);
        c.g().fill(x, y + 9, x + LedgerCtx.w(), y + 10, PAPER_EDGE);
        listTop = y + 13;
        resetY = c.bottom() - 9;
        listBottom = resetY - 3;

        List<KeyMapping> shown = matching();
        lines.clear();
        int visible = (listBottom - listTop) / ROW;
        List<Object> rows = new ArrayList<>();   // category names (String) and keys, in order
        String cat = null;
        for (KeyMapping k : shown) {
            if (!k.getCategory().equals(cat)) rows.add(cat = k.getCategory());
            rows.add(k);
        }
        scroll = Math.max(0, Math.min(scroll, rows.size() - visible));
        int ry = listTop;
        for (int i = scroll; i < rows.size() && ry + ROW <= listBottom + 1; i++, ry += ROW) {
            if (rows.get(i) instanceof String category) {
                c.text(Component.translatable(category), x, ry, FADED);
                continue;
            }
            KeyMapping k = (KeyMapping) rows.get(i);
            lines.add(new Line(k, ry));
            boolean hover = c.mouseX() >= x && c.mouseX() < x + LedgerCtx.w() && c.mouseY() >= ry - 1 && c.mouseY() < ry + ROW - 1;
            Component keyText = k == choosing ? Component.literal("> ? <") : k.getTranslatedKeyMessage();
            int colour = k == choosing ? GOLD : clash(k) ? RED_INK : k.isDefault() ? INK : 0xFF3E6A2A;
            String keyStr = c.font().plainSubstrByWidth(keyText.getString(), 54);
            int kw = c.font().width(keyStr);
            c.text(Component.literal(c.font().plainSubstrByWidth(Component.translatable(k.getName()).getString(), LedgerCtx.w() - kw - 8)),
                    x + 3, ry, INK);
            c.right(keyStr, x + LedgerCtx.w(), ry, hover ? GOLD : colour);
            if (hover) c.g().fill(x + LedgerCtx.w() - kw, ry + 8, x + LedgerCtx.w(), ry + 9, GOLD);
            c.hot().add(x, ry - 1, LedgerCtx.w(), ROW - 1, null, List.of(Component.translatable(k.getName()),
                    tr(clash(k) ? "settings.key_clash" : "settings.key_tip").copy().withStyle(clash(k) ? ChatFormatting.RED : ChatFormatting.GRAY)));
        }
        if (rows.size() > visible) {   // where in the list: a pencil mark in the margin
            int h = listBottom - listTop, mark = Math.max(6, h * visible / rows.size());
            int my = listTop + (h - mark) * scroll / Math.max(1, rows.size() - visible);
            c.g().fill(x - 4, my, x - 3, my + mark, PAPER_EDGE);
        }
        Component reset = tr("settings.keys_reset");
        c.text(reset, x, resetY, RED_INK);
        c.hot().add(x, resetY - 1, c.font().width(reset), 10, null, List.of(tr("settings.keys_reset_tip")));
    }

    private List<KeyMapping> matching() {
        KeyMapping[] all = Minecraft.getInstance().options.keyMappings.clone();
        Arrays.sort(all);
        String f = filter.toLowerCase(Locale.ROOT);
        List<KeyMapping> out = new ArrayList<>();
        for (KeyMapping k : all) {
            if (f.isEmpty() || Component.translatable(k.getName()).getString().toLowerCase(Locale.ROOT).contains(f)
                    || Component.translatable(k.getCategory()).getString().toLowerCase(Locale.ROOT).contains(f)
                    || k.getTranslatedKeyMessage().getString().toLowerCase(Locale.ROOT).contains(f)) out.add(k);
        }
        return out;
    }

    private static boolean clash(KeyMapping k) {
        if (k.isUnbound()) return false;
        for (KeyMapping o : Minecraft.getInstance().options.keyMappings) if (o != k && k.same(o)) return true;
        return false;
    }

    boolean click(double mx, double my, int button) {
        if (choosing != null) {   // a mouse button becomes the key
            bind(KeyModifier.NONE, InputConstants.Type.MOUSE.getOrCreate(button));
            return true;
        }
        if (mx >= x && mx < x + 80 && my >= resetY - 1 && my < resetY + 9 && button == 0) {
            for (KeyMapping k : Minecraft.getInstance().options.keyMappings) k.setToDefault();
            done();
            return true;
        }
        for (Line l : lines) {
            if (mx < x || mx >= x + LedgerCtx.w() || my < l.y - 1 || my >= l.y + ROW - 1) continue;
            if (button == 1) {
                l.key.setToDefault();
                done();
            } else {
                choosing = l.key;
            }
            return true;
        }
        return false;
    }

    boolean scrolled(double mx, double my, double dy) {
        if (mx < x - 6 || mx >= x + LedgerCtx.w() + 4 || my < listTop || my >= listBottom) return false;
        scroll -= (int) Math.signum(dy) * 3;
        return true;
    }

    /** Keys go to a binding being chosen, then to the filter; true when the page took the key. */
    boolean keyPressed(int keyCode, int scanCode) {
        if (choosing != null) {
            InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) bind(KeyModifier.NONE, InputConstants.UNKNOWN);
            else if (KeyModifier.isKeyCodeModifier(key)) heldModifier = key;   // wait: alone, or with a key?
            else bind(heldModifier == InputConstants.UNKNOWN ? KeyModifier.NONE : KeyModifier.getKeyModifier(heldModifier), key);
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_BACKSPACE && !filter.isEmpty()) {
            filter = filter.substring(0, filter.length() - 1);
            scroll = 0;
            return true;
        }
        return keyCode >= GLFW.GLFW_KEY_SPACE && keyCode <= GLFW.GLFW_KEY_GRAVE_ACCENT;   // typed below, in charTyped
    }

    boolean keyReleased(int keyCode, int scanCode) {
        if (choosing == null || heldModifier == InputConstants.UNKNOWN) return false;
        if (InputConstants.getKey(keyCode, scanCode).equals(heldModifier)) bind(KeyModifier.NONE, heldModifier);
        return true;
    }

    boolean charTyped(char ch) {
        if (choosing != null || Character.isISOControl(ch) || filter.length() >= 20) return choosing != null;
        filter += ch;
        scroll = 0;
        return true;
    }

    private void bind(KeyModifier modifier, InputConstants.Key key) {
        choosing.setKeyModifierAndCode(modifier, key);
        Minecraft.getInstance().options.setKey(choosing, key);
        done();
    }

    private void done() {
        choosing = null;
        heldModifier = InputConstants.UNKNOWN;
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Leaving the page drops a half-chosen binding. */
    void leave() {
        choosing = null;
        heldModifier = InputConstants.UNKNOWN;
    }
}
