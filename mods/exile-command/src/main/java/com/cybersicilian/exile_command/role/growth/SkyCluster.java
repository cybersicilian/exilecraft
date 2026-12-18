package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.SplittableRandom;

/**
 * A sky settlement as a cluster of isles (#3589, docs/sky-cities.md § The isles; Ian, 2026-12-18: "structures on
 * multiple islands joined by sky bridges", then "more structure diversity and topology diversity"). The town is
 * planned on level ground as any town is. Then its buildings are shared out over isles (one each, or two or three
 * neighbours on one), garden isles with no building are added, and the isles are set out in one of four
 * {@link Form}s, pushed apart until open sky lies between them, joined by hung, winding {@link SkyBridge}s into a
 * graph, and set at unlike heights, none further apart than its bridge can climb ({@link #STEP} at most). One garden
 * isle is the town's roost ({@link Plan#roost}). The built isle furthest from the hall keeps the dock, facing out.
 * A town that would reach past {@link #SPREAD} from its hall is set out as a ring instead.
 * Pure: generation, its test and the preview read the same plan.
 */
public final class SkyCluster {
    /** Open sky kept between two isles' reaches at least, and how much more a pair may get. */
    static final int GAP = 9, GAP_MORE = 13;
    /** How far under and over the hall's isle a cluster's isles may stand, the most a bridge climbs, a stair's top. */
    static final int DROP = 9, LIFT = 12, STEP = 6, STAIR_TOP = 33;
    /** The shallowest an isle hangs. */
    static final int LEAST_DEPTH = 5;
    /** The longest side of the ground buildings sharing an isle may cover; the hall's isle may cover more. */
    static final int SHARE = 30, SHARE_HALL = 44;
    /** How far from the hall a cluster may reach. */
    public static final int SPREAD = 220;
    /** How far an isle's rim keeps from where a wild island may start: a wild island's reach and a gap. */
    public static final int WILD = 44;
    static final int ROUNDS = 160;

    /** The most a bridge bows to one side and winds, and the span it takes to bow or wind one block. */
    static final int BOW = 8, WIND = 4;
    static final double BOW_SPAN = 4, WIND_SPAN = 8;
    /** The most bridges an isle takes in the web; the hall's takes two more. */
    static final int WEB = 4;
    /** How far a town plan's isle may be shifted before the isles are pushed apart. */
    static final int JITTER = 10;

    /**
     * How a settlement's isles are set out. In every form the bridges make a graph (Ian, 2026-12-18: "islands should
     * not necessarily connect circularly, but in a graph"): the form's own chain where it has one, then the shortest
     * clear bridges that make one town of it, then enough more between isles that hang close to make a web of it.
     */
    public enum Form {
        /** Where the town plan put them, shifted and pushed apart. */
        CLUSTER,
        /** Scattered round the hall's isle in two uneven shells. (The name is from when they stood in a ring.) */
        RING,
        /** Two arms from the hall's isle, curling opposite ways: one bridge after another, rising and falling. */
        SPINE,
        /** A spiral from the hall's isle, each isle higher than the last. */
        STAIR;

        static Form of(long seed, int isles) {
            return isles < 4 ? CLUSTER : values()[Math.floorMod(mix(seed, 11, 13), values().length)];
        }
    }

    /** Where a building went: its isle, and how far it moved from where the town plan put it. */
    public record Part(int isle, int dx, int dy, int dz) {
    }

