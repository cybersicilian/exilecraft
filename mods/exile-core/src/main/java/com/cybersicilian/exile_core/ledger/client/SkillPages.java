package com.cybersicilian.exile_core.ledger.client;

import static com.cybersicilian.exile_core.ledger.client.LedgerCtx.w;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.FADED;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.GOLD;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.INK;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.PAPER_SHADE;
import static com.cybersicilian.exile_core.ledger.client.LedgerScreen.RESONANT;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ledger.Ledger;
import com.cybersicilian.exile_core.ledger.LedgerView;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * The Ledger's skill pages, discovery first (Ian, 2026-11-29): only the skills you have trained, under their superskills
 * (docs/progression/superskills.md) group by group, each with its unlocks by level (passive gains always shown, recipe
 * sets as silhouettes of what they make until reached) and a page of its perks, a row per branch: the ones you took or
 * glimpsed by their icons, the locked ones as silhouettes over the level they need (Ian, 2026-12-04). No list of the
 * skills still to find.
 */
final class SkillPages {
    private static Component tr(String key, Object... args) { return Component.translatable("exile_core.ledger." + key, args); }

    static Component skillName(Skill s) { return SkillTable.name(s.id()); }

    /** A perk cell's width, and a branch row's height: the icon and, under a locked one, its level. */
    private static final int CELL = 24, BRANCH = 29;

    /**
     * One perk as an icon, its words on hover (icons before words, 2026-12-02): one you hold in full colour, one you
     * were dealt and passed over faded, one still locked a silhouette with the skill level it needs under it.
     */
    private static void cell(LedgerCtx c, LedgerView.PerkLine l, int skillLevel, int x, int y) {
        if (l.known()) {
            LedgerInk.perk(c.g(), l.id(), x, y);
            if (!l.taken()) c.g().fill(x, y, x + 16, y + 16, 0x88EADCB8);
            List<Component> tip = new ArrayList<>(List.of(Component.literal(l.name()).withStyle(l.taken() ? ChatFormatting.GOLD : ChatFormatting.GRAY),
                    Component.literal(l.text())));
            com.cybersicilian.exile_core.skills.PerkGuide.tip(tip, l.guide());
            tip.add(tr(l.taken() ? "taken" : "glimpsed").copy().withStyle(ChatFormatting.GRAY));
            c.hot().add(x, y, 16, 16, null, tip);
            return;
        }
        LedgerInk.silhouette(c.g(), l.id(), x, y);
        boolean reached = skillLevel >= l.level();
        String figure = String.valueOf(l.level());
        LedgerInk.text(c.g(), c.font(), Component.literal(figure), x + 8 - c.font().width(figure) / 2, y + 18, reached ? INK : FADED);
        List<Component> tip = new ArrayList<>(List.of(tr("perk.locked").copy().withStyle(ChatFormatting.GRAY), tr("perk.level", l.level())));
        if (reached) tip.add(tr(l.open() ? "perk.open" : "perk.after").copy().withStyle(ChatFormatting.GRAY));
        c.hot().add(x, y, 16, 27, null, tip);
    }

    /** The right page: each branch a row of its perks in level order, a thread between each and the next. */
    private static void perks(LedgerCtx c, LedgerView.SkillPage p) {
        int x = c.rx(), y = c.top();
        LedgerInk.header(c.g(), c.font(), tr("perks"), x, y);
        y += 20;
        if (p.perks().isEmpty()) {
            LedgerInk.wrap(c.g(), c.font(), tr("perks_none"), x, y, w(), FADED);
            return;
        }
        Map<String, List<LedgerView.PerkLine>> rows = new LinkedHashMap<>();
        for (LedgerView.PerkLine l : p.perks()) rows.computeIfAbsent(l.branch(), b -> new ArrayList<>()).add(l);
        int perRow = Math.max(1, (w() + CELL - 16) / CELL);
        for (List<LedgerView.PerkLine> row : rows.values()) {
            for (int i = 0; i < row.size(); i++) {
                int col = i % perRow;
                if (i > 0 && col == 0) y += BRANCH;
                if (y > c.bottom() - BRANCH + 2) return;
                int cx = x + col * CELL;
                if (col > 0) c.g().fill(cx - CELL + 18, y + 8, cx - 2, y + 9, 0x668C785A);
                cell(c, row.get(i), p.level(), cx, y);
            }
            y += BRANCH;
        }
    }

