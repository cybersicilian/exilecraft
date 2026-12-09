package com.cybersicilian.exile_wilderness.geo;

import com.cybersicilian.exile_wilderness.world.globe.GlobeMap;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * A privileged place (docs/grove-of-einhar.md § A privileged place): a fixed, authored place that outranks the
 * generated geography, the same in every world. Its name is held in the name register before anything is drawn, it
 * stands where the region would on the location tag, and it may lay its own biome over the land inside it. The Grove
 * of Einhar round the Sunken Foundry is the first. No Minecraft types.
 *
 * @param id     its id, unique among privileged places ("grove_of_einhar")
 * @param name   its name as the world writes it ("Grove of Einhar"); never starts with an article
 * @param kind   what kind of place it is, for its record ("grove": the Ledger reads "Grove")
 * @param label  what the arrival line says it is ("Old coppice")
 * @param radius how far it reaches from its centre: true distance on the ball, or on the map when that is flat
 * @param biome  the biome id it lays over its land, or null for none
 * @param leaving the scene a player is shown the first time they walk out of it, or null for none (the Grove's
 *               "grove_leaving": a reflection on a beginning, Ian 2026-12-03)
 */
public record Privileged(String id, String name, String kind, String label, int x, int z, int radius, String biome,
        String leaving) {
    /** The group its records and register entries are kept under. */
    public static final String GROUP = "privileged";

    public Privileged {
        if (id == null || id.isBlank() || name == null || name.isBlank() || radius <= 0) {
            throw new IllegalArgumentException("A privileged place needs an id, a name and a radius: " + id);
        }
        if (name.regionMatches(true, 0, "the ", 0, 4)) {
            throw new IllegalArgumentException("Place names never start with an article: " + name);
        }
        kind = kind == null || kind.isBlank() ? "place" : kind;
        label = label == null || label.isBlank() ? name : label;
        biome = biome == null || biome.isBlank() ? null : biome;
        leaving = leaving == null || leaving.isBlank() ? null : leaving;
    }

    public Privileged(String id, String name, String kind, String label, int x, int z, int radius, String biome) {
        this(id, name, kind, label, x, z, radius, biome, null);
    }

    /** Its owner key, in the name register and on the player's record of places: "privileged:grove_of_einhar". */
    public String owner() {
        return GROUP + ":" + id;
    }

    /** Its kind as a place record keeps it: "privileged/grove". */
    public String recordKind() {
        return GROUP + "/" + kind;
    }

    /** Reads {@code {"places": [{id, name, kind, label, x, z, radius, biome, leaving}, ...]}}; ids must be unique. */
    public static List<Privileged> parse(JsonObject o) {
        List<Privileged> out = new ArrayList<>();
        if (o == null || !o.has("places")) {
            return out;
        }
        for (JsonElement e : o.getAsJsonArray("places")) {
            JsonObject p = e.getAsJsonObject();
            Privileged place = new Privileged(str(p, "id"), str(p, "name"), str(p, "kind"), str(p, "label"),
                    p.has("x") ? p.get("x").getAsInt() : 0, p.has("z") ? p.get("z").getAsInt() : 0,
                    p.has("radius") ? p.get("radius").getAsInt() : 0, str(p, "biome"), str(p, "leaving"));
            if (out.stream().anyMatch(q -> q.id().equals(place.id()))) {
                throw new IllegalArgumentException("Two privileged places share the id " + place.id());
            }
            out.add(place);
        }
        return List.copyOf(out);
    }

    private static String str(JsonObject o, String key) {
        return o.has(key) && !o.get(key).isJsonNull() ? o.get(key).getAsString() : null;
    }

    /**
     * The privileged places of one map, ready to look up: each with the map box that holds it, so a column far from
     * every place costs four comparisons (the ring layer asks for every column of every chunk).
     */
    public static final class Lookup {
        public static final Lookup NONE = new Lookup(List.of(), 0);

        private final List<Privileged> places;
        private final double[][] boxes;
        private final double sphereRadius;

        /** sphereRadius: the ball the map draws (docs/globe.md); 0 for a flat map. */
        public Lookup(List<Privileged> places, double sphereRadius) {
            this.places = List.copyOf(places);
            this.sphereRadius = sphereRadius;
            this.boxes = new double[this.places.size()][];
            for (int i = 0; i < boxes.length; i++) {
                Privileged p = this.places.get(i);
                boxes[i] = sphereRadius > 0 ? GlobeMap.reachBox(p.x(), p.z(), p.radius(), sphereRadius)
                        : new double[] {p.x() - p.radius(), p.z() - p.radius(), p.x() + p.radius(), p.z() + p.radius()};
            }
        }

        public List<Privileged> places() {
            return places;
        }

        public boolean isEmpty() {
            return places.isEmpty();
        }

        /** The first listed place that holds map point (x, z), if any. */
        public Optional<Privileged> at(double x, double z) {
            for (int i = 0; i < boxes.length; i++) {
                double[] b = boxes[i];
                if (x < b[0] || z < b[1] || x > b[2] || z > b[3]) {
                    continue;
                }
                Privileged p = places.get(i);
                double d = sphereRadius > 0 ? GlobeMap.arc(p.x(), p.z(), x, z, sphereRadius) : Math.hypot(x - p.x(), z - p.z());
                if (d <= p.radius()) {
                    return Optional.of(p);
                }
            }
            return Optional.empty();
        }
    }
}
