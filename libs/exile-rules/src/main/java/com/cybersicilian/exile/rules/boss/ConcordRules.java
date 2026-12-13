package com.cybersicilian.exile.rules.boss;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The Concord Engine's rules for taking it apart (#2074; {@code docs/bosses/25-concord-engine.md} § Attacks, the
 * phases and § Difficulty and fairness). Three couplings lock three engines into one. Each springs only by its own
 * engine's lever, each locked coupling is cover for another engine, a coupling sprung three times goes cold, and
 * whatever is kept out of the recouple is missing from phase three.
 *
 * <p>Pure: no game types. The fight's entities ask it what holds, what a lunge may reach, whom the worm hunts and
 * what a blow is worth; they tell it when a lever is pulled and when a tick passes.
 */
public final class ConcordRules {
    private ConcordRules() {}

    /** The three engines. */
    public enum Engine { LEVIATHAN, FOREMAN, HARRIER }

    /** The levers the three engines' own fights already have. */
    public enum Lever {
        /** The Harrier climbed past its stall line after a quarry above it. */
        STALL,
        /** Two of the Foreman's booms crossed within their knot distance in one strike window. */
        KNOT,
        /** The Leviathan's spine spanned {@link #STRETCH} of its length. */
        OVERREACH
    }

    /** The three couplings: the two engines each joins, and the lever that springs it. */
    public enum Coupling {
        /** The Harrier to the crane's mast. Locked, it sees: its lamp marks steer the worm's lunges. */
        PERCH(Engine.HARRIER, Engine.FOREMAN, Lever.STALL),
        /** The crane's booms to the worm's jaws. Locked, it drives: every lunge is checked short. */
        REINS(Engine.FOREMAN, Engine.LEVIATHAN, Lever.KNOT),
        /** The crane's feet to the worm's collar. Locked, it carries: the booms reach the whole yard. */
        BEDPLATE(Engine.FOREMAN, Engine.LEVIATHAN, Lever.OVERREACH);

        public final Engine rider, bearer;
        public final Lever lever;

        Coupling(Engine rider, Engine bearer, Lever lever) {
            this.rider = rider;
            this.bearer = bearer;
            this.lever = lever;
        }

        /** The engine whose weak point this coupling bares while it is sprung. */
        public Engine bares() {
            return this == PERCH ? Engine.HARRIER : this == REINS ? Engine.FOREMAN : Engine.LEVIATHAN;
        }
    }

    /** A coupling's state. Locked and cold both hold; cold is unlit and will not spring. */
    public enum State { LOCKED, SPRUNG, RELOCKING, COLD }

    /** Whom the worm's lunge goes for. */
    public enum Quarry { MARK, WARMEST }

    /** Ticks a sprung coupling stays open, its relock's tell, and the stagger each spring gives the whole engine. */
    public static final int SPRUNG_TICKS = 400, RELOCK_TICKS = 60, STAGGER_TICKS = 30;
    /** Springs before a coupling goes cold; ticks before a cold one warms in Dissonant. */
    public static final int COLD_AFTER = 3, WARM_TICKS = 900;
    /** With all three sprung at once the engine hangs open this long. */
    public static final int OPEN_TICKS = 200;
    /** What a blow on a bared weak point is worth, and on any of it while it hangs open. */
    public static final double WEAK = 1.5, HANGING = 2.5;
    /** The reined worm stops at this share of its reach; it overreaches at this share of its length. */
    public static final double REINED_REACH = 0.8, STRETCH = 0.95;
    /** Share of the bar in hits the bedplate's bared bolts take before they shear. */
    public static final double BOLT_SHARE = 0.02;
    /** The bar at which it splits, the bar under which hanging open splits it early, and at which it recouples. */
    public static final double SPLIT_AT = 0.6, EARLY_SPLIT_UNDER = 0.7, RECOUPLE_AT = 0.3;
    /** Dissonant: the recouple comes twice. */
    public static final double DISSONANT_RECOUPLE_FIRST = 0.45, DISSONANT_RECOUPLE_SECOND = 0.2;
    /** Each engine missing from the recoupled body adds this to damage on the rest. */
    public static final double MISSING_BONUS = 0.25;
    /** Ticks between lamp marks and between sorties (alone, sorties are rarer), and between any two tells. */
    public static final int MARK_EVERY = 200, SORTIE_EVERY = 300, SORTIE_SOLO = 400, TELL_GAP = 40;
    /** The couple and split scenes; recoupled, it fights this much faster. */
    public static final int COUPLE_TICKS = 160, SPLIT_TICKS = 120;
    public static final double RECOUPLED_PACE = 1.25;