    /**
     * The cluster: its form, its isles (the hall's first, the garden isles from {@code built} on), a part per
     * building in the order given, the bridges, which isle keeps the dock on which side, and the side each isle's
     * landing ledge runs out on (-1 for none; {@link SkyWorks}), and the lie of each isle's top ({@link SkyRelief}).
     */
    public record Plan(Form form, List<SkyIsle> isles, int built, List<Part> parts, List<SkyBridge> bridges, int dock, int side,
                       List<Integer> ledges, List<SkyRelief> reliefs) {
        /** The roost isle: the one garden isle kept for the flyers' roost; -1 in a town with no garden isle. */
        public int roost() {
            return built < isles.size() ? built : -1;
        }

        /** This plan with every isle's top shaped by a land model (Wayworks'); itself when there is none. */
        public Plan shaped(java.util.function.IntBinaryOperator land) {
            if (land == null) return this;
            List<SkyRelief> on = new ArrayList<>();
            for (int i = 0; i < isles.size(); i++) on.add(reliefs.get(i).on(land, isles.get(i)));
            return new Plan(form, isles, built, parts, bridges, dock, side, ledges, List.copyOf(on));
        }

        /** The same cluster {@code by} blocks higher: planned at one level, then set at the one the ground allows. */
        public Plan raised(int by) {
            if (by == 0) return this;
            List<SkyIsle> up = new ArrayList<>();
            for (SkyIsle i : isles) up.add(new SkyIsle(i.cx(), i.cz(), i.a(), i.b(), i.floor() + by, i.depth(), i.seed()));
            List<SkyBridge> over = new ArrayList<>();
            for (SkyBridge b : bridges) over.add(new SkyBridge(b.x0(), b.y0() + by, b.z0(), b.x1(), b.y1() + by, b.z1(), b.bow(), b.wind(), b.sag()));
            return new Plan(form, List.copyOf(up), built, parts, List.copyOf(over), dock, side, ledges, reliefs);
        }

        /** Whether this isle is a garden isle: no building. The first is the {@link #roost}; the rest are left wild. */
        public boolean garden(int isle) {
            return isle >= built;
        }

        /** How far from the hall isle's middle the furthest isle's ground reaches. */
        public int reach() {
            SkyIsle hall = isles.get(0);
            double far = 0;
            for (SkyIsle i : isles) {
                far = Math.max(far, Math.hypot(i.cx() - hall.cx(), i.cz() - hall.cz()) + Math.max(i.reachX(), i.reachZ()));
            }
            return (int) Math.ceil(far);
        }

        /** Whether every isle's rim is {@code keep} blocks or more from each of {@code points} ({x, z} each). */
        public boolean clearOf(List<int[]> points, int keep) {
            for (SkyIsle i : isles) {
                int reach = Math.max(i.reachX(), i.reachZ()) + keep;
                for (int[] p : points) {
                    if (Math.hypot(p[0] - i.cx(), p[1] - i.cz()) < reach) return false;
                }
            }
            return true;
        }
    }

    private SkyCluster() {
    }

    /** {@link #plan(List, int, int, int, int, long, int, Form)} in the form the seed draws. */
    public static Plan plan(List<int[]> rects, int margin, int hall, int depth, int floor, long seed, int gardens) {
        return plan(rects, margin, hall, depth, floor, seed, gardens, null);
    }

