package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile_core.skills.PerkGuide;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.tr;
import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/**
 * The Growth page, discovery first (Ian, 2026-11-29): the level-up draft on the left, three attributes side by side over
 * up to three perks or feats, the ones picked set in the two mounts at the foot; on the right everything kept so far, a
 * row of icons per skill, the glimpsed ones faded. No tree, no list of what is still to find.
 */
final class GrowthPage {
    private static final int CARD_H = 46, ICON = 18, NAME_W = 100;

    /** The cards picked, oldest first, until they are written in. */
    private final List<String> picked = new ArrayList<>();
    private List<String> pickedFrom = List.of();
    private final ListScroll scroll = new ListScroll();

    /** A perk or feat as the right page shows it. */
    private record Held(String id, String name, String text, boolean taken, PerkGuide.Guide guide) {}

    /** A line of the right page: whose perks these are (empty when the line above says), and up to a line of them. */
    private record Row(Component whose, Skill skill, List<Held> held) {}

    void draw(LedgerCtx c, Consumer<Skill> open) {
        List<LedgerView.Card> offer = c.view().offer();
        List<String> keys = offer.stream().map(LedgerView.Card::key).toList();
        if (!keys.equals(pickedFrom)) {   // a new offer on the table clears the last one's picks
            picked.clear();
            pickedFrom = keys;
        }
        LedgerView.Self s = c.view().character();
        c.header(tr(offer.isEmpty() ? "draft.level" : "draft.title", s.level()), c.lx());
        int y = SelfPage.xpBar(c, s, c.lx(), c.top() + 20, w()) + 6;
        if (offer.isEmpty()) c.wrap(tr("draft.none"), c.lx(), y, FADED);
        else {
            y = attributes(c, offer, c.lx(), y) + 5;
            int foot = c.bottom() - 22;
            perks(c, offer, c.lx(), y, foot - 4);
            foot(c, offer, c.lx(), foot);
        }
        held(c, open);
    }

    boolean scrolled(double mx, double my, double dy) { return scroll.scrolled(mx, my, dy); }

    /**
     * Picks or unpicks a card. A perk or feat toggles and takes the place of the one picked before it (one stat raise
     * is always kept). A stat cycles once, twice (the same stat may fill both mounts), then back to none.
     */
    private void toggle(String key) {
        if (Draft.isStat(key)) {
            if (count(key) >= Draft.PICKS) {
                picked.removeIf(key::equals);
                return;
            }
            if (picked.size() >= Draft.PICKS) picked.stream().filter(k -> !k.equals(key)).findFirst().ifPresent(picked::remove);
            picked.add(key);
            return;
        }
        if (picked.remove(key)) return;
        picked.removeIf(k -> !Draft.isStat(k));
        picked.add(key);
        if (picked.size() > Draft.PICKS) picked.remove(0);
    }

    private int count(String key) { return (int) picked.stream().filter(key::equals).count(); }

    // ---- The offer -------------------------------------------------------------------------------------------

    /** The attributes, side by side: the icon, what one more gives, how many are picked already; words on hover. */
    private int attributes(LedgerCtx c, List<LedgerView.Card> offer, int x, int y) {
        List<LedgerView.Card> cards = offer.stream().filter(LedgerView.Card::attribute).toList();
        if (cards.isEmpty()) return y;
        int cw = (w() - 4 * (cards.size() - 1)) / cards.size();
        for (LedgerView.Card card : cards) {
            int n = count(card.key());
            boolean on = n > 0;
            LedgerInk.slip(c.g(), x, y, cw, CARD_H, on);
            int left = x, width = cw, times = Math.max(1, n);
            Attribute.byId(card.id()).ifPresent(a -> {
                LedgerInk.attribute(c.g(), a, left + 5, y + 5);
                LedgerInk.text(c.g(), c.font(), Component.literal("×" + c.view().character().attributes()[a.ordinal()]), left + 24, y + 10, FADED);
                LedgerInk.gains(c.g(), c.font(), a, a.limbHealth * times, a.stamina * times, a.carry * times, a.mana * times,
                        left + 5, y + 25, on ? GOLD : INK);
            });
            Component name = Component.translatable("exile_core.attribute." + card.id());
            String hint = n == 0 ? "draft.pick" : n < Draft.PICKS ? "draft.again" : "draft.unpick";
            c.hot().add(x, y, cw, CARD_H, () -> toggle(card.key()), List.of(name.copy().withStyle(ChatFormatting.GOLD),
                    tr("attribute." + card.id()), tr(hint).copy().withStyle(ChatFormatting.GRAY)));
            x += width + 4;
        }
        return y + CARD_H;
    }

