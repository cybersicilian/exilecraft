package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import com.cybersicilian.exile_core.ledger.client.ListSearch.Filter;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.client.settings.KeyModifier;
import org.lwjgl.glfw.GLFW;

/**
 * Every key binding as a list on a Ledger page, grouped by category: click one and press its new key (or a mouse
 * button; Escape leaves it unbound; a modifier pressed alone binds the modifier), right-click puts it back as it came.
 * Keys bound twice are written in red. The search line is ready to type in as soon as the page opens, and filters show
 * only the keys bound twice or the ones changed; the wheel scrolls the list.
 */
final class KeysPage {
    private static final int ROW = 10;

    private record Line(KeyMapping key, int y) {}

    private final List<Line> lines = new ArrayList<>();
    final ListSearch<KeyMapping> search = new ListSearch<>(tr("settings.keys_find"), k -> Component.translatable(k.getName()).getString() + " "
            + Component.translatable(k.getCategory()).getString() + " " + k.getTranslatedKeyMessage().getString(), 1);
    private KeyMapping choosing;
    private InputConstants.Key heldModifier = InputConstants.UNKNOWN;
    private int x, resetY;

    void draw(LedgerCtx c, int x) {
        this.x = x;
        int y = c.top();
        c.header(tr("settings.keys_list"), x);
        List<KeyMapping> all = Arrays.stream(Minecraft.getInstance().options.keyMappings).filter(KeysPage::listed).sorted().toList();
        int listTop = search.draw(c.g(), c.font(), x, y + 21, LedgerCtx.w(), all, List.of(
                new Filter<>("state", "clash", Items.FLINT_AND_STEEL, tr("settings.keys_clashing"), KeysPage::clash),
                new Filter<>("state", "changed", Items.NAME_TAG, tr("settings.keys_changed"), k -> !k.isDefault())), c.hot());
        search.focus(choosing == null);
        resetY = c.bottom() - 9;
        int listBottom = resetY - 3;

        lines.clear();
        int visible = (listBottom - listTop) / ROW;
        List<Object> rows = new ArrayList<>();   // category names (String) and keys, in order
        String cat = null;
        for (KeyMapping k : search.kept()) {
            if (!k.getCategory().equals(cat)) rows.add(cat = k.getCategory());
            rows.add(k);
        }
        int scroll = search.scroll().from(rows.size(), visible, x, listTop, LedgerCtx.w(), listBottom - listTop);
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
            String keyStr = c.font().plainSubstrByWidth(keyText.getString(), LedgerCtx.w() / 3);
            int kw = c.font().width(keyStr);
            c.text(Component.literal(c.font().plainSubstrByWidth(Component.translatable(k.getName()).getString(), LedgerCtx.w() - kw - 8)),
                    x + 3, ry, INK);
            c.right(keyStr, x + LedgerCtx.w(), ry, hover ? GOLD : colour);
            if (hover) c.g().fill(x + LedgerCtx.w() - kw, ry + 8, x + LedgerCtx.w(), ry + 9, GOLD);
            c.hot().add(x, ry - 1, LedgerCtx.w(), ROW - 1, null, List.of(Component.translatable(k.getName()),
                    tr(clash(k) ? "settings.key_clash" : "settings.key_tip").copy().withStyle(clash(k) ? ChatFormatting.RED : ChatFormatting.GRAY)));
        }
        search.scroll().arrows(c.g(), c.font(), x + LedgerCtx.w() - 40, resetY, visible, c.hot());
        Component reset = tr("settings.keys_reset");
        c.text(reset, x, resetY, RED_INK);
        c.hot().add(x, resetY - 1, c.font().width(reset), 10, null, List.of(tr("settings.keys_reset_tip")));
    }

    /** Every key but JEI's: its screens are off ({@code compat/jei}), so none of them does anything. */
    private static boolean listed(KeyMapping k) { return !k.getCategory().startsWith("jei.key.category"); }

    private static boolean clash(KeyMapping k) {
        if (k.isUnbound()) return false;
        for (KeyMapping o : Minecraft.getInstance().options.keyMappings) if (o != k && listed(o) && k.same(o)) return true;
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

    /** Keys go to a binding being chosen; true when the page took the key. */
    boolean keyPressed(int keyCode, int scanCode) {
        if (choosing != null) {
            InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
            if (keyCode == GLFW.GLFW_KEY_ESCAPE) bind(KeyModifier.NONE, InputConstants.UNKNOWN);
            else if (KeyModifier.isKeyCodeModifier(key)) heldModifier = key;   // wait: alone, or with a key?
            else bind(heldModifier == InputConstants.UNKNOWN ? KeyModifier.NONE : KeyModifier.getKeyModifier(heldModifier), key);
            return true;
        }
        return false;
    }

    boolean keyReleased(int keyCode, int scanCode) {
        if (choosing == null || heldModifier == InputConstants.UNKNOWN) return false;
        if (InputConstants.getKey(keyCode, scanCode).equals(heldModifier)) bind(KeyModifier.NONE, heldModifier);
        return true;
    }

    /** A key being chosen is not typed into the search. */
    boolean charTyped() { return choosing != null; }

    private void bind(KeyModifier modifier, InputConstants.Key key) {
        choosing.setKeyModifierAndCode(modifier, key);
        Minecraft.getInstance().options.setKey(choosing, key);
        done();
    }

    private void done() {
        choosing = null;
        heldModifier = InputConstants.UNKNOWN;
        search.reread();
        KeyMapping.resetMapping();
        Minecraft.getInstance().options.save();
    }

    /** Leaving the page drops a half-chosen binding. */
    void leave() {
        choosing = null;
        heldModifier = InputConstants.UNKNOWN;
    }
}