    /**
     * The cluster for these footprints ({minX, minZ, maxX, maxZ} each, the hall's first), with one roost isle and up
     * to {@code gardens} wild garden isles more (none of either when {@code gardens} is 0). Every isle keeps {@code margin} round its buildings; the hall's reaches at least
     * {@code hall} each way, room for the town to grow; none hangs deeper than {@code depth}. {@code floor} is the
     * hall isle's first open block. {@code form} null draws it from the seed.
     */
    public static Plan plan(List<int[]> rects, int margin, int hall, int depth, int floor, long seed, int gardens, Form form) {
        SplittableRandom rng = new SplittableRandom(seed ^ 0x5C1F5L);
        // 1. Share the buildings out over isles: neighbours may share one.
        int[] isleOf = new int[rects.size()];
        List<int[]> boxes = new ArrayList<>();
        share(rects, isleOf, boxes, rng);
        int built = boxes.size();
        int wild = gardens == 0 ? 0 : 1 + rng.nextInt(gardens + 1);   // the roost isle, then none to all of the wild ones
        for (int g = 0; g < wild; g++) {   // a garden isle starts under the hall and is pushed out along its own heading
            int s = g == 0 ? SkyWorks.ROOST + 3 + rng.nextInt(3) : 5 + rng.nextInt(7);
            int[] h = rects.get(0);
            int mx = (h[0] + h[2]) / 2, mz = (h[1] + h[3]) / 2;
            boxes.add(new int[] {mx - s, mz - s, mx + s, mz + s});
        }
        int n = boxes.size();
        double[] cx = new double[n], cz = new double[n], reach = new double[n], heading = new double[n];
        int[] a = new int[n], b = new int[n];
        for (int i = 0; i < n; i++) {
            int[] r = boxes.get(i);
            cx[i] = (r[0] + r[2]) / 2;
            cz[i] = (r[1] + r[3]) / 2;
            int least = i == 0 ? hall : 0;
            a[i] = Math.max(least, (int) Math.ceil((r[2] - r[0] + 1) / 2.0 * Math.sqrt(2)) + margin);
            b[i] = Math.max(least, (int) Math.ceil((r[3] - r[1] + 1) / 2.0 * Math.sqrt(2)) + margin);
            reach[i] = Math.max(a[i], b[i]) * (1 + SkyIsle.CAPES);
            heading[i] = i >= built || Math.hypot(cx[i] - cx[0], cz[i] - cz[0]) < 1 ? rng.nextDouble() * 2 * Math.PI
                    : Math.atan2(cz[i] - cz[0], cx[i] - cx[0]);
        }
        if (form == null) form = Form.of(seed, n);
        if (n < 4) form = Form.CLUSTER;
        // 2. Set them out. The others go round the hall's isle in the order of their headings from it.
        List<Integer> order = new ArrayList<>();
        for (int i = 1; i < n; i++) order.add(i);
        order.sort(Comparator.comparingDouble(i -> heading[i]));
        double[] px = cx.clone(), pz = cz.clone();
        int[] dy = new int[n];
        List<int[]> wanted = new ArrayList<>();
        double start = rng.nextDouble() * 2 * Math.PI;
        switch (form) {
            case RING -> {
                // Two uneven shells round the hall's isle: as many as fit near it, the rest further out.
                double widest = 0, mean = 0;
                for (int i : order) {
                    widest = Math.max(widest, reach[i]);
                    mean += reach[i] / order.size();
                }
                double near = reach[0] + mean + GAP + 4, far = near + mean + widest + GAP + 6;
                int fit = Math.max(3, (int) (2 * Math.PI * near / (2 * mean + GAP + GAP_MORE)));
                List<Integer> inner = new ArrayList<>(), outer = new ArrayList<>();
                for (int i : order) (rng.nextInt(order.size()) < fit && inner.size() < fit ? inner : outer).add(i);
                for (List<Integer> shell : List.of(inner, outer)) {
                    double radius = shell == inner ? near : far, turn = start + (shell == inner ? 0 : rng.nextDouble() * Math.PI);
                    for (int k = 0; k < shell.size(); k++) {
                        int i = shell.get(k);
                        double angle = turn + (k + 0.7 * (rng.nextDouble() - 0.5)) * 2 * Math.PI / shell.size();
                        double out = radius * (0.85 + 0.3 * rng.nextDouble());
                        px[i] = cx[0] + Math.cos(angle) * out;
                        pz[i] = cz[0] + Math.sin(angle) * out;
                    }
                }
            }
            case SPINE -> {
                double phase = rng.nextDouble() * 2 * Math.PI;
                int half = (order.size() + 1) / 2 + (order.size() > 4 ? rng.nextInt(3) - 1 : 0);   // arms of unlike length
                for (int arm = 0; arm < 2; arm++) {
                    double at = start + arm * Math.PI, x = cx[0], z = cz[0];
                    int from = 0;
                    List<Integer> run = arm == 0 ? order.subList(0, half) : order.subList(half, order.size());
                    for (int k = 0; k < run.size(); k++) {
                        int i = run.get(k);
                        double far = reach[from] + reach[i] + GAP + 3 + rng.nextInt(GAP_MORE);
                        x += Math.cos(at) * far;
                        z += Math.sin(at) * far;
                        px[i] = x;
                        pz[i] = z;
                        int steps = (arm == 0 ? 1 : -1) * (k + 1);
                        dy[i] = (int) Math.round(STEP * (Math.sin(0.9 * steps + phase) - Math.sin(phase)));
                        wanted.add(new int[] {from, i});
                        from = i;
                        at += Math.toRadians(15 + rng.nextInt(50)) * (rng.nextInt(4) == 0 ? -1 : 1);
                    }
                }
            }
            case STAIR -> {
                double at = start, turn = Math.toRadians(72), x = cx[0], z = cz[0];
                double rise = Math.min(STEP - 1, STAIR_TOP / (double) order.size());
                int from = 0;
                for (int k = 0; k < order.size(); k++) {
                    int i = order.get(k);
                    double far = reach[from] + reach[i] + GAP + 3 + rng.nextInt(GAP_MORE);
                    x += Math.cos(at) * far;
                    z += Math.sin(at) * far;
                    px[i] = x;
                    pz[i] = z;
                    dy[i] = (int) Math.round((k + 1) * rise);
                    wanted.add(new int[] {from, i});
                    from = i;
                    at += turn * (0.7 + 0.6 * rng.nextDouble());
                    turn *= 0.82;
                }
            }
            default -> {
                for (int i = 1; i < n; i++) {   // off the town plan's grid
                    px[i] += rng.nextInt(2 * JITTER + 1) - JITTER;
                    pz[i] += rng.nextInt(2 * JITTER + 1) - JITTER;
                }
            }
        }
        spread(px, pz, reach, heading, seed);
        // 3. Bridges: the form's own where the way is clear, then the shortest that make one town of it, then a few more.
        SkyIsle[] isles = new SkyIsle[n];
        int[] mx = new int[n], mz = new int[n];
        for (int i = 0; i < n; i++) {
            int[] r = boxes.get(i);
            mx[i] = (int) Math.round(px[i] - cx[i]);
            mz[i] = (int) Math.round(pz[i] - cz[i]);
            double deep = Math.min(a[i], b[i]) * (0.35 + 0.55 * rng.nextDouble());
            isles[i] = SkyIsle.fit(r[0] + mx[i], r[1] + mz[i], r[2] + mx[i], r[3] + mz[i], margin, i == 0 ? hall : 0, floor,
                    (int) Math.max(LEAST_DEPTH, Math.min(depth, deep)), seed + i * 0x9E3779B97F4A7C15L);
        }
        Net net = new Net(isles, seed);
        for (int[] w : wanted) net.hang(w[0], w[1]);
        List<int[]> pairs = new ArrayList<>();
        for (int i = 0; i < n; i++) for (int j = i + 1; j < n; j++) pairs.add(new int[] {i, j});
        pairs.sort(Comparator.comparingDouble(p -> Math.hypot(px[p[1]] - px[p[0]], pz[p[1]] - pz[p[0]]) - reach[p[0]] - reach[p[1]]));
        for (int[] p : pairs) {   // a clear way first
            if (net.find(p[0]) != net.find(p[1])) net.hang(p[0], p[1]);
        }
        for (int[] p : pairs) {   // any way sooner than an isle left alone
            if (net.find(p[0]) != net.find(p[1])) net.join(p[0], p[1], SkyBridge.between(isles[p[0]], isles[p[1]]));
        }
        // A web (Ian, 2026-12-18: "like a web - some of them can be connected to more than one island"): half as many
        // again to as many again, between isles that hang close, no isle with more than WEB bridges but the hall's.
        int more = n < 4 ? rng.nextInt(2) : (n + 1) / 2 + rng.nextInt(n / 2 + 1);
        for (int[] p : pairs) {
            double gap = Math.hypot(px[p[1]] - px[p[0]], pz[p[1]] - pz[p[0]]) - reach[p[0]] - reach[p[1]];
            if (more == 0 || gap > GAP + GAP_MORE + 14) break;
            if (net.degree(p[0]) >= (p[0] == 0 ? WEB + 2 : WEB) || net.degree(p[1]) >= WEB) continue;
            // not between two turns of a stair, or two reaches of a spine, that stand far apart in height
            if (!net.linked(p[0], p[1]) && Math.abs(dy[p[1]] - dy[p[0]]) <= STEP && rng.nextInt(5) < 4 && net.hang(p[0], p[1])) more--;
        }
        List<int[]> links = net.links;
        if (form == Form.CLUSTER || form == Form.RING) climb(links, dy, n, rng);
        if (built < n) dy[built] = LIFT;   // the roost isle stands as high as its bridges let it
        int[] caps = new int[links.size()];
        for (int k = 0; k < caps.length; k++) {   // no bridge so steep that its deck cannot be walked
            caps[k] = (int) Math.max(1, Math.min(STEP, Math.floor(SkyBridge.STEEP * 0.8 * net.spans.get(k).span())));
        }
        settle(links, caps, dy, form == Form.STAIR ? STAIR_TOP : LIFT);
        // 4. The isles at their heights, the parts, the bridges and the dock.
        List<SkyIsle> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            SkyIsle s = isles[i];
            out.add(new SkyIsle(s.cx(), s.cz(), s.a(), s.b(), floor + dy[i], s.depth(), s.seed()));
        }
        List<Part> parts = new ArrayList<>();
        for (int r = 0; r < rects.size(); r++) parts.add(new Part(isleOf[r], mx[isleOf[r]], dy[isleOf[r]], mz[isleOf[r]]));
        List<SkyBridge> bridges = new ArrayList<>();
        for (int[] l : links) bridges.add(SkyBridge.between(out.get(l[0]), out.get(l[1]), l[2], l[3]));
        int dock = 0;
        double far = -1;
        for (int i = 0; i < built; i++) {
            double d = Math.hypot(px[i] - px[0], pz[i] - pz[0]) + reach[i];
            if (d > far) {
                far = d;
                dock = i;
            }
        }
        // The dock faces out from the hall: 0 south (+z), 1 west (-x), 2 north (-z), 3 east (+x), as Direction's 2D values.
        double ox = px[dock] - px[0], oz = pz[dock] - pz[0];
        int side = dock == 0 ? (int) (seed >>> 32 & 3) : Math.abs(ox) > Math.abs(oz) ? (ox > 0 ? 3 : 1) : (oz > 0 ? 0 : 2);
        // A landing ledge on each built isle but the dock's, on the side furthest from its bridges, where the sky is open.
        List<Integer> ledges = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int best = -1;
            double open = Math.toRadians(50);
            for (int s = 0; i < built && i != dock && s < 4; s++) {
                double at = Math.atan2(SkyWorks.STEPS[s][1], SkyWorks.STEPS[s][0]), least = Math.PI;
                for (int[] l : links) {
                    int j = l[0] == i ? l[1] : l[1] == i ? l[0] : -1;
                    if (j < 0) continue;
                    double off = Math.abs(Math.atan2(pz[j] - pz[i], px[j] - px[i]) - at);
                    least = Math.min(least, Math.min(off, 2 * Math.PI - off));
                }
                int[] end = SkyWorks.ledgeEnd(out.get(i), s);
                boolean clear = true;
                for (int j = 0; j < n && clear; j++) {
                    SkyIsle o = out.get(j);
                    if (j != i && Math.hypot(end[0] - o.cx(), end[1] - o.cz()) < Math.max(o.reachX(), o.reachZ()) + 4) clear = false;
                }
                if (clear && least > open) {
                    open = least;
                    best = s;
                }
            }
            ledges.add(best);
        }
        // The lie of each top: level under its buildings and where a bridge, the dock, a ledge or a spire meets it.
        List<SkyRelief> reliefs = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            List<Integer> flats = new ArrayList<>(), spots = new ArrayList<>();
            for (int r = 0; r < rects.size(); r++) {
                if (isleOf[r] != i) continue;
                int[] f = rects.get(r);
                flats.addAll(List.of(f[0] + mx[i], f[1] + mz[i], f[2] + mx[i], f[3] + mz[i]));
            }
            for (int k = 0; k < links.size(); k++) {
                SkyBridge bridge = bridges.get(k);
                if (links.get(k)[0] == i) spots.addAll(List.of(bridge.x0(), bridge.z0()));
                if (links.get(k)[1] == i) spots.addAll(List.of(bridge.x1(), bridge.z1()));
            }
            SkyIsle isle = out.get(i);
            int edge = i == dock ? side : ledges.get(i);
            if (edge >= 0) {
                int rim = isle.rim(SkyWorks.STEPS[edge][0], SkyWorks.STEPS[edge][1]) - 2;
                spots.addAll(List.of(isle.cx() + SkyWorks.STEPS[edge][0] * rim, isle.cz() + SkyWorks.STEPS[edge][1] * rim));
            }
            if (i == built) {   // the roost's masts stand on level ground
                for (int[] m : SkyWorks.masts(isle)) spots.addAll(List.of(m[0], m[1]));
            }
            // The hall's isle is the growing room: low knolls and no hollow. A garden isle is the wildest.
            int amp = i == 0 ? 4 : i >= built ? 6 + rng.nextInt(5) : 3 + rng.nextInt(4);
            reliefs.add(new SkyRelief(flats.stream().mapToInt(Integer::intValue).toArray(), spots.stream().mapToInt(Integer::intValue).toArray(),
                    amp, i == 0 ? 0 : 2, i != 0 && rng.nextInt(3) == 0, isle.seed()));
        }
        Plan plan = new Plan(form, List.copyOf(out), built, List.copyOf(parts), List.copyOf(bridges), dock, side, List.copyOf(ledges),
                List.copyOf(reliefs));
        // A town too long for its piece of sky is drawn in as a ring, the closest form.
        return plan.reach() > SPREAD && form != Form.RING ? plan(rects, margin, hall, depth, floor, seed, gardens, Form.RING) : plan;
    }

    /**
     * Shares the buildings out: each takes an isle, and may take one or two of its nearest neighbours onto it while
     * the ground they cover together stays under {@link #SHARE} a side. How readily is the town's own (none, some, many).
     */
    private static void share(List<int[]> rects, int[] isleOf, List<int[]> boxes, SplittableRandom rng) {
        double readily = new double[] {0, 0.35, 0.65}[rng.nextInt(3)];
        boolean[] taken = new boolean[rects.size()];
        for (int i = 0; i < rects.size(); i++) {
            if (taken[i]) continue;
            taken[i] = true;
            int[] box = rects.get(i).clone();
            isleOf[i] = boxes.size();
            int most = i == 0 ? SHARE_HALL : SHARE;
            for (int more = 0; more < 2 && rng.nextDouble() < readily; more++) {
                int best = -1;
                double near = Double.MAX_VALUE;
                for (int j = 1; j < rects.size(); j++) {
                    if (taken[j]) continue;
                    int[] r = rects.get(j);
                    int w = Math.max(box[2], r[2]) - Math.min(box[0], r[0]) + 1, d = Math.max(box[3], r[3]) - Math.min(box[1], r[1]) + 1;
                    double far = Math.hypot((r[0] + r[2] - box[0] - box[2]) / 2.0, (r[1] + r[3] - box[1] - box[3]) / 2.0);
                    if (w <= most && d <= most && far < near) {
                        near = far;
                        best = j;
                    }
                }
                if (best < 0) break;
                int[] r = rects.get(best);
                box = new int[] {Math.min(box[0], r[0]), Math.min(box[1], r[1]), Math.max(box[2], r[2]), Math.max(box[3], r[3])};
                taken[best] = true;
                isleOf[best] = boxes.size();
            }
            boxes.add(box);
        }
    }

    /** Pushes the isles apart until each pair has its gap; the hall's isle (the first) stays where it is. */
    private static void spread(double[] px, double[] pz, double[] reach, double[] heading, long seed) {
        int n = px.length;
        for (int round = 0; round < ROUNDS; round++) {
            boolean moved = false;
            for (int i = 0; i < n; i++) {
                for (int j = i + 1; j < n; j++) {
                    double dx = px[j] - px[i], dz = pz[j] - pz[i], d = Math.hypot(dx, dz);
                    double need = reach[i] + reach[j] + GAP + Math.floorMod(mix(seed, i, j), GAP_MORE);
                    if (d >= need) continue;
                    if (d < 0.01) {   // one on the other: apart along the later one's heading
                        dx = Math.cos(heading[j]);
                        dz = Math.sin(heading[j]);
                        d = 1;
                    }
                    double push = need - d, share = i == 0 ? 1 : 0.5;
                    px[j] += dx / d * push * share;
                    pz[j] += dz / d * push * share;
                    if (i != 0) {
                        px[i] -= dx / d * push * 0.5;
                        pz[i] -= dz / d * push * 0.5;
                    }
                    moved = true;
                }
            }
            if (!moved) break;
        }
    }

    /** The bridges as they are hung: which isles each joins and how it winds, and every column it covers. */
    private static final class Net {
        final SkyIsle[] isles;
        final long seed;
        /** {i, j, bow, wind} each. */
        final List<int[]> links = new ArrayList<>();
        final List<SkyBridge> spans = new ArrayList<>();
        final List<java.util.Set<Long>> covers = new ArrayList<>();
        final int[] group;

        Net(SkyIsle[] isles, long seed) {
            this.isles = isles;
            this.seed = seed;
            group = new int[isles.length];
            for (int i = 0; i < group.length; i++) group[i] = i;
        }

        /** Hangs a bridge from isle {@code i} to {@code j} if a way is clear: winding as the seed has it, else straight. */
        boolean hang(int i, int j) {
            if (i == j || linked(i, j)) return false;
            SkyBridge taut = SkyBridge.between(isles[i], isles[j]);
            double span = taut.span();
            int h = mix(seed, 31 + Math.min(i, j), 57 + Math.max(i, j));
            int bow = (int) Math.round(Math.min(BOW, span / BOW_SPAN) * (0.4 + 0.6 * (h & 0xFF) / 255.0)) * ((h >> 8 & 1) == 0 ? 1 : -1);
            int wind = (int) Math.round(Math.min(WIND, span / WIND_SPAN) * (0.3 + 0.7 * (h >> 9 & 0xFF) / 255.0)) * ((h >> 17 & 1) == 0 ? 1 : -1);
            for (SkyBridge b : bow == 0 && wind == 0 ? List.of(taut) : List.of(taut.hung(bow, wind), taut)) {
                if (clear(b, i, j)) {
                    join(i, j, b);
                    return true;
                }
            }
            return false;
        }

        /** Whether this bridge would pass over no third isle and touch no bridge but those at its own two isles. */
        boolean clear(SkyBridge b, int i, int j) {
            java.util.Set<Long> cover = b.cells().keySet();
            for (int k = 0; k < isles.length; k++) {
                if (k == i || k == j) continue;
                SkyIsle o = isles[k];
                int near = Math.max(o.reachX(), o.reachZ()) + 3;
                for (long key : cover) {
                    int x = SkyBridge.x(key), z = SkyBridge.z(key);
                    if (Math.abs(x - o.cx()) > near || Math.abs(z - o.cz()) > near) continue;
                    if (o.on(x, z) || o.on(x + 2, z) || o.on(x - 2, z) || o.on(x, z + 2) || o.on(x, z - 2)) return false;
                }
            }
            for (int k = 0; k < links.size(); k++) {
                int[] l = links.get(k);
                if (l[0] == i || l[0] == j || l[1] == i || l[1] == j) continue;
                for (long key : covers.get(k)) if (cover.contains(key)) return false;
            }
            return true;
        }

        void join(int i, int j, SkyBridge b) {
            links.add(new int[] {i, j, b.bow(), b.wind()});
            spans.add(b);
            covers.add(new java.util.HashSet<>(b.cells().keySet()));
            group[find(i)] = find(j);
        }

        int degree(int i) {
            int d = 0;
            for (int[] l : links) if (l[0] == i || l[1] == i) d++;
            return d;
        }

        boolean linked(int i, int j) {
            for (int[] l : links) if (l[0] == i && l[1] == j || l[0] == j && l[1] == i) return true;
            return false;
        }

        int find(int i) {
            while (group[i] != i) i = group[i] = group[group[i]];
            return i;
        }
    }

    /** A cluster's heights: each isle a little higher or lower than the one it was reached from, out from the hall's. */
    private static void climb(List<int[]> links, int[] dy, int n, SplittableRandom rng) {
        boolean[] seen = new boolean[n];
        List<Integer> queue = new ArrayList<>(List.of(0));
        seen[0] = true;
        for (int q = 0; q < queue.size(); q++) {
            int i = queue.get(q);
            for (int[] l : links) {
                int j = l[0] == i ? l[1] : l[1] == i ? l[0] : -1;
                if (j < 0 || seen[j]) continue;
                seen[j] = true;
                dy[j] = dy[i] + rng.nextInt(2 * STEP + 1) - STEP;
                queue.add(j);
            }
        }
    }

    /** Brings the heights within bounds and every bridge's climb within its cap; the hall's isle stays at 0. */
    private static void settle(List<int[]> links, int[] caps, int[] dy, int top) {
        dy[0] = 0;
        for (int i = 1; i < dy.length; i++) dy[i] = Math.max(-DROP, Math.min(top, dy[i]));
        for (int round = 0; round < 200; round++) {
            boolean moved = false;
            for (int k = 0; k < links.size(); k++) {
                int[] l = links.get(k);
                int d = dy[l[1]] - dy[l[0]];
                if (Math.abs(d) <= caps[k]) continue;
                int over = Math.abs(d) - caps[k], s = Integer.signum(d);
                if (l[1] != 0) dy[l[1]] -= s * (l[0] == 0 ? over : (over + 1) / 2);
                if (l[0] != 0) dy[l[0]] += s * (l[1] == 0 ? over : over / 2);
                moved = true;
            }
            if (!moved) break;
        }
    }

    private static int mix(long seed, int i, int j) {
        long h = seed ^ i * 0x9E3779B97F4A7C15L ^ j * 0xC2B2AE3D27D4EB4FL;
        h = (h ^ h >>> 31) * 0xBF58476D1CE4E5B9L;
        return (int) (h >>> 33);
    }
}