    /** The perks and feats, each on a slip; their words are cut to the room there is and whole on hover. */
    private void perks(LedgerCtx c, List<LedgerView.Card> offer, int x, int y, int bottom) {
        List<LedgerView.Card> cards = offer.stream().filter(card -> !card.attribute()).toList();
        if (cards.isEmpty()) {
            c.wrap(tr("draft.no_perks"), x, y, FADED);
            return;
        }
        int most = Math.max(0, ((bottom - y) / cards.size() - 4 - 25) / c.font().lineHeight);
        for (LedgerView.Card card : cards) y = perk(c, card, x, y, most) + 4;
    }

    /** A perk or feat's slip: icon, name, whose it is, what it does. Returns the y under it. */
    private int perk(LedgerCtx c, LedgerView.Card card, int x, int y, int most) {
        Skill skill = card.skill().isEmpty() ? null : Skill.byId(card.skill()).orElse(null);
        List<FormattedCharSequence> lines = c.font().split(Component.literal(card.text()), w() - 28);
        List<FormattedCharSequence> shown = lines.subList(0, Math.min(most, lines.size()));
        int h = 25 + shown.size() * c.font().lineHeight;
        boolean on = picked.contains(card.key());
        LedgerInk.slip(c.g(), x, y, w(), h, on);
        LedgerInk.perk(c.g(), card.id(), x + 4, y + 4);
        c.g().drawString(c.font(), c.font().plainSubstrByWidth(card.name(), w() - 38), x + 24, y + 4, on ? GOLD : INK, false);
        LedgerInk.text(c.g(), c.font(), skill != null ? SkillPages.skillName(skill) : tr("draft.feat"), x + 24, y + 13, FADED);
        if (card.fresh()) LedgerInk.right(c.g(), c.font(), "✧", x + w() - 5, y + 4, RESONANT);
        int ly = y + 22;
        for (FormattedCharSequence line : shown) {
            c.g().drawString(c.font(), line, x + 24, ly, INK, false);
            ly += c.font().lineHeight;
        }
        List<Component> tip = new ArrayList<>(List.of(Component.literal(card.name()).withStyle(ChatFormatting.GOLD), Component.literal(card.text())));
        PerkGuide.tip(tip, card.guide());
        if (card.fresh()) tip.add(tr("draft.fresh").copy().withStyle(ChatFormatting.AQUA));
        tip.add(tr(on ? "draft.unpick" : "draft.pick").copy().withStyle(ChatFormatting.GRAY));
        c.hot().add(x, y, w(), h, () -> toggle(card.key()), tip);
        return y + h;
    }

    /** The two mounts the picks are set in, and the button that writes them in once both are filled. */
    private void foot(LedgerCtx c, List<LedgerView.Card> offer, int x, int y) {
        int need = Math.min(Draft.PICKS, offer.size());
        int at = x;
        for (int i = 0; i < need; i++) {
            c.g().blitSprite(LedgerScreen.sprite("pick"), at, y, 20, 20);
            if (i < picked.size()) {
                String key = picked.get(i);
                int px = at, slot = i;
                offer.stream().filter(card -> card.key().equals(key)).findFirst().ifPresent(card -> {
                    if (card.attribute()) Attribute.byId(card.id()).ifPresent(a -> LedgerInk.attribute(c.g(), a, px + 2, y + 2));
                    else LedgerInk.perk(c.g(), card.id(), px + 2, y + 2);
                    c.hot().add(px, y, 20, 20, () -> picked.remove(slot), List.of(tr("draft.unpick")));
                });
            }
            at += 23;
        }
        boolean ready = picked.size() == need;
        Component keep = ready ? tr("draft.keep") : tr("draft.pick_more", need - picked.size());
        if (ready) {
            int bw = c.font().width(keep) + 14;
            LedgerInk.slip(c.g(), at + 2, y + 2, bw, 16, true);
            LedgerInk.text(c.g(), c.font(), keep, at + 9, y + 6, GOLD);
            c.hot().add(at + 2, y + 2, bw, 16, () -> c.send().accept(Ledger.Action.DRAFT, String.join(",", picked)), List.of(tr("draft.keep_tip")));
        } else LedgerInk.text(c.g(), c.font(), keep, at + 4, y + 6, FADED);
        int more = c.view().character().drafts() - 1;
        if (more > 0) c.right(tr("draft.more", more).getString(), x + w(), y + 6, GOLD);
    }

