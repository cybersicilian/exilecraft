package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.pageW;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/**
 * The Ledger's skill pages, discovery first (Ian, 2026-11-29): each area lists only the skills you have trained, each with
 * the perks you took or glimpsed and the unlocks you have reached. No tree, no list of what is still to find.
 */
final class SkillPages {
    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    static Component skillName(Skill s) { return com.cybersicilian.exile_core.skills.SkillTable.name(s.id()); }

    /** One perk or feat you hold (ink) or glimpsed (faded), with its icon. Returns the next y. */
    private static int line(LedgerCtx c, String id, String name, String text, String icon, Skill skill, boolean taken, int x, int y) {
        LedgerInk.icon(c.g(), id, icon, skill, x, y);
        if (!taken) c.g().fill(x, y, x + 16, y + 16, 0x88EADCB8);
        LedgerInk.text(c.g(), c.font(), Component.literal(name), x + 19, y + 4, taken ? INK : FADED);
        c.hot().add(x, y, w(), 17, null, List.of(Component.literal(name).withStyle(taken ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                Component.literal(text), tr(taken ? "taken" : "glimpsed").copy().withStyle(ChatFormatting.GRAY)));
        return y + 18;
    }

    // ---- An area: the skills you have found -------------------------------------------------------------------

    /** The area's found skills down the left page, the hovered one on the right. Returns the skill now in focus. */
    Skill area(LedgerCtx c, Skill.Area area, Skill focus, Consumer<Skill> open) {
        int x = c.lx(), y = c.top();
        LedgerInk.header(c.g(), c.font(), tr("area." + area.id()), x, y);
        y += 20;
        y = LedgerInk.wrap(c.g(), c.font(), tr("area." + area.id() + ".blurb"), x, y, w(), FADED) + 3;
        List<LedgerView.SkillPage> found = c.view().skills().stream().filter(p -> p.skill().area() == area).toList();
        if (found.isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr("area.none_yet"), x, y + 4, w(), FADED);
            return focus;
        }
        if (focus == null || focus.area() != area || c.view().skill(focus) == null) focus = found.get(0).skill();
        int row = Math.min(19, (c.bottom() - y) / Math.max(1, found.size()));
        for (LedgerView.SkillPage p : found) {
            boolean hover = c.mouseX() >= x - 2 && c.mouseX() < x + pageW() - 4 && c.mouseY() >= y - 2 && c.mouseY() < y + row - 2;
            if (hover) {
                focus = p.skill();
                c.g().fill(x - 2, y - 2, x + pageW() - 4, y + row - 2, PAPER_SHADE);
            }
            LedgerInk.text(c.g(), c.font(), skillName(p.skill()), x, y, INK);
            String lvl = Integer.toString(p.level());
            LedgerInk.right(c.g(), c.font(), lvl, x + pageW() - 8, y, INK);
            if (p.legendary() > 0) {
                LedgerInk.right(c.g(), c.font(), "★".repeat(Math.min(3, p.legendary())), x + pageW() - 12 - c.font().width(lvl), y, GOLD);
            }
            LedgerInk.bar(c.g(), x, y + 10, pageW() - 8, 3, p.fraction(), RESONANT);
            Skill target = p.skill();
            c.hot().add(x - 2, y - 2, pageW() - 2, row, () -> open.accept(target), null);
            y += row;
        }
        LedgerView.SkillPage p = c.view().skill(focus);
        x = c.rx();
        y = c.top();
        LedgerInk.header(c.g(), c.font(), skillName(focus), x, y);
        y = summary(c, p, x, y + 20) + 3;
        LedgerInk.text(c.g(), c.font(), tr("perks_taken", p.taken()), x, y, INK);
        return focus;
    }

    /** Level, XP, how it trains, and its bonuses now. Returns the next y. */
    private static int summary(LedgerCtx c, LedgerView.SkillPage p, int x, int y) {
        LedgerInk.text(c.g(), c.font(), tr("skill_level", p.level(), num(p.xp() - p.from()), num(p.to() - p.from())), x, y, INK);
        y += 10;
        LedgerInk.bar(c.g(), x, y, w(), 4, p.fraction(), RESONANT);
        y += 8;
        if (!p.trainedBy().isEmpty()) y = LedgerInk.wrap(c.g(), c.font(), tr("trained_by", p.trainedBy()), x, y, w(), FADED);
        if (!p.stations().isEmpty() && !p.stations().equalsIgnoreCase("none")) {
            y = LedgerInk.wrap(c.g(), c.font(), tr("stations", p.stations()), x, y, w(), FADED);
        }
        for (LedgerView.Bonus b : p.bonuses()) y = LedgerInk.wrap(c.g(), c.font(), bonus(b), x, y, w(), 0xFF3E6A2A);
        return y;
    }

    private static Component bonus(LedgerView.Bonus b) {
        String text = b.text().isEmpty() ? b.text() : Character.toUpperCase(b.text().charAt(0)) + b.text().substring(1);
        return Component.literal(text + ": " + b.value());
    }

    private static String num(double v) { return String.format(Locale.ROOT, "%,.0f", v); }

    // ---- One skill: what you know of it -----------------------------------------------------------------------

    void skill(LedgerCtx c, Skill s, Runnable back) {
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
            y = LedgerInk.wrap(c.g(), c.font(), Component.literal("✓ " + u.level() + "  " + u.text()), x, y, w(), INK);
        }
        if (p.nextUnlock() > 0 && y < c.bottom() - 30) LedgerInk.wrap(c.g(), c.font(), tr("more_with_practice"), x, y + 1, w(), FADED);
        if (p.canLegendary()) {
            Component leg = tr("make_legendary");
            LedgerInk.text(c.g(), c.font(), leg, x, c.bottom() - 20, GOLD);
            c.hot().add(x, c.bottom() - 21, c.font().width(leg), 10, () -> c.send().accept(Ledger.Action.LEGENDARY, s.id()), List.of(tr("legendary_tip")));
        }
        Component backLine = tr("back", tr("area." + s.area().id()));
        LedgerInk.text(c.g(), c.font(), backLine, x, c.bottom() - 9, FADED);
        c.hot().add(x, c.bottom() - 10, c.font().width(backLine), 10, back, null);

        x = c.rx();
        y = c.top();
        LedgerInk.header(c.g(), c.font(), tr("perks"), x, y);
        y += 20;
        if (p.perks().isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr("perks_none"), x, y, w(), FADED);
            return;
        }
        for (LedgerView.PerkLine l : p.perks()) {
            if (y > c.bottom() - 16) break;
            y = line(c, l.id(), l.name(), l.text(), l.icon(), s, l.taken(), x, y);
        }
    }
}
