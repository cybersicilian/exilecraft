package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.character.CharacterTable;
import com.cybersicilian.exile.rules.Attribute;
import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.CharacterLevel;
import com.cybersicilian.exile.rules.Draft;
import com.cybersicilian.exile.rules.Feats;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Nutrients;
import com.cybersicilian.exile.rules.Perks;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillTree;
import com.cybersicilian.exile.rules.Stomach;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryView;
import com.cybersicilian.exile_core.bestiary.SpecimenView;
import com.cybersicilian.exile_core.bestiary.Specimens;
import com.cybersicilian.exile_core.character.CharacterTags;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.data.PlayerData;
import com.cybersicilian.exile_core.food.FoodEvents;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SkillDraft;
import com.cybersicilian.exile_core.skills.RowOffers;
import com.cybersicilian.exile_core.storage.InventoryLock;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;

/**
 * Everything the Ledger's pages show, read on the server and sent by changed section when the book opens (and again after each
 * choice made in it). Plain records so the client screen never touches server tables. Discovery first (Ian,
 * 2026-11-29): only skills the player has trained are written, only the feats they took or were dealt, and only the
 * unlocks already reached. A trained skill's perks are all written (Ian, 2026-12-04: "Locked perks should be
 * silhouetted and show what level"), but a perk's name and text only once it was taken or dealt.
 */
