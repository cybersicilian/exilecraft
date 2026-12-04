package com.cybersicilian.exile_commons.look;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.ToIntFunction;

/**
 * What people in the world can look like, and how one person's look is chosen. A look is four layers drawn on the
 * player model: a body (skin, face, build), hair (a grey texture tinted by a colour), and an outfit chosen by role
 * (a profession, "merchant", "" for common folk). Every choice is weighted per sex and seeded by the person's id, so
 * a person always looks the same and their sex agrees with their name ({@link #female}).
 *
 * <p>Tables come from {@code assets/<ns>/exile_looks/*.json} and merge: lists append, outfit roles append. Written by
 * tools/skins/build.py. No Minecraft types; texture ids are strings.
 */
public record Looks(List<Option> bodies, List<Option> hair, List<Colour> hairColours, Map<String, List<Option>> outfits) {
    public static final Looks EMPTY = new Looks(List.of(), List.of(), List.of(), Map.of());

    /** A weighted choice. {@code slim} is the texture for the slim (female) build, or the same as {@code texture}. */
    public record Option(String texture, String slim, int female, int male) {
        int weight(boolean isFemale) {
            return isFemale ? female : male;
        }

        public String forBuild(boolean slimBuild) {
            return slimBuild ? slim : texture;
        }
    }

    public record Colour(int rgb, int weight) {
    }

    /** One person's look. {@code outfit} is already the texture for their build, or empty. */
    public record Look(boolean female, Optional<String> body, Optional<String> hair, int hairColour,
                       Optional<String> outfit) {
    }

    /** A person's sex, from their id alone, so every mod that draws or names them agrees. */
    public static boolean female(UUID id) {
        return (mix(id, 0x5EED) & 1L) == 1L;
    }

    public Look pick(UUID id, String role) {
        boolean f = female(id);
        Optional<String> body = choose(bodies, o -> o.weight(f), mix(id, 1)).map(Option::texture);
        Optional<String> hairTex = choose(hair, o -> o.weight(f), mix(id, 2)).map(Option::texture);
        int colour = choose(hairColours, Colour::weight, mix(id, 3)).map(Colour::rgb).orElse(0x6E4A30);
        List<Option> worn = outfits.getOrDefault(role == null ? "" : role, outfits.getOrDefault("", List.of()));
        Optional<String> outfit = choose(worn, o -> o.weight(f), mix(id, 4)).map(o -> o.forBuild(f));
        return new Look(f, body, hairTex, colour, outfit);
    }

    public Looks merge(Looks other) {
        Map<String, List<Option>> o = new LinkedHashMap<>();
        outfits.forEach((k, v) -> o.computeIfAbsent(k, x -> new ArrayList<>()).addAll(v));
        other.outfits.forEach((k, v) -> o.computeIfAbsent(k, x -> new ArrayList<>()).addAll(v));
        return new Looks(join(bodies, other.bodies), join(hair, other.hair), join(hairColours, other.hairColours),
                Map.copyOf(o));
    }

    public static Looks parse(JsonObject json) {
        Map<String, List<Option>> outfits = new LinkedHashMap<>();
        if (json.has("outfits")) {
            json.getAsJsonObject("outfits").entrySet()
                    .forEach(e -> outfits.put(e.getKey(), options(e.getValue().getAsJsonArray())));
        }
        List<Colour> colours = new ArrayList<>();
        if (json.has("hair_colours")) {
            for (JsonElement el : json.getAsJsonArray("hair_colours")) {
                JsonObject c = el.getAsJsonObject();
                colours.add(new Colour(Integer.parseInt(c.get("colour").getAsString().replace("#", ""), 16),
                        c.has("weight") ? c.get("weight").getAsInt() : 1));
            }
        }
        return new Looks(json.has("bodies") ? options(json.getAsJsonArray("bodies")) : List.of(),
                json.has("hair") ? options(json.getAsJsonArray("hair")) : List.of(), colours, outfits);
    }

    private static List<Option> options(JsonArray array) {
        List<Option> out = new ArrayList<>();
        for (JsonElement el : array) {
            JsonObject o = el.getAsJsonObject();
            String tex = o.get("texture").getAsString();
            int both = o.has("weight") ? o.get("weight").getAsInt() : 1;
            out.add(new Option(tex, o.has("slim") ? o.get("slim").getAsString() : tex,
                    o.has("female") ? o.get("female").getAsInt() : both, o.has("male") ? o.get("male").getAsInt() : both));
        }
        return List.copyOf(out);
    }

    private static <T> List<T> join(List<T> a, List<T> b) {
        List<T> out = new ArrayList<>(a);
        out.addAll(b);
        return List.copyOf(out);
    }

    private static <T> Optional<T> choose(List<T> options, ToIntFunction<T> weight, long seed) {
        long total = options.stream().mapToLong(o -> Math.max(0, weight.applyAsInt(o))).sum();
        if (total <= 0) return Optional.empty();
        long roll = Math.floorMod(seed, total);
        for (T o : options) {
            roll -= Math.max(0, weight.applyAsInt(o));
            if (roll < 0) return Optional.of(o);
        }
        return Optional.empty();
    }

    /** A well-mixed number from an id and a slot (SplitMix64 finaliser), so slots don't move together. */
    static long mix(UUID id, long slot) {
        long z = id.getMostSignificantBits() * 31 + id.getLeastSignificantBits() + slot * 0x9E3779B97F4A7C15L;
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return (z ^ (z >>> 31)) >>> 1;
    }
}
