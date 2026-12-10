package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.realm.people.People;
import com.cybersicilian.exile.rules.sim.Prehistory;
import com.cybersicilian.exile_legends.ExileLegends;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.util.profiling.ProfilerFiller;

/**
 * The peoples who hold land and how long their history ran: {@code data/<ns>/legends/realm/peoples/*.json}, one people a
 * file (any data pack can add one), and {@code legends/realm/ages.json}.
 */
final class RealmPeoples extends SimpleJsonResourceReloadListener {
    static final RealmPeoples INSTANCE = new RealmPeoples();

    private volatile List<People> peoples = List.of();
    private volatile Optional<Prehistory.Ages> ages = Optional.empty();

    private RealmPeoples() {
        super(new Gson(), "legends/realm");
    }

    List<People> peoples() {
        return peoples;
    }

    Optional<Prehistory.Ages> ages() {
        return ages;
    }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        List<People> found = new ArrayList<>();
        Optional<Prehistory.Ages> span = Optional.empty();
        for (Map.Entry<ResourceLocation, JsonElement> f : files.entrySet()) {
            try {
                Object json = Json.parse(f.getValue().toString());
                if (f.getKey().getPath().startsWith("peoples/")) {
                    found.add(People.read(json));
                } else if (f.getKey().getPath().equals("ages")) {
                    span = Optional.of(Prehistory.Ages.read(json));
                }
            } catch (RuntimeException ex) {
                ExileLegends.LOG.error("Can't read the realm's {}", f.getKey(), ex);
            }
        }
        peoples = List.copyOf(found);
        ages = span;
    }
}
