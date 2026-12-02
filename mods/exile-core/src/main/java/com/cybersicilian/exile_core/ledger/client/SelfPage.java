package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RED_INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.num;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile_core.compat.resonance.ResonancePool;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_core.purse.client.PurseClient;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * The Self page: who you are on the left (level, the choices waiting, background, trait and flaw), and what you have
 * made of yourself on the right, the attribute picks set out as a table (picks, and what they give in all), then the
 * body's Resonance and the purse at the foot (#1503: tables, not prose).
 */
final class SelfPage {
    private static final int RES_H = 16, PURSE_H = 18;
    private int resSeen = -1, resDelta;
    private long resUntil;

    void draw(LedgerCtx c, Runnable toDraft) {
        LedgerView.Self s = c.view().character();
        left(c, s, toDraft);
        int y = attributes(c, s, c.rx(), c.top());
        int foot = Math.max(y + 6 + RES_H, c.bottom() - PURSE_H);
        resonance(c, c.rx(), foot - RES_H);
        purse(c, c.rx(), foot);
    }

    private void left(LedgerCtx c, LedgerView.Self s, Runnable toDraft) {
        int x = c.lx(), y = c.top();
        c.header(Minecraft.getInstance().player.getName().copy(), x);
        y += 20;
        c.text(tr("character_level", s.level()), x, y, INK);
        y += 11;
        boolean capped = s.to() <= s.from();
        float f = capped ? 1f : (float) ((s.xp() - s.from()) / (s.to() - s.from()));
        LedgerInk.bar(c.g(), x, y, w(), 5, f, RESONANT);
        c.hot().add(x, y - 2, w(), 8, null, List.of(capped ? tr("character_max")
                        : tr("character_xp", num(s.xp() - s.from()), num(s.to() - s.from()), s.level() + 1),
                tr("character_how").copy().withStyle(ChatFormatting.GRAY)));
        y += 10;
        c.text(s.drafts() > 0 ? tr("drafts_waiting", s.drafts()) : tr("drafts_none"), x, y, s.drafts() > 0 ? GOLD : INK);
        c.hot().add(x, y - 1, w(), 10, toDraft, List.of(tr("to_draft")));
        y += 16;

        if (s.background() == null) {
            backgrounds(c, x, y);
            return;
        }
        c.text(tr("background", s.background()), x, y, INK);
        y += 11;
        y = c.wrap(tr("trait", s.trait()), x, y, 0xFF3E6A2A);
        MutableComponent flaw = tr("flaw", s.flaw()).copy();
        if (s.flawOff()) flaw.withStyle(ChatFormatting.STRIKETHROUGH);
        y = c.wrap(flaw, x, y, s.flawOff() ? FADED : RED_INK);
        if (!s.ownFlaws().isEmpty()) y = c.wrap(tr("own_flaws", s.ownFlaws()), x, y, RED_INK);
        if (s.canBuyFlaw()) {
            y += 3;
            Component buy = tr("buy_flaw");
            c.text(buy, x, y, GOLD);
            c.hot().add(x, y - 1, c.font().width(buy), 10, () -> c.send().accept(Ledger.Action.FLAW, ""), List.of(tr("buy_flaw_tip")));
        }
    }

    /** No background yet: the list to choose from, each one's head start, trait and flaw on hover. */
    private static void backgrounds(LedgerCtx c, int x, int y) {
        c.text(tr("choose_background"), x, y, GOLD);
        y += 11;
        for (LedgerView.BackgroundLine b : c.view().backgrounds()) {
            if (y > c.bottom() - 10) break;
            c.text(Component.literal("• " + b.name()), x, y, INK);
            String[] head = b.headStart().split(",");   // none listed: they are drawn at random
            c.hot().add(x, y - 1, w(), 10, () -> c.send().accept(Ledger.Action.BACKGROUND, b.id()), List.of(
                    Component.literal(b.name()).withStyle(ChatFormatting.GOLD),
                    head.length > 1 ? tr("head_start", skillName(head[0]), skillName(head[1])) : tr("head_start_drawn"),
                    tr("trait", b.trait()).copy().withStyle(ChatFormatting.GREEN),
                    tr("flaw", b.flaw()).copy().withStyle(ChatFormatting.RED),
                    tr("choose_once").copy().withStyle(ChatFormatting.GRAY)));
            y += 10;
        }
    }

