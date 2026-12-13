package com.cybersicilian.exile.rules.boss;

/**
 * The Hundredcar's rules for cutting it short (#3078; {@code docs/bosses/30-hundredcar.md} § Attacks, § The memorable
 * moment, § Difficulty and fairness). Couplings break only while bent open; a cut piece under {@link #MIN_DIG} cars
 * can't dig, so it stalls and burns out, each car taking a share of the one bar every train shares; a longer piece
 * turns out a new head and fights on. The last {@link #AMBER} cars' couplings burn amber: a cut there is always a
 * burnout.
 *
 * <p>Pure: no game types. A train's cars count its head; coupling <i>c</i> joins car <i>c</i> to car <i>c</i> + 1
 * ({@link TrainPath}).
 */
public final class TrainRules {
    private TrainRules() {}

    /** Cars a piece needs to dig: fewer, and it stalls on the surface. */
    public static final int MIN_DIG = 12;
    /** Cars at the tail whose couplings burn amber: one fewer than a piece needs to dig. */
    public static final int AMBER = MIN_DIG - 1;
    /** Cars in the whole train as it is called. */
    public static final int WHOLE = 100;
    /** Degrees a coupling must be bent through to stand open: a turn of about 8.5 blocks' radius or tighter. */
    public static final double OPEN_BEND = 10.0;
    /** Share of the bar in hits an open coupling's pins take before it breaks. */
    public static final double PIN_SHARE = 0.03;
    /** Share of the bar each car takes off as it burns out; alone, a quarter more. */
    public static final double BURNOUT_SHARE = 0.01, BURNOUT_SHARE_SOLO = 0.0125;
    /** The Coil: the spiral's inner turn, the ticks it takes to draw in, and the bar at which it starts. */
    public static final double COIL_INNER = 4.0;
    public static final int COIL_DRAW_TICKS = 400;
    public static final double COIL_AT = 0.5;
    /** Phase 2, the Bore: a quarter faster. */
    public static final double BORE_SPEED = 1.25;
    /** The Breach's tell, and the ticks each broken crown petal adds to it. */
    public static final int BREACH_TELL = 24, PETAL_TELL = 2, PETALS = 6;

    /** What becomes of a piece after a cut. */
    public enum Fate {
        /** The head piece, still long enough to dig: it fights on as it was. */
        RUNS,
        /** Too short to dig: it stalls on the surface and burns out, each car taking its share off the bar. */
        STALLS,
        /** A rear piece long enough to dig: its lead car turns its cutter out and it becomes a train of its own. */
        TURNS_OUT
    }

    /** A cut's two pieces: how many cars each has, the head's among the front, and what becomes of each. */
    public record Cut(int front, int rear, Fate frontFate, Fate rearFate) {
        /** Cars that burn out because of this cut. */
        public int burning() {
            return (frontFate == Fate.STALLS ? front : 0) + (rearFate == Fate.STALLS ? rear : 0);
        }

        /** Trains still fighting after it. */
        public int trains() {
            return (frontFate == Fate.RUNS ? 1 : 0) + (rearFate == Fate.TURNS_OUT ? 1 : 0);
        }
    }

    /** Whether a piece of {@code cars} can dig. */
    public static boolean digs(int cars) {
        return cars >= MIN_DIG;
    }

    /**
     * Cutting a train of {@code cars} at coupling {@code c}. The head piece follows the same rule as any other: left
     * too short to dig it stalls, and the rest turns out a new head at the cut.
     */
    public static Cut cut(int cars, int c) {
        if (c < 0 || c >= cars - 1) throw new IndexOutOfBoundsException("no coupling " + c + " in a train of " + cars);
        int front = c + 1, rear = cars - front;
        return new Cut(front, rear, digs(front) ? Fate.RUNS : Fate.STALLS, digs(rear) ? Fate.TURNS_OUT : Fate.STALLS);
    }

    /** Whether coupling {@code c} of a train of {@code cars} burns amber: cut there, the tail behind it can't dig. */
    public static boolean amber(int cars, int c) {
        return c >= 0 && c < cars - 1 && cars - (c + 1) < MIN_DIG;
    }