    // ---- The list: the skills you have found, under their superskills -------------------------------------------

    private static final int ROW = 20, NESTED = 15;
    private static final List<ListSearch.Filter<LedgerView.SkillPage>> FILTERS = List.of(
            new ListSearch.Filter<>("has", "perks", Items.ENCHANTED_BOOK, tr("skills.with_perks"), p -> p.taken() > 0));

    /** The search over the skills: the left column is the superskills holding what it keeps, the right one's skills. */
    final ListSearch<LedgerView.SkillPage> search = new ListSearch<>(tr("search"), SkillPages::words, 2);
    /** The superskill whose skills the right page lists; null for the skills under none. */
    @Nullable
    private Skill chosen;

    private static String words(LedgerView.SkillPage p) {
        return skillName(p.skill()).getString() + ' ' + overName(p.over()).getString() + ' ' + p.group();
    }

    private static Component overName(@Nullable Skill over) { return over == null ? tr("skills.other") : skillName(over); }

    /** A line of the right page: a group's name, or a skill in it. */
    private record Line(String group, @Nullable LedgerView.SkillPage page) {}

    void list(LedgerCtx c, Consumer<Skill> open) {
        int x = c.lx(), y = c.top() + 20;
        c.header(tr("tab.skills"), x);
        List<LedgerView.SkillPage> nested = c.view().skills().stream().filter(p -> !p.skill().isSuper() && !p.form()).toList();
        if (nested.isEmpty()) {
            c.wrap(tr("skills.none_yet"), x, y + 4, FADED);
            return;
        }
        y = search.draw(c.g(), c.font(), x, y, w(), nested, FILTERS, c.hot());
        Set<Skill> supers = new LinkedHashSet<>();
        for (LedgerView.SkillPage p : search.kept()) supers.add(p.over());
        if (supers.isEmpty()) return;
        if (!supers.contains(chosen)) chosen = supers.iterator().next();
        supers(c, new ArrayList<>(supers), x, y + 2);
        nested(c, open);
    }

    // ---- The Forms spread: the trees of the forms the player is in (#1110) ---------------------------------------

    /** The form whose perks the right page shows; null for the first. */
    @Nullable
    private Skill form;

    /**
     * The Forms spread, shown only while the player is in a form (the view carries a form's skill only then): each form
     * down the left page with its level, how it trains and its bonuses; the right page the chosen one's perks. A click
     * chooses a form, a second opens its full page.
     */
    void forms(LedgerCtx c, Consumer<Skill> open) {
        int x = c.lx(), y = c.top() + 20;
        c.header(tr("tab.forms"), x);
        List<LedgerView.SkillPage> held = c.view().skills().stream().filter(LedgerView.SkillPage::form).toList();
        if (held.isEmpty()) {
            c.wrap(tr("forms.none"), x, y + 4, FADED);
            return;
        }
        LedgerView.SkillPage chosenForm = held.stream().filter(p -> p.skill() == form).findFirst().orElse(held.get(0));
        for (LedgerView.SkillPage p : held) {
            if (y > c.bottom() - ROW) break;
            boolean picked = p == chosenForm;
            if (picked) c.g().fill(x - 2, y - 2, x + w(), y + ROW - 2, PAPER_SHADE);
            row(c, p.skill(), p, x, y, 16, picked ? GOLD : INK);
            List<Component> tip = about(p);
            tip.add(tr(picked ? "forms.open" : "forms.choose").copy().withStyle(ChatFormatting.GRAY));
            c.hot().add(x - 2, y - 2, w() + 2, ROW, picked ? () -> open.accept(p.skill()) : () -> form = p.skill(), tip);
            y = summary(c, p, x, y + ROW) + 6;
        }
        perks(c, chosenForm);
    }

    /** The superskills down the left page; a click shows one's skills. */
    private void supers(LedgerCtx c, List<Skill> supers, int x, int y) {
        int rows = (c.bottom() - y) / ROW, from = search.scroll(0).from(supers.size(), rows, x, y, w(), c.bottom() - y);
        for (Skill s : supers.subList(from, Math.min(supers.size(), from + rows))) {
            boolean hover = c.mouseX() >= x - 2 && c.mouseX() < x + w() && c.mouseY() >= y - 2 && c.mouseY() < y + ROW - 2;
            if (hover || s == chosen) c.g().fill(x - 2, y - 2, x + w(), y + ROW - 2, PAPER_SHADE);
            LedgerView.SkillPage page = s == null ? null : c.view().skill(s);
            row(c, s, page, x, y, 16, s == chosen ? GOLD : INK);
            c.hot().add(x - 2, y - 2, w() + 2, ROW, () -> choose(s), page == null ? null : about(page));
            y += ROW;
        }
    }

