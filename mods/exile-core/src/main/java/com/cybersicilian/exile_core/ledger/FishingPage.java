package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.FishingRules.Water;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.fishing.CritterBait;
import com.cybersicilian.exile_core.fishing.FishBook;
import com.cybersicilian.exile_core.fishing.FishRecords;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Fishing;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;

/**
 * The Ledger's fish gallery (#350, #2709), in place of Tide's fishing journal (a screen, off in the pack): every species
 * the player has caught (the {@code catch:<item>} firsts that {@link Fishing} records) out of every fish a line can bring
 * up ({@link FishBook}), each with its water, its Bestiary page and how far that is studied (a catch is a study), its
 * scientific name once the page shows it, the angler's best length against the species record, and the count in each habitat.
 * With a clock in hand or Tide Reader, each catch also shows its best hours,
 * weather and moon. Every bait and what it does (Tide's bait and live critters, #2188) is listed too, and the nearest
 * town Angler's fish of the day with its water and hours (#1182). Sent inside the Ledger's pages under {@code "fishing"};
 * the client keeps the last one in {@link #latest}.
 */
public record FishingPage(List<Caught> caught, int total, List<WaterLine> waters, boolean reader, List<BaitLine> baits, Ask ask) {
    /**
     * One species caught.
     *
     * @param creature the creature it is (drawn on its plate), or "" when it has none
     * @param page   the Bestiary page its catches study (its species' page), or "" when it has none
     * @param stage  the stage that page has reached; {@code stages} how many it has
     * @param named  whether the page shows its scientific name yet
     * @param best   the angler's longest in cm, or 0; {@code record} the species' record in cm, or 0
     */
    public record Caught(String item, String water, String creature, String page, int stage, int stages, boolean named, double best, double record,
                         String hours, String weather, String moon) {}

    /** Species caught out of the local catalog for this habitat. */
    public record WaterLine(String water, int caught, int total) {
        public String count() { return caught + "/" + total; }
    }

    /** One bait: an item, or a critter in a net ({@code critter}); its bite speed and luck levels; whether it works in lava. */
    public record BaitLine(String id, boolean critter, int speed, int luck, boolean lava, int keep, int crates, List<String> draws) {
        /** A bait's own doing as the page carries it: keep and crates in percent, each draw as {@code key=percent}. */
        static BaitLine of(String id, boolean critter, int speed, int luck, boolean lava, CritterBait.Bait own) {
            List<String> draws = new ArrayList<>();
            if (own != null) own.draws().forEach(d -> draws.add(d.key() + "=" + Math.round(d.weight() * 100)));
            return new BaitLine(id, critter, speed, luck, lava, own == null ? 0 : (int) Math.round(own.keep() * 100),
                    own == null ? 100 : (int) Math.round(own.crates() * 100), draws);
        }
    }

    /**
     * The fish a town's Angler wants today (#1182): its item id ("" when no Angler is near), its water and hours, the
     * town, and whether this player has already brought it today.
     */
    public record Ask(String item, String water, String hours, String town, boolean done) {
        public static final Ask NONE = new Ask("", "", "", "", false);
    }

    /** What an Angler near a player asks today: the fish, the town's name, whether it was brought. Set by Exile Commons. */
    public record Wanted(Item fish, String town, boolean done) {}

    /** Exile Commons installs its Anglers here; without it no fish is asked for. */
    public static volatile java.util.function.Function<ServerPlayer, java.util.Optional<Wanted>> anglers = p -> java.util.Optional.empty();

    static final String KEY = "fishing", FIRST = "catch:", READER = "fishing.tide_reader";
    public static final FishingPage EMPTY = new FishingPage(List.of(), 0, List.of(), false, List.of(), Ask.NONE);
    /** Client: the page from the last Ledger the server sent. */
    public static FishingPage latest = EMPTY;

    public static CompoundTag write(ServerPlayer player) {
        boolean reader = player.isHolding(net.minecraft.world.item.Items.CLOCK) || ExileSkills.has(player, READER);
        int[] landed = new int[Water.values().length];
        int[] habitat = new int[Water.values().length];
        Map<Item, FishBook.Fish> book = FishBook.all(player.server);
        Set<Item> every = new HashSet<>(book.keySet());
        ListTag caught = new ListTag();
        for (String first : ExileXp.of(player).progress().firsts().stream().filter(f -> f.startsWith(FIRST)).sorted().toList()) {
            ResourceLocation id = ResourceLocation.tryParse(first.substring(FIRST.length()));
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            every.add(item);
            FishBook.Fish fish = book.get(item);
            CompoundTag c = new CompoundTag();
            c.putString("item", id.toString());
            Water habitatOfCatch = Fishing.waterOf(item.builtInRegistryHolder());
            landed[habitatOfCatch.ordinal()]++;
            c.putString("water", habitatOfCatch.id());
            if (fish != null && fish.creature() != null) c.putString("creature", fish.creature().toString());
            BestiaryEntry page = fish == null || fish.creature() == null ? null : BestiaryBook.of(fish.creature()).orElse(null);
            if (page != null) {
                ResourceLocation entity = ResourceLocation.parse(page.entity());
                c.putString("page", page.entity());
                c.putInt("stage", Bestiary.stage(player, entity));
                c.putInt("stages", page.stages().size());
                c.putBoolean("named", Bestiary.revealed(player, entity).contains(Field.TAXON));
            }
            c.putDouble("best", FishRecords.of(player).best(id));
            if (fish != null) {
                c.putDouble("record", fish.recordCm());
                if (reader) {
                    c.putString("hours", fish.hours());
                    c.putString("weather", fish.weather());
                    c.putString("moon", fish.moon());
                }
            }
            caught.add(c);
        }
        for (Item item : every) habitat[Fishing.waterOf(item.builtInRegistryHolder()).ordinal()]++;
        ListTag waters = new ListTag();
        for (Water water : Water.values()) {
            CompoundTag w = new CompoundTag();
            w.putString("water", water.id());
            w.putInt("caught", landed[water.ordinal()]);
            w.putInt("total", habitat[water.ordinal()]);
            waters.add(w);
        }
        CompoundTag t = new CompoundTag();
        t.put("caught", caught);
        t.putInt("total", every.size());
        t.put("waters", waters);
        t.putBoolean("reader", reader);
        t.put("baits", baits(player));
        anglers.apply(player).ifPresent(w -> {
            CompoundTag a = new CompoundTag();
            a.putString("item", BuiltInRegistries.ITEM.getKey(w.fish()).toString());
            a.putString("water", Fishing.waterOf(w.fish().builtInRegistryHolder()).id());
            a.putString("hours", FishBook.of(player.server, w.fish()).map(FishBook.Fish::hours).orElse(""));
            a.putString("town", w.town());
            a.putBoolean("done", w.done());
            t.put("ask", a);
        });
        return t;
    }

