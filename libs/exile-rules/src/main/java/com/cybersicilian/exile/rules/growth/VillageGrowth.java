package com.cybersicilian.exile.rules.growth;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * What a town builds next (#2508): the choice of Millénaire's village growth, adapted from Kinniken's code with his OK
 * (design #2495). A town has a layout, an ordered list of slots each naming a blueprint and a tier; the lowest tier
 * with a slot still open gates the rest (start before core before secondary before extra). Among the open slots and
 * the next stage of every finished building, one is drawn by weight (the stage's priority times its tier's factor,
 * times the town's need of it). If the stores can pay, it starts; if not, it waits as the town's pending project while
 * something the stores can pay, after what other works have already claimed, goes up instead. A town stalled a whole
 * day on its pending project opens the next tier (the safety valve). A slot whose blueprint finds no site is struck
 * and cooled; after {@link #STRIKE_OUT} strikes it no longer holds its tier open.
 *
 * <p>Reshaped for us: no player tier bought with coin (an order from the post goes first, ahead of this choice), no
 * sub-buildings or marvels, and the weight counts the town's needs: bedrooms short, trades whose goods run short. No
 * Minecraft types; the adapter is Exile Command's {@code role/growth/TownGrowth}.
 */
public final class VillageGrowth {
    /** Common deliveries and project accounting use the same cube about the hall, on all three axes. */
    public static final int STORE_RADIUS = 64;

    /** How long a town with nothing to build waits before looking again (ticks). */
    public static final long NO_PROJECTS_WAIT = 600;
    /** A failed placement cools its blueprint for this long, a struck-out one for a day. */
    public static final long STRIKE_COOLDOWN = 1600, STRUCK_OUT_COOLDOWN = 24000;
    /** Failed placements before a blueprint stops holding its tier open. */
    public static final int STRIKE_OUT = 16;
    /** Stalled this long on the pending project, a town may build from the next tier. */
    public static final long STALL_VALVE = 24000;
    /** The longest an idle stretch counts at one evaluation, so a long unloaded spell is not a stall. */
    public static final long IDLE_STEP = 200;
    /** How much a need adds to a candidate's weight factor (1 + this per need met). */
    public static final int NEED_FACTOR = 2;

    private VillageGrowth() {
    }

    /** Layout tiers, in the order they open, each with its weight factor. */
    public enum Tier {
        CENTRE(6), START(6), CORE(4), SECONDARY(2), EXTRA(1);

        public final int factor;

        Tier(int factor) {
            this.factor = factor;
        }

        public static Optional<Tier> of(String id) {
            for (Tier t : values()) if (t.name().equalsIgnoreCase(id)) return Optional.of(t);
            return Optional.empty();
        }
    }

    /** The tiers that gate, in order; the centre is built when the town is founded. */
    static final List<Tier> ORDER = List.of(Tier.START, Tier.CORE, Tier.SECONDARY, Tier.EXTRA);

    /** One stage of a blueprint as growth sees it. */
    public record Stage(String blueprint, String variant, int stage, int priority, int beds, Set<String> trades,
                        Set<String> tags, Set<String> requiredTags, Set<String> forbiddenVillageTags,
                        Set<String> requiredVillageTags) {
    }

    /** The blueprints growth may draw on. */
    public interface Catalogue {
        List<String> variants(String blueprint);

        Optional<Stage> stage(String blueprint, String variant, int stage);
    }

    /** A layout slot: a blueprint, its tier, and a priority that overrides the stage's own when above 0. */
    public record Slot(String blueprint, Tier tier, int priority) {
    }

    /** A town's layout: its slots in order, blueprints it never builds, and how many works may run at once. */
    public record Layout(List<Slot> slots, Set<String> never, int maxConstructions) {
    }

    /** A building the town has: its blueprint, variant, stage, whether that stage is finished, and its tags. */
    public record Building(String id, String blueprint, String variant, int stage, boolean complete, Set<String> tags) {
    }

    /** What the town lacks: bedrooms, and trades whose goods run short. */
    public record Needs(int bedroomsShort, Set<String> shortTrades) {
        public static final Needs NONE = new Needs(0, Set.of());
    }

    /** A possible next work: a new building in {@code slot}, or the next stage of {@code building}. */
    public record Candidate(Stage stage, String building, Slot slot, int weight) {
        public boolean upgrade() {
            return building != null;
        }
    }

    /** Whether the stores can pay for a stage: counting everything, or only what other works have not claimed. */
    public interface Purse {
        boolean affords(Stage stage, boolean afterClaims);
    }

    /** The project a town waits to afford. */
    public record Pending(String blueprint, String variant, int stage, String building) {
    }

    /** A town's growth memory, saved with it. */
    public static final class State {
        public Pending pending;
        public final Map<String, Integer> strikes = new HashMap<>();
        public final Map<String, Long> cooldowns = new HashMap<>();
        public long idleTicks, idleLast = -1, noProjectsUntil;

        /** A placement of {@code blueprint} failed: one more strike, and the cooldown it earns (returned). */
        public long struck(String blueprint, long now) {
            int n = strikes.merge(blueprint, 1, Integer::sum);
            long cool = n >= STRIKE_OUT ? STRUCK_OUT_COOLDOWN : STRIKE_COOLDOWN;
            cooldowns.put(blueprint, now + cool);
            return cool;
        }

        public void placed(String blueprint) {
            strikes.remove(blueprint);
        }

        /** A work finished: look again at once. */
        public void finished() {
            noProjectsUntil = 0;
        }

        boolean cooling(String blueprint, long now) {
            Long until = cooldowns.get(blueprint);
            return until != null && now < until;
        }

        boolean struckOut(String blueprint) {
            return strikes.getOrDefault(blueprint, 0) >= STRIKE_OUT;
        }
    }

    /**
     * One evaluation: the work to start now, if any. {@code ongoing} is how many of the town's works are under way.
     * Updates {@code st} (pending project, idle time, the no-projects wait).
     */
    public static Optional<Candidate> evaluate(State st, Layout layout, Catalogue cat, List<Building> built, int ongoing,
                                               Needs needs, Purse purse, long now, RandomGenerator rng) {
        if (now < st.noProjectsUntil) return Optional.empty();
        idle(st, ongoing, now);
        if (ongoing >= Math.max(1, layout.maxConstructions())) return Optional.empty();
        if (st.pending != null) {
            Optional<Candidate> pending = pendingCandidate(st.pending, layout, cat, built, needs);
            if (pending.isEmpty()) {
                st.pending = null; // its slot or building is gone
            } else if (purse.affords(pending.get().stage(), false)) {
                st.pending = null;
                return pending;
            } else {
                return fallback(st, layout, cat, built, needs, purse, now, rng, pending.get());
            }
        }
        List<Candidate> all = candidates(st, layout, cat, built, needs, now, null, rng);
        if (all.isEmpty()) {
            st.noProjectsUntil = now + NO_PROJECTS_WAIT;
            return Optional.empty();
        }
        Candidate chosen = pick(all, rng);
        if (purse.affords(chosen.stage(), false)) return Optional.of(chosen);
        st.pending = new Pending(chosen.stage().blueprint(), chosen.stage().variant(), chosen.stage().stage(), chosen.building());
        return fallback(st, layout, cat, built, needs, purse, now, rng, chosen);
    }

    /**
     * Every work the town may start now, weighed, for a planner that chooses by itself (Annal's building pack, which
     * takes the most wanted its stores cover; #3353): the gate's candidates, and the valve's tier once the town has
     * stalled. Unlike {@link #evaluate} it leaves {@code st} as it is.
     */
    public static List<Candidate> options(State st, Layout layout, Catalogue cat, List<Building> built, Needs needs, long now,
                                          RandomGenerator rng) {
        if (now < st.noProjectsUntil) return List.of();
        return candidates(st, layout, cat, built, needs, now, valveTier(st, layout, cat, built, now), rng);
    }

    /** Something the stores can pay after other works' claims, other than the pending project. */
    static Optional<Candidate> fallback(State st, Layout layout, Catalogue cat, List<Building> built, Needs needs,
                                        Purse purse, long now, RandomGenerator rng, Candidate exclude) {
        Tier valve = valveTier(st, layout, cat, built, now);
        List<Candidate> affordable = new ArrayList<>();
        for (Candidate c : candidates(st, layout, cat, built, needs, now, valve, rng)) {
            if (same(c, exclude)) continue;
            if (purse.affords(c.stage(), true)) affordable.add(c);
        }
        return affordable.isEmpty() ? Optional.empty() : Optional.of(pick(affordable, rng));
    }

    static boolean same(Candidate a, Candidate b) {
        if (a.upgrade() != b.upgrade()) return false;
        if (a.upgrade()) return a.building().equals(b.building());
        return a.stage().blueprint().equals(b.stage().blueprint()) && a.stage().variant().equals(b.stage().variant())
                && a.stage().stage() == b.stage().stage();
    }

    /** Stalled: a pending project and nothing under way. Counted in steps no longer than {@link #IDLE_STEP}. */
    static void idle(State st, int ongoing, long now) {
        if (st.pending == null || ongoing > 0) {
            st.idleTicks = 0;
            st.idleLast = -1;
            return;
        }
        if (st.idleLast != -1 && now > st.idleLast) st.idleTicks += Math.min(now - st.idleLast, IDLE_STEP);
        st.idleLast = now;
    }

    /** The tier the safety valve opens: the first after the gating tier with a slot still open, once stalled a day. */
    static Tier valveTier(State st, Layout layout, Catalogue cat, List<Building> built, long now) {
        if (st.idleTicks < STALL_VALVE) return null;
        Tier gate = lowestOpenTier(st, layout, cat, built, now);
        if (gate == null) return null;
        for (int i = ORDER.indexOf(gate) + 1; i < ORDER.size(); i++) {
            if (tierOpen(st, layout, cat, built, ORDER.get(i), now)) return ORDER.get(i);
        }
        return null;
    }

    /** The first tier, in order, with a slot that can still be filled; null when every tier is full. */
    static Tier lowestOpenTier(State st, Layout layout, Catalogue cat, List<Building> built, long now) {
        for (Tier t : ORDER) if (tierOpen(st, layout, cat, built, t, now)) return t;
        return null;
    }

    static boolean tierOpen(State st, Layout layout, Catalogue cat, List<Building> built, Tier tier, long now) {
        for (Slot s : layout.slots()) {
            if (s.tier() == tier && slotOpen(st, layout, cat, built, s, now, true) && !st.struckOut(s.blueprint())) return true;
        }
        return false;
    }

    /**
     * Whether a slot can take a new building: its blueprint not refused, fewer of it standing than slots naming it up to
     * this one, not cooling (unless asked to skip that), and some variant's first stage allowed in this town.
     */
    static boolean slotOpen(State st, Layout layout, Catalogue cat, List<Building> built, Slot slot, long now, boolean skipCooldown) {
        if (layout.never().contains(slot.blueprint())) return false;
        long standing = built.stream().filter(b -> b.blueprint().equals(slot.blueprint())).count();
        int before = 0;
        for (Slot s : layout.slots()) {
            if (s == slot) break;
            if (s.blueprint().equals(slot.blueprint())) before++;
        }
        if (standing > before) return false;
        if (!skipCooldown && st.cooling(slot.blueprint(), now)) return false;
        for (String v : cat.variants(slot.blueprint())) {
            Optional<Stage> first = cat.stage(slot.blueprint(), v, 0);
            if (first.isPresent() && newAllowed(first.get(), built)) return true;
        }
        return false;
    }

    /** Every candidate the gate (or the valve) lets through: open slots of the tier, then next stages. */
    static List<Candidate> candidates(State st, Layout layout, Catalogue cat, List<Building> built, Needs needs, long now,
                                      Tier valve, RandomGenerator rng) {
        List<Candidate> out = new ArrayList<>();
        Tier gate = lowestOpenTier(st, layout, cat, built, now);
        for (Slot slot : layout.slots()) {
            if (slot.tier() == Tier.CENTRE) continue;
            boolean inGate = gate == null ? !ORDER.contains(slot.tier()) : gate == slot.tier();
            boolean retry = gate != null && ORDER.indexOf(slot.tier()) < ORDER.indexOf(gate) && st.struckOut(slot.blueprint());
            if (!inGate && slot.tier() != valve && !retry) continue;
            if (!slotOpen(st, layout, cat, built, slot, now, false)) continue;
            List<String> variants = cat.variants(slot.blueprint());
            if (variants.isEmpty()) continue;
            String v = variants.get(rng.nextInt(variants.size()));
            cat.stage(slot.blueprint(), v, 0).filter(s -> newAllowed(s, built)).ifPresent(s -> {
                int base = slot.priority() > 0 ? slot.priority() : s.priority();
                out.add(new Candidate(s, null, slot, weight(base, slot.tier().factor, s, needs)));
            });
        }
        for (Building b : built) {
            if (!b.complete()) continue;
            cat.stage(b.blueprint(), b.variant(), b.stage() + 1).filter(s -> upgradeAllowed(s, b, built))
                    .ifPresent(s -> out.add(new Candidate(s, b.id(), null, weight(s.priority(), 1, s, needs))));
        }
        return out;
    }

    /** A first stage may go up where it needs no building tags and the town's tags allow it. */
    static boolean newAllowed(Stage s, List<Building> built) {
        return s.requiredTags().isEmpty() && villageAllows(s, built);
    }

    static boolean upgradeAllowed(Stage s, Building b, List<Building> built) {
        return b.tags().containsAll(s.requiredTags()) && villageAllows(s, built);
    }

    static boolean villageAllows(Stage s, List<Building> built) {
        for (String t : s.forbiddenVillageTags()) if (hasTag(built, t)) return false;
        for (String t : s.requiredVillageTags()) if (!hasTag(built, t)) return false;
        return true;
    }

    static boolean hasTag(List<Building> built, String tag) {
        for (Building b : built) if (b.tags().contains(tag)) return true;
        return false;
    }

    /** Priority times tier factor, times one plus {@link #NEED_FACTOR} for each need the stage meets. */
    static int weight(int priority, int factor, Stage s, Needs needs) {
        int need = 1;
        if (s.beds() > 0 && needs.bedroomsShort() > 0) need += NEED_FACTOR;
        for (String t : s.trades()) {
            if (needs.shortTrades().contains(t)) {
                need += NEED_FACTOR;
                break;
            }
        }
        return (int) Math.max(1, Math.min(Integer.MAX_VALUE, (long) priority * factor * need));
    }

    static Optional<Candidate> pendingCandidate(Pending p, Layout layout, Catalogue cat, List<Building> built, Needs needs) {
        Optional<Stage> stage = cat.stage(p.blueprint(), p.variant(), p.stage());
        if (stage.isEmpty()) return Optional.empty();
        if (p.building() != null) {
            for (Building b : built) {
                if (b.id().equals(p.building()) && b.complete() && b.stage() + 1 == p.stage()) {
                    return Optional.of(new Candidate(stage.get(), b.id(), null, 1));
                }
            }
            return Optional.empty();
        }
        for (Slot s : layout.slots()) {
            if (s.blueprint().equals(p.blueprint()) && slotOpen(new State(), layout, cat, built, s, 0, true)) {
                return Optional.of(new Candidate(stage.get(), null, s, 1));
            }
        }
        return Optional.empty();
    }

    /** A draw by weight. */
    static Candidate pick(List<Candidate> all, RandomGenerator rng) {
        if (all.size() == 1) return all.get(0);
        long total = 0;
        for (Candidate c : all) total += c.weight();
        long roll = rng.nextLong(total);
        for (Candidate c : all) {
            roll -= c.weight();
            if (roll < 0) return c;
        }
        return all.get(all.size() - 1);
    }
}
