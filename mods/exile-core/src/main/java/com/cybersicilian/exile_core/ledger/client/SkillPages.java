package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.BRASS;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAGE_W;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_EDGE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.bestiary.client.BestiaryPage;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;

/**
 * The Ledger's skill pages, discovery first (Ian, 2026-11-29): the Growth spread deals the level-up draft (three stat
 * boosts and up to three perks or feats; keep two), and each area lists only the skills you have trained, each with
 * the perks you took or glimpsed and the unlocks you have reached. No tree, no list of what is still to find.
 */
final class SkillPages {
    /** Where a page draws and how it answers: the book's pages, its hotspots and its sends. */
    record Ctx(GuiGraphics g, Font font, LedgerView view, int lx, int rx, int top, int bottom, int mouseX, int mouseY,
               BestiaryPage.Hot hot, Consumer<String> keep, Consumer<String> legendary) {}

    private static final int W = PAGE_W - 6;
    /** The cards picked on the Growth spread, oldest first, until they are written in. */
    private final List<String> picked = new ArrayList<>();
    private List<String> pickedFrom = List.of();

    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    static Component skillName(Skill s) { return com.cybersicilian.exile_core.skills.SkillTable.name(s.id()); }

    // ---- Growth: the level-up draft ---------------------------------------------------------------------------

    void draft(Ctx c) {
        List<LedgerView.Card> offer = c.view().offer();
        List<String> keys = offer.stream().map(LedgerView.Card::key).toList();
        if (!keys.equals(pickedFrom)) {   // a new offer on the table clears the last one's picks
            picked.clear();
            pickedFrom = keys;
        }
        int y = c.top();
        LedgerInk.header(c.g(), c.font(), tr("draft.title", c.view().character().level()), c.lx(), y);
        y += 20;
        if (offer.isEmpty()) {
            y = LedgerInk.wrap(c.g(), c.font(), tr("draft.none"), c.lx(), y, W, FADED) + 6;
            feats(c, c.rx(), c.top());
            return;
        }
        int waiting = c.view().character().drafts();
        y = LedgerInk.wrap(c.g(), c.font(), tr(waiting > 1 ? "draft.how_more" : "draft.how", waiting), c.lx(), y, W, FADED) + 4;
        for (LedgerView.Card card : offer) if (card.attribute()) y = stat(c, card, c.lx(), y) + 3;

        int need = Math.min(Draft.PICKS, offer.size());
        boolean ready = picked.size() == need;
        Component keep = tr(ready ? "draft.keep" : "draft.pick_more", need - picked.size());
        int by = c.bottom() - 12;
        if (ready) {
            int bw = c.font().width(keep) + 8;
            c.g().fill(c.lx(), by - 2, c.lx() + bw, by + 10, LedgerScreen.BRASS_DARK);
            c.g().fill(c.lx() + 1, by - 1, c.lx() + bw - 1, by + 9, BRASS);
            LedgerInk.text(c.g(), c.font(), keep, c.lx() + 4, by, 0xFF2A1A0A);
            c.hot().add(c.lx(), by - 2, bw, 12, () -> c.keep().accept(String.join(",", picked)), List.of(tr("draft.keep_tip")));
        } else {
            LedgerInk.text(c.g(), c.font(), keep, c.lx(), by, FADED);
        }

        int ry = c.top();
        LedgerInk.header(c.g(), c.font(), tr("draft.found"), c.rx(), ry);
        ry += 20;
        boolean any = false;
        for (LedgerView.Card card : offer) {
            if (card.attribute()) continue;
            ry = perk(c, card, c.rx(), ry) + 4;
            any = true;
        }
        if (!any) LedgerInk.wrap(c.g(), c.font(), tr("draft.no_perks"), c.rx(), ry, W, FADED);
    }

    private void toggle(String key) {
        if (!picked.remove(key)) {
            picked.add(key);
            if (picked.size() > Draft.PICKS) picked.remove(0);
        }
    }

    /** A stat card: the attribute, what one more gives, and how many you have. Returns the y under it. */
    private int stat(Ctx c, LedgerView.Card card, int x, int y) {
        int h = 21;
        boolean on = picked.contains(card.key());
        box(c, x, y, h, on);
        Component name = Component.translatable("exile_core.attribute." + card.id());
        LedgerInk.text(c.g(), c.font(), name, x + 3, y + 2, on ? GOLD : INK);
        int idx = com.cybersicilian.exile.rules.Attribute.byId(card.id()).map(Enum::ordinal).orElse(0);
        LedgerInk.right(c.g(), c.font(), Integer.toString(c.view().character().attributes()[idx]), x + W - 3, y + 2, FADED);
        LedgerInk.text(c.g(), c.font(), tr("attribute." + card.id()), x + 3, y + 11, FADED);
        c.hot().add(x, y, W, h, () -> toggle(card.key()), List.of(name.copy().withStyle(ChatFormatting.GOLD),
                tr("attribute." + card.id()), tr(on ? "draft.unpick" : "draft.pick").copy().withStyle(ChatFormatting.GRAY)));
        return y + h;
    }