    /**
     * Whether a coupling bent through {@code bend} degrees stands open, so its pins can be struck. On a straight it is
     * shut; in the Coil every coupling in the ring is open, however wide the ring.
     */
    public static boolean open(double bend, boolean coiled) {
        return coiled || bend >= OPEN_BEND;
    }

    /**
     * Damage an open coupling's pins take before it breaks: {@link #PIN_SHARE} of the bar. The bar grows with the
     * group, but past four players the pins don't: {@code barForFour} is the bar a group of four would face.
     */
    public static double pinHealth(double bar, double barForFour) {
        return PIN_SHARE * Math.min(bar, barForFour);
    }

    /** Share of the bar {@code cars} take off as they burn out, for a group of {@code players}. */
    public static double burnout(int cars, int players) {
        return cars * (players <= 1 ? BURNOUT_SHARE_SOLO : BURNOUT_SHARE);
    }

    /** Whether the Coil starts: the bar at or under half, and it has not coiled yet. */
    public static boolean coils(double health, double bar, boolean coiled) {
        return !coiled && health <= bar * COIL_AT;
    }

    /**
     * The ring a train of {@code cars} draws round the group in the Coil: its own length bent into a circle, so the
     * head ends just behind its amber tail. A whole train rings at about 24 blocks, one cut down to 60 cars at about 14.
     */
    public static double coilRadius(int cars) {
        return Math.max(COIL_INNER + 2.0, cars * TrainPath.SPACING / (2.0 * Math.PI));
    }

    /** Lenses Lens Fire lights at once: two alone, three for a group, up to five for eight. */
    public static int lenses(int players) {
        if (players <= 1) return 2;
        if (players <= 4) return 3;
        return Math.min(5, 3 + (players - 3) / 2);
    }

    /** Ticks of tell before a Breach, with {@code brokenPetals} of the crown's six struck off. */
    public static int breachTell(int brokenPetals) {
        return BREACH_TELL + PETAL_TELL * Math.max(0, Math.min(PETALS, brokenPetals));
    }

    /** Ticks between a Breach and the second of a Double Breach (phase 2): longer alone, under the same player. */
    public static int doubleBreachDelay(int players) {
        return players <= 1 ? 60 : 40;
    }

    /**
     * The Coil's head path: once round the group at the ring's radius, so the whole train surfaces in a ring, then an
     * Archimedean spiral drawn in to {@link #COIL_INNER} over {@link #COIL_DRAW_TICKS}. The cars follow it as they
     * follow any path. It keeps a constant ground speed, so it turns faster as it tightens.
     */
    public static final class Coil {
        private final double cx, cz, ring, speed;
        private final int lapTicks;
        private double angle;
        private int tick;

        /**
         * @param cx,cz the group's centre
         * @param cars the train's cars
         * @param startAngle radians round the centre where the head surfaces
         * @param speed blocks a tick along the ground
         */
        public Coil(double cx, double cz, int cars, double startAngle, double speed) {
            if (speed <= 0.0) throw new IllegalArgumentException("the Coil needs a speed");
            this.cx = cx;
            this.cz = cz;
            this.ring = coilRadius(cars);
            this.speed = speed;
            this.angle = startAngle;
            this.lapTicks = (int) Math.ceil(2.0 * Math.PI * ring / speed);
        }

        /** The ring's radius while it circles. */
        public double ring() {
            return ring;
        }

        /** The spiral's radius now. */
        public double radius() {
            if (tick <= lapTicks) return ring;
            double drawn = Math.min(1.0, (tick - lapTicks) / (double) COIL_DRAW_TICKS);
            return ring + (COIL_INNER - ring) * drawn;
        }

        /** Whether the ring is closed and the spiral has started to draw in. */
        public boolean drawing() {
            return tick > lapTicks;
        }

        /** Whether the spiral has closed to its inner turn. */
        public boolean closed() {
            return tick >= lapTicks + COIL_DRAW_TICKS;
        }

        /** Steps the head one tick along the Coil: {@code {x, z}} of where it goes. */
        public double[] step() {
            tick++;
            double r = radius();
            angle += speed / r;
            return new double[] {cx + Math.cos(angle) * r, cz + Math.sin(angle) * r};
        }
    }
}
