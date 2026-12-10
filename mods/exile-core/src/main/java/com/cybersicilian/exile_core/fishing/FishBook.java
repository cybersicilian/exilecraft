package com.cybersicilian.exile_core.fishing;

import com.cybersicilian.exile.rules.FishingHours;
import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import javax.annotation.Nullable;

/**
 * Every fish a line can bring up, read from Tide's fish files ({@code data/<ns>/fishing/fish/}) as JSON, so Core names
 * no Tide class (#2709): the creature whose Bestiary page a catch studies ({@code display_data.entity}, else the fish's
 * own id when that is a creature), the species' record length, and when it bites (for the Tide Reader). Rebuilt when the
 * server's data reloads. A fish with no creature (Stardew Fishing's) is in the gallery with no Bestiary page.
 */
public final class FishBook {
    /**
     * One species on the line.
     *
     * @param creature the entity its Bestiary page is studied on, or null
     * @param recordCm Tide's record length for it in cm, or 0
     * @param hours    the hours it bites ({@link FishingHours#clock}), or ""
     * @param weather  the weathers it bites in, comma-separated, or ""
     * @param moon     the moon phases it bites under, comma-separated, or ""
     * @param seasons  the seasons it bites in (Tide's ids: spring, summer, fall, winter), comma-separated, or "" for all
     */
    public record Fish(Item item, @Nullable ResourceLocation creature, double recordCm, String hours, String weather, String moon,
                       String seasons) {
        /** Whether it bites in the season at {@code pos} (local on the globe, #1786); any season when it names none. */
        public boolean inSeason(Level level, BlockPos pos) {
            if (seasons.isEmpty()) return true;
            Season now = LocalSeasons.at(level, pos).season();
            String id = now == Season.AUTUMN ? "fall" : now.id();
            return List.of(seasons.split(",")).contains(id);
        }
    }

    private static ResourceManager seen;
    private static Map<Item, Fish> fish = Map.of();

    private FishBook() {}

    /** Every fish, by item, in the order the files list them. */
    public static synchronized Map<Item, Fish> all(ResourceManager manager) {
        if (manager == seen) return fish;
        Map<Item, Fish> out = new LinkedHashMap<>();
        manager.listResources("fishing/fish", rl -> rl.getPath().endsWith(".json")).forEach((rl, res) -> {
            try (Reader r = res.openAsReader()) {
                JsonObject json = JsonParser.parseReader(r).getAsJsonObject();
                ResourceLocation id = ResourceLocation.tryParse(json.get("fish").getAsString());
                if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return;
                Item item = BuiltInRegistries.ITEM.get(id);
                String[] when = when(json);
                out.putIfAbsent(item, new Fish(item, creature(json, id), record(json), when[0], when[1], when[2], when[3]));
            } catch (Exception e) {
                // A file Tide itself would reject: the fish is left out of the gallery.
            }
        });
        seen = manager;
        fish = out;
        return out;
    }

    public static Map<Item, Fish> all(MinecraftServer server) { return all(server.getResourceManager()); }

    public static Optional<Fish> of(MinecraftServer server, Item item) { return Optional.ofNullable(all(server).get(item)); }

    /** The creature named for its display, else the fish's own id when a creature has it. */
    private static @Nullable ResourceLocation creature(JsonObject json, ResourceLocation item) {
        if (json.has("display_data") && json.getAsJsonObject("display_data").has("entity")) {
            ResourceLocation named = ResourceLocation.tryParse(json.getAsJsonObject("display_data").get("entity").getAsString());
            if (named != null && BuiltInRegistries.ENTITY_TYPE.containsKey(named)) return named;
        }
        return BuiltInRegistries.ENTITY_TYPE.containsKey(item) ? item : null;
    }

    private static double record(JsonObject json) {
        if (!json.has("size")) return 0;
        JsonObject size = json.getAsJsonObject("size");
        return size.has("record_high_cm") ? size.get("record_high_cm").getAsDouble() : 0;
    }

    /** {hours, weather, moon, seasons} from its bite conditions. */
    private static String[] when(JsonObject json) {
        List<FishingHours.Span> spans = new ArrayList<>();
        List<String> weather = new ArrayList<>(), moon = new ArrayList<>(), seasons = new ArrayList<>();
        if (json.has("conditions")) for (JsonElement e : json.getAsJsonArray("conditions")) {
            JsonObject c = e.getAsJsonObject();
            switch (c.get("type").getAsString()) {
                case "tide:time_of_day" -> c.getAsJsonArray("ranges").forEach(r -> spans.add(new FishingHours.Span(
                        r.getAsJsonObject().get("min").getAsInt(), r.getAsJsonObject().get("max").getAsInt())));
                case "tide:weather" -> c.getAsJsonArray("types").forEach(w -> weather.add(w.getAsString()));
                case "tide:moon_phase" -> c.getAsJsonArray("any_of").forEach(m -> moon.add(m.getAsString()));
                case "tide:seasons" -> c.getAsJsonArray("seasons").forEach(x -> seasons.add(x.getAsString()));
                default -> {}
            }
        }
        return new String[] {FishingHours.clock(spans), String.join(",", weather), String.join(",", moon), String.join(",", seasons)};
    }
}
