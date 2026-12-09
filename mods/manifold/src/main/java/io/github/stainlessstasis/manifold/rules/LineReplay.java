package io.github.stainlessstasis.manifold.rules;

/**
 * An adapted line's replay (#1144, #1272): another mod's line, measured while loaded, stands in for itself while
 * unloaded. Per step it takes from the engine what it was measured taking and gives back what it was measured giving,
 * both per tick, <b>input-limited</b>: the line runs only as many of the step's ticks as its scarcest input (or its
 * fullest output) allows, so when the engine can supply half the inputs the outputs are half. Whole inputs and outputs
 * (matter: items, and fluid in mB) carry their fractions between steps, so 0.05 items a tick replays as one item a
 * second at any step size; continuous ones (FE) move exactly. No Minecraft types, so JUnit tests it.
 */
public final class LineReplay {
    private static final double EPSILON = 1e-9;

    /** The engine side of the line's edges, by input and output index. Amounts of whole resources are whole. */
    public interface Engine {
        double available(int input);
        void take(int input, double amount);
        double room(int output);
        void give(int output, double amount);
    }

    private final double[] takes;
    private final boolean[] wholeIn;
    private final double[] gives;
    private final boolean[] wholeOut;
    private final double[] stock;
    private final double[] credit;
    private final double[] supply;
    private final double[] room;

    /** Fractional matter already taken and made, respectively; these are part of a line's conserved state. */
    public record Remainders(double[] stock, double[] credit) {
        public Remainders {
            stock = stock.clone();
            credit = credit.clone();
        }

        @Override public double[] stock() { return stock.clone(); }
        @Override public double[] credit() { return credit.clone(); }
    }

    /**
     * @param takesPerTick what the line was measured taking from the engine, per input
     * @param wholeIn      which inputs are matter, moving in whole units (items, mB)
     * @param givesPerTick what the line was measured giving the engine, per output
     * @param wholeOut     which outputs are matter, moving in whole units (items, mB)
     */
    public LineReplay(double[] takesPerTick, boolean[] wholeIn, double[] givesPerTick, boolean[] wholeOut) {
        if (takesPerTick.length != wholeIn.length || givesPerTick.length != wholeOut.length) {
            throw new IllegalArgumentException("each input and output needs a whole flag");
        }
        this.takes = takesPerTick.clone();
        this.wholeIn = wholeIn.clone();
        this.gives = givesPerTick.clone();
        this.wholeOut = wholeOut.clone();
        this.stock = new double[takes.length];
        this.credit = new double[gives.length];
        this.supply = new double[takes.length];
        this.room = new double[gives.length];
    }

    /** Capture the fractions along with the rates and external stores when transferring or saving a replay. */
    public Remainders remainders() { return new Remainders(stock, credit); }

    /** Restore only a compatible, valid snapshot; never partially change a running replay. */
    public void restore(Remainders state) {
        double[] savedStock = state.stock(), savedCredit = state.credit();
        validateRemainders(savedStock, wholeIn);
        validateRemainders(savedCredit, wholeOut);
        System.arraycopy(savedStock, 0, stock, 0, stock.length);
        System.arraycopy(savedCredit, 0, credit, 0, credit.length);
    }

    private static void validateRemainders(double[] values, boolean[] whole) {
        if (values.length != whole.length) throw new IllegalArgumentException("remainder count does not match");
        for (int i = 0; i < values.length; i++) {
            if (!Double.isFinite(values[i]) || values[i] < 0 || values[i] >= 1 || (!whole[i] && values[i] != 0)) {
                throw new IllegalArgumentException("invalid replay remainder");
            }
        }
    }

    /**
     * Whether a measured line may replay at all. It must give the engine something (a line that only takes is a sink
     * or foreign storage, and its products land where the engine cannot reach); and matter never comes from nothing: a
     * line that gives items or fluid ({@code wholeOut}) must take something (items, fluid or FE), or a chest emptied by
     * a hopper, or a tank by a pump, would replay forever. A line that only gives FE (a generator behind the grid
     * interface) replays.
     */
    public static boolean adaptable(double[] takesPerTick, double[] givesPerTick, boolean[] wholeOut) {
        boolean gives = false, givesWhole = false, takes = false;
        for (int o = 0; o < givesPerTick.length; o++) {
            if (givesPerTick[o] <= 0) continue;
            gives = true;
            givesWhole |= wholeOut[o];
        }
        for (double rate : takesPerTick) takes |= rate > 0;
        return gives && (takes || !givesWhole);
    }

    /**
     * The ticks of {@code dt} the line can run: {@code dt} cut by each input's {@code supply / takes} and each output's
     * {@code room / gives}. Divided by {@code dt} it is the input-limited ratio.
     */
    public static double runTicks(int dt, double[] takesPerTick, double[] supply, double[] givesPerTick, double[] room) {
        double run = Math.max(dt, 0);
        for (int i = 0; i < takesPerTick.length; i++) {
            if (takesPerTick[i] > 0) run = Math.min(run, supply[i] / takesPerTick[i]);
        }
        for (int o = 0; o < givesPerTick.length; o++) {
            if (givesPerTick[o] > 0) run = Math.min(run, room[o] / givesPerTick[o]);
        }
        return Math.max(run, 0);
    }

    /** Replays {@code dt} ticks against the engine; returns the ticks the line ran. Allocates nothing. */
    public double step(int dt, Engine engine) {
        for (int i = 0; i < takes.length; i++) supply[i] = takes[i] > 0 ? stock[i] + engine.available(i) : 0;
        for (int o = 0; o < gives.length; o++) room[o] = gives[o] > 0 ? Math.max(0, engine.room(o) - credit[o]) : 0;
        double run = runTicks(dt, takes, supply, gives, room);
        if (run <= 0) return 0;

        for (int i = 0; i < takes.length; i++) {
            if (takes[i] <= 0) continue;
            double need = takes[i] * run;
            double pull = wholeIn[i] ? Math.ceil(need - stock[i] - EPSILON) : need;
            pull = Math.clamp(pull, 0, supply[i] - stock[i]);
            if (pull > 0) engine.take(i, pull);
            stock[i] = wholeIn[i] ? Math.max(0, stock[i] + pull - need) : 0;
        }
        for (int o = 0; o < gives.length; o++) {
            if (gives[o] <= 0) continue;
            double made = credit[o] + gives[o] * run;
            double out = wholeOut[o] ? Math.floor(made + EPSILON) : made;
            if (out > 0) engine.give(o, out);
            credit[o] = wholeOut[o] ? Math.max(0, made - out) : 0;
        }
        return run;
    }
}
