package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.CoreFaction;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The core factions (#2112, docs/factions.md § The four): data/&lt;ns&gt;/legends/core_factions/*.json, each read by
 * the pure {@link CoreFaction} with the file name as its id ({@code crown}, the same as its order file's). A faction
 * that fronts a people ({@code people}, the Hollowed's {@code exile_legends:hollowed}) is also found by that people's
 * id, so its members' bands can spare its sworn. A sworn faction's {@code bargain} ({@link Bargain}) is read here, not
 * by the rules: it names Minecraft things. A broken file is logged and skipped.
 */
public final class CoreFactions extends SimpleJsonResourceReloadListener {
    public static final CoreFactions INSTANCE = new CoreFactions();

    /**
     * How a bargain oath is struck (CoreFaction.Oath.BARGAIN): handing {@code item} to one of the {@code with} entity
     * types, sneaking. Until the Hollow Spire stands (docs/capitals.md), anywhere a member is met.
     */
    public record Bargain(List<String> with, String item) {
        public Bargain {
            with = List.copyOf(with);
        }
    }

    private volatile Map<String, CoreFaction> byId = Map.of();
    private volatile Map<String, CoreFaction> byPeople = Map.of();
    private volatile Map<String, Bargain> bargains = Map.of();

    private CoreFactions() {
        super(new com.google.gson.Gson(), "legends/core_factions");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, CoreFaction> ids = new LinkedHashMap<>(), people = new HashMap<>();
        Map<String, Bargain> deals = new HashMap<>();
        files.forEach((rl, json) -> {
            try {
                CoreFaction f = CoreFaction.parse(rl.getPath(), json.toString());
                ids.put(f.id(), f);
                if (!f.people().isEmpty()) people.putIfAbsent(f.people(), f);
                bargain(json.getAsJsonObject()).ifPresent(b -> deals.put(f.id(), b));
            } catch (RuntimeException e) {
                ExileLegends.LOG.error("Core faction {} skipped: {}", rl, e.getMessage());
            }
        });
        byId = Map.copyOf(ids);
        byPeople = Map.copyOf(people);
        bargains = Map.copyOf(deals);
    }

    private static Optional<Bargain> bargain(JsonObject o) {
        if (!o.has("bargain")) return Optional.empty();
        JsonObject b = o.getAsJsonObject("bargain");
        List<String> with = new ArrayList<>();
        b.getAsJsonArray("with").forEach(e -> with.add(e.getAsString()));
        return Optional.of(new Bargain(with, b.get("item").getAsString()));
    }

    public Collection<CoreFaction> all() {
        return byId.values();
    }

    public Optional<CoreFaction> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** The core faction fronting a people's faction ({@link Faction#id()}), if any. */
    public Optional<CoreFaction> ofPeople(String people) {
        return Optional.ofNullable(byPeople.get(people));
    }

    public Optional<Bargain> bargain(CoreFaction f) {
        return Optional.ofNullable(bargains.get(f.id()));
    }
}
