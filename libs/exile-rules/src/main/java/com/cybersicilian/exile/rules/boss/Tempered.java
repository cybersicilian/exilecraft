package com.cybersicilian.exile.rules.boss;

import com.cybersicilian.exile.rules.AffixTable;
import com.cybersicilian.exile.rules.Scaling;
import java.util.Locale;
import java.util.Optional;

/**
 * Tempered reruns (#3380; docs/inspiration/2026-12-06-mobs-for-scaling.md § P10 and § 3 row 8): once the Seal is
 * broken (Act 8), a boss the world has already beaten comes back <b>Starborn</b>. It is the boss you know with one new
 * move, a verb and not a bigger number, and each part broken off it drops one Starborn Plate, the one part every
 * returned boss shares (Ian, 2026-12-14). The first to return is the Mossback Engine, whose new move is the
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
     * Starborn Plates a part pays as it breaks: one, from a returned form only, once a part however often it regrows
     * and breaks again ({@code paid}), and none from a boss the Recurrence called, which drops nothing.
     */
    public static int plates(Form form, boolean paid, boolean recurrence) {
        return form.tempered() && !paid && !recurrence ? 1 : 0;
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
