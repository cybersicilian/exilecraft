package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import com.cybersicilian.exile_commons.town.Affinities;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * Where each profession works and what it carries: {@code data/<ns>/exile/workplaces/*.json}, profession id to
 * {@code {"poi": [poi type ids], "held": item id, "vehicle": vehicle entity id, "villagers": [villager profession ids],
 * "duty": bool, "core": bool, "likes": [...], "dislikes": [...]}}. A vehicle ({@link VehicleKind}, a wheelbarrow) is
 * fetched from the town's yard for the work hours ({@link TownVehicles}). Later files override a profession; duties feed {@link Duties#ids}. A core trade
 * (Minecraft's base professions) needs nothing but a free bedroom and its work site to send a founder to town; likes
 * feed {@link Affinities}. Work sites are vanilla points of interest, so finding one costs a lookup in the POI index, not a scan.
 */
public final class Workplaces extends SimpleJsonResourceReloadListener {
    public static final Workplaces INSTANCE = new Workplaces();

    public record Workplace(List<ResourceLocation> poi, Optional<ResourceLocation> held, List<ResourceLocation> villagers,
                            boolean duty, boolean core, Optional<VehicleKind> vehicle) {
    }

    private volatile Map<String, Workplace> byProfession = Map.of();

    private Workplaces() {
        super(new Gson(), "exile/workplaces");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager manager, ProfilerFiller profiler) {
        Map<String, Workplace> next = new HashMap<>();
        Map<String, Affinities.Affinity> likes = new HashMap<>();
        files.forEach((file, json) -> {
            try {
                json.getAsJsonObject().entrySet().forEach(e -> {
                    if (e.getKey().startsWith("_") || !e.getValue().isJsonObject()) return;
                    JsonObject o = e.getValue().getAsJsonObject();
                    next.put(e.getKey(), new Workplace(ids(o, "poi"),
                            o.has("held") ? Optional.ofNullable(ResourceLocation.tryParse(o.get("held").getAsString())) : Optional.empty(),
                            ids(o, "villagers"), flag(o, "duty"), flag(o, "core"),
                            o.has("vehicle") ? Optional.ofNullable(ResourceLocation.tryParse(o.get("vehicle").getAsString()))
                                    .flatMap(VehicleKind::byId) : Optional.empty()));
                    Affinities.Affinity a = new Affinities.Affinity(strings(o, "likes"), strings(o, "dislikes"));
                    if (a.isEmpty()) likes.remove(e.getKey());
                    else likes.put(e.getKey(), a);
                });
            } catch (RuntimeException ex) {
                ExileCommons.LOG.error("Workplaces {} is invalid: {}", file, ex.toString());
            }
        });
        byProfession = Map.copyOf(next);
        Affinities.setTrades(likes);
        Set<String> duties = new HashSet<>();
        next.forEach((id, w) -> {
            if (w.duty()) duties.add(id);
        });
        Duties.ids = duties.isEmpty() ? Set.of(Duties.GUARD, Duties.LAMPLIGHTER) : Set.copyOf(duties);
    }

    private static boolean flag(JsonObject o, String key) {
        return o.has(key) && o.get(key).getAsBoolean();
    }

    private static Set<String> strings(JsonObject o, String key) {
        Set<String> out = new HashSet<>();
        if (o.has(key)) o.getAsJsonArray(key).forEach(el -> out.add(el.getAsString()));
        return out;
    }

    private static List<ResourceLocation> ids(JsonObject o, String key) {
        List<ResourceLocation> out = new ArrayList<>();
        if (o.has(key)) o.getAsJsonArray(key).forEach(el -> {
            ResourceLocation id = ResourceLocation.tryParse(el.getAsString());
            if (id != null) out.add(id);
        });
        return List.copyOf(out);
    }

    public Optional<Workplace> of(String profession) {
        return profession == null ? Optional.empty() : Optional.ofNullable(byProfession.get(profession));
    }

    /** True when a POI type is a work site of the profession. */
    public boolean worksAt(String profession, Holder<PoiType> type) {
        return of(profession).map(w -> type.unwrapKey().map(k -> w.poi().contains(k.location())).orElse(false))
                .orElse(false);
    }

    /** Core trades and their work sites, by trade id in order. */
    public Map<String, List<ResourceLocation>> coreTrades() {
        Map<String, List<ResourceLocation>> out = new java.util.TreeMap<>();
        byProfession.forEach((id, w) -> {
            if (w.core() && !w.duty() && !w.poi().isEmpty()) out.put(id, w.poi());
        });
        return out;
    }

    /** The item a profession carries at work, when it exists in this pack. */
    public Optional<Item> held(String profession) {
        return of(profession).flatMap(Workplace::held).map(BuiltInRegistries.ITEM::get).filter(i -> i != Items.AIR);
    }

    /** The vehicle a profession wheels to work, if any. */
    public Optional<VehicleKind> vehicle(String profession) {
        return of(profession).flatMap(Workplace::vehicle);
    }

    /** The Commons profession a vanilla villager profession becomes, if any. */
    public Optional<String> fromVillager(ResourceLocation villagerProfession) {
        return byProfession.entrySet().stream().filter(e -> e.getValue().villagers().contains(villagerProfession))
                .map(Map.Entry::getKey).sorted().findFirst();
    }
}
