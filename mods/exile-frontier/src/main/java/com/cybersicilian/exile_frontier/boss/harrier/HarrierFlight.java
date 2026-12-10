package com.cybersicilian.exile_frontier.boss.harrier;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Iron Harrier's flight and its lever (docs/bosses/15-iron-harrier.md § Summon and arena, § Phase one, #3001): where
 * its deck and roost are, which row of the signal lamps is its stall line, whether it is still getting its air back,
 * and the one test the fight asks: <b>is it stalling?</b> It climbs after the highest thing it hunts; passing the stall
 * line, its wings lose the air and it tumbles.
 *
 * <p>The rows are {@link #ROWS} over the deck (+30, +24, +18, +12); each torn wing lowers the line one row in the shaft
 * (phase one) and {@link #OPEN_STEP} in open sky (phase two); Dissonant's burn raises it {@link #BURN_RISE}. While it
 * gets its air back ({@link #AIR_BACK} ticks after it rights itself) it will not climb past the line and hunts a high
 * quarry with a stoop instead. Hollow's counter: if its last two stalls were drawn from the same perch, the next quarry
 * there draws a stoop.
 *
 * <p>Until the Eyrie under the Tusk Steppe lands (its worldgen thread), the deck is where the lure was swung, the lamp
 * rows are drawn as rings of red or amber light at the line's height round the deck, and phase two's open-sky line is
 * the top row lowered by {@link #OPEN_STEP} a torn wing (the launch mast's beacon is not built yet).
 */
final class HarrierFlight {
    /** The signal lamps' rows over the deck, top first. */
    static final double[] ROWS = {30.0, 24.0, 18.0, 12.0};
    static final double OPEN_STEP = 4.0, BURN_RISE = 6.0;
    /** Where it roosts over the deck, and the height it cruises at. */
    static final double ROOST = 44.0, CRUISE = 14.0;
    /** Ticks the lamps blink amber after it rights itself; alone, fewer. Eight or more: no stall within this many. */
    static final int AIR_BACK = 300, AIR_BACK_SOLO = 200, CROWD_STALL_GAP = 400;
    /** A perch: the 4-block cell a quarry stood in. */
    static final int PERCH = 4;

    /** Its flight's states: cruising (and its blows), climbing after a quarry, stalling, tumbling, floored, righting. */
    enum State { CRUISE, CLIMB, STALL, TUMBLE, FLOORED, RIGHT }

    private @Nullable Vec3 deck;
    private State state = State.CRUISE;
    private int airBack;
    private long lastStall = Long.MIN_VALUE / 2;
    /** The perches its last two stalls were drawn from (Hollow's counter). */
    private @Nullable BlockPos perch1, perch2;

    /** Sets its deck: the floor's centre, where the lure was swung. */
    void deck(Vec3 at) {
        deck = at;
    }

    boolean anchored() {
        return deck != null;
    }

    Vec3 deck() {
        return deck != null ? deck : Vec3.ZERO;
    }

    Vec3 roost() {
        return deck().add(0.0, ROOST, 0.0);
    }

    State state() {
        return state;
    }

    void state(State to) {
        state = to;
    }

    /** True from the stall to the righting: it is not in the air under its own wings. */
    boolean down() {
        return state == State.TUMBLE || state == State.FLOORED || state == State.RIGHT;
    }

    /** The stall line's height over the deck: {@code phase} 1, 2 or 3, with {@code torn} wings torn. */
    static double lineAbove(int phase, int torn) {
        int rows = Math.max(0, Math.min(ROWS.length - 1, torn));
        double above = phase <= 1 ? ROWS[rows] : Math.max(ROWS[ROWS.length - 1], ROWS[0] - OPEN_STEP * torn);
        return phase >= 3 ? above + BURN_RISE : above;
    }

    /** The stall line's world height. */
    double line(int phase, int torn) {
        return deck().y + lineAbove(phase, torn);
    }

    boolean recovering() {
        return airBack > 0;
    }

    /** It has righted itself: the lamps blink amber for {@code ticks}. */
    void airBack(int ticks) {
        airBack = ticks;
    }

    void tick() {
        if (airBack > 0) airBack--;
    }

    /**
     * The lever: a quarry at {@code quarryY} draws a climb (and so a stall) when it is above the line and it has its air;
     * with eight or more fighting, no sooner than {@link #CROWD_STALL_GAP} ticks after its last stall.
     */
    boolean drawsClimb(double quarryY, double line, long now, int crowd) {
        if (recovering() || quarryY <= line) return false;
        return crowd < 8 || now - lastStall >= CROWD_STALL_GAP;
    }

    /** Is it stalling? Climbing, it has passed the line. */
    static boolean stalls(double y, double line) {
        return y >= line;
    }

    /** It stalled at {@code now}, drawn by a quarry at {@code at}: noted for Hollow's counter and the crowd gap. */
    void stalled(long now, Vec3 at) {
        lastStall = now;
        perch2 = perch1;
        perch1 = perch(at);
    }

    /** Hollow: the last two stalls were drawn from the perch {@code at} is on, so this one draws a stoop. */
    boolean perchSpent(Vec3 at) {
        BlockPos p = perch(at);
        return p.equals(perch1) && p.equals(perch2);
    }

    static BlockPos perch(Vec3 at) {
        return new BlockPos(Math.floorDiv((int) Math.floor(at.x), PERCH), Math.floorDiv((int) Math.floor(at.y), PERCH),
                Math.floorDiv((int) Math.floor(at.z), PERCH));
    }

    void save(CompoundTag tag) {
        if (deck == null) return;
        tag.putDouble("DeckX", deck.x);
        tag.putDouble("DeckY", deck.y);
        tag.putDouble("DeckZ", deck.z);
    }

    void load(CompoundTag tag) {
        if (tag.contains("DeckX")) deck = new Vec3(tag.getDouble("DeckX"), tag.getDouble("DeckY"), tag.getDouble("DeckZ"));
    }
}
