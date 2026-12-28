package com.cybersicilian.exile.rules.boss;

import com.cybersicilian.exile.rules.boss.TrainRules.Cut;
import com.cybersicilian.exile.rules.boss.TrainRules.Fate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Every piece of the Hundredcar under its one bar (#3078; {@code docs/bosses/30-hundredcar.md} § Attacks "Cut",
 * § Resonance modes): the trains still running, the pieces stalled and burning out, the pins of each open coupling,
 * and what the burnouts take off the bar. {@link TrainPath} says where the cars are and {@link TrainRules} what a
 * cut does; this keeps the fight's state between them, so the entity only moves heads and draws cars.
 *
 * <p>Pure: no game types. Shares are of the bar's maximum.
 */
public final class TrainSet {
    /** A stalled piece sprays spoil this long, then burns out this long; a turned-out lead rears this long. */
    public static final int STALL_TICKS = 60, BURNOUT_TICKS = 40, TURN_OUT_TICKS = 30;
    /** Dissonant: a stalled piece crawls for a tail this long, and blows worth this share finish it first. */
    public static final int CRAWL_TICKS = 100;
    public static final double CRAWL_SHARE = 0.02;
    /** Hollow: after this many burnouts in a phase it runs its tail deep: this many cars, this far under. */
    public static final int DEEP_AFTER = 2, DEEP_CARS = 20;
    public static final double DEEP_UNDER = 6.0;

    /** What a piece is doing. */
    public enum Doing {
        /** A train with a head: it digs, bites and breaches. */
        RUNS,
        /** A rear piece turning its lead car's cutter out; it runs when the clip ends. */
        TURNS_OUT,
        /** Too short to dig: on the surface, spraying spoil. */
        STALLS,
        /** Dissonant: crawling for the nearest train's tail to couple back on. */
        CRAWLS,
        /** Burning out; its cars come off the bar when it ends. */
        BURNS
    }

    /** Keep the most recently accepted limit with the actual damage as a train splits and joins. */
    private record Pin(double damage, double limit) {}

    /** One piece: its cars' path, what it is doing, and the blows its couplings' pins have taken. */
    public static final class Piece {
        private final TrainPath path;
        private Doing doing;
        private int ticks;
        private Pin[] pins;
        private double crawlHits;

        private Piece(TrainPath path, Doing doing, int ticks) {
            this.path = path;
            this.doing = doing;
            this.ticks = ticks;
            this.pins = new Pin[Math.max(0, path.couplings())];
        }

        /** Whole thirds taken by this pin in the current encounter. Only the present exposure permits a hit. */
        public int wear(int coupling) {
            if (coupling < 0 || coupling >= pins.length) return 0;
            Pin pin = pins[coupling];
            if (pin == null) return 0;
            double taken = pin.damage();
            double third = pin.limit() / 3.0;
            return taken >= 2 * third ? 2 : taken >= third ? 1 : 0;
        }

        public TrainPath path() {
            return path;
        }

        public Doing doing() {
            return doing;
        }

        /** Ticks left of what it is doing (a stall, a turn-out, a crawl, a burn), for a save. */
        public int ticks() {
            return ticks;
        }

        public int cars() {
            return path.cars();
        }

        /** Whether it fights: it has a head that digs. */
        public boolean runs() {
            return doing == Doing.RUNS;
        }
    }

    /** What a tick or a blow did, for the entity to play. */
    public record Event(Kind kind, Piece piece, int cars) {
        public enum Kind { CUT, STALLED, TURNED_OUT, BURNING, BURNED_OUT, RECOUPLED }
    }

    private final List<Piece> pieces = new ArrayList<>();
    private boolean dissonant;
    private final boolean hollow;
    private double owed;
    private int burnouts;

    /** The whole train on {@code path}, running. */
    public TrainSet(TrainPath path, boolean dissonant, boolean hollow) {
        this.dissonant = dissonant;
        this.hollow = hollow;
        pieces.add(new Piece(path, Doing.RUNS, 0));
    }

    private TrainSet(boolean dissonant, boolean hollow) {
        this.dissonant = dissonant;
        this.hollow = hollow;
    }