public record LedgerView(Self character, List<Card> offer, List<SkillPage> skills, List<FeatLine> feats,
                         List<BackgroundLine> backgrounds, Meals meals, List<LedgerNotes.Note> notes, int liveNotes, int hintStart,
                         List<TableLine> table, Home home,
                         List<LedgerPlaces.Place> places, BestiaryView bestiary, SpecimenView specimens, List<LibraryPage.Book> library) {

    public record Self(int level, double xp, double from, double to, int drafts, int[] attributes, int limbBonus,
                            int stamina, int carry, int mana,
                            String species, String speciesText, String background, String kit, List<Trait> traits,
                            List<CharacterTags.Shown> tags) {}

    /** stat is {@code <skill>.<stat>}, its icon's name. */
    public record Bonus(String stat, String text, String value) {}

    /**
     * Something a skill gives at a level that is neither perk nor feat. A plain one (items empty) is a passive gain,
     * always shown; a recipe one is a set of recipes that craft cleanly from that level (hard: not at all below it),
     * items the first few things they make by id, count how many in all. Its icon is items' first, a silhouette until
     * reached (Ian, 2026-12-04).
     */
    public record Unlock(int level, String text, List<ResourceLocation> items, int count, boolean hard) {
        public boolean recipes() { return !items.isEmpty(); }
    }

    /** How many of a recipe unlock's items travel, for its icon and the names on hover. */
    private static final int ITEMS_SHOWN = 8;

    // Server-owned recipe descriptions only. Never reuse a player's levels, visibility or perks.
    private record Unlocks(SkillTable.Def definition, List<RecipeSkills.Shown> recipes, ListTag rows) {}
    private static final java.util.Map<Skill, Unlocks> UNLOCKS = new java.util.HashMap<>();

    static void clearUnlocks() { UNLOCKS.clear(); }

    private static ListTag unlocks(SkillTable.Def def, List<RecipeSkills.Shown> recipes) {
        Unlocks cached = UNLOCKS.get(def.skill());
        if (cached != null && cached.definition == def && cached.recipes == recipes) return cached.rows;
        List<CompoundTag> unlocks = new ArrayList<>();
        for (SkillTable.Unlock u : def.unlocks()) {
            CompoundTag ut = new CompoundTag();
            ut.putInt("level", u.level());
            ut.putString("text", u.text());
            unlocks.add(ut);
        }
        for (RecipeSkills.Shown r : recipes) {
            CompoundTag ut = new CompoundTag();
            ut.putInt("level", r.level());
            ListTag items = new ListTag();
            r.items().stream().limit(ITEMS_SHOWN).forEach(i -> items.add(StringTag.valueOf(i.toString())));
            ut.put("items", items);
            ut.putInt("count", r.items().size());
            ut.putBoolean("hard", r.hard());
            unlocks.add(ut);
        }
        unlocks.sort((a, b) -> Integer.compare(a.getInt("level"), b.getInt("level")));
        ListTag ul = new ListTag();
        ul.addAll(unlocks);
        UNLOCKS.put(def.skill(), new Unlocks(def, recipes, ul));
        return ul;
    }

    /**
     * One card of the level-up offer. kind is a {@link com.cybersicilian.exile.rules.Draft.Kind} id; an attribute
     * card's name and text come from the client's lang file, so they are empty here.
     * fresh: no player in this world has kept it yet.
     */
    public record Card(String key, String kind, String id, String name, String text, String skill,
                       boolean fresh, com.cybersicilian.exile_core.skills.PerkGuide.Guide guide) {
        public boolean attribute() { return "attribute".equals(kind); }
    }

    /**
     * One of a skill's perks. known: taken, or dealt and passed over (glimpsed); a perk not known comes without its
     * name and text and is drawn as a silhouette. branch: the row it sits in. level: the skill level it needs.
     * open: not known yet, but a level-up may deal it now (its level reached, the perk before it taken).
     * guide: what it needs, how to use it and whether it acts yet (a known perk's only).
     */
    public record PerkLine(String id, String name, String text, boolean taken, boolean known, String branch, int level,
                           boolean open, com.cybersicilian.exile_core.skills.PerkGuide.Guide guide) {}

    /**
     * over and group: the superskill it nests under (null for none, or a superskill itself) and its group's name there.
     * unlocks: all of them in level order, reached or not, the recipe ones among them. nextUnlock: the level of the
     * next plain one, or 0 when none is left. form: a transformation's skill, listed on the Forms spread, not Skills.
     */
    public record SkillPage(Skill skill, @Nullable Skill over, String group, int level, long xp, long from, long to,
                            int legendary, boolean canLegendary,
                            String trainedBy, String stations, List<Bonus> bonuses, List<Unlock> unlocks,
                            int nextUnlock, List<PerkLine> perks, boolean form) {
        public int taken() { return (int) perks.stream().filter(PerkLine::taken).count(); }

        public float fraction() { return to <= from ? 1f : (float) (xp - from) / (to - from); }
    }

    /** A feat the player took, or was dealt and passed over. */
    public record FeatLine(String id, String name, String text, boolean taken) {}

    public record BackgroundLine(String id, String name, String headStart, String trait, String flaw) {}

    /** A good table's effect still on the player, and the minutes it has left. */
    public record TableLine(String effect, int minutes) {}

    public record MealLine(String food, double calories, String tier, Nutrients nutrients) {}

    public record Meals(double calories, int max, double[] nutrients, double density, double balance, double variety,
                        double meals, double home, double homeScore, double total, List<MealLine> recent,
                        boolean needsOff, double rest, double exertion, double remembered, int mealCount) {
        public boolean starving() { return !needsOff && calories <= 0; }
        public double effectiveXp() { return starving() ? 0 : total; }
    }

    /**
     * One room of the home, as the Home page draws it, and how much of its score the house counts
     * ({@link com.cybersicilian.exile.rules.HomeScore#houseShares}).
     */
    public record HomeRoom(HouseData.Room room, double share, String climate) {
        public int tier() { return HomeScore.tier(room.score()); }

        /** The room's climate bands (#436), {@code warmth,wetness,storage} ids, or none when it was not read. */
        public String[] bands() { return climate.isEmpty() ? new String[0] : climate.split(","); }
    }

    /**
     * The player's home. present is false before a bed is claimed; found is false when the claimed bed's room
     * isn't enclosed. bed and frontDoors are packed like plan.
     */
    public record Home(boolean present, boolean found, int width, int depth, int bed, int[] frontDoors,
                       List<HomeRoom> rooms, double score, double multiplier, boolean rested, Here here) {
        static final Home NONE = new Home(false, false, 0, 0, -1, new int[0], List.of(), 0, 1, true, Here.NONE);
    }

    /**
     * The climate where the player stood when the book opened (#807: Complicated Bees' meter folded in; #3309: fitting
     * crop climate bands): the room's when in a closed one, else outdoors. beeTemperature and beeHumidity are the bee
     * bands' lang keys, or "" without Complicated Bees.
     */
    public record Here(boolean read, double tempC, double humidity, boolean indoors, String beeTemperature,
                       String beeHumidity, List<String> cropBands) {
        static final Here NONE = new Here(false, 0, 0, false, "", "", List.of());

        public RoomClimate.Warmth warmth() { return RoomClimate.Warmth.of(tempC); }

        public RoomClimate.Wetness wetness() { return RoomClimate.Wetness.of(humidity); }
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
        c.putDouble("from", CharacterLevel.xpForLevel(level, p.characterTotal()));
        c.putDouble("to", CharacterLevel.xpForLevel(level + 1, p.characterTotal()));
        c.putInt("drafts", p.draftsPending());
        int[] attrs = new int[Attribute.values().length];
        // The vessels taken in, and what they and gear give together (Vitals): levels raise no stat.
        for (Attribute a : Attribute.values()) attrs[a.ordinal()] = com.cybersicilian.exile_core.vitals.Vitals.raises(player, a);
        c.putIntArray("attrs", attrs);
        c.putInt("limb", com.cybersicilian.exile_core.vitals.Vitals.limbBonus(player));
        c.putInt("stamina", com.cybersicilian.exile_core.vitals.Vitals.staminaBonus(player));
        c.putInt("carry", 0);
        c.putInt("mana", com.cybersicilian.exile_core.vitals.Vitals.focusBonus(player));
        Background bg = p.background() == null ? null : SkillTable.backgrounds().get(p.background());
        if (bg != null) {
            c.putString("bg", bg.name());
            c.putString("kit", bg.kitText());
        }
        Species species = Characters.species(player);
        if (species != null) {
            c.putString("species", species.name());
            c.putString("species_text", species.text());
        }
        c.put("traits", Trait.write(player, p, bg));
        ListTag tags = new ListTag();
        for (CharacterTags.Shown s : CharacterTags.shown(player)) {
            CompoundTag st = new CompoundTag();
            st.putString("id", s.id());
            st.putString("name", s.name());
            st.putString("from", s.from());
            st.putString("icon", s.icon());
            tags.add(st);
        }
        c.put("tags", tags);
        t.put("character", c);

        ListTag offer = new ListTag();
        java.util.Set<String> census = com.cybersicilian.exile_core.skills.PerkCensus.get(player.server).picked();
        for (String key : SkillDraft.dealIfNeeded(player)) {
            SkillDraft.describe(key).ifPresent(shown -> {
                CompoundTag ct = new CompoundTag();
                ct.putString("key", key);
                ct.putString("kind", shown.card().kind().id());
                ct.putString("id", shown.card().id());
                ct.putString("name", shown.name());
                ct.putString("text", shown.text());
                ct.putString("skill", shown.skill() == null ? "" : shown.skill().id());
                ct.putBoolean("fresh", shown.card().kind() != Draft.Kind.ATTRIBUTE && !census.contains(key));
                if (shown.card().kind() == Draft.Kind.PERK) com.cybersicilian.exile_core.skills.PerkGuide.put(ct, shown.card().id());
                offer.add(ct);
            });
        }
        t.put("offer", offer);

        RowOffers rowOffers = new RowOffers(p, ExileSkills.granted(player, InventoryLock.ROWS_GRANT));
        ListTag skills = new ListTag();
        SkillTree tree = SkillTable.tree();
        for (Skill s : tree.ordered(List.of(Skill.values()))) {
            boolean found = p.discovered(s) || tree.under(s).stream().anyMatch(p::discovered);
            if (!found || !com.cybersicilian.exile_core.forms.Forms.visible(player, s)) continue;   // a form's tree shows with the form
            CompoundTag k = new CompoundTag();
            int lvl = p.level(s);
            k.putString("id", s.id());
            k.putString("area", s.area().id());   // a data skill registers on the client from this
            k.putInt("importance", s.importance());   // its weight on the character level, shown as pips (#2106)
            k.putBoolean("levelled", s.levelled());
            k.putBoolean("form", com.cybersicilian.exile_core.forms.FormTable.ofSkill(s).isPresent());   // on the Forms spread (#1110)
            tree.over(s).ifPresent(over -> k.putString("over", over.id()));
            tree.group(s).ifPresent(g -> k.putString("group", g.name()));
            k.putInt("level", lvl);
            // at 99 the XP past it shows only with Overachiever's Show-Off (#2104)
            k.putLong("xp", lvl >= XpCurve.MAX_LEVEL && !com.cybersicilian.exile_core.skills.Overachiever.showsOff(player)
                    ? XpCurve.xpForLevel(lvl) : p.xp(s));
            k.putLong("from", XpCurve.xpForLevel(lvl));
            k.putLong("to", lvl >= XpCurve.MAX_LEVEL ? XpCurve.xpForLevel(lvl) : XpCurve.xpForLevel(lvl + 1));
            k.putInt("legendary", p.legendary(s));
            k.putBoolean("can_legendary", p.canMakeLegendary(s));
            SkillTable.def(s).ifPresent(def -> {
                k.putString("trained_by", def.trainedBy());
                k.putString("stations", def.stations());
                ListTag bonuses = new ListTag();
                def.forEachActiveBonus((stat, at99) -> {
                    CompoundTag b = new CompoundTag();
                    b.putString("stat", stat);
                    b.putString("text", def.bonusText().getOrDefault(stat, stat));
                    double now = ExileSkills.bonus(player, stat);
                    b.putString("value", at99 >= 2 ? String.format(Locale.ROOT, "%.1f", now)
                            : String.format(Locale.ROOT, "%.1f%%", now * 100));
                    bonuses.add(b);
                });
                k.put("bonuses", bonuses);
                // Every unlock, reached or not (passives always shown), then the recipes that steady at a level.
                for (SkillTable.Unlock u : def.unlocks()) {
                    if (u.level() > lvl) { k.putInt("next_unlock", u.level()); break; }
                }
                k.put("unlocks", unlocks(def, RecipeSkills.INSTANCE.shown(s, player.server.getRecipeManager(), player.registryAccess())));
                ListTag perks = new ListTag();
                for (Perks.Node n : def.constellation().nodes()) {
                    if (n.isRoot()) continue;   // the skill itself, never dealt
                    boolean taken = p.has(n.id());
                    boolean known = taken || p.seen().contains(new Draft.Card(Draft.Kind.PERK, n.id()).key());
                    CompoundTag pt = known ? line(n.id(), n.name(), n.text(), taken) : line(n.id(), "", "", false);
                    if (known) com.cybersicilian.exile_core.skills.PerkGuide.put(pt, n.id());
                    pt.putBoolean("known", known);
                    pt.putString("branch", n.branch());
                    pt.putInt("level", n.level());
                    if (!known) pt.putBoolean("open", Perks.eligible(n, lvl, p.perks())
                            && rowOffers.test(new Draft.Card(Draft.Kind.PERK, n.id())));
                    perks.add(pt);
                }
                k.put("perks", perks);
            });
            skills.add(k);
        }
        t.put("skills", skills);

        ListTag feats = new ListTag();
        for (Feats.Feat f : SkillTable.allFeats()) {
            boolean taken = p.hasFeat(f.id());
            if (taken || p.seen().contains(new Draft.Card(Draft.Kind.FEAT, f.id()).key())) {
                feats.add(line(f.id(), f.name(), f.text(), taken));
            }
        }
        t.put("feats", feats);

        ListTag bgs = new ListTag();
        if (p.background() == null) {
            for (Background b : SkillTable.backgrounds().values()) {
                CompoundTag bt = new CompoundTag();
                bt.putString("id", b.id());
                bt.putString("name", b.name());
                bt.putString("head", String.join(",", b.headStart().stream().map(Skill::id).toList()));
                bt.putString("trait", b.kitText());
                bt.putString("flaw", CharacterTable.flawText(b, player.getData(Characters.DATA).species()));
                bgs.add(bt);
            }
        }
        t.put("backgrounds", bgs);

        CompoundTag m = new CompoundTag();
        Stomach stomach = data.stomach();
        m.putDouble("cal", data.calories().calories());
        m.putInt("max", data.calories().max());
        if (!data.needsOff()) {
            m.putDouble("rest", data.calories().scaledCost(FoodEvents.burnPerSecond(player, false)));
            m.putDouble("exertion", data.calories().scaledCost(FoodEvents.burnPerSecond(player, true)));
        }
        m.putDouble("remembered", stomach.totalCalories());
        Nutrients avg = stomach.average();
        m.putDouble("c", avg.carbs());
        m.putDouble("p", avg.protein());
        m.putDouble("f", avg.fat());
        m.putDouble("v", avg.vitamins());
        m.putDouble("density", stomach.density());
        m.putDouble("balance", stomach.balance());
        m.putDouble("variety", stomach.variety());
        m.putDouble("meals", data.mealsMultiplier());
        m.putBoolean("needs_off", data.needsOff());
        m.putDouble("home", data.homeMultiplier());
        m.putDouble("home_score", data.homeScore());
        m.putDouble("total", data.multiplier());
        List<Stomach.Entry> entries = new ArrayList<>();
        stomach.entries().forEach(entries::add);
        m.putInt("meal_count", entries.size());
        ListTag recent = new ListTag();
        for (int i = entries.size() - 1; i >= 0 && recent.size() < RECENT_MEALS; i--) {
            Stomach.Entry e = entries.get(i);
            CompoundTag et = new CompoundTag();
            et.putString("food", e.foodId());
            et.putDouble("cal", e.calories());
            et.putString("tier", e.tier().id());
            et.putDouble("c", e.nutrients().carbs());
            et.putDouble("p", e.nutrients().protein());
            et.putDouble("f", e.nutrients().fat());
            et.putDouble("v", e.nutrients().vitamins());
            recent.add(et);
        }
        m.put("recent", recent);
        t.put("meals", m);

        // the Diary's notes: lines other systems wrote (a worker who quit, #694), then the first-steps hints this player has
        // met, newest first, as translation keys with their day (never shown on screen; the book is where they are written)
        ListTag notes = new ListTag();
        for (LedgerNotes.Note n : LedgerNotes.live(player)) notes.add(n.save());   // outstanding objectives first (#26)
        t.putInt("liveNotes", notes.size());
        for (LedgerNotes.Note n : LedgerNotes.of(player.server, Characters.id(player))) notes.add(n.save());
        t.putInt("hintStart", notes.size());
        com.cybersicilian.exile_core.hints.HintsSeen met = player.getData(com.cybersicilian.exile_core.hints.ExileHints.SEEN);
        List<String> seen = new ArrayList<>(met.ids());
        for (int i = seen.size() - 1; i >= 0; i--) {
            com.cybersicilian.exile.rules.hints.Hint h = com.cybersicilian.exile_core.hints.HintTable.INSTANCE.book().byId(seen.get(i));
            if (h != null) notes.add(new LedgerNotes.Note(h.text(), met.day(h.id()).orElse(LedgerNotes.UNDATED)).save());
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
        t.put("home", writeHome(player, data));
        t.put("places", LedgerPlaces.write(player));
        t.put(FishingPage.KEY, FishingPage.write(player));
        t.put(ChartPage.KEY, ChartPage.write(player));
        t.put(HistoryPage.KEY, HistoryPage.write(player));
        t.put(TonguesPage.KEY, TonguesPage.write(player));
        t.put(RealmPage.KEY, RealmPage.write(player));
        t.put(WantedPage.KEY, WantedPage.write(player));
        t.put(ResearchPage.KEY, ResearchPage.write(player));
        t.put(LastPage.KEY, LastPage.write(player));
        t.put("bestiary", Bestiary.view(player).write());
        t.put("specimens", Specimens.view(player).write());
        net.minecraft.nbt.ListTag library = com.cybersicilian.exile_core.lore.LoreBooks.writeLibrary(player);
        library.addAll(LibraryPage.writeScenes(player));
        t.put("library", library);
        return t;
    }

    private static CompoundTag line(String id, String name, String text, boolean taken) {
        CompoundTag t = new CompoundTag();
        t.putString("id", id);
        t.putString("name", name);
        t.putString("text", text);
        t.putBoolean("taken", taken);
        return t;
    }

    static CompoundTag writeHome(ServerPlayer player, PlayerData data) {
        CompoundTag h = new CompoundTag();
        HouseData.House house = HouseData.get(player.server).of(Characters.id(player));
        h.putBoolean("present", house != null);
        h.putDouble("score", data.homeScore());
        h.putDouble("mult", data.homeMultiplier());
        h.putBoolean("unrested", !data.rested());
        h.put("here", writeHere(player));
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
        for (HouseData.Room r : house.rooms) {
            CompoundTag rt = r.save();
            if (player.level().dimension().location().toString().equals(house.dimension)) {
                // the room's bands now, and how food keeps there over a day (crocks read the day's average)
                var now = com.cybersicilian.exile_core.world.RoomClimates.nearby(player.level(), r.start(), false);
                var day = com.cybersicilian.exile_core.world.RoomClimates.nearby(player.level(), r.start(), false,
                        com.cybersicilian.exile.rules.RoomClimate.AVERAGE_SUN);
                rt.putString("climate", now.warmth().id() + "," + now.wetness().id() + ","
                        + day.storage().name().toLowerCase(Locale.ROOT));
            }
            rooms.add(rt);
        }
        h.put("rooms", rooms);
        return h;
    }

    /** {@link Here}, read on the server: the room's climate at the player's feet, or the outdoor one. */
    static CompoundTag writeHere(ServerPlayer player) {
        net.minecraft.world.level.Level level = player.level();
        net.minecraft.core.BlockPos pos = player.blockPosition();
        var room = com.cybersicilian.exile_core.world.RoomClimates.inRoom(level, pos);
        var r = room != null ? room : com.cybersicilian.exile_core.world.RoomClimates.nearby(level, pos, true);
        CompoundTag t = new CompoundTag();
        t.putDouble("c", r.tempC());
        t.putDouble("h", r.humidity());
        t.putBoolean("indoors", room != null);
        String[] bees = com.cybersicilian.exile_core.compat.bees.BeeRooms.bandKeys(level, pos);
        if (bees != null) {
            t.putString("bee_t", bees[0]);
            t.putString("bee_h", bees[1]);
        }
        ListTag crops = new ListTag();
        for (String id : com.cybersicilian.exile_core.world.CropBands.fitting(r)) crops.add(StringTag.valueOf(id));
        if (!crops.isEmpty()) t.put("crops", crops);
        return t;
    }

    static Here readHere(CompoundTag t) {
        if (!t.contains("c")) return Here.NONE;
        List<String> crops = new ArrayList<>();
        ListTag cl = t.getList("crops", Tag.TAG_STRING);
        for (int i = 0; i < cl.size(); i++) crops.add(cl.getString(i));
        return new Here(true, t.getDouble("c"), t.getDouble("h"), t.getBoolean("indoors"), t.getString("bee_t"),
                t.getString("bee_h"), List.copyOf(crops));
    }

    // ---- Client: read ---------------------------------------------------------------------------------------

    public static LedgerView read(CompoundTag t) { return read(t, null); }

    public static LedgerView read(CompoundTag t, @Nullable List<SkillPage> unchangedSkills) {
        CompoundTag c = t.getCompound("character");
        int[] attrs = c.getIntArray("attrs");
        if (attrs.length < Attribute.values().length) attrs = new int[Attribute.values().length];
        Self ch = new Self(c.getInt("level"), c.getDouble("xp"), c.getDouble("from"), c.getDouble("to"),
                c.getInt("drafts"), attrs, c.getInt("limb"), c.getInt("stamina"), c.getInt("carry"), c.getInt("mana"),
                c.getString("species"), c.getString("species_text"), c.contains("bg") ? c.getString("bg") : null,
                c.getString("kit"), Trait.read(c.getList("traits", Tag.TAG_COMPOUND)),
                c.getList("tags", Tag.TAG_COMPOUND).stream().map(e -> (CompoundTag) e).map(e -> new CharacterTags.Shown(
                        e.getString("id"), e.getString("name"), e.getString("from"), e.getString("icon"))).toList());

        List<SkillPage> skills = unchangedSkills == null ? readSkills(t) : unchangedSkills;

        List<Card> offer = new ArrayList<>();
        ListTag ol = t.getList("offer", Tag.TAG_COMPOUND);
        for (int i = 0; i < ol.size(); i++) {
            CompoundTag o = ol.getCompound(i);
            offer.add(new Card(o.getString("key"), o.getString("kind"), o.getString("id"), o.getString("name"),
                    o.getString("text"), o.getString("skill"), o.getBoolean("fresh"),
                    com.cybersicilian.exile_core.skills.PerkGuide.read(o)));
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
            recent.add(new MealLine(e.getString("food"), e.getDouble("cal"), e.getString("tier"),
                    new Nutrients(e.getDouble("c"), e.getDouble("p"), e.getDouble("f"), e.getDouble("v"))));
        }
        Meals meals = new Meals(m.getDouble("cal"), m.getInt("max"),
                new double[] {m.getDouble("c"), m.getDouble("p"), m.getDouble("f"), m.getDouble("v")},
                m.getDouble("density"), m.getDouble("balance"), m.getDouble("variety"), m.getDouble("meals"),
                m.getDouble("home"), m.getDouble("home_score"), m.getDouble("total"), recent, m.getBoolean("needs_off"),
                m.getDouble("rest"), m.getDouble("exertion"), m.getDouble("remembered"), m.getInt("meal_count"));
        List<LedgerNotes.Note> notes = new ArrayList<>();
        ListTag nl = t.getList("notes", Tag.TAG_COMPOUND);
        for (int i = 0; i < nl.size(); i++) notes.add(LedgerNotes.Note.load(nl.getCompound(i)));
        List<TableLine> table = new ArrayList<>();
        ListTag tl = t.getList("table", Tag.TAG_COMPOUND);
        for (int i = 0; i < tl.size(); i++) table.add(new TableLine(tl.getCompound(i).getString("effect"), tl.getCompound(i).getInt("min")));
        return new LedgerView(ch, offer, skills, feats, bgs, meals, notes, t.getInt("liveNotes"), t.getInt("hintStart"), table, readHome(t.getCompound("home")),
                LedgerPlaces.read(t.getList("places", Tag.TAG_COMPOUND)),
                BestiaryView.read(t.getCompound("bestiary")), SpecimenView.read(t.getCompound("specimens")), LibraryPage.read(t.getList("library", Tag.TAG_COMPOUND)));
    }

    static Home readHome(CompoundTag h) {
        if (!h.getBoolean("present")) {
            return new Home(false, false, 0, 0, -1, new int[0], List.of(), h.getDouble("score"),
                    h.contains("mult") ? h.getDouble("mult") : 1, !h.getBoolean("unrested"), readHere(h.getCompound("here")));
        }
        List<HouseData.Room> read = new ArrayList<>();
        ListTag rl = h.getList("rooms", Tag.TAG_COMPOUND);
        for (int i = 0; i < rl.size(); i++) read.add(HouseData.Room.load(rl.getCompound(i)));
        double[] shares = HomeScore.houseShares(read.stream()
                .map(r -> new HomeScore.HouseRoom(r.type(), r.score(), r.bed())).toList());
        List<HomeRoom> rooms = new ArrayList<>();
        for (int i = 0; i < read.size(); i++) rooms.add(new HomeRoom(read.get(i), shares[i], rl.getCompound(i).getString("climate")));
        return new Home(true, h.getBoolean("found"), h.getInt("w"), h.getInt("d"), h.contains("bed") ? h.getInt("bed") : -1,
                h.getIntArray("front"), rooms, h.getDouble("score"), h.getDouble("mult"),
                !h.getBoolean("unrested"), readHere(h.getCompound("here")));
    }

    private static List<SkillPage> readSkills(CompoundTag t) {
        List<SkillPage> skills = new ArrayList<>();
        ListTag sl = t.getList("skills", Tag.TAG_COMPOUND);
        for (int i = 0; i < sl.size(); i++) {
            CompoundTag k = sl.getCompound(i);
            Skill s, over;
            try {
                s = k.contains("levelled") ? Skill.of(k.getString("id"), Skill.Area.byId(k.getString("area")), k.getBoolean("levelled"))
                        : Skill.of(k.getString("id"), Skill.Area.byId(k.getString("area")));
                if (k.contains("importance")) s.importance(Math.max(1, Math.min(5, k.getInt("importance"))));
                over = k.contains("over") ? Skill.of(k.getString("over"), Skill.Area.SUPER) : null;
            } catch (IllegalArgumentException bad) {
                continue;
            }
            List<Bonus> bonuses = new ArrayList<>();
            ListTag bl = k.getList("bonuses", Tag.TAG_COMPOUND);
            for (int j = 0; j < bl.size(); j++) {
                CompoundTag b = bl.getCompound(j);
                bonuses.add(new Bonus(b.getString("stat"), b.getString("text"), b.getString("value")));
            }
            List<Unlock> unlocks = new ArrayList<>();
            ListTag ul = k.getList("unlocks", Tag.TAG_COMPOUND);
            for (int j = 0; j < ul.size(); j++) {
                CompoundTag ut = ul.getCompound(j);
                List<ResourceLocation> items = new ArrayList<>();
                ListTag il = ut.getList("items", Tag.TAG_STRING);
                for (int m = 0; m < il.size(); m++) {
                    ResourceLocation id = ResourceLocation.tryParse(il.getString(m));
                    if (id != null) items.add(id);
                }
                unlocks.add(new Unlock(ut.getInt("level"), ut.getString("text"), List.copyOf(items), ut.getInt("count"), ut.getBoolean("hard")));
            }
            List<PerkLine> perks = new ArrayList<>();
            ListTag pl = k.getList("perks", Tag.TAG_COMPOUND);
            for (int j = 0; j < pl.size(); j++) {
                CompoundTag pt = pl.getCompound(j);
                perks.add(new PerkLine(pt.getString("id"), pt.getString("name"), pt.getString("text"), pt.getBoolean("taken"),
                        pt.getBoolean("known"), pt.getString("branch"), pt.getInt("level"), pt.getBoolean("open"),
                        com.cybersicilian.exile_core.skills.PerkGuide.read(pt)));
            }
            skills.add(new SkillPage(s, over, k.getString("group"), k.getInt("level"), k.getLong("xp"), k.getLong("from"), k.getLong("to"),
                    k.getInt("legendary"), k.getBoolean("can_legendary"), k.getString("trained_by"),
                    k.getString("stations"), bonuses, unlocks, k.getInt("next_unlock"), perks, k.getBoolean("form")));
        }
        return skills;
    }

    public SkillPage skill(Skill s) {
        for (SkillPage p : skills) if (p.skill == s) return p;
        return null;
    }
}
