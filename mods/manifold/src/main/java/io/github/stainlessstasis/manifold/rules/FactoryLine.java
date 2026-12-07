package io.github.stainlessstasis.manifold.rules;

import java.util.ArrayList;
import java.util.List;

/**
 * A connected line as data (#2214, #1757): what each place holds of each good (stores) and what each component was
 * measured moving a tick between them (stages, downstream first). The same shape as the simulation's rules crate
 * ({@code libs/exile-sim/rules/src/factory.rs}, serde field names), so a line handed to the economy's database is this
 * object as JSON, and {@link #step} replays it by the same rules: per step a stage runs only as many ticks as its
 * scarcest input or fullest output allows; whole goods (items, mB) carry their fractions between steps; energy moves
 * exactly. No Minecraft types.
 */
public final class FactoryLine {
    public static final int STEP_TICKS = 20;
    private static final double EPSILON = 1e-9;

    /** What one place holds of one good: its amount and the most it can hold. */
    public static final class Store {
        public String id;
        public String good;
        public double amount;
        public double capacity;
        /** Matter moves in whole units (items, mB); energy does not. */
        public boolean whole;

        public Store(String id, String good, double amount, double capacity, boolean whole) {
            this.id = id;
            this.good = good;
            this.amount = amount;
            this.capacity = capacity;
            this.whole = whole;
        }
    }

    /** A stage's edge: the store it takes from or gives to, and how much a tick. */
    public record Flow(int store, double per_tick) {}

    /** One component as measured, with the fractions it has taken but not used and made but not given. */
    public static final class Stage {
        public String id;
        public String kind;
        public List<Flow> takes = new ArrayList<>();
        public List<Flow> gives = new ArrayList<>();
        public List<Double> stock = new ArrayList<>();
        public List<Double> credit = new ArrayList<>();
        /** Ticks it ran in the last step over the step's ticks: 1 full speed, 0 starved or blocked. */
        public double running;

        public Stage(String id, String kind) {
            this.id = id;
            this.kind = kind;
        }

        /** Sizes the carried fractions to the flows (zeros for new ones). */
        public Stage sized() {
            while (stock.size() < takes.size()) stock.add(0d);
            while (credit.size() < gives.size()) credit.add(0d);
            return this;
        }
    }

    public String id;
    public long time;
    public List<Stage> stages = new ArrayList<>();
    public List<Store> stores = new ArrayList<>();
    /** The belts touching the line, measured at hand-over ({@link FactoryBelt}, #2400); {@link #step} leaves them be. */
    public List<FactoryBelt> belts = new ArrayList<>();

    public FactoryLine(String id, long time) {
        this.id = id;
        this.time = time;
    }

    /** {@code LineReplay.adaptable}: it gives something, and whole goods never come from nothing. */
    public boolean adaptable(Stage stage) {
        boolean gives = false, givesWhole = false, takes = false;
        for (Flow f : stage.gives) {
            gives |= f.per_tick() > 0;
            givesWhole |= f.per_tick() > 0 && stores.get(f.store()).whole;
        }
        for (Flow f : stage.takes) takes |= f.per_tick() > 0;
        return gives && (takes || !givesWhole);
    }

    /** One step of {@code dt} ticks for every stage, in order. */
    public void step(long dt) {
        for (Stage st : stages) st.running = adaptable(st) ? replay(st.sized(), dt) / Math.max(1, dt) : 0;
        time += dt;
    }

    /** Runs the line on to {@code to}, a step at a time, the last one short. */
    public void advance(long to) {
        while (time < to) step(Math.min(to - time, STEP_TICKS));
    }

    /** The amount of {@code good} held across every store of it. */
    public double total(String good) {
        double sum = 0;
        for (Store s : stores) if (s.good.equals(good)) sum += s.amount;
        return sum;
    }

    private double replay(Stage st, long dt) {
        double run = Math.max(0, dt);
        for (int k = 0; k < st.takes.size(); k++) {
            Flow f = st.takes.get(k);
            if (f.per_tick() > 0) run = Math.min(run, (st.stock.get(k) + Math.max(0, stores.get(f.store()).amount)) / f.per_tick());
        }
        for (int k = 0; k < st.gives.size(); k++) {
            Flow f = st.gives.get(k);
            Store s = stores.get(f.store());
            if (f.per_tick() > 0) run = Math.min(run, Math.max(0, s.capacity - s.amount - st.credit.get(k)) / f.per_tick());
        }
        if (run <= 0) return 0;
        for (int k = 0; k < st.takes.size(); k++) {
            Flow f = st.takes.get(k);
            if (f.per_tick() <= 0) continue;
            Store s = stores.get(f.store());
            double need = f.per_tick() * run;
            double pull = s.whole ? Math.ceil(need - st.stock.get(k) - EPSILON) : need;
            pull = Math.clamp(pull, 0, Math.max(0, s.amount));
            s.amount -= pull;
            st.stock.set(k, s.whole ? Math.max(0, st.stock.get(k) + pull - need) : 0);
        }
        for (int k = 0; k < st.gives.size(); k++) {
            Flow f = st.gives.get(k);
            if (f.per_tick() <= 0) continue;
            Store s = stores.get(f.store());
            double made = st.credit.get(k) + f.per_tick() * run;
            double out = s.whole ? Math.floor(made + EPSILON) : made;
            s.amount += out;
            st.credit.set(k, s.whole ? Math.max(0, made - out) : 0);
        }
        return run;
    }
}