    /**
     * A saved train coming back (#3459): a set with no pieces yet, for {@link #restore} to fill one piece at a time.
     * What a save does not keep starts again: the blows its pins had taken, a crawler's hits, Hollow's burnout count.
     */
    public static TrainSet restored(boolean dissonant, boolean hollow) {
        return new TrainSet(dissonant, hollow);
    }

    /** Puts one saved piece back on {@code path}, doing what it was doing with {@code ticks} of that left. */
    public Piece restore(TrainPath path, Doing doing, int ticks) {
        Piece piece = new Piece(path, doing, Math.max(0, ticks));
        pieces.add(piece);
        return piece;
    }

    public List<Piece> pieces() {
        return Collections.unmodifiableList(pieces);
    }

    /** Trains still fighting. */
    public int trains() {
        int n = 0;
        for (Piece p : pieces) if (p.runs() || p.doing == Doing.TURNS_OUT) n++;
        return n;
    }

    /** Cars left under the bar, burning ones among them. */
    public int cars() {
        int n = 0;
        for (Piece p : pieces) n += p.cars();
        return n;
    }

    /** The longest running train: the one the Coil is drawn with. Null when none runs. */
    public Piece longest() {
        Piece best = null;
        for (Piece p : pieces) if (p.runs() && (best == null || p.cars() > best.cars())) best = p;
        return best;
    }

    /** Whether coupling {@code c} of {@code piece} stands open: bent open, or anywhere in the Coil. */
    public boolean open(Piece piece, int c, boolean coiled) {
        return c >= 0 && c < piece.path.couplings() && TrainRules.open(piece.path.bend(c), coiled);
    }

    /** Whether coupling {@code c} of {@code piece} burns amber. */
    public boolean amber(Piece piece, int c) {
        return TrainRules.amber(piece.cars(), c);
    }

    /**
     * A blow on the pins of coupling {@code c}, worth {@code share} of the bar. Shut pins take nothing. When they
     * have taken {@code pinShare} (from {@link TrainRules#pinHealth}, as a share) the coupling breaks: see {@link #cut}.
     */
    public List<Event> hitPins(Piece piece, int c, double share, double pinShare, boolean coiled) {
        if (!pieces.contains(piece) || !open(piece, c, coiled) || piece.doing == Doing.BURNS) return List.of();
        if (!Double.isFinite(share) || share <= 0 || !Double.isFinite(pinShare) || pinShare <= 0) return List.of();
        Pin prior = piece.pins[c];
        double taken = (prior == null ? 0 : prior.damage()) + share;
        piece.pins[c] = new Pin(taken, pinShare);
        return taken + 1.0E-12 >= pinShare ? cut(piece, c) : List.of();
    }

    /**
     * Breaks coupling {@code c} of {@code piece}. A piece left under twelve cars stalls; a rear piece of twelve or
     * more turns out a new head; a head piece long enough runs on as it was.
     */
    public List<Event> cut(Piece piece, int c) {
        List<Event> out = new ArrayList<>();
        boolean headed = piece.runs() || piece.doing == Doing.TURNS_OUT;
        Cut cut = TrainRules.cut(piece.cars(), c);
        Pin[] old = piece.pins;
        TrainPath rearPath = piece.path.splitAfter(c);
        piece.pins = java.util.Arrays.copyOf(old, Math.max(0, piece.path.couplings()));
        out.add(new Event(Event.Kind.CUT, piece, cut.front()));
        if (headed && cut.frontFate() == Fate.STALLS) stall(piece, out);
        // A piece that was already stalled stays as it was, only shorter.
        Piece rear;
        if (headed && cut.rearFate() == Fate.TURNS_OUT) {
            rear = new Piece(rearPath, Doing.TURNS_OUT, TURN_OUT_TICKS);
            out.add(new Event(Event.Kind.TURNED_OUT, rear, rear.cars()));
        } else {
            // The rear of a burning piece burns on with it; any other short piece stalls afresh.
            boolean burning = piece.doing == Doing.BURNS;
            rear = new Piece(rearPath, burning ? Doing.BURNS : Doing.STALLS, burning ? piece.ticks : 0);
            if (!burning) stall(rear, out);
        }
        System.arraycopy(old, c + 1, rear.pins, 0, rear.pins.length);
        pieces.add(pieces.indexOf(piece) + 1, rear);
        return out;
    }