    private void choose(@Nullable Skill s) {
        if (chosen != s) search.scroll(1).home();
        chosen = s;
    }

    /** The chosen superskill across the top of the right page (a click opens its page), then its groups and their skills. */
    private void nested(LedgerCtx c, Consumer<Skill> open) {
        int x = c.rx(), y = c.top();
        if (chosen == null) c.header(overName(null), x);
        else LedgerInk.header(c.g(), c.font(), chosen, skillName(chosen), x, y);
        y += 20;
        LedgerView.SkillPage top = chosen == null ? null : c.view().skill(chosen);
        if (top != null) {
            c.text(levelLine(top), x, y, INK);
            c.right(tr("perks_taken", top.taken()).getString(), x + w(), y, FADED);
            LedgerInk.bar(c.g(), x, y + 10, w(), 4, top.fraction(), RESONANT);
            c.hot().add(x, c.top(), w(), 35, () -> open.accept(top.skill()), about(top));
            y += 20;
        }
        List<Line> lines = new ArrayList<>();
        String group = "";
        for (LedgerView.SkillPage p : search.kept()) {
            if (p.over() != chosen) continue;
            if (!p.group().equals(group)) lines.add(new Line(p.group(), null));
            group = p.group();
            lines.add(new Line(group, p));
        }
        int rows = (c.bottom() - y) / NESTED, from = search.scroll(1).from(lines.size(), rows, x, y, w(), c.bottom() - y);
        for (Line l : lines.subList(from, Math.min(lines.size(), from + rows))) {
            if (l.page == null) {
                c.text(Component.literal(l.group), x, y + 4, FADED);
            } else {
                boolean hover = c.mouseX() >= x - 2 && c.mouseX() < x + w() && c.mouseY() >= y - 1 && c.mouseY() < y + NESTED - 1;
                if (hover) c.g().fill(x - 2, y - 1, x + w(), y + NESTED - 1, PAPER_SHADE);
                row(c, l.page.skill(), l.page, x + 4, y, 12, INK);
                c.hot().add(x - 2, y - 1, w() + 2, NESTED, () -> open.accept(l.page.skill()), about(l.page));
            }
            y += NESTED;
        }
    }

    /** A skill's icon, name, stars, level and bar, ending at the column's edge. */
    private static void row(LedgerCtx c, @Nullable Skill s, @Nullable LedgerView.SkillPage p, int x, int y, int icon, int colour) {
        int end = (x < c.rx() ? c.lx() : c.rx()) + w() - 2, text = x + icon + 4;
        if (s != null) LedgerHud.skillIcon(c.g(), s, x, y, icon);
        c.text(overName(s), text, y, colour);
        if (p == null) return;
        String level = Integer.toString(p.level());
        c.right(level, end, y, colour);
        int stars = 0;
        if (p.legendary() > 0) {
            String mark = "★".repeat(Math.min(3, p.legendary()));
            c.right(mark, end - 4 - c.font().width(level), y, GOLD);
            stars = c.font().width(mark) + 4;
        }
        pips(c, s, end - 4 - c.font().width(level) - stars, y + 3);
        LedgerInk.bar(c.g(), text, y + 9, end - text, 3, p.fraction(), RESONANT);
    }

    /**
     * The skill's weight on the character level as pips ending at {@code right} (#2106; icons before words): five for
     * a rank 1 skill down to one for rank 5, none for a bonus skill that stays out of the character level.
     */
    private static void pips(LedgerCtx c, @Nullable Skill s, int right, int y) {
        if (s == null || !s.levelled()) return;
        int n = 6 - s.importance();
        for (int i = 0; i < n; i++) {
            int px = right - (i + 1) * 3;
            c.g().fill(px, y, px + 2, y + 2, GOLD);
        }
    }

