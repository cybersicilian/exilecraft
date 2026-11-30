package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile.rules.FishingHours;
import com.cybersicilian.exile.rules.FishingRules.Water;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.Fishing;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;

/**
 * The Ledger's Fishing page (#350), in place of Tide's fishing journal (a screen, off in the pack): every species the
 * player has caught (the {@code catch:<item>} firsts that {@link Fishing} records), each with its water, and which
 * waters the Fishing level has opened. With the Tide Reader node (Deepwater, Fishing 30) each catch also shows its
 * best hours, weather and moon, read from Tide's fish data ({@code data/<ns>/fishing/fish/}) as JSON, so Core names no
 * Tide class. Sent inside the Ledger's pages under {@code "fishing"}; the client keeps the last one in {@link #latest}.
 */
public record FishingPage(List<Caught> caught, List<WaterLine> waters, boolean reader) {
    /** One species: its item id, its water id, and (with the Tide Reader) hours, weather and moon, or "". */
    public record Caught(String item, String water, String hours, String weather, String moon) {}

    /** One water: its id, the Fishing level that opens it, the node it also needs (or ""), whether it is open. */
    public record WaterLine(String water, int level, String perk, boolean open) {}

    static final String KEY = "fishing", FIRST = "catch:", READER = "fishing.tide_reader";
    public static final FishingPage EMPTY = new FishingPage(List.of(), List.of(), false);
    /** Client: the page from the last Ledger the server sent. */
    public static FishingPage latest = EMPTY;

    private static ResourceManager seenManager;
    private static Map<Item, String[]> conditions = Map.of();

    public static CompoundTag write(ServerPlayer player) {
        boolean reader = ExileSkills.has(player, READER);
        Map<Item, String[]> when = reader ? conditions(player.server.getResourceManager()) : Map.of();
        ListTag caught = new ListTag();
        for (String first : ExileXp.of(player).progress().firsts().stream().filter(f -> f.startsWith(FIRST)).sorted().toList()) {
            ResourceLocation id = ResourceLocation.tryParse(first.substring(FIRST.length()));
            if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) continue;
            Item item = BuiltInRegistries.ITEM.get(id);
            String[] w = when.getOrDefault(item, new String[] {"", "", ""});
            CompoundTag c = new CompoundTag();
            c.putString("item", id.toString());
            c.putString("water", Fishing.waterOf(item.builtInRegistryHolder()).id());
            c.putString("hours", w[0]);
            c.putString("weather", w[1]);
            c.putString("moon", w[2]);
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
        t.put("waters", waters);
        t.putBoolean("reader", reader);
        return t;
    }

    public static FishingPage read(CompoundTag t) {
        List<Caught> caught = new ArrayList<>();
        for (Tag x : t.getList("caught", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) x;
            caught.add(new Caught(c.getString("item"), c.getString("water"), c.getString("hours"), c.getString("weather"),
                    c.getString("moon")));
        }
        List<WaterLine> waters = new ArrayList<>();
        for (Tag x : t.getList("waters", Tag.TAG_COMPOUND)) {
            CompoundTag w = (CompoundTag) x;
            waters.add(new WaterLine(w.getString("water"), w.getInt("level"), w.getString("perk"), w.getBoolean("open")));
        }
        return new FishingPage(caught, waters, t.getBoolean("reader"));
    }

    /** Fish item -> {hours, weather, moon} from Tide's fish files; rebuilt when the server's data reloads. */
    private static synchronized Map<Item, String[]> conditions(ResourceManager manager) {
        if (manager == seenManager) return conditions;
        Map<Item, String[]> out = new HashMap<>();
        manager.listResources("fishing/fish", rl -> rl.getPath().endsWith(".json")).forEach((rl, res) -> {
            try (Reader r = res.openAsReader()) {
                JsonObject fish = JsonParser.parseReader(r).getAsJsonObject();
                ResourceLocation id = ResourceLocation.tryParse(fish.get("fish").getAsString());
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return;
                out.put(BuiltInRegistries.ITEM.get(id), when(fish));
            } catch (Exception e) {
                // A file Tide itself would reject; the page just shows no hours for it.
            }
        });
        seenManager = manager;
        conditions = out;
        return out;
    }

    private static String[] when(JsonObject fish) {
        List<FishingHours.Span> spans = new ArrayList<>();
        List<String> weather = new ArrayList<>(), moon = new ArrayList<>();
        if (fish.has("conditions")) for (JsonElement e : fish.getAsJsonArray("conditions")) {
            JsonObject c = e.getAsJsonObject();
            switch (c.get("type").getAsString()) {
                case "tide:time_of_day" -> c.getAsJsonArray("ranges").forEach(r -> spans.add(new FishingHours.Span(
                        r.getAsJsonObject().get("min").getAsInt(), r.getAsJsonObject().get("max").getAsInt())));
                case "tide:weather" -> c.getAsJsonArray("types").forEach(w -> weather.add(w.getAsString()));
                case "tide:moon_phase" -> c.getAsJsonArray("any_of").forEach(m -> moon.add(m.getAsString()));
                default -> {}
            }
        }
        return new String[] {FishingHours.clock(spans), String.join(",", weather), String.join(",", moon)};
    }
}
