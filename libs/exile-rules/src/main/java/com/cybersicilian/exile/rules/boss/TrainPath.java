package com.cybersicilian.exile.rules.boss;

/**
 * The Hundredcar's path buffer (#3078; {@code docs/bosses/30-hundredcar.md} § The path buffer): the head steers and
 * every car only follows. The buffer keeps where the head has been, resampled every {@link #STEP} blocks of travel, so
 * car <i>n</i> sits {@link #SPACING} × <i>n</i> blocks of arc behind the head, facing along the path, and a coupling's
 * bend is the angle between its two cars' facings. The bend wave travels down the train with no physics, and a train
 * of any length costs one lookup a car.
 *
 * <p>Car 0 is the head. Coupling <i>c</i> joins car <i>c</i> to car <i>c</i> + 1, so a train of <i>n</i> cars has
 * <i>n</i> − 1 couplings. A cut ({@link #splitAfter}) hands the rear cars their own buffer, laid along the path they
 * already lie on, with the car behind the cut as its head.
 *
 * <p>Pure: no game types. Positions are blocks, as the game's.
 */
public final class TrainPath {
    /** Blocks of arc between one car and the next. */
    public static final double SPACING = 1.5;
    /** Blocks of head travel between two kept samples. */
    public static final double STEP = 0.25;

    /** A place on the path. */
    public record Point(double x, double y, double z) {
        public double distance(Point o) {
            double dx = o.x - x, dy = o.y - y, dz = o.z - z;
            return Math.sqrt(dx * dx + dy * dy + dz * dz);
        }

        Point toward(Point o, double blocks) {
            double d = distance(o);
            if (d < 1.0E-9) return this;
            double f = blocks / d;
            return new Point(x + (o.x - x) * f, y + (o.y - y) * f, z + (o.z - z) * f);
        }
    }

    private int cars;
    private Point[] ring;
    /** Index of the newest sample, and how many are kept. */
    private int newest = -1, kept;
    /** Where the head is now: at most {@link #STEP} past the newest sample. */
    private Point head;

    /** An empty buffer for a train of {@code cars}, the head among them. Seed it with {@link #lay} or {@link #advance}. */
    public TrainPath(int cars) {
        if (cars < 1) throw new IllegalArgumentException("a train has a head at least: " + cars);
        this.cars = cars;
        this.ring = new Point[(int) Math.ceil(cars * SPACING / STEP) + 8];
    }

    /** Cars in this train, the head among them. */
    public int cars() {
        return cars;
    }

    /** Couplings in this train: one between each two cars. */
    public int couplings() {
        return cars - 1;
    }

    /** Blocks from the head to the last car. */
    public double length() {
        return (cars - 1) * SPACING;
    }

    /** Where the head is now, or null before the first {@link #advance}. */
    public Point head() {
        return head;
    }

    /**
     * Lays the whole train out straight: the head at {@code at}, every car behind it along {@code -(dx, dy, dz)}. For a
     * train that has no history yet (the summon, a test), so every car has a place from the first tick.
     */
    public void lay(Point at, double dx, double dy, double dz) {
        double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (len < 1.0E-9) {
            dx = 0.0;
            dy = 0.0;
            dz = 1.0;
            len = 1.0;
        }
        double ux = dx / len, uy = dy / len, uz = dz / len;
        newest = -1;
        kept = 0;
        head = null;
        double back = length() + SPACING;
        advance(new Point(at.x - ux * back, at.y - uy * back, at.z - uz * back));
        advance(at);
    }

    /** The head has moved to {@code to}: a sample is kept for every {@link #STEP} blocks it has gone. */
    public void advance(Point to) {
        if (head == null) {
            push(to);
            head = to;
            return;
        }
        Point last = ring[newest];
        double gap = last.distance(to);
        while (gap >= STEP) {
            last = last.toward(to, STEP);
            push(last);
            gap -= STEP;
        }
        head = to;
    }

    private void push(Point p) {
        newest = (newest + 1) % ring.length;
        ring[newest] = p;
        if (kept < ring.length) kept++;
    }

