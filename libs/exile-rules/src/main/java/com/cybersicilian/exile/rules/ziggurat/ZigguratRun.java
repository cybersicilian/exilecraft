package com.cybersicilian.exile.rules.ziggurat;

/**
 * One ziggurat's run, as a small state machine (docs/ziggurat.md).
 *
 * <ul>
 *   <li>DORMANT: it stands, protected, its gate open.</li>
 *   <li>GATHERING: someone has stepped in; the gate stays open a short while so a party can follow, then seals. If
 *       everyone steps back out first, it goes back to sleep.</li>
 *   <li>RUNNING: the gate is sealed and the party climbs. A floor wakes when someone reaches it, and is cleared when
 *       its monsters and wards are gone. Only then can the party leave, or go up to wake the next.</li>
 *   <li>ABANDONED: the party left by the Egress Stone. Nobody can run it again: it is an inert ruin, unprotected,
 *       with no loot left in it.</li>
 *   <li>COLLAPSED: someone died inside. It is gone.</li>
 * </ul>
 *
 * {@code reached} is the highest floor woken (0 before the gate seals) and {@code cleared} the highest cleared; the
 * party is always on a floor that is cleared or the one just above it, so cleared is reached or reached - 1.
 */
public final class ZigguratRun {
    public enum State { DORMANT, GATHERING, RUNNING, ABANDONED, COLLAPSED }

    private State state;
    private int reached;
    private int cleared;

    public ZigguratRun() {
        this(State.DORMANT, 0, 0);
    }

    public ZigguratRun(State state, int reached, int cleared) {
        if (reached < 0 || reached > ZigguratPlan.FLOORS || cleared > reached || cleared < reached - 1) {
            throw new IllegalArgumentException("run reached " + reached + " cleared " + cleared);
        }
        this.state = state;
        this.reached = reached;
        this.cleared = cleared;
    }

    public State state() {
        return state;
    }

    public int reached() {
        return reached;
    }

    public int cleared() {
        return cleared;
    }

    /** While it stands and nobody has finished it, its blocks can't be broken or placed. */
    public boolean isProtected() {
        return state == State.DORMANT || state == State.GATHERING || state == State.RUNNING;
    }

    /** True while a party is inside (gathering or climbing): a death there collapses it. */
    public boolean isLive() {
        return state == State.GATHERING || state == State.RUNNING;
    }

    /** Someone stepped through the open gate. */
    public boolean begin() {
        if (state != State.DORMANT) return false;
        state = State.GATHERING;
        return true;
    }

    /** Everyone stepped back out before the gate sealed. */
    public boolean stand() {
        if (state != State.GATHERING) return false;
        state = State.DORMANT;
        return true;
    }

    /** The gate seals behind the party and the first floor wakes. */
    public boolean seal() {
        if (state != State.GATHERING) return false;
        state = State.RUNNING;
        reached = 1;
        return true;
    }

    /** True when the floor the party is on is cleared, so they may leave or climb. */
    public boolean floorCleared() {
        return state == State.RUNNING && reached >= 1 && cleared == reached;
    }

    /** May the party wake this floor by reaching it? Only the one above the last cleared floor. */
    public boolean canWake(int floor) {
        return floorCleared() && floor == reached + 1 && floor <= ZigguratPlan.FLOORS;
    }

    /** Someone reached the next floor: it wakes, and the party can't leave until it is cleared. */
    public boolean wake(int floor) {
        if (!canWake(floor)) return false;
        reached = floor;
        return true;
    }

    /** The floor's last monster and ward are gone. */
    public boolean clear(int floor) {
        if (state != State.RUNNING || floor != reached || cleared == reached) return false;
        cleared = floor;
        return true;
    }

    /** True once the apex is cleared: the whole climb is done. */
    public boolean conquered() {
        return cleared == ZigguratPlan.FLOORS;
    }

    /** The party leaves by the Egress Stone of their cleared floor; nobody can run it again. */
    public boolean leave() {
        if (!floorCleared()) return false;
        state = State.ABANDONED;
        return true;
    }

    /**
     * The party got out some other way (every member online is outside, floor cleared or not): the climb is over
     * just as if they had left, and nobody can run it again.
     */
    public boolean forsake() {
        if (state != State.RUNNING) return false;
        state = State.ABANDONED;
        return true;
    }

    /** Someone died inside while it was live: it ceases to exist. */
    public boolean die() {
        if (!isLive()) return false;
        state = State.COLLAPSED;
        return true;
    }
}