    /** Every bait whose item or critter is in the game: Tide's own and the live ones ({@link CritterBait}). */
    private static ListTag baits(ServerPlayer player) {
        Map<ResourceLocation, CritterBait.Bait> items = new TreeMap<>(CritterBait.tide(player.server.getResourceManager()));
        Map<ResourceLocation, CritterBait.Bait> live = CritterBait.byItem();
        live.forEach(items::putIfAbsent);
        ListTag out = new ListTag();
        items.forEach((id, b) -> {
            boolean lava = live.containsKey(id) ? live.get(id).lavaproof() : b.lavaproof();
            if (BuiltInRegistries.ITEM.containsKey(id)) out.add(bait(BaitLine.of(id.toString(), false, b.speed(), b.luck(), lava, live.get(id))));
        });
        new TreeMap<>(CritterBait.byCritter()).forEach((id, b) -> {
            if (BuiltInRegistries.ENTITY_TYPE.containsKey(id)) out.add(bait(BaitLine.of(id.toString(), true, b.speed(), b.luck(), b.lavaproof(), b)));
        });
        // Any insect in a net is bait by its order: one row an order, under the id exile_core:taxon/<order>.
        new TreeMap<>(CritterBait.byTaxon()).forEach((taxon, b) -> out.add(bait(BaitLine.of(
                TAXON + taxon.toLowerCase(java.util.Locale.ROOT), true, b.speed(), b.luck(), b.lavaproof(), b))));
        return out;
    }

    /** The id a bait row has when it stands for an insect order or class, not one creature. */
    public static final String TAXON = "exile_core:taxon/";

    private static CompoundTag bait(BaitLine b) {
        CompoundTag t = new CompoundTag();
        t.putString("id", b.id());
        t.putBoolean("critter", b.critter());
        t.putInt("speed", b.speed());
        t.putInt("luck", b.luck());
        t.putBoolean("lava", b.lava());
        t.putInt("keep", b.keep());
        t.putInt("crates", b.crates());
        ListTag draws = new ListTag();
        b.draws().forEach(d -> draws.add(net.minecraft.nbt.StringTag.valueOf(d)));
        t.put("draws", draws);
        return t;
    }

    public static FishingPage read(CompoundTag t) {
        List<Caught> caught = new ArrayList<>();
        for (Tag x : t.getList("caught", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            caught.add(new Caught(c.getString("item"), c.getString("water"), c.getString("creature"), c.getString("page"), c.getInt("stage"), c.getInt("stages"),
                    c.getBoolean("named"), c.getDouble("best"), c.getDouble("record"), c.getString("hours"), c.getString("weather"),
                    c.getString("moon")));
        }
        List<WaterLine> waters = new ArrayList<>();
        for (Tag x : t.getList("waters", Tag.TAG_COMPOUND)) {
            CompoundTag w = (CompoundTag) x;
            waters.add(new WaterLine(w.getString("water"), w.getInt("caught"), w.getInt("total")));
        }
        List<BaitLine> baits = new ArrayList<>();
        for (Tag x : t.getList("baits", Tag.TAG_COMPOUND)) {
            CompoundTag b = (CompoundTag) x;
            List<String> draws = new ArrayList<>();
            for (Tag d : b.getList("draws", Tag.TAG_STRING)) draws.add(d.getAsString());
            baits.add(new BaitLine(b.getString("id"), b.getBoolean("critter"), b.getInt("speed"), b.getInt("luck"), b.getBoolean("lava"),
                    b.getInt("keep"), b.contains("crates") ? b.getInt("crates") : 100, draws));
        }
        CompoundTag a = t.getCompound("ask");
        Ask ask = a.getString("item").isEmpty() ? Ask.NONE
                : new Ask(a.getString("item"), a.getString("water"), a.getString("hours"), a.getString("town"), a.getBoolean("done"));
        return new FishingPage(caught, t.getInt("total"), waters, t.getBoolean("reader"), baits, ask);
    }
}