    private static List<Component> about(LedgerView.SkillPage p) {
        List<Component> tip = new ArrayList<>(List.of(skillName(p.skill())));
        tip.add(SkillTable.blurb(p.skill().id(), p.trainedBy()).withStyle(ChatFormatting.GRAY));
        tip.add(weightLine(p.skill()));
        if (p.taken() > 0) tip.add(tr("perks_taken", p.taken()).copy().withStyle(ChatFormatting.GRAY));
        return tip;
    }

    /**
     * The level and the XP toward the next; at 99, the XP past it when the server sends any (Overachiever's Show-Off,
     * #2104), else the level alone.
     */
    static Component levelLine(LedgerView.SkillPage p) {
        if (p.to() > p.from()) return tr("skill_level", p.level(), num(p.xp() - p.from()), num(p.to() - p.from()));
        return p.xp() > p.from() ? tr("skill_past", p.level(), num(p.xp() - p.from())) : tr("skill_max", p.level());
    }

    /** Level, XP, how it trains, and its bonuses now. Returns the next y. */
    private static int summary(LedgerCtx c, LedgerView.SkillPage p, int x, int y) {
        LedgerInk.text(c.g(), c.font(), levelLine(p), x, y, INK);
        y += 10;
        LedgerInk.bar(c.g(), x, y, w(), 4, p.fraction(), RESONANT);
        y += 8;
        int start = y;
        y = c.wrap(SkillTable.blurb(p.skill().id(), p.trainedBy()), x, y, INK);
        if (!p.trainedBy().isEmpty()) {
            c.hot().add(x, start, w(), y - start, null, List.of(tr("trained_by", p.trainedBy())));
        }
        if (!p.stations().isEmpty() && !p.stations().equalsIgnoreCase("none")) {
            y = LedgerInk.wrap(c.g(), c.font(), tr("stations", p.stations()), x, y, w(), FADED);
        }
        y = WatchMark.draw(c, "skill_" + p.skill().id(), x, y + 2) - 2;   // where it is worked, as a Ponder scene
        return bonuses(c, p.bonuses(), x, y + 2);
    }

    /** Each bonus's icon and figure, across the page; its words on hover. Returns the next y. */
    private static int bonuses(LedgerCtx c, List<LedgerView.Bonus> bonuses, int x, int y) {
        int at = x;
        for (LedgerView.Bonus b : bonuses) {
            int bw = 18 + c.font().width(b.value());
            if (at > x && at + bw > x + w()) {
                at = x;
                y += 18;
            }
            LedgerInk.bonus(c.g(), b.stat(), at, y);
            LedgerInk.text(c.g(), c.font(), Component.literal(b.value()), at + 18, y + 4, 0xFF3E6A2A);
            c.hot().add(at, y, bw, 17, null, List.of(bonus(b)));
            at += bw + 8;
        }
        return bonuses.isEmpty() ? y : y + 18;
    }

    /**
     * The skill's unlocks as cells in level order, as the perks are, each with its level under it (Ian, 2026-12-04): a
     * passive gain always in full colour, a set of recipes as the first thing it makes, a silhouette until the skill
     * reaches its level. Words on hover. What does not fit above the page's foot is counted at the row's end.
     */
    private static void unlocks(LedgerCtx c, LedgerView.SkillPage p, int x, int y, int foot) {
        int perRow = Math.max(1, (w() + CELL - 16) / CELL);
        List<LedgerView.Unlock> all = p.unlocks();
        for (int i = 0; i < all.size(); i++) {
            int col = i % perRow;
            if (i > 0 && col == 0) y += BRANCH;
            if (y + BRANCH > foot) {
                LedgerInk.text(c.g(), c.font(), Component.literal("+" + (all.size() - i)), x, y + 4, FADED);
                return;
            }
            unlock(c, p, all.get(i), x + col * CELL, y);
        }
    }

