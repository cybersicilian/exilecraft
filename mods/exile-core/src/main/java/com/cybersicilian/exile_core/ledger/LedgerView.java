package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.CharacterLevel;
import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.Nutrients;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.Stomach;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerPlayer;

/**
 * Everything the Ledger's pages show, read on the server and sent whole when the book opens (and again after each
 * choice made in it). Plain records so the client screen never touches server tables: perk states are worked out
 * here with the same {@link Progress#check} the commands use.
 */
public record LedgerView(Self character, List<SkillPage> skills, List<FeatLine> feats,
                         List<BackgroundLine> backgrounds, Meals meals, List<String> notes,
                         List<TableLine> table) {

    public record Self(int level, double xp, double from, double to, int perkFree, int picksFree, int featsFree,
                            int featsEarned, int[] attributes, int limbBonus, int stamina, int carry, int mana,
                            String background, String trait, String flaw, boolean flawOff, boolean canBuyFlaw) {}

    public record Bonus(String text, String value) {}

    public record Unlock(int level, String text) {}

    /** state: 0 locked, 1 can take now, 2 taken. why: the check result when locked (e.g. SKILL_TOO_LOW). */
    public record Star(String id, String name, String text, String branch, String requires, int level, boolean capstone,
                       int state, String why) {}

    public record SkillPage(Skill skill, int level, long xp, long from, long to, int legendary, boolean working,
                            boolean canLegendary, String trainedBy, String stations, List<Bonus> bonuses,
                            List<Unlock> unlocks, List<String> branches, List<Star> stars) {
        public int taken() { return (int) stars.stream().filter(s -> s.state == 2 && s.branch != null).count(); }

        public float fraction() { return to <= from ? 1f : (float) (xp - from) / (to - from); }
    }

    public record FeatLine(String id, String name, String text, boolean taken) {}

    public record BackgroundLine(String id, String name, String headStart, String trait, String flaw) {}

    /** A good table's effect still on the player, and the minutes it has left. */
    public record TableLine(String effect, int minutes) {}

    public record MealLine(String food, double calories, String tier) {}

    public record Meals(double calories, int max, double[] nutrients, double density, double balance, double variety,
                        double meals, double home, double homeScore, double total, List<MealLine> recent) {}

    // ---- Server: build --------------------------------------------------------------------------------------

    static final int RECENT_MEALS = 6;

    public static CompoundTag write(ServerPlayer player) {
        PlayerData data = ExileXp.of(player);
        Progress p = data.progress();
        CompoundTag t = new CompoundTag();

        CompoundTag c = new CompoundTag();
        int level = p.characterLevel();
        c.putInt("level", level);
        c.putDouble("xp", p.characterXp());
        c.putDouble("from", CharacterLevel.xpForLevel(level));
        c.putDouble("to", CharacterLevel.xpForLevel(level + 1));
        c.putInt("perk_free", p.perkPointsFree());
        c.putInt("picks_free", p.attributePicksFree());
        c.putInt("feats_free", p.featsFree());
        c.putInt("feats_earned", p.featsEarned());
        int[] attrs = new int[Attribute.values().length];
        for (Attribute a : Attribute.values()) attrs[a.ordinal()] = p.attribute(a);
        c.putIntArray("attrs", attrs);
        c.putInt("limb", p.limbHealthBonus());
        c.putInt("stamina", p.staminaBonus());
        c.putInt("carry", p.carryBonus());
        c.putInt("mana", p.manaBonus());
        Background bg = p.background() == null ? null : SkillTable.backgrounds().get(p.background());
        if (bg != null) {
            c.putString("bg", bg.name());
            c.putString("trait", bg.traitText());
            c.putString("flaw", bg.flawText());
        }
        c.putBoolean("flaw_off", p.flawBoughtOff());
        c.putBoolean("can_buy_flaw", bg != null && !p.flawBoughtOff() && p.perkPointsFree() >= Perks.FLAW_BUYOFF_POINTS);
        t.put("character", c);

        ListTag skills = new ListTag();
        for (Skill s : Skill.values()) {
            CompoundTag k = new CompoundTag();
            int lvl = p.level(s);
            k.putString("id", s.id());
            k.putInt("level", lvl);
            k.putLong("xp", p.xp(s));
            k.putLong("from", XpCurve.xpForLevel(lvl));
            k.putLong("to", lvl >= XpCurve.MAX_LEVEL ? XpCurve.xpForLevel(lvl) : XpCurve.xpForLevel(lvl + 1));
            k.putInt("legendary", p.legendary(s));
            k.putBoolean("working", p.workingAt(s));
            k.putBoolean("can_legendary", p.canMakeLegendary(s));
            SkillTable.def(s).ifPresent(def -> {
                k.putString("trained_by", def.trainedBy());
                k.putString("stations", def.stations());
                ListTag bonuses = new ListTag();
                def.bonuses().forEach((stat, at99) -> {
                    CompoundTag b = new CompoundTag();
                    b.putString("text", def.bonusText().getOrDefault(stat, stat));
                    double now = ExileSkills.bonus(player, stat);
                    b.putString("value", at99 >= 2 ? String.format(Locale.ROOT, "%+.1f", now)
                            : String.format(Locale.ROOT, "%+.1f%%", now * 100));
                    bonuses.add(b);
                });
                k.put("bonuses", bonuses);
                ListTag unlocks = new ListTag();
                for (SkillTable.Unlock u : def.unlocks()) {
                    CompoundTag ut = new CompoundTag();
                    ut.putInt("level", u.level());
                    ut.putString("text", u.text());
                    unlocks.add(ut);
                }
                k.put("unlocks", unlocks);
                ListTag branches = new ListTag();
                for (String b : def.constellation().branches()) branches.add(net.minecraft.nbt.StringTag.valueOf(b));
                k.put("branches", branches);
                ListTag stars = new ListTag();
                for (Perks.Node n : def.constellation().nodes()) {
                    CompoundTag st = new CompoundTag();
                    st.putString("id", n.id());
                    st.putString("name", n.name());
                    st.putString("text", n.text());
                    if (n.branch() != null) st.putString("branch", n.branch());
                    if (n.requires() != null) st.putString("requires", n.requires());
                    st.putInt("level", n.level());
                    st.putBoolean("capstone", n.capstone());
                    Perks.TakeResult r = p.check(n);
                    st.putInt("state", p.has(n.id()) ? 2 : r == Perks.TakeResult.OK ? 1 : 0);
                    st.putString("why", r.name());
                    stars.add(st);
                }
                k.put("stars", stars);
            });
            skills.add(k);
        }
        t.put("skills", skills);

        ListTag feats = new ListTag();
        for (Feats.Feat f : SkillTable.feats().values()) {
            CompoundTag ft = new CompoundTag();
            ft.putString("id", f.id());
            ft.putString("name", f.name());
            ft.putString("text", f.text());
            ft.putBoolean("taken", p.hasFeat(f.id()));
            feats.add(ft);
        }
        t.put("feats", feats);

        ListTag bgs = new ListTag();
        if (p.background() == null) {
            for (Background b : SkillTable.backgrounds().values()) {
                CompoundTag bt = new CompoundTag();
                bt.putString("id", b.id());
                bt.putString("name", b.name());
                bt.putString("head", b.headStart().get(0).id() + "," + b.headStart().get(1).id());
                bt.putString("trait", b.traitText());
                bt.putString("flaw", b.flawText());
                bgs.add(bt);
            }
        }
        t.put("backgrounds", bgs);

        CompoundTag m = new CompoundTag();
        Stomach stomach = data.stomach();
        m.putDouble("cal", data.calories().calories());
        m.putInt("max", data.calories().max());
        Nutrients avg = stomach.average();
        m.putDouble("c", avg.carbs());
        m.putDouble("p", avg.protein());
        m.putDouble("f", avg.fat());
        m.putDouble("v", avg.vitamins());
        m.putDouble("density", stomach.density());
        m.putDouble("balance", stomach.balance());
        m.putDouble("variety", stomach.variety());
        m.putDouble("meals", data.mealsMultiplier());
        m.putDouble("home", data.homeMultiplier());
        m.putDouble("home_score", data.homeScore());
        m.putDouble("total", data.multiplier());
        List<Stomach.Entry> entries = new ArrayList<>();
        stomach.entries().forEach(entries::add);
        ListTag recent = new ListTag();
        for (int i = entries.size() - 1; i >= 0 && recent.size() < RECENT_MEALS; i--) {
            Stomach.Entry e = entries.get(i);
            CompoundTag et = new CompoundTag();
            et.putString("food", e.foodId());
            et.putDouble("cal", e.calories());
            et.putString("tier", e.tier().id());
            recent.add(et);
        }
        m.put("recent", recent);
        t.put("meals", m);

        // Notes: the first-steps hints this player has met, newest first, as translation keys (they were never
        // shown on screen; the book is where they are written down)
        ListTag notes = new ListTag();
        List<String> seen = new ArrayList<>(player.getData(com.cybersicilian.exile_core.hints.ExileHints.SEEN).ids());
        for (int i = seen.size() - 1; i >= 0; i--) {
            com.cybersicilian.exile.rules.hints.Hint h = com.cybersicilian.exile_core.hints.HintTable.INSTANCE.book().byId(seen.get(i));
            if (h != null) notes.add(net.minecraft.nbt.StringTag.valueOf(h.text()));
        }
        t.put("notes", notes);

        ListTag table = new ListTag();
        long nowTick = player.level().getGameTime();
        player.getData(com.cybersicilian.exile_core.food.ExileFood.STATE).activeTableEffects(nowTick).forEach((effect, until) -> {
            CompoundTag te = new CompoundTag();
            te.putString("effect", effect);
            te.putInt("min", (int) Math.max(1, (until - nowTick) / 1200));
            table.add(te);
        });
        t.put("table", table);
        return t;
    }

    // ---- Client: read ---------------------------------------------------------------------------------------

    public static LedgerView read(CompoundTag t) {
        CompoundTag c = t.getCompound("character");
        int[] attrs = c.getIntArray("attrs");
        if (attrs.length < Attribute.values().length) attrs = new int[Attribute.values().length];
        Self ch = new Self(c.getInt("level"), c.getDouble("xp"), c.getDouble("from"), c.getDouble("to"),
                c.getInt("perk_free"), c.getInt("picks_free"), c.getInt("feats_free"), c.getInt("feats_earned"), attrs,
                c.getInt("limb"), c.getInt("stamina"), c.getInt("carry"), c.getInt("mana"),
                c.contains("bg") ? c.getString("bg") : null, c.getString("trait"), c.getString("flaw"),
                c.getBoolean("flaw_off"), c.getBoolean("can_buy_flaw"));

        List<SkillPage> skills = new ArrayList<>();
        ListTag sl = t.getList("skills", Tag.TAG_COMPOUND);
        for (int i = 0; i < sl.size(); i++) {
            CompoundTag k = sl.getCompound(i);
            Skill s = Skill.byId(k.getString("id")).orElse(null);
            if (s == null) continue;
            List<Bonus> bonuses = new ArrayList<>();
            ListTag bl = k.getList("bonuses", Tag.TAG_COMPOUND);
            for (int j = 0; j < bl.size(); j++) bonuses.add(new Bonus(bl.getCompound(j).getString("text"), bl.getCompound(j).getString("value")));
            List<Unlock> unlocks = new ArrayList<>();
            ListTag ul = k.getList("unlocks", Tag.TAG_COMPOUND);
            for (int j = 0; j < ul.size(); j++) unlocks.add(new Unlock(ul.getCompound(j).getInt("level"), ul.getCompound(j).getString("text")));
            List<String> branches = new ArrayList<>();
            ListTag brl = k.getList("branches", Tag.TAG_STRING);
            for (int j = 0; j < brl.size(); j++) branches.add(brl.getString(j));
            List<Star> stars = new ArrayList<>();
            ListTag stl = k.getList("stars", Tag.TAG_COMPOUND);
            for (int j = 0; j < stl.size(); j++) {
                CompoundTag st = stl.getCompound(j);
                stars.add(new Star(st.getString("id"), st.getString("name"), st.getString("text"),
                        st.contains("branch") ? st.getString("branch") : null,
                        st.contains("requires") ? st.getString("requires") : null, st.getInt("level"),
                        st.getBoolean("capstone"), st.getInt("state"), st.getString("why")));
            }
            skills.add(new SkillPage(s, k.getInt("level"), k.getLong("xp"), k.getLong("from"), k.getLong("to"),
                    k.getInt("legendary"), k.getBoolean("working"), k.getBoolean("can_legendary"),
                    k.getString("trained_by"), k.getString("stations"), bonuses, unlocks, branches, stars));
        }

        List<FeatLine> feats = new ArrayList<>();
        ListTag fl = t.getList("feats", Tag.TAG_COMPOUND);
        for (int i = 0; i < fl.size(); i++) {
            CompoundTag f = fl.getCompound(i);
            feats.add(new FeatLine(f.getString("id"), f.getString("name"), f.getString("text"), f.getBoolean("taken")));
        }

        List<BackgroundLine> bgs = new ArrayList<>();
        ListTag bgl = t.getList("backgrounds", Tag.TAG_COMPOUND);
        for (int i = 0; i < bgl.size(); i++) {
            CompoundTag b = bgl.getCompound(i);
            bgs.add(new BackgroundLine(b.getString("id"), b.getString("name"), b.getString("head"), b.getString("trait"), b.getString("flaw")));
        }

        CompoundTag m = t.getCompound("meals");
        List<MealLine> recent = new ArrayList<>();
        ListTag rl = m.getList("recent", Tag.TAG_COMPOUND);
        for (int i = 0; i < rl.size(); i++) {
            CompoundTag e = rl.getCompound(i);
            recent.add(new MealLine(e.getString("food"), e.getDouble("cal"), e.getString("tier")));
        }
        Meals meals = new Meals(m.getDouble("cal"), m.getInt("max"),
                new double[] {m.getDouble("c"), m.getDouble("p"), m.getDouble("f"), m.getDouble("v")},
                m.getDouble("density"), m.getDouble("balance"), m.getDouble("variety"), m.getDouble("meals"),
                m.getDouble("home"), m.getDouble("home_score"), m.getDouble("total"), recent);
        List<String> notes = new ArrayList<>();
        ListTag nl = t.getList("notes", Tag.TAG_STRING);
        for (int i = 0; i < nl.size(); i++) notes.add(nl.getString(i));
        List<TableLine> table = new ArrayList<>();
        ListTag tl = t.getList("table", Tag.TAG_COMPOUND);
        for (int i = 0; i < tl.size(); i++) table.add(new TableLine(tl.getCompound(i).getString("effect"), tl.getCompound(i).getInt("min")));
        return new LedgerView(ch, skills, feats, bgs, meals, notes, table);
    }

    public SkillPage skill(Skill s) {
        for (SkillPage p : skills) if (p.skill == s) return p;
        return null;
    }
}