    /** Players the lamp marks at once: two with eight or more fighting. */
    public static int marks(int crowd) {
        return crowd >= 8 ? 2 : 1;
    }

    /** Ticks between the Harrier's sorties. */
    public static int sortieEvery(int crowd) {
        return crowd <= 1 ? SORTIE_SOLO : SORTIE_EVERY;
    }

    /** Whether the bar has reached the Split: at {@link #SPLIT_AT}, or early once it has hung open under 70%. */
    public static boolean splits(double bar, boolean hungOpen) {
        return bar <= SPLIT_AT || hungOpen && bar < EARLY_SPLIT_UNDER;
    }

    /** Whether the Muster ends and the engines turn for the cradle; {@code recouples} counts those already made. */
    public static boolean recouples(double bar, boolean dissonant, int recouples) {
        if (!dissonant) return recouples == 0 && bar <= RECOUPLE_AT;
        return recouples == 0 ? bar <= DISSONANT_RECOUPLE_FIRST : recouples == 1 && bar <= DISSONANT_RECOUPLE_SECOND;
    }

    /** The Split hands what is left of the bar to the engines in equal shares. */
    public static double share(double barLeft, int engines) {
        return engines <= 0 ? 0.0 : barLeft / engines;
    }

    /** Damage on what is left of it, by how many engines are missing from the recoupled body. */
    public static double missingBonus(int missing) {
        return 1.0 + MISSING_BONUS * Math.max(0, missing);
    }

    /**
     * Who reaches the cradle when the horn ends. An engine whose share is spent is out; so is a Harrier floored by a
     * stall, a Foreman with two booms knotted, and a Leviathan caught at full stretch.
     */
    public static Set<Engine> reaches(Set<Engine> spent, boolean harrierFloored, boolean foremanKnotted,
            boolean leviathanStretched) {
        Set<Engine> in = EnumSet.allOf(Engine.class);
        in.removeAll(spent);
        if (harrierFloored) in.remove(Engine.HARRIER);
        if (foremanKnotted) in.remove(Engine.FOREMAN);
        if (leviathanStretched) in.remove(Engine.LEVIATHAN);
        return in;
    }

    /** The couplings a body made of {@code engines} has: those whose two engines are both in it. */
    public static Set<Coupling> couplings(Set<Engine> engines) {
        Set<Coupling> out = EnumSet.noneOf(Coupling.class);
        for (Coupling c : Coupling.values()) if (engines.contains(c.rider) && engines.contains(c.bearer)) out.add(c);
        return out;
    }

    /** Whether {@code engines} couple at all: it takes two. One alone fights on by itself. */
    public static boolean couples(Set<Engine> engines) {
        return engines.size() >= 2 && !couplings(engines).isEmpty();
    }

    /** The couplings of one coupled body through a phase: what holds, what is sprung, what has gone cold. */
    public static final class Couplings {
        private final Set<Coupling> has;
        private final Map<Coupling, State> state = new EnumMap<>(Coupling.class);
        private final Map<Coupling, Integer> ticks = new EnumMap<>(Coupling.class), springs = new EnumMap<>(Coupling.class);
        private final boolean dissonant;
        private boolean boltsBare;
        private double boltHits;
        private int open;
        private boolean hungOpen;

        /** A body with the couplings {@code engines} make ({@link ConcordRules#couplings}). */
        public Couplings(Set<Engine> engines, boolean dissonant) {
            this.has = couplings(engines);
            this.dissonant = dissonant;
            for (Coupling c : has) {
                state.put(c, State.LOCKED);
                ticks.put(c, 0);
                springs.put(c, 0);
            }
        }

        public boolean has(Coupling c) {
            return has.contains(c);
        }

        /** The coupling's state; a body without it reads as sprung (nothing holds there). */
        public State state(Coupling c) {
            return state.getOrDefault(c, State.SPRUNG);
        }

        /** Whether the coupling holds, and so covers: locked or cold. */
        public boolean holds(Coupling c) {
            State s = state(c);
            return s == State.LOCKED || s == State.COLD;
        }

        /** Whether its lamp is lit: a lit coupling is cover, a dark one a window (or cold). */
        public boolean lit(Coupling c) {
            return state(c) == State.LOCKED;
        }

        public int sprungTimes(Coupling c) {
            return springs.getOrDefault(c, 0);
        }

