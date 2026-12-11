package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.people.BeastKind;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.realm.world.Feature;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The peoples who hold land, the beasts roster, and how long their history ran:
 * {@code data/<ns>/legends/realm/peoples/*.json}, {@code data/<ns>/legends/realm/beasts/*.json} (#1694),
 * and {@code legends/realm/ages.json}.
 */
public final class RealmPeoples extends SimpleJsonResourceReloadListener {
    public static final RealmPeoples INSTANCE = new RealmPeoples();

    /** One beast kind from data, pairing its realm {@link BeastKind} rules with its in-game entity type. */
    public record BeastEntry(BeastKind kind, String entity, String fallback, boolean crown) {
    }

    private volatile List<People> peoples = List.of();
    private volatile Map<String, BeastEntry> beasts = Map.of();
    private volatile Optional<Prehistory.Ages> ages = Optional.empty();

    private RealmPeoples() {
        super(new Gson(), "legends/realm");
    }

    public List<People> peoples() {
        return peoples;
    }

    /** The pack's beast roster loaded from {@code legends/realm/beasts/*.json}, in deterministic id order. */
    public List<BeastKind> beasts() {
        return beasts.values().stream().map(BeastEntry::kind).toList();
    }

    /** Full entry (including in-game entity and fallback ids) for a beast kind id. */
    public Optional<BeastEntry> beast(String id) {
        return id == null ? Optional.empty() : Optional.ofNullable(beasts.get(id));
    }

    /** All loaded beast entries, in deterministic id order. */
    public List<BeastEntry> beastEntries() {
        return List.copyOf(beasts.values());
    }

    /** History timing &amp; beast roster: uses {@code beasts/*.json} when loaded, else {@code ages.json}'s list. */
    public Optional<Prehistory.Ages> ages() {
        return ages.map(a -> beasts.isEmpty() ? a
                : new Prehistory.Ages(a.before(), a.after(), a.starfall(), a.gap(), a.told(), beasts()));
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<People> found = new ArrayList<>();
        Map<String, BeastEntry> foundBeasts = new TreeMap<>();
        Optional<Prehistory.Ages> span = Optional.empty();
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            try {
                Object json = Json.parse(f.getValue().toString());
                String path = f.getKey().getPath();
                if (path.startsWith("peoples/")) {
                    found.add(People.read(json));
                } else if (path.startsWith("beasts/")) {
                    BeastEntry entry = readBeast(json);
                    foundBeasts.put(entry.kind().id(), entry);
                } else if (path.equals("ages")) {
                    span = Optional.of(Prehistory.Ages.read(json));
                }
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the realm's {}", f.getKey(), ex);
            }
        }
        found.sort(Comparator.comparing(p -> p.culture().id()));
        peoples = List.copyOf(found);
        beasts = Map.copyOf(foundBeasts);
        ages = span;
    }

    @SuppressWarnings("unchecked")
    private static BeastEntry readBeast(Object json) {
        Map<String, Object> m = (Map<String, Object>) json;
        String id = String.valueOf(m.get("id"));
        List<Feature.Kind> dens = new ArrayList<>();
        for (Object o : (List<Object>) m.get("dens")) {
            dens.add(Feature.Kind.valueOf(String.valueOf(o)));
        }
        boolean ruins = Boolean.TRUE.equals(m.get("ruins"));
        int might = ((Number) m.get("might")).intValue();
        int reach = ((Number) m.get("reach")).intValue();
        int wakePermille = ((Number) m.get("wakePermille")).intValue();
        int raidPermille = ((Number) m.get("raidPermille")).intValue();
        String epithet = String.valueOf(m.get("epithet"));
        String entity = m.get("entity") instanceof String s ? s : "minecraft:ravager";
        String fallback = m.get("fallback") instanceof String s ? s : "minecraft:ravager";
        boolean crown = Boolean.TRUE.equals(m.get("crown"));
        BeastKind kind = new BeastKind(id, dens, ruins, might, reach, wakePermille, raidPermille, epithet);
        return new BeastEntry(kind, entity, fallback, crown);
    }
}
