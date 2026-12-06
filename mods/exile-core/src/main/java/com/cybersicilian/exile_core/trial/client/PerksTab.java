package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.cybersicilian.exile_core.trial.TrialNet.Verb;
import com.cybersicilian.exile_core.trial.TrialView;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Every perk of every skill, one row each: a click takes or drops it; the filters keep the taken ones or those in reach. */
final class PerksTab implements TrialScreen.Tab {
    private final TrialSearch<String> search = new TrialSearch<>("Find a perk, its skill or what it does", this::words, () -> {});
    private final List<ListSearch.Filter<String>> filters = List.of(
            new ListSearch.Filter<>("taken", "yes", Items.ENCHANTED_BOOK, Component.literal("Taken"), id -> row(id).taken()),
            new ListSearch.Filter<>("taken", "no", Items.BOOK, Component.literal("Not taken"), id -> !row(id).taken()),
            new ListSearch.Filter<>("reach", "yes", Items.EXPERIENCE_BOTTLE, Component.literal("Within the skill's level"),
                    id -> row(id).level() <= level(row(id).skill())),
            new ListSearch.Filter<>("capstone", "yes", Items.NETHER_STAR, Component.literal("Capstones"), id -> row(id).capstone()));
    private List<String> ids = List.of();
    private List<String> rows = List.of();
    private Map<String, TrialView.PerkRow> perks = Map.of();
    private Map<String, Integer> levels = Map.of();

    @Override
    public String name() { return "Perks"; }

    @Override
    public ItemStack icon() { return new ItemStack(Items.ENCHANTED_BOOK); }

    @Override
    public void update(TrialView v) {
        List<String> fresh = v.perks().stream().map(TrialView.PerkRow::id).toList();
        if (!fresh.equals(ids)) ids = fresh;
        rows = new ArrayList<>(ids);
        Map<String, TrialView.PerkRow> by = new HashMap<>();
        v.perks().forEach(p -> by.put(p.id(), p));
        perks = by;
        Map<String, Integer> lv = new HashMap<>();
        v.skills().forEach(s -> lv.put(s.id(), s.level()));
        levels = lv;
    }

    private TrialView.PerkRow row(String id) {
        TrialView.PerkRow p = perks.get(id);
        return p != null ? p : new TrialView.PerkRow(id, "", id, "", 0, false, false);
    }

    private int level(String skill) { return levels.getOrDefault(skill, 1); }

    private String words(String id) {
        TrialView.PerkRow p = row(id);
        return p.name() + " " + SkillTable.name(p.skill()).getString() + " " + p.text() + " " + id;
    }

    @Override
    public void draw(TrialUi.Ctx c, int x, int y, int w, int h) {
        int take = c.font().width("Take all in reach") + 8, drop = c.font().width("Drop all") + 8, bx = x + w - take;
        TrialUi.button(c, bx, y - 1, "Take all in reach", false, TrialUi.tip("Every perk each skill's level allows"),
                () -> TrialScreen.act(Verb.PERKS, "all", 1));
        TrialUi.button(c, bx - 3 - drop, y - 1, "Drop all", false, TrialUi.tip("Every perk of every skill, gone"),
                () -> TrialScreen.act(Verb.PERKS, "all", 0));
        int top = search.draw(c, x, y, w - take - drop - 12, rows, filters) + 2;
        int sk = w - 150, need = w - 42;
        TrialUi.head(c, x, top, w, new TrialUi.Col("Perk", 14), new TrialUi.Col("Skill", sk), new TrialUi.Col("Needs", need));
        int ty = top + 13, th = y + h - ty, fit = th / TrialUi.ROW;
        List<String> kept = search.kept();
        int from = search.from(kept.size(), fit, x, ty, w, th);
        for (int i = from; i < Math.min(kept.size(), from + fit); i++) {
            TrialView.PerkRow p = row(kept.get(i));
            int ry = ty + (i - from) * TrialUi.ROW;
            TrialUi.row(c, x, ry, w - 4, i);
            check(c, x + 2, ry + 2, p.taken());
            String name = p.name() + (p.capstone() ? "  ★" : "");
            TrialUi.clip(c, name, x + 14, ry + 2, sk - 18, p.taken() ? TrialUi.GILT_HI : TrialUi.TEXT);
            Skill.byId(p.skill()).ifPresent(s -> LedgerHud.skillIcon(c.g(), s, x + sk, ry + 1, 10));
            TrialUi.clip(c, SkillTable.name(p.skill()).getString(), x + sk + 13, ry + 2, need - sk - 17, TrialUi.MUTED);
            boolean reach = p.level() <= level(p.skill());
            c.g().drawString(c.font(), "Lv " + p.level(), x + need, ry + 2, reach ? TrialUi.MUTED : TrialUi.BAD, false);
            String state = (p.taken() ? "Taken; click to drop. " : "Click to take. ")
                    + (reach ? "" : "Needs " + SkillTable.name(p.skill()).getString() + " " + p.level() + " (now " + level(p.skill()) + ").");
            List<Component> tip = TrialUi.tip(c.font(), p.name(), p.text(), 220);
            tip.add(Component.literal(state).withStyle(s -> s.withColor(reach ? Dusk.UNCOMMON : Dusk.HEALTH)));
            c.spots().add(x, ry, w - 4, TrialUi.ROW, () -> TrialScreen.act(Verb.PERK, p.id(), p.taken() ? 0 : 1), null, tip);
        }
        TrialUi.bar(c, x + w - 2, ty, th, from, fit, kept.size());
        if (kept.isEmpty()) c.g().drawString(c.font(), rows.isEmpty() ? "No perks are loaded." : "No perk fits.", x + 14, ty + 4, TrialUi.MUTED, false);
    }

    /** A small box, gilt and filled when taken. */
    private static void check(TrialUi.Ctx c, int x, int y, boolean on) {
        c.g().fill(x, y, x + 8, y + 8, on ? TrialUi.GILT : TrialUi.EDGE);
        c.g().fill(x + 1, y + 1, x + 7, y + 7, TrialUi.SLOT);
        if (on) c.g().fill(x + 2, y + 2, x + 6, y + 6, TrialUi.GILT_HI);
    }

    @Override
    public void blur() { search.blur(); }

    @Override
    public boolean key(int key, int scan, int mods) { return search.key(key, scan, mods); }

    @Override
    public boolean typed(char ch, int mods) { return search.typed(ch, mods); }

    @Override
    public boolean scrolled(double mx, double my, double dy) { return search.scrolled(mx, my, dy); }
}