        /**
         * A lever was pulled. The perch and the reins spring at once if they are locked. An overreach only bares the
         * bedplate's bolts ({@link #hitBolts} shears them), and never happens while the reins hold. True when a
         * coupling sprang.
         */
        public boolean pull(Lever lever) {
            switch (lever) {
                case STALL:
                    return spring(Coupling.PERCH);
                case KNOT:
                    return spring(Coupling.REINS);
                default:
                    if (canStretch() && state(Coupling.BEDPLATE) == State.LOCKED && has(Coupling.BEDPLATE)) boltsBare = true;
                    return false;
            }
        }

        /** Whether the bedplate's bolts are bared and take blows. */
        public boolean boltsBare() {
            return boltsBare;
        }

        /** Blows on the bared bolts, as a share of the bar. True when they shear and the bedplate springs. */
        public boolean hitBolts(double share) {
            if (!boltsBare) return false;
            boltHits += share;
            if (boltHits + 1.0E-12 < BOLT_SHARE) return false;
            return spring(Coupling.BEDPLATE);
        }

        private boolean spring(Coupling c) {
            if (!has(c) || state.get(c) != State.LOCKED) return false;
            state.put(c, State.SPRUNG);
            ticks.put(c, SPRUNG_TICKS);
            springs.merge(c, 1, Integer::sum);
            if (c == Coupling.BEDPLATE) {
                boltsBare = false;
                boltHits = 0.0;
            }
            if (allSprung()) {
                open = OPEN_TICKS;
                hungOpen = true;
            }
            return true;
        }

        /** Whether every coupling it has is sprung at once. */
        public boolean allSprung() {
            for (Coupling c : has) if (state.get(c) != State.SPRUNG) return false;
            return !has.isEmpty();
        }

        /** Whether it hangs open now (the big window), and whether it ever has this phase. */
        public boolean hanging() {
            return open > 0;
        }

        public boolean hungOpen() {
            return hungOpen;
        }

        /** One tick: sprung couplings run down and relock, a third relock goes cold, a cold one warms in Dissonant. */
        public void tick() {
            if (open > 0) open--;
            for (Coupling c : has) {
                int t = ticks.get(c);
                if (t <= 0) continue;
                ticks.put(c, --t);
                if (t > 0) continue;
                switch (state.get(c)) {
                    case SPRUNG:
                        state.put(c, State.RELOCKING);
                        ticks.put(c, RELOCK_TICKS);
                        break;
                    case RELOCKING:
                        if (springs.get(c) >= COLD_AFTER) {
                            state.put(c, State.COLD);
                            ticks.put(c, dissonant ? WARM_TICKS : 0);
                        } else {
                            state.put(c, State.LOCKED);
                        }
                        break;
                    case COLD:
                        state.put(c, State.LOCKED);
                        springs.put(c, 0);
                        break;
                    default:
                        break;
                }
            }
        }

        // ---- the cover each locked coupling gives ----

        /** It drives: while the reins hold, the worm can never be stretched. */
        public boolean canStretch() {
            return !holds(Coupling.REINS);
        }

        /** How far a lunge runs, of the worm's {@code reach}: checked at 80% while the reins hold. */
        public double lungeReach(double reach) {
            return canStretch() ? reach : reach * REINED_REACH;
        }

        /** It sees: while the perch holds the lunge goes for the lamp's mark, not the warmest thing in reach. */
        public Quarry lungeQuarry() {
            return holds(Coupling.PERCH) ? Quarry.MARK : Quarry.WARMEST;
        }

        /** It carries: while the bedplate holds, the booms reach the whole yard from the worm's back. */
        public boolean carried() {
            return holds(Coupling.BEDPLATE);
        }

        /** Whether an engine's own attacks come: a sprung perch grounds the Harrier, sprung reins hang the booms. */
        public boolean attacks(Engine engine) {
            if (engine == Engine.HARRIER && has(Coupling.PERCH)) return state(Coupling.PERCH) != State.SPRUNG;
            if (engine == Engine.FOREMAN && has(Coupling.REINS)) return state(Coupling.REINS) != State.SPRUNG;
            return true;
        }

        /** What a blow on {@code engine}'s weak point is worth now. */
        public double weak(Engine engine) {
            if (hanging()) return HANGING;
            for (Coupling c : has) if (c.bares() == engine && state.get(c) == State.SPRUNG) return WEAK;
            return 1.0;
        }
    }
}
