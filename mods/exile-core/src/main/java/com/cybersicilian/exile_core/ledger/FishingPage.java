package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.FishingRules.Water;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry;
import com.cybersicilian.exile.rules.bestiary.BestiaryEntry.Field;
import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.bestiary.BestiaryBook;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.fishing.FishBook;
import com.cybersicilian.exile_core.fishing.FishRecords;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Fishing;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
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
 * scientific name once the page shows it, the angler's best length against the species record, and which waters the
 * Fishing level has opened. With the Tide Reader node (Deepwater, Fishing 30) each catch also shows its best hours,
 * weather and moon. Sent inside the Ledger's pages under {@code "fishing"}; the client keeps the last one in
 * {@link #latest}.
 */
public record FishingPage(List<Caught> caught, int total, List<WaterLine> waters, boolean reader) {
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

    /** One water: its id, the Fishing level that opens it, the node it also needs (or ""), whether it is open. */
    public record WaterLine(String water, int level, String perk, boolean open) {}

    static final String KEY = "fishing", FIRST = "catch:", READER = "fishing.tide_reader";
    public static final FishingPage EMPTY = new FishingPage(List.of(), 0, List.of(), false);
    /** Client: the page from the last Ledger the server sent. */
    public static FishingPage latest = EMPTY;

    public static CompoundTag write(ServerPlayer player) {
        boolean reader = ExileSkills.has(player, READER);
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
            c.putString("water", Fishing.waterOf(item.builtInRegistryHolder()).id());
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
        ListTag waters = new ListTag();
        for (Water water : Water.values()) {
            CompoundTag w = new CompoundTag();
            w.putString("water", water.id());
            w.putInt("level", water.level());
            w.putString("perk", water.perk() == null ? "" : water.perk());
            w.putBoolean("open", Fishing.mayFish(player, water));
            waters.add(w);
        }
        CompoundTag t = new CompoundTag();
        t.put("caught", caught);
        t.putInt("total", every.size());
        t.put("waters", waters);
        t.putBoolean("reader", reader);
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
            waters.add(new WaterLine(w.getString("water"), w.getInt("level"), w.getString("perk"), w.getBoolean("open")));
        }
        return new FishingPage(caught, t.getInt("total"), waters, t.getBoolean("reader"));
    }
}