    /** The {@code back}th sample behind the newest (0 is the newest), held at the oldest kept. */
    private Point sample(int back) {
        int i = Math.min(back, kept - 1);
        return ring[Math.floorMod(newest - i, ring.length)];
    }

    /**
     * Where the path is {@code arc} blocks behind the head. Past the oldest sample kept, the path's last stretch is
     * carried on straight, so a train longer than its history still has a place for every car.
     */
    public Point at(double arc) {
        if (head == null) throw new IllegalStateException("the path has no head yet");
        if (arc <= 0.0) return head;
        Point last = ring[newest];
        double lead = head.distance(last);
        if (arc <= lead) return head.toward(last, arc);
        double rest = arc - lead;
        int whole = (int) Math.floor(rest / STEP);
        double part = rest - whole * STEP;
        if (whole + 1 < kept) return sample(whole).toward(sample(whole + 1), part);
        // Off the end of what is kept: carry the last stretch on.
        Point end = sample(kept - 1);
        Point before = kept > 1 ? sample(kept - 2) : head;
        double over = rest - (kept - 1) * STEP;
        double d = before.distance(end);
        if (d < 1.0E-9) return end;
        double f = over / d;
        return new Point(end.x + (end.x - before.x) * f, end.y + (end.y - before.y) * f, end.z + (end.z - before.z) * f);
    }

    /** Where car {@code n} is (0 is the head). */
    public Point car(int n) {
        return at(n * SPACING);
    }

    /** Where coupling {@code c} is: midway along the path between car {@code c} and car {@code c + 1}. */
    public Point coupling(int c) {
        return at((c + 0.5) * SPACING);
    }

    /** The way car {@code n} faces, a unit vector along the path toward the head (null for a car that has not moved). */
    public Point facing(int n) {
        double mid = n * SPACING, half = SPACING / 2.0;
        Point fore = at(Math.max(0.0, mid - half)), aft = at(mid + half);
        double d = aft.distance(fore);
        if (d < 1.0E-9) return null;
        return new Point((fore.x - aft.x) / d, (fore.y - aft.y) / d, (fore.z - aft.z) / d);
    }

    /** Degrees coupling {@code c} is bent through: the angle between the facings of the two cars it joins. */
    public double bend(int c) {
        if (c < 0 || c >= couplings()) throw new IndexOutOfBoundsException("no coupling " + c + " in a train of " + cars);
        Point a = facing(c), b = facing(c + 1);
        if (a == null || b == null) return 0.0;
        double dot = Math.max(-1.0, Math.min(1.0, a.x * b.x + a.y * b.y + a.z * b.z));
        return Math.toDegrees(Math.acos(dot));
    }

    /**
     * Couples {@code more} cars onto the tail (Dissonant's re-coupling, #3078). The history kept is carried over, and
     * the new cars lie along the path's last stretch carried on straight until the train has run their length.
     */
    public void join(int more) {
        if (more < 1) return;
        // A split retains the original front buffer. Rejoining a shorter tail may need no growth.
        int needed = (int) Math.ceil((cars + more) * SPACING / STEP) + 8;
        if (needed <= ring.length) {
            cars += more;
            return;
        }
        Point[] grown = new Point[needed];
        for (int i = 0; i < kept; i++) grown[i] = sample(kept - 1 - i); // oldest first
        ring = grown;
        newest = kept - 1;
        cars += more;
    }

    /**
     * Cuts the train at coupling {@code c}. This buffer keeps cars 0 to {@code c}; the cars behind are returned as a
     * train of their own, the car just behind the cut its lead, lying where they lay.
     */
    public TrainPath splitAfter(int c) {
        if (c < 0 || c >= couplings()) throw new IndexOutOfBoundsException("no coupling " + c + " in a train of " + cars);
        int front = c + 1;
        TrainPath rear = new TrainPath(cars - front);
        double lead = front * SPACING;
        // Oldest first, so the rear's own samples run from its tail up to its lead car.
        for (double arc = rear.length() + SPACING; arc > 0.0; arc -= STEP) rear.advance(at(lead + arc));
        rear.advance(at(lead));
        cars = front;
        return rear;
    }
}