    /** A perk or feat card: icon, name, whose it is, what it does. Returns the y under it. */
    private int perk(Ctx c, LedgerView.Card card, int x, int y) {
        Skill skill = card.skill().isEmpty() ? null : Skill.byId(card.skill()).orElse(null);
        List<net.minecraft.util.FormattedCharSequence> lines = c.font().split(Component.literal(card.text()), W - 22);
        int h = Math.max(30, 22 + lines.size() * c.font().lineHeight);
        boolean on = picked.contains(card.key());
        box(c, x, y, h, on);
        LedgerInk.icon(c.g(), card.id(), card.icon(), skill, x + 2, y + 2);
        LedgerInk.text(c.g(), c.font(), Component.literal(card.name()), x + 21, y + 2, on ? GOLD : INK);
        Component whose = skill != null ? skillName(skill) : tr("draft.feat");
        LedgerInk.text(c.g(), c.font(), whose, x + 21, y + 11, FADED);
        if (card.fresh()) LedgerInk.right(c.g(), c.font(), "✧", x + W - 3, y + 2, RESONANT);
        int ly = y + 21;
        for (var line : lines) {
            c.g().drawString(c.font(), line, x + 21, ly, INK, false);
            ly += c.font().lineHeight;
        }
        List<Component> tip = new ArrayList<>();
        tip.add(Component.literal(card.name()).withStyle(ChatFormatting.GOLD));
        tip.add(Component.literal(card.text()));
        if (card.fresh()) tip.add(tr("draft.fresh").copy().withStyle(ChatFormatting.AQUA));
        tip.add(tr(on ? "draft.unpick" : "draft.pick").copy().withStyle(ChatFormatting.GRAY));
        c.hot().add(x, y, W, h, () -> toggle(card.key()), tip);
        return y + h;
    }

    private static void box(Ctx c, int x, int y, int h, boolean on) {
        c.g().fill(x, y, x + W, y + h, on ? GOLD : PAPER_EDGE);
        c.g().fill(x + 1, y + 1, x + W - 1, y + h - 1, on ? 0xFFF2E2B0 : PAPER_SHADE);
    }

