package com.cybersicilian.exile.rules.boss;

/**
 * The Slider's Compactor (#732, {@code docs/bosses/aether-side-bosses.md} § The Slider, The memorable moment): at a
 * quarter health the room closes in, one wall a block at a time, until it is the target size. This rule is the
 * schedule only: which wall moves next, when its tell starts, when it moves, and which lanes it bans. The boss's code
 * fills the blocks and shoves whoever stands in the way.
 *
 * <ul>
 *   <li>Walls take turns round the room (north, east, south, west), skipping a wall whose axis is already down to its
 *       target. The shorter axis closes to the short target (11 in Standard), the longer to the long one (13).</li>
 *   <li>A wall's tell runs {@link #TELL} ticks before it moves; one wall moves every {@code every} ticks.</li>
 *   <li><b>Spacer:</b> a wall never moves while the boss slides, nor within {@link #SPACER} ticks of a slide's landing;
 *       it waits instead, its tell still showing. A lane toward the wall that is about to move is banned from
 *       {@link #BAN_LEAD} ticks before its tell.</li>
 * </ul>
 */
public final class Compactor {
    public static final int EVERY = 100, TELL = 40, SPACER = 15, BAN_LEAD = 30;
    /** Standard's floor (the plan's open question 2 keeps 11 by 13; Dissonant would pass 9 and 11). */
    public static final int SHORT = 11, LONG = 13;

    /** A wall of the room, by the way it faces out. */
    public enum Side {
        NORTH, EAST, SOUTH, WEST;

        /** Whether moving this wall in narrows the room's width (its x span). */
        public boolean alongX() {
            return this == EAST || this == WEST;
        }
    }

    private static final Side[] ORDER = Side.values();

    private final int targetWidth, targetDepth, every;
    private int width, depth, turn;
    private Side side;
    private long tellAt, moveAt;

    /** A room of {@code width} (x) by {@code depth} (z) blocks of floor, closing to {@code shortSide} by {@code longSide}. */
    public Compactor(int width, int depth, int shortSide, int longSide, int every) {
        this(width, depth, width <= depth ? shortSide : longSide, width <= depth ? longSide : shortSide, 0, every);
    }

    /** A Compactor part done, as saved: the room's current size, its targets and whose turn is next. */
    public Compactor(int width, int depth, int targetWidth, int targetDepth, int turn, int every) {
        this.width = width;
        this.depth = depth;
        this.targetWidth = targetWidth;
        this.targetDepth = targetDepth;
        this.turn = Math.floorMod(turn, ORDER.length);
        this.every = Math.max(TELL + 1, every);
    }

    /** It starts: the first wall's tell runs from now. */
    public void begin(long now) {
        side = next();
        tellAt = now;
        moveAt = now + TELL;
    }

    /** The wall whose tell runs or is coming, or null once the room is done (or before {@link #begin}). */
    public Side side() {
        return side;
    }

    /** Whether {@link #side()}'s tell is showing at {@code now}. */
    public boolean telling(long now) {
        return side != null && now >= tellAt;
    }

    /** Whether a lane toward {@code s} is banned at {@code now}: that wall moves soon. */
    public boolean bans(Side s, long now) {
        return side == s && now >= tellAt - BAN_LEAD;
    }

    /**
     * One tick. Returns the wall that moves in now, or null. {@code sliding} and {@code landedAt} (the tick the boss's
     * last slide ended) keep the spacer.
     */
    public Side step(long now, boolean sliding, long landedAt) {
        if (side == null || now < moveAt) return null;
        if (sliding) {
            moveAt = now + 1;
            return null;
        }
        if (now - landedAt < SPACER) {
            moveAt = landedAt + SPACER;
            return null;
        }
        Side moved = side;
        if (moved.alongX()) width--;
        else depth--;
        side = next();
        tellAt = now + every - TELL;
        moveAt = now + every;
        return moved;
    }

    /** Whether the room is down to its target size. */
    public boolean done() {
        return width <= targetWidth && depth <= targetDepth;
    }

    public int width() {
        return width;
    }

    public int depth() {
        return depth;
    }

    public int targetWidth() {
        return targetWidth;
    }

    public int targetDepth() {
        return targetDepth;
    }

    /** The index in north, east, south, west of the wall to look at first next time. */
    public int turn() {
        return turn;
    }

    private Side next() {
        for (int i = 0; i < ORDER.length; i++) {
            Side s = ORDER[(turn + i) % ORDER.length];
            if (s.alongX() ? width > targetWidth : depth > targetDepth) {
                turn = (turn + i + 1) % ORDER.length;
                return s;
            }
        }
        return null;
    }
}