    // ---- What has been kept ----------------------------------------------------------------------------------

    /** Every perk and feat kept, a row per skill (its name opens its page), feats first; the glimpsed ones faded. */
    private void held(LedgerCtx c, Consumer<Skill> open) {
        int x = c.rx(), y = c.top() + 20;
        c.header(tr("draft.found"), x);
        List<Row> rows = rows(c, (w() - NAME_W) / ICON);
        if (rows.isEmpty()) {
            c.wrap(tr("draft.none_kept"), x, y, FADED);
            return;
        }
        int fits = Math.max(1, (c.bottom() - 11 - y) / (ICON + 3));
        int from = scroll.from(rows.size(), fits, x, y, w(), c.bottom() - y);
        scroll.arrows(c.g(), c.font(), x, c.bottom() - 9, fits, c.hot());
        for (Row r : rows.subList(from, Math.min(rows.size(), from + fits))) {
            if (!r.whose().getString().isEmpty()) {
                if (y > c.top() + 20) c.g().fill(x, y - 2, x + w(), y - 1, PAPER_EDGE);
                int indent = r.skill() == null ? 0 : 19;
                if (r.skill() != null) LedgerInk.skill(c.g(), r.skill(), x, y);
                String name = c.font().plainSubstrByWidth(r.whose().getString(), NAME_W - 6 - indent);
                LedgerInk.text(c.g(), c.font(), Component.literal(name), x + indent, y + 4, INK);
                if (r.skill() != null) c.hot().add(x, y, NAME_W - 4, ICON, () -> open.accept(r.skill()), List.of(tr("draft.open_skill", r.whose())));
            }
            int ix = x + NAME_W;
            for (Held h : r.held()) {
                LedgerInk.perk(c.g(), h.id(), ix, y);
                if (!h.taken()) c.g().fill(ix, y, ix + 16, y + 16, 0xA8EADCB8);
                List<Component> tip = new ArrayList<>(List.of(Component.literal(h.name()).withStyle(h.taken() ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                        Component.literal(h.text())));
                PerkGuide.tip(tip, h.guide());
                tip.add(tr(h.taken() ? "taken" : "glimpsed").copy().withStyle(ChatFormatting.GRAY));
                c.hot().add(ix, y, 16, 16, null, tip);
                ix += ICON;
            }
            y += ICON + 3;
        }
    }

    private static List<Row> rows(LedgerCtx c, int perLine) {
        List<Row> rows = new ArrayList<>();
        lines(rows, tr("feats"), null, c.view().feats().stream().map(f -> new Held(f.id(), f.name(), f.text(), f.taken(), PerkGuide.Guide.NONE)).toList(), perLine);
        for (LedgerView.SkillPage p : c.view().skills()) {
            lines(rows, SkillPages.skillName(p.skill()), p.skill(),
                    p.perks().stream().filter(LedgerView.PerkLine::known).map(l -> new Held(l.id(), l.name(), l.text(), l.taken(), l.guide())).toList(), perLine);
        }
        return rows;
    }

    /** One owner's perks over as many lines as they need, the kept ones first. */
    private static void lines(List<Row> rows, Component whose, Skill skill, List<Held> held, int perLine) {
        List<Held> all = held.stream().sorted(Comparator.comparing(h -> !h.taken())).toList();
        for (int i = 0; i < all.size(); i += perLine) {
            rows.add(new Row(i == 0 ? whose : Component.empty(), skill, all.subList(i, Math.min(all.size(), i + perLine))));
        }
    }
}
