package com.cybersicilian.exile.rules.command;

/**
 * A town's alarm (docs/plans/command-post-rts.md §3, #1922): peace, alert or battle, what moves it, and what each of
 * the post's roles does under it. A commander sets it from the post's peg; the alarm bell, a herald, a wave, the end of
 * an invasion, first light and a calm town move it on their own. No Minecraft types.
 */
public final class Alarm {
    /** A battle with no hostile inside the town for this long (ticks) stands down. */
    public static final long CALM_TICKS = 1200;
    /** Under alert, a civilian further than this from home walks back toward it. */
    public static final int HOME_LEASH = 16;
    /** In battle, a mender leaves a gap with a hostile this near it (blocks). */
    public static final int GAP_CLEAR = 12;

    private Alarm() {
    }

    public enum State { PEACE, ALERT, BATTLE }

    /** What moved the alarm. */
    public enum Cause {
        /** A commander set it from the post's peg: the players' last word. */
        PEG,
        /** The alarm bell rang: by hand, on a wire, or by a guard who saw an invader. */
        BELL,
        /** A herald named the town for the next night. */
        HERALD,
        /** A wave came in. */
        WAVE,
        /** The invasion ended (won, lost or faded), or its herald lapsed. */
        OVER,
        /** First light. */
        DAWN,
        /** No hostile inside the town for {@link #CALM_TICKS}. */
        CALM
    }

    /**
     * The alarm after {@code cause}. {@code asked} is the peg's choice (read only for {@link Cause#PEG});
     * {@code heralded} says a herald's alert stands for the town, so dawn and calm step a battle down to alert, not
     * peace. A herald never lowers a battle.
     */
    public static State next(State now, Cause cause, State asked, boolean heralded) {
        return switch (cause) {
            case PEG -> asked;
            case BELL, WAVE -> State.BATTLE;
            case HERALD -> now == State.BATTLE ? State.BATTLE : State.ALERT;
            case OVER -> State.PEACE;
            case DAWN -> floor(heralded);
            case CALM -> now == State.BATTLE ? floor(heralded) : now;
        };
    }

    /** Where a town rests when no fight is on: alert while a herald's word stands, else peace. */
    public static State floor(boolean heralded) {
        return heralded ? State.ALERT : State.PEACE;
    }

    /** The post's roles, as the alarm reads them (the Command Post's {@code RoleKind}, one for one). */
    public enum Hand { CIVILIAN, MENDER, HAULER, GUARD, MEDIC, WORKER }

    /** What a unit does under the alarm. */
    public enum Duty {
        /** Its own day or its role's work, as in peace. */
        USUAL,
        /** Its own day, kept within {@link #HOME_LEASH} of home. */
        NEAR_HOME,
        /** Drops its work and shelters: at the rally point if that is a roofed room, else at home. */
        SHELTER,
        /** Planned walls before repairs. */
        PLANS_FIRST,
        /** Only gaps with no hostile within {@link #GAP_CLEAR}. */
        SAFE_GAPS,
        /** Crates before loose items. */
        CRATES_FIRST,
        /** Crates only: nothing loose is fetched from outside. */
        CRATES_ONLY,
        /** Walks between the rally point and the town's centre. */
        WATCH,
        /** Holds the muster point (the bell that rang, else the rally point, else the centre) and fights. */
        HOLD
    }

    /** The table in docs/plans/command-post-rts.md §3: what {@code hand} does under {@code state}. */
    public static Duty duty(Hand hand, State state) {
        if (state == State.PEACE) return Duty.USUAL;
        boolean battle = state == State.BATTLE;
        return switch (hand) {
            case CIVILIAN -> battle ? Duty.SHELTER : Duty.NEAR_HOME;
            case WORKER -> battle ? Duty.SHELTER : Duty.USUAL;
            case MENDER -> battle ? Duty.SAFE_GAPS : Duty.PLANS_FIRST;
            case HAULER -> battle ? Duty.CRATES_ONLY : Duty.CRATES_FIRST;
            case GUARD -> battle ? Duty.HOLD : Duty.WATCH;
            case MEDIC -> Duty.USUAL;
        };
    }

    /** Whether a shelterer goes to the rally point: one is set and it is a roofed room. Otherwise it goes home. */
    public static boolean shelterAtRally(boolean rallySet, boolean roofed) {
        return rallySet && roofed;
    }
}
