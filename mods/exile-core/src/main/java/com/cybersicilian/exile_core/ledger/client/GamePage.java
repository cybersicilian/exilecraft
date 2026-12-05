package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.InkLine.head;
import static com.cybersicilian.exile_core.ledger.client.InkLine.opt;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.language.LanguageInfo;
import net.minecraft.client.resources.language.LanguageManager;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundChangeDifficultyPacket;
import net.minecraft.network.protocol.game.ServerboundLockDifficultyPacket;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.player.PlayerModelPart;

/**
 * The Game spread. Left: the world's difficulty as four words, the one in force circled, with a padlock drawn beside it
 * (in your own world; a second click on the open lock, "for good?", locks it, as vanilla's lock button asks first); the
 * skin's layers and main hand; the online switches. Right: every language the game has, with a search line, the one in
 * use circled, and the font switches under them. Choosing a language reloads the game's text, as vanilla's screen does.
 */
final class GamePage {
    private static final int ROW = 10;
    private final InkFlow flow;
    final ListSearch<Map.Entry<String, LanguageInfo>> search = new ListSearch<>(tr("settings.language_find"),
            e -> e.getValue().name() + " " + e.getValue().region() + " " + e.getKey(), 1);
    private List<InkLine> lines;
    /** The open padlock was clicked once: the next click locks the difficulty. */
    private boolean asking;

    GamePage(InkFlow flow) { this.flow = flow; }

    void turned() {
        lines = null;
        asking = false;
    }

    void draw(LedgerCtx c) {
        c.header(tr("settings.game"), c.lx());
        int y = difficulty(c, c.lx(), c.top() + 21);
        if (lines == null) lines = lines();
        flow.write(c, c.lx(), y, lines, 0);
        languages(c, c.rx());
    }

    private static List<InkLine> lines() {
        Options o = Minecraft.getInstance().options;
        List<InkLine> out = new ArrayList<>(List.of(head("skin")));
        for (PlayerModelPart part : PlayerModelPart.values()) {
            out.add(opt(OptionInstance.createBoolean("options.modelPart." + part.getId(), o.isModelPartEnabled(part),
                    on -> o.toggleModelPart(part, on))));
        }
        out.addAll(List.of(opt(o.mainHand()), head("online"), opt(o.realmsNotifications()), opt(o.allowServerListing()),
                opt(o.telemetryOptInExtra())));
        return out;
    }

    // ---- Difficulty -----------------------------------------------------------------------------------------------