    /** The attribute table in icons and figures: a row each, its picks and what they give in all, the words on hover
     * (docs/feedback.md § Icons before words); returns the y under it. */
    private static int attributes(LedgerCtx c, LedgerView.Self s, int x, int y) {
        c.header(tr("attributes"), x);
        y += 20;
        int picksX = x + 18, givesX = x + 46;
        c.text(tr("attr_col.picks"), picksX, y, FADED);
        c.text(tr("attr_col.gives"), givesX, y, FADED);
        y += 10;
        c.g().fill(x, y, x + w(), y + 1, PAPER_EDGE);
        y += 4;
        for (Attribute a : Attribute.values()) {
            Component name = Component.translatable("exile_core.attribute." + a.id());
            Component gives = switch (a) {
                case VITALITY -> tr("attr_gives.vitality", s.limbBonus());
                case STAMINA -> tr("attr_gives.stamina", s.stamina(), s.carry());
                case FOCUS -> tr("attr_gives.focus", s.mana());
            };
            LedgerInk.attribute(c.g(), a, x, y);
            c.right(Integer.toString(s.attributes()[a.ordinal()]), picksX + 16, y + 4, INK);
            LedgerInk.gains(c.g(), c.font(), a, s.limbBonus(), s.stamina(), s.carry(), s.mana(), givesX, y, INK);
            c.hot().add(x, y, w(), 16, null, List.of(name.copy().withStyle(ChatFormatting.GOLD), tr("attribute." + a.id()),
                    tr("attr_col.gives").copy().append(": ").append(gives).withStyle(ChatFormatting.GRAY)));
            y += 17;
        }
        return y;
    }

    /**
     * The body's Resonance (#284), held over capacity in Resonant blue above the purse, read from {@link ResonancePool}
     * (the client's synced bar). A change while the Ledger is open is pencilled beside it for a few seconds and fades,
     * the way the HUD's gain ticker does. Nothing is drawn when no mod holds a bar.
     */
    private void resonance(LedgerCtx c, int x, int y) {
        var player = Minecraft.getInstance().player;
        int have = ResonancePool.amount(player), cap = ResonancePool.capacity(player);
        if (cap <= 0) return;
        long now = System.currentTimeMillis();
        if (resSeen >= 0 && have != resSeen) {
            resDelta = (now < resUntil ? resDelta : 0) + have - resSeen;
            resUntil = now + 3000;
        }
        resSeen = have;
        c.text(tr("resonance"), x, y, RESONANT);
        c.right(have + " / " + cap, x + w() - 2, y, RESONANT);
        LedgerInk.bar(c.g(), x, y + 10, w(), 3, have / (float) cap, RESONANT);
        if (now < resUntil && resDelta != 0) {
            int alpha = (int) Mth.clamp((resUntil - now) / 3000f * 255, 40, 255);
            String note = (resDelta > 0 ? "+" : "") + resDelta;
            c.g().drawString(c.font(), note, x + c.font().width(tr("resonance")) + 4, y,
                    (alpha << 24) | (resDelta > 0 ? RESONANT : RED_INK) & 0xFFFFFF, false);
        }
        c.hot().add(x, y - 1, w(), RES_H - 2, null, List.of(tr("resonance_tip").copy().withStyle(ChatFormatting.GRAY)));
    }

    /** The coin purse, diamonds first (#217): each count written beside its coin, never over it. */
    private static void purse(LedgerCtx c, int x, int y) {
        int width = w(), cell = (width - 4) / 4;
        long[] counts = PurseClient.counts();
        c.g().fill(x, y, x + width, y + PURSE_H, PurseClient.LEATHER_DARK);
        c.g().fill(x + 1, y + 1, x + width - 1, y + PURSE_H - 1, PurseClient.LEATHER);
        for (int i = 0; i < 4; i++) {
            int kind = 3 - i, cx = x + 2 + i * cell;
            ItemStack coin = Purse.coin(Purse.Kind.values()[kind], 1);
            if (coin.isEmpty()) continue;
            boolean none = counts[kind] == 0;
            c.g().renderItem(coin, cx, y + 1);
            if (none) c.g().fill(cx, y + 1, cx + 16, y + 17, 0x88402A18);
            String n = c.font().plainSubstrByWidth(counts[kind] > 99_999 ? "99,999+" : num(counts[kind]), cell - 20);
            c.g().drawString(c.font(), n, cx + 18, y + 5, none ? 0xFF8A7560 : 0xFFFFF0D0, false);
        }
        c.hot().add(x, y, width, PURSE_H, null,
                List.of(Component.translatable("exile_core.purse.title", PurseClient.format(Purse.ClientState.copper()))));
    }

    private static Component skillName(String id) { return com.cybersicilian.exile_core.skills.SkillTable.name(id); }
}