    private static void unlock(LedgerCtx c, LedgerView.SkillPage p, LedgerView.Unlock u, int x, int y) {
        boolean reached = p.level() >= u.level();
        List<Component> tip = new ArrayList<>();
        if (u.recipes()) {
            ItemStack icon = new ItemStack(BuiltInRegistries.ITEM.get(u.items().get(0)));
            if (reached) {
                c.g().renderItem(icon, x, y);
                tip.add(icon.getHoverName().copy().withStyle(ChatFormatting.GOLD));
                for (ResourceLocation id : u.items().subList(1, u.items().size())) {
                    tip.add(BuiltInRegistries.ITEM.get(id).getDescription().copy().withStyle(ChatFormatting.GRAY));
                }
                if (u.count() > u.items().size()) tip.add(tr("unlock.more", u.count() - u.items().size()).copy().withStyle(ChatFormatting.GRAY));
                tip.add(tr("unlock.steady"));
            } else {
                LedgerInk.silhouette(c.g(), icon, x, y);
                tip.add(tr("unlock.recipes", u.count()).copy().withStyle(ChatFormatting.GRAY));
                tip.add(tr(u.hard() ? "perk.level" : "unlock.botch", u.level()));
            }
        } else {
            LedgerInk.unlock(c.g(), p.skill(), u.level(), x, y);
            String text = u.text().isEmpty() ? u.text() : Character.toUpperCase(u.text().charAt(0)) + u.text().substring(1);
            tip.add(Component.literal(text).withStyle(reached ? ChatFormatting.GOLD : ChatFormatting.GRAY));
            tip.add(reached ? tr("unlock.reached") : tr("perk.level", u.level()));
        }
        String figure = String.valueOf(u.level());
        LedgerInk.text(c.g(), c.font(), Component.literal(figure), x + 8 - c.font().width(figure) / 2, y + 18, reached ? INK : FADED);
        c.hot().add(x, y, 16, 27, null, tip);
    }

    private static Component bonus(LedgerView.Bonus b) {
        String text = b.text().isEmpty() ? b.text() : Character.toUpperCase(b.text().charAt(0)) + b.text().substring(1);
        return Component.literal(text + ": " + b.value());
    }

    /**
     * The skill's weight on the character level in its tooltip as the row's pips, filled to its rank and hollow past
     * it, then the multiplier: "■■■■■ ×4" for rank 1, "■■■□□ ×1" for rank 3, all hollow "×0" for a bonus skill
     * (icons before words, 2026-12-02; the pips are the row's own, so the tooltip teaches what they mean).
     */
    private static Component weightLine(Skill s) {
        int filled = s.levelled() ? 6 - s.importance() : 0;
        return Component.literal("■".repeat(filled)).withStyle(ChatFormatting.GOLD)
                .append(Component.literal("□".repeat(5 - filled)).withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(" ×" + (s.levelled() ? weight(s.importance()) : "0")).withStyle(ChatFormatting.GOLD));
    }

    /** A rank's weight as the Ledger writes it: 4, 2, 1, 1/2, 1/4. */
    private static String weight(int importance) {
        double w = com.cybersicilian.exile.rules.CharacterLevel.weight(importance);
        return w >= 1 ? Integer.toString((int) w) : "1/" + Math.round(1 / w);
    }

    /** An XP figure, read at your Precision ("1,200ish" untrained; skills-niche-13.md). */
    private static String num(double v) {
        return com.cybersicilian.exile.rules.sense.Figures.read(v, 0, true, com.cybersicilian.exile_core.skills.Senses.precision());
    }

    // ---- One skill: what you know of it -----------------------------------------------------------------------

    void skill(LedgerCtx c, Skill s, Runnable back) {
        LedgerView.SkillPage p = c.view().skill(s);
        if (p == null) {
            back.run();
            return;
        }
        int x = c.lx(), y = c.top();
        Component title = p.legendary() > 0 ? skillName(s).copy().append(" " + "★".repeat(Math.min(3, p.legendary()))) : skillName(s);
        LedgerInk.header(c.g(), c.font(), s, title, x, y);
        y = summary(c, p, x, y + 20) + 3;
        LedgerInk.text(c.g(), c.font(), tr("unlocks"), x, y, INK);
        unlocks(c, p, x, y + 12, c.bottom() - (p.canLegendary() ? 22 : 11));
        if (p.canLegendary()) {
            Component leg = tr("make_legendary");
            LedgerInk.text(c.g(), c.font(), leg, x, c.bottom() - 20, GOLD);
            c.hot().add(x, c.bottom() - 21, c.font().width(leg), 10, () -> c.send().accept(Ledger.Action.LEGENDARY, s.id()), List.of(tr("legendary_tip")));
        }
        chosen = s.isSuper() ? s : p.over();   // back lands on its superskill
        Component backLine = tr("back", tr("tab.skills"));
        LedgerInk.text(c.g(), c.font(), backLine, x, c.bottom() - 9, FADED);
        c.hot().add(x, c.bottom() - 10, c.font().width(backLine), 10, back, null);
        perks(c, p);
    }
}