    /** The difficulty's words and padlock, in a world; returns the y under them. */
    private int difficulty(LedgerCtx c, int x, int y) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return y;
        boolean locked = mc.level.getLevelData().isDifficultyLocked();
        boolean mine = mc.hasSingleplayerServer() && !mc.level.getLevelData().isHardcore() && mc.getConnection() != null;
        boolean can = mine && !locked;
        c.text(Component.translatable("options.difficulty"), x, y, INK);
        y += 11;
        int wx = x;
        Difficulty now = mc.level.getDifficulty();
        for (Difficulty d : Difficulty.values()) {
            Component word = d.getDisplayName();
            int w = c.font().width(word);
            boolean on = d == now, hover = can && !on && c.mouseX() >= wx - 1 && c.mouseX() < wx + w + 1 && c.mouseY() >= y - 2 && c.mouseY() < y + 9;
            if (on) InkFlow.ring(c.g(), wx, y, w, can ? RED_INK : FADED);
            c.text(word, wx, y, on ? (can ? RED_INK : INK) : hover ? GOLD : FADED);
            c.hot().add(wx - 1, y - 2, w + 2, 11, can && !on ? () -> mc.getConnection().send(new ServerboundChangeDifficultyPacket(d)) : null,
                    List.of(d.getInfo()));
            wx += w + 5;
        }
        if (mine) padlock(c, wx + 2, y - 1, locked, mc);
        return y + 15;
    }

    /** A padlock in ink: shut once locked; open, it locks on a second click. */
    private void padlock(LedgerCtx c, int x, int y, boolean locked, Minecraft mc) {
        GuiGraphics g = c.g();
        boolean hover = !locked && c.mouseX() >= x - 1 && c.mouseX() < x + 9 && c.mouseY() >= y - 1 && c.mouseY() < y + 11;
        int col = locked ? INK : asking ? RED_INK : hover ? GOLD : FADED;
        g.fill(x, y + 5, x + 8, y + 10, col);   // the body
        g.fill(x + 3, y + 6, x + 5, y + 8, PAPER);   // the keyhole
        int sx = locked ? x + 1 : x + 3;   // the shackle, swung up and over when open
        g.fill(sx, y + 1, sx + 6, y + 2, col);
        g.fill(sx, y + 2, sx + 1, y + (locked ? 5 : 3), col);
        g.fill(sx + 5, y + 2, sx + 6, y + 5, col);
        if (locked) {
            c.hot().add(x - 1, y - 1, 10, 12, null, List.of(tr("settings.difficulty_locked")));
            return;
        }
        if (asking) c.text(tr("settings.difficulty_lock_ask"), x + 12, y + 2, RED_INK);
        c.hot().add(x - 1, y - 1, asking ? 12 + c.font().width(tr("settings.difficulty_lock_ask")) : 10, 12, () -> {
            if (!asking) {
                asking = true;
                return;
            }
            asking = false;
            if (mc.getConnection() != null) mc.getConnection().send(new ServerboundLockDifficultyPacket(true));
        }, List.of(tr("settings.difficulty_lock"), Component.translatable("difficulty.lock.question", mc.level.getDifficulty().getDisplayName())));
    }

    // ---- Languages ------------------------------------------------------------------------------------------------

    private void languages(LedgerCtx c, int x) {
        Minecraft mc = Minecraft.getInstance();
        LanguageManager lm = mc.getLanguageManager();
        c.header(tr("settings.language"), x);
        int w = LedgerCtx.w();
        List<Map.Entry<String, LanguageInfo>> all = new ArrayList<>(lm.getLanguages().entrySet());
        int top = search.draw(c.g(), c.font(), x, c.top() + 21, w, all, List.of(), c.hot());
        search.focus(true);
        int fontLines = 2 * OptionInk.LINE;
        int bottom = c.bottom() - fontLines - 2;
        List<Map.Entry<String, LanguageInfo>> kept = search.kept();
        int visible = Math.max(1, (bottom - top) / ROW);
        int from = search.scroll().from(kept.size(), visible, x, top, w, bottom - top);
        int y = top;
        for (int i = from; i < kept.size() && y + ROW <= bottom + 1; i++, y += ROW) {
            String code = kept.get(i).getKey();
            Component name = kept.get(i).getValue().toComponent();
            boolean on = code.equals(lm.getSelected());
            boolean hover = !on && c.mouseX() >= x && c.mouseX() < x + w && c.mouseY() >= y - 1 && c.mouseY() < y + ROW - 1;
            String s = c.font().plainSubstrByWidth(name.getString(), w - 12);
            InkFlow.bullet(c.g(), x, y + 1, on, hover);
            c.text(Component.literal(s), x + 9, y, on ? RED_INK : hover ? GOLD : INK);
            if (on) InkFlow.ring(c.g(), x + 7, y, c.font().width(s) + 4, RED_INK);
            c.hot().add(x, y - 1, w, ROW - 1, on ? null : () -> choose(code), null);
        }
        Options o = mc.options;
        flow.write(c, x, c.bottom() - fontLines + 2, List.of(opt(o.forceUnicodeFont()), opt(o.japaneseGlyphVariants())), 0);
    }

    /** What vanilla's language screen does on Done. */
    private static void choose(String code) {
        Minecraft mc = Minecraft.getInstance();
        if (code.equals(mc.getLanguageManager().getSelected())) return;
        mc.getLanguageManager().setSelected(code);
        mc.options.languageCode = code;
        mc.reloadResourcePacks();
        mc.options.save();
    }
}
