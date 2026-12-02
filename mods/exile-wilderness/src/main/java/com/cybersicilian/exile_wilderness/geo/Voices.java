package com.cybersicilian.exile_wilderness.geo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntFunction;

/**
 * The naming voices of the world's cultures, read from voices.json, plus which voices name the land in each ring.
 * A voice that lacks a form borrows it from the fallback voice, so a new culture can start with only its stems.
 */
public final class Voices {
    private final Map<String, Voice> voices;
    private final Voice fallback;
    /** Ring name -> voice id -> weight. */
    private final Map<String, Map<String, Integer>> byRing;

    public Voices(Map<String, Voice> voices, String fallback, Map<String, Map<String, Integer>> byRing) {
        if (!voices.containsKey(fallback)) {
            throw new IllegalArgumentException("No fallback voice " + fallback);
        }
        this.voices = Map.copyOf(voices);
        this.fallback = voices.get(fallback);
        this.byRing = Map.copyOf(byRing);
    }

    public Voice get(String id) {
        Voice v = voices.get(id);
        return v == null ? fallback : v;
    }

    public Voice fallback() {
        return fallback;
    }

    public Iterable<Voice> all() {
        return voices.values();
    }

    /** The voice that names a feature in this ring, drawn by weight from h. */
    public Voice forRing(String ring, long h) {
        Map<String, Integer> w = byRing.getOrDefault(ring, byRing.get("default"));
        if (w == null || w.isEmpty()) {
            return fallback;
        }
        int total = w.values().stream().mapToInt(Integer::intValue).sum();
        int roll = Seeded.index(h, Math.max(1, total));
        for (Map.Entry<String, Integer> e : w.entrySet()) {
            roll -= e.getValue();
            if (roll < 0) {
                return get(e.getKey());
            }
        }
        return fallback;
    }

    /**
     * A feature's draws for {@link NameBook#claim}: roll 0 is the stem and form it has always had (the stem from
     * mix(h, 1), the form from mix(h, 2)); each later roll a new stem and form, for when the name is taken.
     */
    public IntFunction<NameBook.Named> draws(Voice voice, String feature, long h) {
        return roll -> {
            String stem = voice.word("stem", Seeded.mix(h, roll == 0 ? 1 : 1000 + roll));
            return new NameBook.Named(stem, name(voice, feature, stem, Seeded.mix(h, roll == 0 ? 2 : 2000 + roll)));
        };
    }

    /** The feature's name in a voice, or in the fallback voice's form when the voice has none. */
    public String name(Voice voice, String feature, String stem, long h) {
        return (voice.hasForm(feature) ? voice : fallback).form(feature, stem, h);
    }

    /**
     * Reads {"fallback": id, "voices": {id: {"words": {recipe: [{"parts": [...], "chance": c}]}, "forms": {feature:
     * [patterns]}}}} and a ring table {ring: {voice: weight}} (the "default" ring covers unlisted ones). Words come
     * from the tables alone.
     */
    public static Voices parse(JsonObject root, JsonObject rings) {
        return parse(root, rings, WordSource.NONE);
    }

    /** As {@link #parse(JsonObject, JsonObject)}, with words from the source before the tables. */
    public static Voices parse(JsonObject root, JsonObject rings, WordSource source) {
        Map<String, Voice> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> e : root.getAsJsonObject("voices").entrySet()) {
            JsonObject o = e.getValue().getAsJsonObject();
            Map<String, List<Voice.Slot>> words = new LinkedHashMap<>();
            for (Map.Entry<String, JsonElement> w : o.getAsJsonObject("words").entrySet()) {
                List<Voice.Slot> slots = new ArrayList<>();
                for (JsonElement s : w.getValue().getAsJsonArray()) {
                    JsonObject so = s.getAsJsonObject();
                    slots.add(new Voice.Slot(strings(so.getAsJsonArray("parts")),
                            so.has("chance") ? so.get("chance").getAsDouble() : 1.0));
                }
                words.put(w.getKey(), List.copyOf(slots));
            }
            Map<String, List<String>> forms = new LinkedHashMap<>();
            if (o.has("forms")) {
                for (Map.Entry<String, JsonElement> f : o.getAsJsonObject("forms").entrySet()) {
                    forms.put(f.getKey(), strings(f.getValue().getAsJsonArray()));
                }
            }
            out.put(e.getKey(), new Voice(e.getKey(), Map.copyOf(words), Map.copyOf(forms), source));
        }
        Map<String, Map<String, Integer>> byRing = new LinkedHashMap<>();
        if (rings != null) {
            for (Map.Entry<String, JsonElement> r : rings.entrySet()) {
                Map<String, Integer> w = new LinkedHashMap<>();
                r.getValue().getAsJsonObject().entrySet().forEach(v -> w.put(v.getKey(), v.getValue().getAsInt()));
                byRing.put(r.getKey(), w);
            }
        }
        return new Voices(out, root.get("fallback").getAsString(), byRing);
    }

    private static List<String> strings(JsonArray a) {
        List<String> out = new ArrayList<>();
        a.forEach(x -> out.add(x.getAsString()));
        return List.copyOf(out);
    }
}
