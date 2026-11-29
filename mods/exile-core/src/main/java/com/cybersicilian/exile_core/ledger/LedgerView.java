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
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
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
                         List<TableLine> table, List<ChapterPage> leads, String pinned, Home home,
                         List<LedgerPlaces.Place> places, BestiaryView bestiary) {

    /** One step of a lead as the page draws it: a sketch, a tally ({@code have} of {@code need}), a caption. */
    public record StepLine(String kind, String sketch, String match, String trigger, int have, int need, String text) {
        public boolean done() { return have >= need; }
    }

    /** One written-in lead. */
    public record LeadPage(String id, String title, String body, String closing, boolean closed, List<StepLine> steps) {}

    /** A chapter of the Leads, with only the leads the player knows: open first, then struck through. */
    public record ChapterPage(String id, String title, String closing, boolean closed, List<LeadPage> leads) {}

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

    /** One room of the home, as the Home spread draws it. plan: floor columns packed x << 16 | z from the house corner. */
    public record HomeRoom(String type, String source, double score, int tier, List<String> problems, boolean bed,
                           int[] plan) {}

    /**
     * The player's home. present is false before a bed is claimed; found is false when the claimed bed's room
     * isn't enclosed. bed and frontDoors are packed like plan.
     */
    public record Home(boolean present, boolean found, int width, int depth, int bed, int[] frontDoors,
                       List<HomeRoom> rooms, double score, double multiplier) {
        static final Home NONE = new Home(false, false, 0, 0, -1, new int[0], List.of(), 0, 1);
    }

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
        writeLeads(player, t);
        t.put("home", writeHome(player, data));
        t.put("places", LedgerPlaces.write(player));
        t.put(FishingPage.KEY, FishingPage.write(player));
        t.put("bestiary", Bestiary.view(player).write());
        return t;
    }

    /** The Leads the player knows (never the ones not yet written in), chapter by chapter in act order. */
    private static void writeLeads(ServerPlayer player, CompoundTag t) {
        var book = com.cybersicilian.exile_core.leads.ExileLeads.book();
        var lp = com.cybersicilian.exile_core.leads.ExileLeads.of(player);
        ListTag chapters = new ListTag();
        for (var ch : book.chapters()) {
            ListTag open = new ListTag(), closed = new ListTag();
            for (var l : book.leads(ch.id())) {
                if (!lp.isOpen(l.id()) && !lp.isClosed(l.id())) continue;
                CompoundTag lt = new CompoundTag();
                lt.putString("id", l.id());
                lt.putString("title", l.title());
                if (l.body() != null) lt.putString("body", l.body());
                if (l.closing() != null) lt.putString("closing", l.closing());
                boolean isClosed = lp.isClosed(l.id());
                lt.putBoolean("closed", isClosed);
                ListTag steps = new ListTag();
                for (int i = 0; i < l.steps().size(); i++) {
                    var s = l.steps().get(i);
                    CompoundTag st = new CompoundTag();
                    st.putString("kind", s.kind().name().toLowerCase(Locale.ROOT));
                    if (s.sketch() != null) st.putString("sketch", s.sketch());
                    if (s.match() != null) st.putString("match", s.match());
                    if (s.trigger() != null) st.putString("trigger", s.trigger());
                    st.putInt("have", isClosed ? s.count() : lp.count(l.id(), i));
                    st.putInt("need", s.count());
                    if (s.text() != null) st.putString("text", s.text());
                    steps.add(st);
                }
                lt.put("steps", steps);
                (isClosed ? closed : open).add(lt);
            }
            if (open.isEmpty() && closed.isEmpty()) continue;
            CompoundTag ct = new CompoundTag();
            ct.putString("id", ch.id());
            ct.putString("title", ch.title());
            if (ch.closing() != null) ct.putString("closing", ch.closing());
            ct.putBoolean("closed", lp.chaptersClosed().contains(ch.id()));
            ListTag all = new ListTag();
            all.addAll(open);
            all.addAll(closed);
            ct.put("leads", all);
            chapters.add(ct);
        }
        t.put("leads", chapters);
        if (lp.pinned() != null) t.putString("pinned", lp.pinned());
    }

    private static List<ChapterPage> readLeads(CompoundTag t) {
        List<ChapterPage> out = new ArrayList<>();
        ListTag cl = t.getList("leads", Tag.TAG_COMPOUND);
        for (int i = 0; i < cl.size(); i++) {
            CompoundTag c = cl.getCompound(i);
            List<LeadPage> leads = new ArrayList<>();
            ListTag ll = c.getList("leads", Tag.TAG_COMPOUND);
            for (int j = 0; j < ll.size(); j++) {
                CompoundTag l = ll.getCompound(j);
                List<StepLine> steps = new ArrayList<>();
                ListTag sl = l.getList("steps", Tag.TAG_COMPOUND);
                for (int k = 0; k < sl.size(); k++) {
                    CompoundTag s = sl.getCompound(k);
                    steps.add(new StepLine(s.getString("kind"), opt(s, "sketch"), opt(s, "match"), opt(s, "trigger"),
                            s.getInt("have"), s.getInt("need"), opt(s, "text")));
                }
                leads.add(new LeadPage(l.getString("id"), l.getString("title"), opt(l, "body"), opt(l, "closing"),
                        l.getBoolean("closed"), steps));
            }
            out.add(new ChapterPage(c.getString("id"), c.getString("title"), opt(c, "closing"), c.getBoolean("closed"), leads));
        }
        return out;
    }

    private static String opt(CompoundTag t, String key) { return t.contains(key) ? t.getString(key) : null; }

    static CompoundTag writeHome(ServerPlayer player, PlayerData data) {
        CompoundTag h = new CompoundTag();
        com.cybersicilian.exile_core.house.HouseData.House house =
                com.cybersicilian.exile_core.house.HouseData.get(player.server).of(player.getUUID());
        h.putBoolean("present", house != null);
        h.putDouble("score", data.homeScore());
        h.putDouble("mult", data.homeMultiplier());
        if (house == null) return h;
        h.putBoolean("found", house.found());
        int[] b = house.bounds;
        if (b.length == 6) {
            h.putInt("w", b[3] - b[0] + 1);
            h.putInt("d", b[5] - b[2] + 1);
            h.putInt("bed", ((house.bed.getX() - b[0]) << 16) | ((house.bed.getZ() - b[2]) & 0xffff));
        }
        h.putIntArray("front", house.frontDoors);
        ListTag rooms = new ListTag();
        for (com.cybersicilian.exile_core.house.HouseData.Room r : house.rooms) {
            CompoundTag rt = new CompoundTag();
            rt.putString("type", r.type());
            rt.putString("source", r.source());
            rt.putDouble("score", r.score());
            rt.putInt("tier", com.cybersicilian.exile.rules.HomeScore.tier(r.score()));
            rt.putString("problems", String.join(",", r.problems()));
            rt.putBoolean("bed", r.bed());
            rt.putIntArray("plan", r.plan());
            rooms.add(rt);
        }
        h.put("rooms", rooms);
        return h;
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
        return new LedgerView(ch, skills, feats, bgs, meals, notes, table, readLeads(t), opt(t, "pinned"),
                readHome(t.getCompound("home")), LedgerPlaces.read(t.getList("places", Tag.TAG_COMPOUND)),
                BestiaryView.read(t.getCompound("bestiary")));
    }

    static Home readHome(CompoundTag h) {
        if (!h.getBoolean("present")) {
            return new Home(false, false, 0, 0, -1, new int[0], List.of(), h.getDouble("score"),
                    h.contains("mult") ? h.getDouble("mult") : 1);
        }
        List<HomeRoom> rooms = new ArrayList<>();
        ListTag rl = h.getList("rooms", Tag.TAG_COMPOUND);
        for (int i = 0; i < rl.size(); i++) {
            CompoundTag r = rl.getCompound(i);
            String p = r.getString("problems");
            rooms.add(new HomeRoom(r.getString("type"), r.getString("source"), r.getDouble("score"), r.getInt("tier"),
                    p.isEmpty() ? List.of() : List.of(p.split(",")), r.getBoolean("bed"), r.getIntArray("plan")));
        }
        return new Home(true, h.getBoolean("found"), h.getInt("w"), h.getInt("d"), h.contains("bed") ? h.getInt("bed") : -1,
                h.getIntArray("front"), rooms, h.getDouble("score"), h.getDouble("mult"));
    }

    public SkillPage skill(Skill s) {
        for (SkillPage p : skills) if (p.skill == s) return p;
        return null;
    }
}
