package com.cybersicilian.exile.rules.boss;

import com.cybersicilian.exile.rules.AffixTable;
import com.cybersicilian.exile.rules.Scaling;
import java.util.Locale;
import java.util.Optional;

/**
 * Tempered reruns (#3380; docs/inspiration/2026-12-06-mobs-for-scaling.md § P10 and § 3 row 8): once the Seal is
 * broken (Act 8), a boss the world has already beaten comes back <b>Starborn</b>. It is the boss you know with one new
 * move, a verb and not a bigger number, and each part broken off it drops one Starborn Plate, the one part every
 * returned boss shares (Ian, 2026-12-14). The plate is star matter and also armour plating ({@link Plating}). The first to return is the Mossback Engine, whose new move is the
 * {@link Lodestar}.
 *
 * <p>The returned form stands where the Seal's act stands: its level moves up to the same place in Act
 * {@link #SEAL_ACT}'s band, the band-up Starborn mobs already take ({@link AffixTable#bandUp}), so nothing here is a
 * number of its own.
 */
public final class Tempered {
    /** The act whose Seal lets a beaten boss return. */
    public static final int SEAL_ACT = 8;
    /** What a returned form's trial id adds to its boss's ({@code mossback_engine_starborn}). */
    public static final String SUFFIX = "_starborn";

    private Tempered() {
    }

    /** The two forms a boss trial records. */
    public enum Form {
        BASE("base"),
        STARBORN("starborn");

        private final String id;

        Form(String id) {
            this.id = id;
        }

        public String id() {
            return id;
        }

        public boolean tempered() {
            return this == STARBORN;
        }

        public static Optional<Form> byId(String id) {
            String key = id == null ? "" : id.toLowerCase(Locale.ROOT);
            for (Form f : values()) if (f.id.equals(key)) return Optional.of(f);
            return Optional.empty();
        }
    }

    /** Whether a boss returns Starborn: the Seal is broken and the world has beaten it once already. */
    public static boolean returns(boolean sealBroken, boolean beaten) {
        return sealBroken && beaten;
    }

    /** The form a boss wakes in at its own summon. */
    public static Form wakes(boolean sealBroken, boolean beaten) {
        return returns(sealBroken, beaten) ? Form.STARBORN : Form.BASE;
    }

    /** A form's id for the trial screen and {@code /exile boss}: the boss's own, with {@link #SUFFIX} when returned. */
    public static String trialId(String boss, Form form) {
        return form.tempered() ? boss + SUFFIX : boss;
    }

    /** The form a trial id names. */
    public static Form formOf(String trialId) {
        return trialId != null && trialId.length() > SUFFIX.length() && trialId.endsWith(SUFFIX) ? Form.STARBORN : Form.BASE;
    }

    /** The boss a trial id names, whichever its form. */
    public static String bossOf(String trialId) {
        return formOf(trialId).tempered() ? trialId.substring(0, trialId.length() - SUFFIX.length()) : trialId;
    }

    /**
     * A returned boss's level: {@code level} moved from its home act's band to the same place in the Seal's
     * ({@link AffixTable#bandUp}). A boss whose home is the Seal's act or later keeps its level.
     */
    public static int level(int level, int homeAct) {
        return AffixTable.bandUp(level, Math.max(0, SEAL_ACT - homeAct));
    }

    /** As {@link #level(int, int)} for a boss with no level written yet: from the middle of its home act's band. */
    public static int level(int homeAct) {
        int[] band = Scaling.ACT_BANDS[Math.max(0, Math.min(Scaling.ACT_BANDS.length - 1, homeAct))];
        return level((band[0] + band[1]) / 2, homeAct);
    }

    /**
     * World ticks a part rests after it pays a plate, counted for the boss's kind across the whole world and not for
     * one body: a day of world time, which a bed does not shorten (#3509). A shrine that resets wakes a new Engine,
     * and without the rest its legs would pay again at every crank.
     */
    public static final long PLATE_REST = 24000L;

    /**
     * Whether a part that last paid a plate at world tick {@code paidAt} may pay again at {@code now}. A part that
     * has never paid is {@code paidAt < 0}. A clock that has run backwards (a world edited by hand) does not pay.
     */
    public static boolean rested(long now, long paidAt) {
        return paidAt < 0 || now - paidAt >= PLATE_REST;
    }

    /**
     * Starborn Plates a part pays as it breaks: one, from a returned form only, once a part however often it regrows
     * and breaks again ({@code paid}), none while that part of the boss's kind is still resting in this world
     * ({@link #rested}), and none from a boss the Recurrence called, which drops nothing.
     */
    public static int plates(Form form, boolean paid, boolean recurrence, boolean rested) {
        return form.tempered() && !paid && !recurrence && rested ? 1 : 0;
    }

    /**
     * The form a rung of the Recurrence is fought in: the returned one for a boss that has one (Ian, 2026-12-14). The
     * Recurrence opens after the Archon, long past the Seal and every rung's first fall, so it does not ask the
     * world's flags again; an operator's early run meets the same rung.
     */
    public static Form recurs(boolean hasReturnedForm) {
        return hasReturnedForm ? Form.STARBORN : Form.BASE;
    }

