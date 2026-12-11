package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile.rules.defence.Muster;
import com.cybersicilian.exile.rules.defence.RaidRole;
import com.cybersicilian.exile_legends.raids.Eruption;
import com.cybersicilian.exile_legends.raids.RaidTarget;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * One invasion as data: {@code data/<ns>/legends/invasions/<path>.json}. The Terraria-style event above a raid band:
 * unlocked by a world flag, heralded a day ahead, fought in waves, with a flag set on victory. No Minecraft types, so
 * the parsing is tested on its own.
 *
 * @param id           {@code <ns>:<path>}
 * @param name         shown on the boss bar and in the Chronicle
 * @param unlock       world flag that must be set first (Frontier's {@code FoundryData}, or a Commons flag such as
 *                     {@code killed/minecraft:wither}), or empty for always
 * @param minTier      lowest town tier it targets (Commons' {@code Tier} ordinal: 0 hamlet)
 * @param chance       chance per eligible night once unlocked
 * @param cooldownDays days after one ends before it can be heralded again
 * @param waves        in order; each comes from a different side
 * @param requires     mods the file waits for ({@code InvasionDefinitions} leaves it out while one is missing)
 * @param minPollution the pollution line: only towns whose air pressure (0 to 1) is at least this are heralded
 * @param target       what the waves march on: the centre, the polluter, a machine, the stores, the loudest block or
 *                     the players (docs/invasions-and-defense.md, #2978)
 * @param when         when it comes (#1240, #2978): any night, a new moon, a thunder night, by day, or at once when
 *                     its unlock flag is first set
 * @param biomes       ids or {@code #tags}; only a town with one of them near it is heralded (none: any town)
 * @param fromWater    {@code "from": "water"}: each wave musters on open water where the town has some (#1240)
 * @param drop         what each invader killed leaves, the stuff of its answer (invasion rule 4), if any
 * @param leader       the barred miniboss that comes with one wave (#1166), if any
 * @param block        with {@code "target": "block"}, the machine the waves go for and how many blows it takes (#1172)
 * @param summon       with {@code "when": "summoned"}, the toll that calls it (#1171)
 * @param climb        waves past the file's last, each the last again with a step up (#1171), if any
 * @param drops        drops by wave: each invader killed in wave {@code from} or deeper leaves these too (#1171)
 * @param eruption     how its {@code erupter} groups come up out of the ground inside a smoky town ({@link Eruption})
 * @param darkOnly     {@code "dark_only": true}: waves come only in the dark; the wave on the field at first light is
 *                     its last (biters played for horror), as a summoned night's climb stops at dawn (#1171)
 * @param muster       in place of {@code waves}: a budget per wave and a roster its waves are bought from at the town,
 *                     against its walls (exile-rules' {@link Muster}; docs/invasions-and-defense.md, "The muster reads
 *                     the walls"), if any
 * @param variant      the mob variant every invader and its leader comes as (Exile Core's {@code mob_variants} rule by
 *                     name, the Eclipse's {@code starborn}, #2287), or empty for none
 * @param ends         world flag that ends it for good once set (the Hollowed Muster's {@code boss/hollow_star}: the
 *                     Star's fall ends the Hollowed, #555, #1909), or empty for never
 */
public record InvasionDefinition(String id, String name, String unlock, int minTier, double chance, int cooldownDays,
                                 List<Wave> waves, List<String> requires, double minPollution, RaidTarget target,
                                 When when, List<String> biomes, boolean fromWater, Optional<Drop> drop,
                                 Optional<Leader> leader, Optional<TargetBlock> block, Optional<Summon> summon,
                                 Optional<Climb> climb, List<WaveDrop> drops, Optional<Eruption> eruption,
                                 boolean darkOnly, Optional<MusterSpec> muster, String variant, String ends) {
    /** The nights an invasion comes on. */
    public enum When {
        NIGHT,
        /** Moon phase 4: the herald goes up the night before. */
        NEW_MOON,
        /**
         * A thunderstorm night (Storm Night, #2702): heralded like a night one, and it brings its storm, a thunderstorm
         * over the town as it begins ({@code Sky.summonThunder}), since a local storm over one town is too rare to wait for.
         */
        THUNDER,
        /** Never by chance and never heralded: a loud enough toll at a town at night calls it there and then (#1171). */
        SUMMONED,
        /** By day (the Eclipse, #2978): heralded the night before like a night one, it begins at the town's next daylight. */
        DAY,
        /**
         * At once when its {@code unlock} flag is first set (a hangar opened, a Reach key taken; #2978): the first begins
         * at a watched town that fits without waiting for night, chance or the pace; after that it recurs like a night one.
         */
        FIRST_ON,
        /** Never rolled by chance: heralded by a realm war's {@code SiegeRaised} event (#1910). */
        SIEGE
    }

    /**
     * The toll that calls a summoned invasion (#1171, the Long Toll): within {@code InvasionPlan.TOLL_WINDOW} at one
     * town at night, the {@code sounds} (sound event ids) heard from different places add up to {@code volume}. It is
     * a sound level, not one bell: a deep bell alone (Eternal Nether's netherite bell, 4.5) or three village bells
     * rung together (2 each) call it; one alarm bell never does.
     */
    public record Summon(List<String> sounds, double volume) {
    }

    /**
     * Waves past the file's last (#1171): wave {@code n} after it is the file's last wave with every group's count
     * times {@code 1 + step * n} (rounded), up to wave {@code last} (1-based), the bell's last wave.
     */
    public record Climb(double step, int last) {
    }

    /** A drop that pays from wave {@code from} (1-based) on: the deeper wave pays more (#1171). */
    public record WaveDrop(int from, Drop drop) {
    }

    /** {@code count} of {@code item} from each invader killed. */
    public record Drop(String item, int count) {
    }

    /**
     * The machine a {@code "target": "block"} invasion goes for (#1172, the Backlash's Harmonizer): a block id or
     * {@code #tag} that has a block entity, nearest the town's centre within {@code RaidManager.AIR_RADIUS} chunks.
     * Only a town that has one is heralded. The invasion is lost the moment it is gone: broken by {@code health} blows
     * from invaders standing at it, or by anyone else.
     */
    public record TargetBlock(String block, int health) {
    }

    /** What a leader does besides fighting: its invasion's verb, made its own (#1166). */
    public enum Verb {
        /** Nothing more: its own mob's fight (the Wildfire's blaze shields) under the bar, grace and leash. */
        NONE,
        /** Smog Night's: takes half damage while the stack it marched on smokes over {@link Leader#feedsAbove}. */
        STACK_FED,
        /**
         * The Gleaning's elder: a thief of the biggest stack in the stores. While it holds it, it can't blink (the
         * thief's rule) and it runs for the edge of town; portal motes gather round it as it nears the edge, and out
         * there it blinks away with the stack. Catch it before it blinks. No leash while it carries: it is fleeing.
         */
        BLINK,
        /**
         * The Eclipse's last elite: one trick at a time out of its variant's table, the trick of the Starfall crater it
         * stands in (each crater its own); out of a crater it keeps the trick it last had. A burst of motes and a chime
         * as the trick changes, and the trick on its bar.
         */
        CRATER
    }

    /**
     * The invasion's leader (#1166): one {@code entity} with wave {@code wave}, its health times {@code health}, worth
     * {@code points}, under its own bar named {@code name}; {@code drop} is its own, on top of the invasion's.
     */
    public record Leader(String entity, String name, int wave, double health, int points, Verb verb, double feedsAbove,
                         Optional<Drop> drop) {
    }

    /**
     * {@code count} of {@code entity}, each worth {@code points} toward the bar, doing its {@link RaidRole} besides
     * fighting. Roles with a behaviour so far: {@code breacher} (breaks soft blocks in its way), {@code lander} (comes
     * ashore at its own landing point along the shore, #1172) and {@code erupter} (bursts up out of the earth inside a
     * town over the {@code eruption} line, never through a built floor). The others march and fight as fighters until
     * theirs lands (#555), and are named by the herald and read by the muster and the approach all the same.
     */
    public record Group(String entity, int count, int points, RaidRole role) {
    }

    public record Wave(List<Group> groups) {
        public int points() {
            int p = 0;
            for (Group g : groups) p += g.count() * g.points();
            return p;
        }

        /** A wave of the kinds a muster bought, each worth its cost toward the bar. */
        public static Wave of(List<Muster.Pick> picks) {
            List<Group> gs = new ArrayList<>(picks.size());
            for (Muster.Pick p : picks) gs.add(new Group(p.kind().entity(), p.count(), p.kind().cost(), p.kind().role()));
            return new Wave(List.copyOf(gs));
        }
    }

    /**
     * A muster file's waves (in place of {@code waves}): wave {@code w} spends {@code budget.get(w)} points (for one
     * player; more watching scale it as groups scale) on the {@code roster}, against the town's walls when it comes.
     */
    public record MusterSpec(List<Integer> budget, List<Muster.Kind> roster) {
    }

    /** Whether any wave brings landers (#1172): its herald lights the shore where they will land (#1295). */
    public boolean landers() {
        return roles().contains(RaidRole.LANDER);
    }

    /** Every role its waves can bring: its file waves', or its muster roster's. */
    public Set<RaidRole> roles() {
        Set<RaidRole> out = EnumSet.noneOf(RaidRole.class);
        for (Wave w : waves) for (Group g : w.groups()) out.add(g.role());
        muster.ifPresent(m -> m.roster().forEach(k -> out.add(k.role())));
        return out;
    }

    /** Whether its waves stop at first light: a summoned night's climb (#1171), or a dark-only invasion's. */
    public boolean stopsAtDawn() {
        return darkOnly || when == When.SUMMONED;
    }

    /** The flag set when this invasion is beaten: {@code invasion/<path>}, for a resident's {@code arrival: flag}. */
    public String victoryFlag() {
        return "invasion/" + id.substring(id.indexOf(':') + 1);
    }

    public int points() {
        int p = 0;
        for (int w = 0; w < waveCount(); w++) p += wavePoints(w);
        return p;
    }

    /** How many waves it can come in: the file's, the climb's last, or its muster's budgets. */
    public int waveCount() {
        return muster.map(m -> m.budget().size()).orElseGet(() -> climb.map(Climb::last).orElse(waves.size()));
    }

    /**
     * Wave {@code w} (from 0): the file's, or past its last the last again with the climb's step up (#1171). A muster
     * file's waves are bought at the town when they come ({@code InvasionMuster}), so it has none here.
     */
    public Wave wave(int w) {
        if (muster.isPresent()) throw new IllegalStateException(id + ": a muster's waves are bought at the town");
        if (w < waves.size()) return waves.get(w);
        double scale = 1 + climb.map(Climb::step).orElse(0.0) * (w - waves.size() + 1);
        List<Group> gs = new ArrayList<>();
        for (Group g : waves.get(waves.size() - 1).groups()) {
            gs.add(new Group(g.entity(), Math.max(g.count(), (int) Math.round(g.count() * scale)), g.points(), g.role()));
        }
        return new Wave(List.copyOf(gs));
    }

    /**
     * What wave {@code w} is worth toward the bar, its leader's points with it if the leader comes then; a muster's
     * wave, its budget for one player.
     */
    public int wavePoints(int w) {
        int bought = muster.map(m -> m.budget().get(w)).orElseGet(() -> wave(w).points());
        return bought + leader.filter(l -> l.wave() == w).map(Leader::points).orElse(0);
    }

    /** What an invader of wave {@code w} (from 0) leaves: the invasion's drop and every drop by wave it has reached. */
    public List<Drop> dropsFor(int w) {
        List<Drop> out = new ArrayList<>();
        drop.ifPresent(out::add);
        for (WaveDrop d : drops) if (w + 1 >= d.from()) out.add(d.drop());
        return out;
    }

    /** Parses one file; throws {@link IllegalArgumentException} naming what is wrong. */
    public static InvasionDefinition parse(String id, JsonObject o) {
        String name = str(o, "name", id);
        String unlock = str(o, "unlock", "");
        int minTier = o.has("min_tier") ? o.get("min_tier").getAsInt() : 0;
        double chance = o.has("chance") ? o.get("chance").getAsDouble() : 0.15;
        int cooldown = o.has("cooldown_days") ? o.get("cooldown_days").getAsInt() : 10;
        if (chance < 0 || chance > 1) throw new IllegalArgumentException(id + ": chance must be 0 to 1");
        List<String> requires = new ArrayList<>();
        if (o.has("requires")) o.getAsJsonArray("requires").forEach(e -> requires.add(e.getAsString()));
        double line = o.has("min_pollution") ? o.get("min_pollution").getAsDouble() : 0;
        RaidTarget target = RaidTarget.parse(str(o, "target", "centre"));
        Optional<MusterSpec> muster = o.has("muster") ? Optional.of(muster(id, o.getAsJsonObject("muster"))) : Optional.empty();
        if (muster.isPresent() == o.has("waves")) throw new IllegalArgumentException(id + ": give either waves or a muster");
        if (muster.isEmpty() && !o.get("waves").isJsonArray()) throw new IllegalArgumentException(id + ": no waves");
        List<Wave> waves = new ArrayList<>();
        for (JsonElement w : muster.isPresent() ? new JsonArray() : o.getAsJsonArray("waves")) {
            JsonArray groups = w.getAsJsonObject().getAsJsonArray("groups");
            if (groups == null || groups.isEmpty()) throw new IllegalArgumentException(id + ": a wave has no groups");
            List<Group> gs = new ArrayList<>();
            for (JsonElement g : groups) {
                JsonObject go = g.getAsJsonObject();
                if (!go.has("entity")) throw new IllegalArgumentException(id + ": a group has no entity");
                int count = go.has("count") ? go.get("count").getAsInt() : 1;
                int points = go.has("points") ? go.get("points").getAsInt() : 1;
                if (count < 1 || points < 0) throw new IllegalArgumentException(id + ": bad count or points");
                RaidRole role = RaidRole.parse(str(go, "role", "fighter"));
                gs.add(new Group(go.get("entity").getAsString(), count, points, role));
            }
            waves.add(new Wave(List.copyOf(gs)));
        }
        if (waves.isEmpty() && muster.isEmpty()) throw new IllegalArgumentException(id + ": no waves");
        int waveCount = muster.map(m -> m.budget().size()).orElse(waves.size());
        When when = When.valueOf(str(o, "when", "night").toUpperCase(Locale.ROOT));
        List<String> biomes = new ArrayList<>();
        if (o.has("biomes")) o.getAsJsonArray("biomes").forEach(e -> biomes.add(e.getAsString()));
        Optional<Drop> drop = Optional.empty();
        if (o.has("drop")) drop = Optional.of(drop(id, o.getAsJsonObject("drop")));
        Optional<Leader> leader = o.has("leader") ? Optional.of(leader(id, name, o.getAsJsonObject("leader"), waveCount, line))
                : Optional.empty();
        Optional<TargetBlock> block = Optional.empty();
        if (o.has("block")) {
            JsonObject b = o.getAsJsonObject("block");
            int health = b.has("health") ? b.get("health").getAsInt() : 20;
            if (!b.has("id") || health < 1) throw new IllegalArgumentException(id + ": a target block needs an id and health of 1 or more");
            block = Optional.of(new TargetBlock(b.get("id").getAsString(), health));
        }
        if ((target == RaidTarget.BLOCK) != block.isPresent()) {
            throw new IllegalArgumentException(id + ": \"target\": \"block\" and a \"block\" go together");
        }
        Optional<Summon> summon = o.has("summon") ? Optional.of(summon(id, o.getAsJsonObject("summon"))) : Optional.empty();
        if ((when == When.SUMMONED) != summon.isPresent()) {
            throw new IllegalArgumentException(id + ": \"when\": \"summoned\" and a \"summon\" go together");
        }
        if (when == When.FIRST_ON && unlock.isEmpty()) throw new IllegalArgumentException(id + ": \"when\": \"first_on\" needs an unlock flag");
        Optional<Climb> climb = Optional.empty();
        if (o.has("climb")) {
            if (muster.isPresent()) throw new IllegalArgumentException(id + ": a climb repeats the file's last wave; a muster has none");
            JsonObject c = o.getAsJsonObject("climb");
            double step = c.has("step") ? c.get("step").getAsDouble() : 0.25;
            int last = c.has("last") ? c.get("last").getAsInt() : waves.size();
            if (step < 0 || last < waves.size()) throw new IllegalArgumentException(id + ": a climb steps up from 0 and ends at or past the file's last wave");
            climb = Optional.of(new Climb(step, last));
        }
        List<WaveDrop> drops = new ArrayList<>();
        if (o.has("drops")) {
            for (JsonElement e : o.getAsJsonArray("drops")) {
                JsonObject d = e.getAsJsonObject();
                int from = d.has("wave") ? d.get("wave").getAsInt() : 1;
                if (from < 1) throw new IllegalArgumentException(id + ": a drop by wave starts at wave 1 or later");
                drops.add(new WaveDrop(from, drop(id, d)));
            }
        }
        Optional<Eruption> eruption = Eruption.parse(id, o);
        boolean erupters = waves.stream().anyMatch(w -> w.groups().stream().anyMatch(g -> g.role() == RaidRole.ERUPTER))
                || muster.stream().anyMatch(m -> m.roster().stream().anyMatch(k -> k.role() == RaidRole.ERUPTER));
        if (erupters && eruption.isEmpty()) throw new IllegalArgumentException(id + ": erupter groups need an \"eruption\"");
        boolean darkOnly = o.has("dark_only") && o.get("dark_only").getAsBoolean();
        String variant = str(o, "variant", "");
        if (leader.map(l -> l.verb() == Verb.CRATER).orElse(false) && variant.isEmpty()) {
            throw new IllegalArgumentException(id + ": a crater leader takes its tricks from the file's variant");
        }
        return new InvasionDefinition(id, name, unlock, minTier, chance, cooldown, List.copyOf(waves), List.copyOf(requires),
                line, target, when, List.copyOf(biomes), "water".equals(str(o, "from", "land")), drop, leader, block, summon,
                climb, List.copyOf(drops), eruption, darkOnly, muster, variant, str(o, "ends", ""));
    }

    /**
     * The {@code muster} block: {@code "budget"}, the points of each wave for one player, and {@code "roster"}, the
     * kinds its waves are bought from: {@code {"entity", "role" (default fighter), "points" (its cost, default 1),
     * "act" (when it joins, default 0)}}.
     */
    private static MusterSpec muster(String id, JsonObject m) {
        List<Integer> budget = new ArrayList<>();
        if (m.has("budget")) m.getAsJsonArray("budget").forEach(e -> budget.add(e.getAsInt()));
        if (budget.isEmpty() || budget.stream().anyMatch(b -> b < 1)) {
            throw new IllegalArgumentException(id + ": a muster's budget lists one or more waves of 1 point or more");
        }
        List<Muster.Kind> roster = new ArrayList<>();
        if (m.has("roster")) {
            for (JsonElement e : m.getAsJsonArray("roster")) {
                JsonObject k = e.getAsJsonObject();
                if (!k.has("entity")) throw new IllegalArgumentException(id + ": a roster kind has no entity");
                roster.add(new Muster.Kind(k.get("entity").getAsString(), RaidRole.parse(str(k, "role", "fighter")),
                        k.has("points") ? k.get("points").getAsInt() : 1, k.has("act") ? k.get("act").getAsInt() : 0));
            }
        }
        if (roster.isEmpty()) throw new IllegalArgumentException(id + ": a muster needs a roster");
        return new MusterSpec(List.copyOf(budget), List.copyOf(roster));
    }

    private static Summon summon(String id, JsonObject s) {
        List<String> sounds = new ArrayList<>();
        if (s.has("sounds")) s.getAsJsonArray("sounds").forEach(e -> sounds.add(e.getAsString()));
        double volume = s.has("volume") ? s.get("volume").getAsDouble() : 4.5;
        if (sounds.isEmpty() || volume <= 0) throw new IllegalArgumentException(id + ": a summon names its sounds and a volume over 0");
        return new Summon(List.copyOf(sounds), volume);
    }

    private static Drop drop(String id, JsonObject d) {
        int n = d.has("count") ? d.get("count").getAsInt() : 1;
        if (!d.has("item") || n < 1) throw new IllegalArgumentException(id + ": a drop needs an item and a count");
        return new Drop(d.get("item").getAsString(), n);
    }

    /** The leader block: it comes with the last wave unless {@code wave} (from 1) says otherwise. */
    private static Leader leader(String id, String invasion, JsonObject o, int waveCount, double line) {
        if (!o.has("entity")) throw new IllegalArgumentException(id + ": the leader has no entity");
        int wave = o.has("wave") ? o.get("wave").getAsInt() - 1 : waveCount - 1;
        double health = o.has("health") ? o.get("health").getAsDouble() : 1;
        int points = o.has("points") ? o.get("points").getAsInt() : 10;
        if (wave < 0 || wave >= waveCount) throw new IllegalArgumentException(id + ": the leader's wave is not one of its waves");
        if (health < 1 || points < 0) throw new IllegalArgumentException(id + ": the leader's health is at least 1, points 0 or more");
        Verb verb = Verb.valueOf(str(o, "verb", "none").toUpperCase(Locale.ROOT));
        double feeds = o.has("feeds_above") ? o.get("feeds_above").getAsDouble() : line;
        if (verb == Verb.STACK_FED && feeds <= 0) throw new IllegalArgumentException(id + ": a stack-fed leader needs a line");
        Optional<Drop> drop = o.has("drop") ? Optional.of(drop(id, o.getAsJsonObject("drop"))) : Optional.empty();
        return new Leader(o.get("entity").getAsString(), str(o, "name", invasion), wave, health, points, verb, feeds, drop);
    }

    private static String str(JsonObject o, String key, String fallback) {
        return o.has(key) ? o.get(key).getAsString() : fallback;
    }
}