    private void stall(Piece piece, List<Event> out) {
        piece.doing = Doing.STALLS;
        piece.ticks = STALL_TICKS;
        out.add(new Event(Event.Kind.STALLED, piece, piece.cars()));
    }

    /** Dissonant's re-coupling starts or stops: stalled pieces crawl for a tail before they burn (its third phase). */
    public void recouples(boolean on) {
        dissonant = on;
    }

    /**
     * A crawled piece's {@code cars} couple onto the tail of {@code train} (after {@link Event.Kind#RECOUPLED}): the
     * train is that much longer, its new couplings whole. False for a piece that is not in the set or does not run.
     */
    public boolean join(Piece train, int cars) {
        if (cars < 1 || !pieces.contains(train) || !train.runs()) return false;
        train.path.join(cars);
        train.pins = java.util.Arrays.copyOf(train.pins, train.path.couplings());
        return true;
    }

    /** Dissonant: blows on a crawling piece, worth {@code share} of the bar; enough of them and it burns out. */
    public List<Event> hitCrawler(Piece piece, double share) {
        if (piece.doing != Doing.CRAWLS) return List.of();
        piece.crawlHits += share;
        if (piece.crawlHits + 1.0E-12 < CRAWL_SHARE) return List.of();
        List<Event> out = new ArrayList<>();
        burn(piece, out);
        return out;
    }

    private void burn(Piece piece, List<Event> out) {
        piece.doing = Doing.BURNS;
        piece.ticks = BURNOUT_TICKS;
        out.add(new Event(Event.Kind.BURNING, piece, piece.cars()));
    }

    /**
     * One tick for a group of {@code players}. Stalled pieces burn out (in Dissonant they crawl first, and couple
     * back on if nobody finishes them and a train still runs); a burned-out piece is gone and its cars come off the
     * bar ({@link #drain}); a turned-out lead starts to run.
     */
    public List<Event> tick(int players) {
        List<Event> out = new ArrayList<>();
        for (Piece p : new ArrayList<>(pieces)) {
            if (p.ticks <= 0 || --p.ticks > 0) continue;
            switch (p.doing) {
                case TURNS_OUT:
                    p.doing = Doing.RUNS;
                    break;
                case STALLS:
                    if (dissonant && longest() != null) {
                        p.doing = Doing.CRAWLS;
                        p.ticks = CRAWL_TICKS;
                    } else {
                        burn(p, out);
                    }
                    break;
                case CRAWLS:
                    // It reached a tail: the entity joins its cars to that train; here it leaves the set whole.
                    pieces.remove(p);
                    out.add(new Event(Event.Kind.RECOUPLED, p, p.cars()));
                    break;
                case BURNS:
                    pieces.remove(p);
                    owed += TrainRules.burnout(p.cars(), players);
                    burnouts++;
                    out.add(new Event(Event.Kind.BURNED_OUT, p, p.cars()));
                    break;
                default:
                    break;
            }
        }
        return out;
    }

    /** The share of the bar burnouts have taken since this was last asked; asking clears it. */
    public double drain() {
        double d = owed;
        owed = 0.0;
        return d;
    }

    /** A new phase: Hollow's count of burnouts starts again. */
    public void phase() {
        burnouts = 0;
    }

    /** Hollow: whether it runs its tail deep now. */
    public boolean deepTail() {
        return hollow && burnouts >= DEEP_AFTER;
    }

    /** How far under its path car {@code n} of {@code piece} swims: the deep tail's cars, unless it is coiled or on a hairpin. */
    public double under(Piece piece, int n, boolean surfaced) {
        return deepTail() && piece.runs() && !surfaced && n >= piece.cars() - DEEP_CARS ? DEEP_UNDER : 0.0;
    }
}
