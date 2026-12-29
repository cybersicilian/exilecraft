package com.cybersicilian.exile_core.trial.client;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ledger.client.LedgerHud;
import com.cybersicilian.exile_core.ledger.client.ListSearch;
import com.cybersicilian.exile_core.skills.SkillTable;
import com.cybersicilian.exile_core.trial.TrialNet.Verb;
import com.cybersicilian.exile_core.trial.TrialView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

/**
 * Skills and vessel raises: one row per skill with its level stepper and its perks (taken of those its level
 * allows), the whole set's levels in one click, and the vessel raises.
 */
final class SkillsTab implements TrialScreen.Tab {
    private static final int[] PRESETS = {1, 10, 25, 50, 75, 99};
    private static final Map<String, ItemLike> AREA_ICONS = Map.of("settle", Items.WHEAT, "make", Items.ANVIL,
            "fight", Items.IRON_SWORD, "odd", Items.RABBIT_FOOT, "super", Items.NETHER_STAR);

    /** Perks of one skill: taken, within its level, in all. */
    private record Perks(int taken, int within, int all) {}

    private final TrialSearch<String> search = new TrialSearch<>("Find a skill", this::words, () -> {});
    private List<String> ids = List.of();
    private List<String> rows = List.of();
    private Map<String, TrialView.SkillRow> skills = Map.of();
    private Map<String, Perks> perks = Map.of();
    private List<TrialView.AttrRow> attributes = List.of();
    private List<ListSearch.Filter<String>> filters = List.of();

    @Override
    public String name() { return "Skills"; }

    @Override
    public ItemStack icon() { return new ItemStack(Items.EXPERIENCE_BOTTLE); }

    @Override
    public void update(TrialView v) {
        List<String> fresh = v.skills().stream().map(TrialView.SkillRow::id).toList();
        if (!fresh.equals(ids)) ids = fresh;
        rows = new ArrayList<>(ids);
        Map<String, TrialView.SkillRow> by = new HashMap<>();
        v.skills().forEach(s -> by.put(s.id(), s));
        skills = by;
        Map<String, int[]> counts = new HashMap<>();
        for (TrialView.PerkRow p : v.perks()) {
            int[] n = counts.computeIfAbsent(p.skill(), k -> new int[3]);
            TrialView.SkillRow s = by.get(p.skill());
            if (p.taken()) n[0]++;
            if (s != null && p.level() <= s.level()) n[1]++;
            n[2]++;
        }
        Map<String, Perks> out = new HashMap<>();
        counts.forEach((k, n) -> out.put(k, new Perks(n[0], n[1], n[2])));
        perks = out;
        attributes = v.attributes();
        List<ListSearch.Filter<String>> f = new ArrayList<>();
        f.add(new ListSearch.Filter<>("trained", "yes", Items.EXPERIENCE_BOTTLE, Component.literal("Trained: above level 1"),
                id -> level(id) > 1));
        for (Skill.Area a : Skill.Area.values()) {
            f.add(new ListSearch.Filter<>("area", a.id(), AREA_ICONS.getOrDefault(a.id(), Items.BOOK),
                    SkillTable.name(a.id()), id -> skills.containsKey(id) && skills.get(id).area().equals(a.id())));
        }
        filters = f;
    }

    private int level(String id) { return skills.containsKey(id) ? skills.get(id).level() : 1; }

    private String words(String id) {
        TrialView.SkillRow s = skills.get(id);
        return SkillTable.name(id).getString() + " " + id + (s == null ? "" : " " + s.area());
    }

    @Override
    public void draw(TrialUi.Ctx c, int x, int y, int w, int h) {
        int side = 132, tw = w - side - 10;
        table(c, x, y, tw, h);
        every(c, x + tw + 10, y, side);
    }