    /** The feats you hold, and the ones you were dealt and passed over. */
    private void feats(Ctx c, int x, int y) {
        LedgerInk.header(c.g(), c.font(), tr("feats"), x, y);
        y += 20;
        if (c.view().feats().isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr("feats_none"), x, y, W, FADED);
            return;
        }
        for (LedgerView.FeatLine f : c.view().feats()) {
            if (y > c.bottom() - 16) break;
            y = line(c, f.id(), f.name(), f.text(), f.icon(), null, f.taken(), x, y);
        }
    }

    /** One perk or feat you hold (ink) or glimpsed (faded), with its icon. Returns the next y. */
    private static int line(Ctx c, String id, String name, String text, String icon, Skill skill, boolean taken, int x, int y) {
        LedgerInk.icon(c.g(), id, icon, skill, x, y);
        if (!taken) c.g().fill(x, y, x + 16, y + 16, 0x88EADCB8);
        LedgerInk.text(c.g(), c.font(), Component.literal(name), x + 19, y + 4, taken ? INK : FADED);
        c.hot().add(x, y, W, 17, null, List.of(Component.literal(name).withStyle(taken ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                Component.literal(text), tr(taken ? "taken" : "glimpsed").copy().withStyle(ChatFormatting.GRAY)));
        return y + 18;
    }

    // ---- An area: the skills you have found -------------------------------------------------------------------

    /** The area's found skills down the left page, the hovered one on the right. Returns the skill now in focus. */
    Skill area(Ctx c, Skill.Area area, Skill focus, Consumer<Skill> open) {
        int x = c.lx(), y = c.top();
        LedgerInk.header(c.g(), c.font(), tr("area." + area.id()), x, y);
        y += 18;
        y = LedgerInk.wrap(c.g(), c.font(), tr("area." + area.id() + ".blurb"), x, y, W, FADED) + 3;
        List<LedgerView.SkillPage> found = c.view().skills().stream().filter(p -> p.skill().area() == area).toList();
        if (found.isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr("area.none_yet"), x, y + 4, W, FADED);
            return focus;
        }
        if (focus == null || focus.area() != area || c.view().skill(focus) == null) focus = found.get(0).skill();
        int row = Math.min(19, (c.bottom() - y) / Math.max(1, found.size()));
        for (LedgerView.SkillPage p : found) {
            boolean hover = c.mouseX() >= x - 2 && c.mouseX() < x + PAGE_W - 4 && c.mouseY() >= y - 2 && c.mouseY() < y + row - 2;
            if (hover) {
                focus = p.skill();
                c.g().fill(x - 2, y - 2, x + PAGE_W - 4, y + row - 2, PAPER_SHADE);
            }
            LedgerInk.text(c.g(), c.font(), skillName(p.skill()), x, y, INK);
            String lvl = Integer.toString(p.level());
            LedgerInk.right(c.g(), c.font(), lvl, x + PAGE_W - 8, y, INK);
            if (p.legendary() > 0) {
                LedgerInk.right(c.g(), c.font(), "★".repeat(Math.min(3, p.legendary())), x + PAGE_W - 12 - c.font().width(lvl), y, GOLD);
            }
            LedgerInk.bar(c.g(), x, y + 10, PAGE_W - 8, 3, p.fraction(), RESONANT);
            Skill target = p.skill();
            c.hot().add(x - 2, y - 2, PAGE_W - 2, row, () -> open.accept(target), null);
            y += row;
        }
        LedgerView.SkillPage p = c.view().skill(focus);
        x = c.rx();
        y = c.top();
        LedgerInk.header(c.g(), c.font(), skillName(focus), x, y);
        y = summary(c, p, x, y + 20) + 3;
        LedgerInk.text(c.g(), c.font(), tr("perks_taken", p.taken()), x, y, INK);
        LedgerInk.wrap(c.g(), c.font(), tr("click_for_skill"), x, Math.max(y + 12, c.bottom() - 18), W, FADED);
        return focus;
    }

    /** Level, XP, how it trains, and its bonuses now. Returns the next y. */
    private static int summary(Ctx c, LedgerView.SkillPage p, int x, int y) {
        LedgerInk.text(c.g(), c.font(), tr("skill_level", p.level(), num(p.xp() - p.from()), num(p.to() - p.from())), x, y, INK);
        y += 10;
        LedgerInk.bar(c.g(), x, y, W, 4, p.fraction(), RESONANT);
        y += 8;
        if (!p.trainedBy().isEmpty()) y = LedgerInk.wrap(c.g(), c.font(), tr("trained_by", p.trainedBy()), x, y, W, FADED);
        if (!p.stations().isEmpty() && !p.stations().equalsIgnoreCase("none")) {
            y = LedgerInk.wrap(c.g(), c.font(), tr("stations", p.stations()), x, y, W, FADED);
        }
        for (LedgerView.Bonus b : p.bonuses()) y = LedgerInk.wrap(c.g(), c.font(), Component.literal(b.value() + " " + b.text()), x, y, W, 0xFF3E6A2A);
        return y;
    }

    private static String num(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

    // ---- One skill: what you know of it -----------------------------------------------------------------------

    void skill(Ctx c, Skill s, Runnable back) {
        LedgerView.SkillPage p = c.view().skill(s);
        if (p == null) {
            back.run();
            return;
        }
        int x = c.lx(), y = c.top();
        Component title = p.legendary() > 0 ? skillName(s).copy().append(" " + "★".repeat(Math.min(3, p.legendary()))) : skillName(s);
        LedgerInk.header(c.g(), c.font(), title, x, y);
        y = summary(c, p, x, y + 20) + 3;
        LedgerInk.text(c.g(), c.font(), tr("unlocks"), x, y, INK);
        y += 10;
        for (LedgerView.Unlock u : p.unlocks()) {
            if (y > c.bottom() - 30) break;
            y = LedgerInk.wrap(c.g(), c.font(), Component.literal("✓ " + u.level() + "  " + u.text()), x, y, W, INK);
        }
        if (p.nextUnlock() > 0 && y < c.bottom() - 30) LedgerInk.wrap(c.g(), c.font(), tr("more_with_practice"), x, y + 1, W, FADED);
        if (p.canLegendary()) {
            Component leg = tr("make_legendary");
            LedgerInk.text(c.g(), c.font(), leg, x, c.bottom() - 20, GOLD);
            c.hot().add(x, c.bottom() - 21, c.font().width(leg), 10, () -> c.legendary().accept(s.id()), List.of(tr("legendary_tip")));
        }
        Component backLine = tr("back", tr("area." + s.area().id()));
        LedgerInk.text(c.g(), c.font(), backLine, x, c.bottom() - 9, FADED);
        c.hot().add(x, c.bottom() - 10, c.font().width(backLine), 10, back, null);

        x = c.rx();
        y = c.top();
        LedgerInk.header(c.g(), c.font(), tr("perks"), x, y);
        y += 20;
        if (p.perks().isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr("perks_none"), x, y, W, FADED);
            return;
        }
        for (LedgerView.PerkLine l : p.perks()) {
            if (y > c.bottom() - 16) break;
            y = line(c, l.id(), l.name(), l.text(), l.icon(), s, l.taken(), x, y);
        }
    }
}
