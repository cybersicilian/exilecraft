package com.cybersicilian.exile_legends.wanderers;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;

/**
 * The deep's wanderers (Living world idea 13), generated once per world: one per depth band, each put together from
 * a body plan, a material and one breath or touch, with a name and a lair. Pure and seeded: the same seed and tables
 * give the same wanderers. No Minecraft types.
 */
public final class WandererGen {
    private WandererGen() {}

    /** A depth band; a wanderer roams only its own. */
    public record Band(String id, String title, int minY, int maxY) {
        public boolean contains(double y) { return y >= minY && y <= maxY + 1; }

        public int middle() { return (minY + maxY) / 2; }
    }

    public static final List<Band> BANDS = List.of(
            new Band("upper_deep", "the upper deep", -32, 0),
            new Band("lower_deep", "the lower deep", -60, -33));

    public record Body(String id, double health, double speed, double scale, boolean climbs) {}

    public record Material(String id, double armor, boolean fireproof, String texture) {}

    /** {@code delivery} is "breath" (a cone every few seconds) or "touch" (on a hit). */
    public record Ability(String id, String delivery) {
        public boolean breath() { return "breath".equals(delivery); }
    }

    public record Tables(List<Body> bodies, List<Material> materials, List<Ability> abilities,
                         List<String> nameStart, List<String> nameEnd) {
        public Tables {
            bodies = List.copyOf(bodies);
            materials = List.copyOf(materials);
            abilities = List.copyOf(abilities);
            nameStart = List.copyOf(nameStart);
            nameEnd = List.copyOf(nameEnd);
        }

        /** Any empty list falls back to the built-in default. */
        public Tables orDefaults() {
            return new Tables(bodies.isEmpty() ? DEFAULTS.bodies : bodies, materials.isEmpty() ? DEFAULTS.materials : materials,
                    abilities.isEmpty() ? DEFAULTS.abilities : abilities, nameStart.isEmpty() ? DEFAULTS.nameStart : nameStart,
                    nameEnd.isEmpty() ? DEFAULTS.nameEnd : nameEnd);
        }
    }

    public static final Tables DEFAULTS = new Tables(
            List.of(new Body("crawler", 80, 0.22, 1.4, true), new Body("strider", 60, 0.32, 1.6, false),
                    new Body("coiled", 120, 0.18, 1.8, false), new Body("many_legged", 70, 0.27, 1.5, true)),
            List.of(new Material("basalt", 8, true, "spider"), new Material("verdigris", 6, false, "cave_spider"),
                    new Material("glass", 2, false, "spider"), new Material("bone", 4, false, "spider"),
                    new Material("slag", 10, true, "spider")),
            List.of(new Ability("searing", "breath"), new Ability("choking_smoke", "breath"),
                    new Ability("freezing", "breath"), new Ability("rust", "touch"), new Ability("ringing", "touch")),
            List.of("Ost", "Grav", "Morr", "Teth", "Skar", "Vul", "Hesk", "Drom", "Ulk", "Brael"),
            List.of("maw", "gut", "rend", "coil", "thrum", "gall", "mire", "rasp", "hulk", "wend"));

    /** One wanderer. Lair x/z are at least {@link #LAIR_MIN} blocks from the Foundry at (0, 0). */
    public record Spec(int id, Band band, String name, Body body, Material material, Ability ability,
                       int lairX, int lairY, int lairZ) {
        /** "Ostmaw, the verdigris crawler" */
        public String title() {
            return name + ", the " + words(material.id()) + " " + words(body.id());
        }
    }

    static final int LAIR_MIN = 600;
    static final int LAIR_MAX = 1600;

    public static List<Spec> generate(long seed, Tables tables) {
        Tables t = tables.orDefaults();
        Random r = new Random(seed ^ 0xDEE9A11L);
        List<Spec> out = new ArrayList<>();
        List<String> usedBodies = new ArrayList<>(), usedAbilities = new ArrayList<>();
        for (int i = 0; i < BANDS.size(); i++) {
            Band band = BANDS.get(i);
            Body body = pickFresh(r, t.bodies(), usedBodies, Body::id);
            Material mat = t.materials().get(r.nextInt(t.materials().size()));
            Ability ab = pickFresh(r, t.abilities(), usedAbilities, Ability::id);
            String name = t.nameStart().get(r.nextInt(t.nameStart().size())) + t.nameEnd().get(r.nextInt(t.nameEnd().size()));
            double angle = r.nextDouble() * Math.PI * 2;
            int dist = LAIR_MIN + r.nextInt(LAIR_MAX - LAIR_MIN);
            out.add(new Spec(i, band, name, body, mat, ab, (int) Math.round(Math.cos(angle) * dist), band.middle(),
                    (int) Math.round(Math.sin(angle) * dist)));
        }
        return out;
    }

    /** Picks an entry not used by an earlier band when there is one, so the two wanderers differ. */
    private static <T> T pickFresh(Random r, List<T> from, List<String> used, java.util.function.Function<T, String> id) {
        List<T> fresh = from.stream().filter(x -> !used.contains(id.apply(x))).toList();
        List<T> pool = fresh.isEmpty() ? from : fresh;
        T pick = pool.get(r.nextInt(pool.size()));
        used.add(id.apply(pick));
        return pick;
    }

    static String words(String id) {
        return id.replace('_', '-').toLowerCase(Locale.ROOT);
    }
}