    private void table(TrialUi.Ctx c, int x, int y, int w, int h) {
        int top = search.draw(c, x, y, w, rows, filters) + 2;
        int lv = w - 128, pk = w - 70;
        TrialUi.head(c, x, top, w, new TrialUi.Col("Skill", 2), new TrialUi.Col("Level", lv + 10), new TrialUi.Col("Perks", pk));
        int ty = top + 13, th = y + h - ty, fit = th / TrialUi.ROW;
        List<String> kept = search.kept();
        int from = search.from(kept.size(), fit, x, ty, w, th);
        for (int i = from; i < Math.min(kept.size(), from + fit); i++) {
            String id = kept.get(i);
            int ry = ty + (i - from) * TrialUi.ROW;
            TrialUi.row(c, x, ry, w - 4, i);
            Skill.byId(id).ifPresent(s -> LedgerHud.skillIcon(c.g(), s, x + 2, ry + 1, 10));
            TrialUi.clip(c, SkillTable.name(id).getString(), x + 15, ry + 2, lv - 18, level(id) > 1 ? TrialUi.TEXT : TrialUi.MUTED);
            String blurb = SkillTable.blurb(id, "").getString();
            if (!blurb.isEmpty()) c.spots().add(x, ry, lv, TrialUi.ROW, null, null,
                    TrialUi.tip(c.font(), SkillTable.name(id).getString(), blurb, 240));
            TrialUi.stepper(c, x + lv, ry, level(id), 1, 99, n -> TrialScreen.act(Verb.SKILL, id, n));
            Perks p = perks.getOrDefault(id, new Perks(0, 0, 0));
            if (p.all() == 0) continue;
            c.g().drawString(c.font(), p.taken() + "/" + p.within(), x + pk, ry + 2, p.taken() >= p.within() ? TrialUi.MUTED : TrialUi.TEXT, false);
            c.spots().add(x + pk, ry, 28, TrialUi.ROW, null, null, TrialUi.tip(p.taken() + " perks taken",
                    p.within() + " within level " + level(id) + ", " + p.all() + " in all"));
            if (p.taken() < p.within()) {
                TrialUi.button(c, x + w - 30, ry, "all", false, TrialUi.tip("Take every perk level " + level(id) + " allows"),
                        () -> TrialScreen.act(Verb.PERKS, id, 1));
            }
        }
        TrialUi.bar(c, x + w - 2, ty, th, from, fit, kept.size());
    }

    private void every(TrialUi.Ctx c, int x, int y, int w) {
        c.g().drawString(c.font(), "Every skill to", x, y, TrialUi.HEAD, false);
        int bx = x, by = y + 12;
        for (int level : PRESETS) {
            String label = Integer.toString(level);
            if (bx + c.font().width(label) + 8 > x + w) {
                bx = x;
                by += 14;
            }
            bx += TrialUi.button(c, bx, by, label, false, TrialUi.tip("Every skill to level " + level), () -> TrialScreen.act(Verb.SKILL, "all", level)) + 3;
        }
        by += 16;
        TrialUi.button(c, x, by, "Take every perk", false, TrialUi.tip("Every perk each skill's level allows"),
                () -> TrialScreen.act(Verb.PERKS, "all", 1));
        by += 14;
        TrialUi.button(c, x, by, "Drop every perk", false, TrialUi.tip("Every skill's perks, gone"), () -> TrialScreen.act(Verb.PERKS, "all", 0));
        by += 20;
        c.g().drawString(c.font(), "Attributes", x, by, TrialUi.HEAD, false);
        by += 12;
        for (TrialView.AttrRow a : attributes) {
            c.g().drawString(c.font(), Component.translatable("exile_core.attribute." + a.id()), x, by + 2, a.points() > 0 ? TrialUi.TEXT : TrialUi.MUTED, false);
            TrialUi.stepper(c, x + w - 46, by, a.points(), 0, 99, n -> TrialScreen.act(Verb.ATTRIBUTE, a.id(), n));
            by += 13;
        }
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