    /**
     * The Starborn Plate as armour plating (Ian, 2026-12-14): the Lodestar in the wearer's hands. While the wearer
     * <b>sneaks</b>, every foe within {@link #REACH} blocks that can see them is drawn toward them at a slow walk. The
     * verb is to gather a fight onto yourself: archers come off their ledges and a pack closes on the one who called
     * it. It keeps the Lodestar's answer, turned round: a foe with a wall between it and the wearer is not drawn.
     *
     * <p>It adds no armour over the Wither's Tithebone. The nearest verbs on the ladder move one foe on a blow
     * (Enderite's Displace, the Gaff, Undertow); this moves every foe in sight, and strikes nobody.
     */
    public static final class Plating {
        /** How far the wearer draws, in blocks, and how near a foe is drawn no further (a sword's reach). */
        public static final double REACH = 8.0, HELD = 2.0;
        /** Blocks a tick a seen foe is drawn: half the Engine's own draw. */
        public static final double PULL = Lodestar.PULL / 2.0;

        private Plating() {
        }

        /**
         * Blocks a tick a foe {@code distance} blocks off is drawn toward a sneaking wearer. Nothing when it cannot
         * see the wearer, past {@link #REACH}, or within {@link #HELD}; {@code resist} is its knockback resistance
         * (0 to 1), so a boss that cannot be shoved is not drawn either.
         */
        public static double pull(double distance, boolean sees, double resist) {
            if (!sees || distance > REACH || distance <= HELD) return 0.0;
            double give = Math.max(0.0, 1.0 - Math.max(0.0, resist));
            return Math.min(PULL, distance - HELD) * give;
        }

        /**
         * Speed to add toward the wearer to a foe already moving {@code along} blocks a tick toward them (negative:
         * away) so that it closes at {@code pull}. A foe coming on faster than the draw is left alone: the draw never
         * slows anyone.
         */
        public static double add(double pull, double along) {
            return pull <= 0.0 ? 0.0 : Math.max(0.0, pull - along);
        }
    }

    /**
     * The Lodestar, the Starborn Mossback Engine's new move. Its heart, star-fed now, lifts clear of the shell and
     * <b>draws in everyone who can see it</b>; when the draw ends the heart flares, and whoever stands within
     * {@link #RING} blocks takes the flare. The answer is the shrine's own furniture: <b>put a pier between you and
     * the heart</b>. A body the heart cannot see is not drawn at all, so the piers the fight has you lead it into are
     * now also the cover you break its sight with, and a pier broken to rubble is cover lost.
     *
     * <p>The draw is a steady walk's pace, the same for everyone it sees: running against it slows it and does not
     * stop it. The flare is the burrow's blow, the unit its other blows are weighed in. The nearest move on the ladder
     * is the Gale Orrery's lee ({@link Lee}): that is a shove away, braced by crouching, sheltered by anything upwind;
     * this is a draw inward with no brace, and its cover is the piers the fight itself breaks.
     */
    public static final class Lodestar {
        /** Ticks the heart lifts and both rings show before the draw starts; ticks the draw then lasts. */
        public static final int TELL = 30, DRAW = 60;
        /** How far the heart sees, and how near it the flare lands, in blocks across the floor. */
        public static final double REACH = 16.0, RING = 5.0;
        /** Nearer the heart than this a body is already against the shell and is drawn no further. */
        public static final double HELD = 2.0;
        /** Blocks a tick a seen body is drawn toward the heart. */
        public static final double PULL = 0.2;
        /** Ticks between two Lodestars, and before the first of a fight. */
        public static final int EVERY = 400, FIRST = 160;
        /** The flare's weight in the Engine's attack damage: the burrow's. */
        public static final float FLARE = 1.0F;

        private Lodestar() {
        }

        /** Whether the draw is running {@code tick} ticks into the move (the tell first, then the draw). */
        public static boolean drawing(int tick) {
            return tick >= TELL && tick < TELL + DRAW;
        }

        /**
         * Blocks a tick a body {@code distance} blocks from the heart is drawn toward it. Nothing when a pier (any
         * solid block) hides it from the heart, past the heart's {@link #REACH}, or once it is against the shell.
         */
        public static double pull(double distance, boolean sheltered) {
            if (sheltered || distance > REACH || distance <= HELD) return 0.0;
            return Math.min(PULL, distance - HELD);
        }

        /** Whether the flare reaches a body {@code distance} blocks from the heart: cover does not stop it, room does. */
        public static boolean flared(double distance) {
            return distance <= RING;
        }

        /**
         * Where a body left in the open ends the draw, in blocks from the heart, if it only stands. From anywhere the
         * heart sees that is inside the flare ({@link #flared}): standing still is not an answer.
         */
        public static double drawnTo(double distance) {
            double at = distance;
            for (int t = 0; t < DRAW; t++) at -= pull(at, false);
            return at;
        }
    }
}
