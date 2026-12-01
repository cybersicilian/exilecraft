package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.JsonElement;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;
import net.neoforged.fml.ModList;

/**
 * Factions: data/&lt;ns&gt;/legends/factions/*.json ({@link Faction}). A file whose {@code requires} names a mod that
 * isn't loaded is left out; a broken file is logged and skipped. Looked up by member entity, raid force or invasion.
 */
public final class Factions extends SimpleJsonResourceReloadListener {
    public static final Factions INSTANCE = new Factions();
    private volatile Map<String, Faction> byId = Map.of();
    private volatile Map<String, Faction> byMember = Map.of();
    private volatile Map<String, Faction> byForce = Map.of();
    private volatile Map<String, Faction> byInvasion = Map.of();
    private volatile Map<String, Faction> byResident = Map.of();

    private Factions() {
        super(new com.google.gson.Gson(), "legends/factions");
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<String, Faction> ids = new LinkedHashMap<>();
        Map<String, Faction> members = new HashMap<>(), forces = new HashMap<>(), invasions = new HashMap<>(),
                residents = new HashMap<>();
        files.forEach((rl, json) -> {
            try {
                Faction f = Faction.parse(rl.toString(), json.getAsJsonObject());
                if (!f.requires().stream().allMatch(ModList.get()::isLoaded)) return;
                ids.put(f.id(), f);
                f.members().forEach(m -> members.putIfAbsent(m, f));
                f.forces().forEach(m -> forces.putIfAbsent(m, f));
                f.invasions().forEach(m -> invasions.putIfAbsent(m, f));
                f.envoy().ifPresent(e -> residents.putIfAbsent(e.resident(), f));
            } catch (RuntimeException e) {
                ExileLegends.LOG.error("Faction {} skipped: {}", rl, e.getMessage());
            }
        });
        byId = Map.copyOf(ids);
        byMember = Map.copyOf(members);
        byForce = Map.copyOf(forces);
        byInvasion = Map.copyOf(invasions);
        byResident = Map.copyOf(residents);
    }

    public Collection<Faction> all() {
        return byId.values();
    }

    public Optional<Faction> get(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    /** The faction an entity type ({@code ns:path}) belongs to. */
    public Optional<Faction> ofMember(String entity) {
        return Optional.ofNullable(byMember.get(entity));
    }

    /** The faction a raid force's bands belong to. */
    public Optional<Faction> ofForce(String force) {
        return Optional.ofNullable(byForce.get(force));
    }

    /** The faction whose envoy lives as this Commons specialist ({@code ns:path} of its townsfolk file). */
    public Optional<Faction> ofResident(String specialist) {
        return specialist == null ? Optional.empty() : Optional.ofNullable(byResident.get(specialist));
    }

    /** The faction an invasion musters for. */
    public Optional<Faction> ofInvasion(String invasion) {
        return Optional.ofNullable(byInvasion.get(invasion));
    }
}
