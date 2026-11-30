package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.IntFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.state.properties.DripstoneThickness;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Sunken Foundry's labyrinth: an irregular three-dimensional maze under the Keeper's Hall, sealed until
 * the Keeper falls, with the Descent to the Nether at its far end.
 *
 * <p>Rooms sit on a loose 9x9 lattice on up to four layers ten blocks apart, but each is nudged off the grid,
 * sized at random, and about a fifth of the lattice is left as solid rock, so no two corridors line up. The
 * rooms are joined by a random spanning tree plus some loops, using three kinds of link:
 * <ul>
 *   <li>level corridors between neighbours on one layer, bending once;</li>
 *   <li>ladder shafts straight down to the room below;</li>
 *   <li>long stair galleries that climb a whole layer on the diagonal, often bridging through the rooms
 *       they pass over or under, so the layers overlap and cross.</li>
 * </ul>
 * The whole block is cast in Foundry stone (see {@link FoundryStone}), so the only way through is the maze.
 * Dead ends hold loot or Cast Lock vaults; the Descent chamber is the room farthest from the way in.
 */
final class FoundryLabyrinth {
    enum Theme { WORKS, FORGE, DEEP }

    enum Kind { PLAIN, LOOT, LAVA, WEBS, COLLAPSE, THEMED, VAULT, ENTRY, DESCENT }

    static final int N = 4;           // lattice cells run -N..N on x and z
    static final int PITCH = 12;      // blocks between lattice points
    static final int JITTER = 3;      // how far a room can sit off its lattice point
    static final int LAYER = 10;      // blocks between layer floors
    static final int SPAN = N * PITCH + JITTER + 7 + 3; // half-width of the stone block, past the widest room
    static final ResourceKey<LootTable> VAULT_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("chests/foundry_vault"));

    record Node(int i, int j, int k) {
    }

    /** A carved room: interior from (cx-hx, f+1, cz-hz) to (cx+hx, f+h, cz+hz), floor at f. */
    static final class Room {
        final Node node;
        int cx;
        int cz;
        int f;
        int hx;
        int hz;
        int h;
        Kind kind = Kind.PLAIN;
        final Set<Room> links = new HashSet<>();
        final Set<Room> shafts = new HashSet<>(); // the subset of links that are ladder shafts

        Room(Node node) {
            this.node = node;
        }

        boolean inside(int x, int z) {
            return Math.abs(x - cx) <= hx && Math.abs(z - cz) <= hz;
        }
    }

    /** What the labyrinth made, for the builder. */
    record Result(Room entry, BlockPos gate, BlockPos mechanist, int bottom) {
    }

    private final FoundryBuilder b;
    private final ServerLevel level;
    private final long seed;
    private final int top;
    private final int layers;
    private final IntFunction<FoundryBuilder.Style> styleFor;
    private final IntFunction<Theme> themeFor;
    private final ResourceKey<LootTable> loot;
    private final Map<Node, Room> rooms = new LinkedHashMap<>();
    /** Fewer reachable rooms than this and the layout is redone from the next seed. */
    static final int MIN_ROOMS = 24;
    private static final int MAX_LAYOUT_TRIES = 8;

    /**
     * @param top the top of the stone block; the first layer's rooms sit below it
     * @param styleFor the dressing for each layer, 0 at the top
     */
    FoundryLabyrinth(FoundryBuilder builder, ServerLevel level, long seed, int top, int maxLayers,
                     IntFunction<FoundryBuilder.Style> styleFor, IntFunction<Theme> themeFor,
                     ResourceKey<LootTable> loot) {
        this.b = builder;
        this.level = level;
        this.seed = seed;
        this.top = top;
        int l = maxLayers;
        while (l > 2 && floorOf(l - 1) - 4 < level.getMinBuildHeight() + 1) {
            l--;
        }
        this.layers = l;
        this.styleFor = styleFor;
        this.themeFor = themeFor;
        this.loot = loot;
    }

    /** The first (top) layer's floor: the entry room under the main stair. */
    int entryFloor() {
        return floorOf(0);
    }

    private int floorOf(int k) {
        return top - 10 - LAYER * k;
    }

    private int bottom() {
        return floorOf(layers - 1) - 3;
    }

    private int layerOf(int y) {
        return Math.max(0, Math.min(layers - 1, (floorOf(0) + 7 - y) / LAYER));
    }

    /** What {@link #layOut} settled on: the entry, the room the Descent goes in, and the rng the dressing goes on with. */
    record Plan(Room entry, Room descent, Random rng, int rooms) {
    }

    /**
     * Lays the maze out, without touching the world. A seed whose entry is walled in by rock reaches too few rooms
     * (once, only the entry, so it doubled as the Descent and the chamber was never built: world seed 320, #197).
     * Lay it out again from the next seed until the maze has room.
     */
    Plan layOut() {
        Random rng = null;
        Room entry = null;
        for (int attempt = 0; attempt < MAX_LAYOUT_TRIES; attempt++) {
            rooms.clear();
            rng = new Random((seed + attempt * 0x9E37_79B9_7F4A_7C15L) ^ 0x1AB7_217EL);
            placeRooms(rng);
            entry = rooms.get(new Node(0, 0, 0));
            link(rng, entry);
            Set<Room> reached = reachable(entry);
            rooms.values().removeIf(r -> !reached.contains(r));
            if (rooms.size() >= MIN_ROOMS) {
                break;
            }
            ExileFrontier.LOG.warn("Foundry labyrinth: layout {} reached only {} rooms; laying it out again",
                    attempt, rooms.size());
        }
        if (rooms.size() < 2) {
            throw new IllegalStateException("Foundry labyrinth reached no room beyond the entry");
        }
        return new Plan(entry, farthest(entry), rng, rooms.size());
    }

    Result build() {
        Plan plan = layOut();
        Room entry = plan.entry();
        Random rng = plan.rng();
        Room descent = plan.descent();
        descent.kind = Kind.DESCENT;
        descent.hx = 7;
        descent.hz = 7;
        descent.h = 6;
        entry.kind = Kind.ENTRY;

        solid();
        for (Room r : rooms.values()) {
            if (r != entry && r != descent) {
                carveRoom(r);
            }
        }
        Set<List<Room>> done = new HashSet<>();
        for (Room r : rooms.values()) {
            for (Room o : r.links) {
                if (done.add(List.of(r, o)) && done.add(List.of(o, r)) && !r.shafts.contains(o)) {
                    passage(r, o);
                }
            }
        }
        // The two special rooms go in last, so neighbours that overlap them don't leave steps in their floors.
        carveRoom(entry);
        carveRoom(descent);

        for (Room r : rooms.values()) {
            if (r.kind == Kind.PLAIN) {
                r.kind = pickKind(r, rng);
            }
        }
        BlockPos[] descentPoints = null;
        List<Room> order = new ArrayList<>(rooms.values());
        order.remove(descent); // dressed last, so no neighbour's cobweb or barrel lands in the chamber
        order.add(descent);
        for (Room r : order) {
            if (r == descent) {
                clearClutter(r);
            }
            pillars(r);
            switch (r.kind) {
                case PLAIN -> plain(r);
                case LOOT -> loot(r, loot);
                case LAVA -> lava(r);
                case WEBS -> webs(r);
                case COLLAPSE -> collapse(r);
                case THEMED -> themed(r);
                case VAULT -> vault(r);
                case ENTRY -> entryHall(r);
                case DESCENT -> descentPoints = descentChamber(r);
            }
            if (r.kind != Kind.WEBS && r.kind != Kind.COLLAPSE && r.kind != Kind.ENTRY && r.kind != Kind.DESCENT) {
                b.set(r.cx, r.f + r.h, r.cz, FoundryBuilder.hanging(styleFor.apply(r.node.k()).hangingLight()));
            }
        }
        // Shafts last, so no dressing lands in a ladder's way.
        done.clear();
        for (Room r : rooms.values()) {
            for (Room o : r.shafts) {
                if (done.add(List.of(r, o)) && done.add(List.of(o, r))) {
                    shaft(r.node.k() < o.node.k() ? r : o, r.node.k() < o.node.k() ? o : r);
                }
            }
        }
        b.addHall(new FoundryBuilder.Hall(entry.cx - entry.hx, entry.f + 1, entry.cz - entry.hz,
                entry.cx + entry.hx, entry.f + entry.h, entry.cz + entry.hz));
        ExileFrontier.LOG.info("Foundry labyrinth: {} rooms on {} layers, Descent at {} {} {}", rooms.size(), layers,
                descent.cx, descent.f, descent.cz);
        return new Result(entry, descentPoints[0], descentPoints[1], bottom());
    }

    // ---- layout --------------------------------------------------------------------------------------------

    private void placeRooms(Random rng) {
        for (int k = 0; k < layers; k++) {
            for (int i = -N; i <= N; i++) {
                for (int j = -N; j <= N; j++) {
                    Node n = new Node(i, j, k);
                    boolean entry = i == 0 && j == 0 && k == 0;
                    if (!entry && rng.nextInt(100) < 22) {
                        continue; // left as solid rock
                    }
                    Room r = new Room(n);
                    r.f = floorOf(k);
                    if (entry) {
                        r.hx = 6;
                        r.hz = 6;
                        r.h = 7;
                    } else {
                        r.cx = i * PITCH + rng.nextInt(2 * JITTER + 1) - JITTER;
                        r.cz = j * PITCH + rng.nextInt(2 * JITTER + 1) - JITTER;
                        int big = rng.nextInt(10) == 0 ? 2 : 0;
                        r.hx = 2 + rng.nextInt(3) + big;
                        r.hz = 2 + rng.nextInt(3) + big;
                        r.h = 4 + rng.nextInt(3);
                    }
                    rooms.put(n, r);
                }
            }
        }
    }

    /** A random spanning tree from the entry over every kind of link, then extra loops. */
    private void link(Random rng, Room entry) {
        Set<Room> seen = new HashSet<>();
        Deque<Room> stack = new ArrayDeque<>();
        stack.push(entry);
        seen.add(entry);
        while (!stack.isEmpty()) {
            Room cur = stack.peek();
            List<Room[]> next = new ArrayList<>(); // {neighbour, shaft marker or null}
            for (Room[] c : candidates(cur)) {
                if (!seen.contains(c[0])) {
                    next.add(c);
                }
            }
            if (next.isEmpty()) {
                stack.pop();
                continue;
            }
            Room[] pick = next.get(rng.nextInt(next.size()));
            connect(cur, pick[0], pick[1] != null);
            seen.add(pick[0]);
            stack.push(pick[0]);
        }
        for (Room r : rooms.values()) {
            for (Room[] c : candidates(r)) {
                boolean sameLayer = c[0].node.k() == r.node.k();
                if (!r.links.contains(c[0]) && rng.nextInt(100) < (sameLayer ? 11 : 3)) {
                    connect(r, c[0], c[1] != null);
                }
            }
        }
    }

    /** The rooms one link away: level neighbours (weighted up), the room straight below or above, galleries. */
    private List<Room[]> candidates(Room r) {
        List<Room[]> out = new ArrayList<>();
        Node n = r.node;
        boolean special = n.i() == 0 && n.j() == 0 && n.k() == 0;
        for (int[] d : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
            Room o = rooms.get(new Node(n.i() + d[0], n.j() + d[1], n.k()));
            if (o != null) {
                out.add(new Room[]{o, null});
                out.add(new Room[]{o, null});
                out.add(new Room[]{o, null});
            }
        }
        for (int dk : new int[]{-1, 1}) {
            Room o = rooms.get(new Node(n.i(), n.j(), n.k() + dk));
            if (o != null && !special) {
                out.add(new Room[]{o, o});
            }
            for (int[] d : new int[][]{{1, 1}, {1, -1}, {-1, 1}, {-1, -1}}) {
                Room g = rooms.get(new Node(n.i() + d[0], n.j() + d[1], n.k() + dk));
                if (g != null && galleryFits(r, g)) {
                    out.add(new Room[]{g, null});
                }
            }
        }
        return out;
    }

    /** A gallery needs enough run outside both rooms to climb a whole layer one step per block. */
    private static boolean galleryFits(Room a, Room c) {
        int run = Math.abs(a.cx - c.cx) + Math.abs(a.cz - c.cz) - a.hx - a.hz - c.hx - c.hz;
        return run >= LAYER + 3;
    }

    private static void connect(Room a, Room c, boolean shaft) {
        a.links.add(c);
        c.links.add(a);
        if (shaft) {
            a.shafts.add(c);
            c.shafts.add(a);
        }
    }

    private static Set<Room> reachable(Room from) {
        Set<Room> seen = new HashSet<>();
        Deque<Room> queue = new ArrayDeque<>();
        queue.add(from);
        seen.add(from);
        while (!queue.isEmpty()) {
            for (Room o : queue.poll().links) {
                if (seen.add(o)) {
                    queue.add(o);
                }
            }
        }
        return seen;
    }

    /** The bottom-layer room that takes the most links to reach, not reached by a shaft. */
    private Room farthest(Room from) {
        Map<Room, Integer> dist = new HashMap<>();
        Deque<Room> queue = new ArrayDeque<>();
        queue.add(from);
        dist.put(from, 0);
        while (!queue.isEmpty()) {
            Room r = queue.poll();
            for (Room o : r.links) {
                if (!dist.containsKey(o)) {
                    dist.put(o, dist.get(r) + 1);
                    queue.add(o);
                }
            }
        }
        Room best = null;
        for (Map.Entry<Room, Integer> e : dist.entrySet()) {
            Room r = e.getKey();
            if (r.node.k() != layers - 1 || !r.shafts.isEmpty()) {
                continue;
            }
            if (best == null || e.getValue() > dist.get(best)) {
                best = r;
            }
        }
        if (best == null) { // no shaft-free room at the bottom: take the deepest farthest of any
            for (Map.Entry<Room, Integer> e : dist.entrySet()) {
                Room r = e.getKey();
                if (best == null || r.node.k() > best.node.k()
                        || r.node.k() == best.node.k() && e.getValue() > dist.get(best)) {
                    best = r;
                }
            }
            for (Room o : new ArrayList<>(best.shafts)) { // the Descent is entered on foot
                o.shafts.remove(best);
                best.shafts.remove(o);
                best.links.remove(o);
                o.links.remove(best);
            }
        }
        return best;
    }

    private Kind pickKind(Room r, Random rng) {
        int roll = rng.nextInt(100);
        if (r.links.size() == 1 && r.shafts.isEmpty()) {
            return roll < 40 ? Kind.VAULT : roll < 85 ? Kind.LOOT : Kind.THEMED;
        }
        if (roll < 38) return Kind.PLAIN;
        if (roll < 48) return Kind.LOOT;
        if (roll < 60) return r.shafts.isEmpty() ? Kind.LAVA : Kind.PLAIN;
        if (roll < 72) return Kind.WEBS;
        if (roll < 82) return Kind.COLLAPSE;
        return Kind.THEMED;
    }

    // ---- carving -------------------------------------------------------------------------------------------

    /** Casts the whole labyrinth block in Foundry stone; the rooms and passages are cut out of it. */
    private void solid() {
        for (int y = bottom(); y <= top; y++) {
            FoundryPalette.Mix wall = styleFor.apply(layerOf(y)).wall();
            for (int x = -SPAN; x <= SPAN; x++) {
                for (int z = -SPAN; z <= SPAN; z++) {
                    b.mix(x, y, z, wall);
                }
            }
        }
    }

    private void floorAt(int x, int y, int z, FoundryBuilder.Style style) {
        b.set(x, y, z, ((x + z) & 1) == 0 ? style.floorA() : style.floorB());
    }

    private void carveRoom(Room r) {
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                floorAt(x, r.f, z, style);
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    b.set(x, y, z, Blocks.AIR);
                }
            }
        }
    }

    /**
     * A three-wide passage from one room's center to another's, bending once. Between rooms on one layer it's
     * level; a gallery climbs evenly, one stair per block, over the stretch outside both rooms, and cuts
     * through (or bridges over) anything in its way.
     */
    private void passage(Room a, Room c) {
        Room lo = a.f <= c.f ? a : c;
        Room hi = lo == a ? c : a;
        boolean xFirst = (FoundryPalette.hash(seed, lo.cx, hi.cx, lo.cz + hi.cz) & 1) == 0;
        List<int[]> route = route(lo.cx, lo.cz, hi.cx, hi.cz, xFirst);
        // The stretch outside both rooms, where the climb happens.
        int first = 0;
        while (first < route.size() && lo.inside(route.get(first)[0], route.get(first)[1])) {
            first++;
        }
        int last = route.size() - 1;
        while (last >= 0 && hi.inside(route.get(last)[0], route.get(last)[1])) {
            last--;
        }
        int dy = hi.f - lo.f;
        int run = Math.max(1, last - first);
        // Each column gets one floor height: first come (lowest) wins, so steps never cap the step below.
        Map<Long, int[]> columns = new LinkedHashMap<>(); // column -> {x, z, y, dx, dz, on the center line}
        for (int s = 0; s < route.size(); s++) {
            int[] p = route.get(s);
            int y;
            if (s <= first) {
                y = lo.f;
            } else if (s >= last) {
                y = hi.f;
            } else {
                y = lo.f + dy * (s - first) / run;
            }
            int[] prev = route.get(Math.max(0, s - 1));
            int[] next = route.get(Math.min(route.size() - 1, s + 1));
            int dx = Integer.signum(next[0] - prev[0]);
            int dz = Integer.signum(next[1] - prev[1]);
            boolean corner = dx != 0 && dz != 0;
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    if (!corner && (dx != 0 ? ox != 0 : oz != 0)) {
                        continue; // straight runs: only across the direction of travel
                    }
                    int x = p[0] + ox, z = p[1] + oz;
                    if (lo.inside(x, z) && y == lo.f || hi.inside(x, z) && y == hi.f) {
                        continue; // the room itself is the floor here
                    }
                    long key = BlockPos.asLong(x, 0, z);
                    int sx = Integer.signum(p[0] - prev[0]), sz = Integer.signum(p[1] - prev[1]);
                    columns.putIfAbsent(key, new int[]{x, z, y, sx, sz, ox == 0 && oz == 0 ? 1 : 0});
                }
            }
        }
        FoundryBuilder.Style style = styleFor.apply(Math.max(lo.node.k(), hi.node.k()));
        Block trim = FoundryPalette.copperTrim(style.depth());
        for (int[] col : columns.values()) {
            int x = col[0], z = col[1], y = col[2];
            int[] behind = columns.get(BlockPos.asLong(x - col[3], 0, z - col[4]));
            Direction travel = Direction.fromDelta(col[3], 0, col[4]);
            if (behind != null && behind[2] == y - 1 && travel != null) {
                b.set(x, y, z, FoundryBuilder.stair(style.stairs(), travel, false));
            } else if (dy == 0 && col[5] == 1 && Math.floorMod(x + z, 3) == 0) {
                b.set(x, y, z, trim);
            } else {
                floorAt(x, y, z, style);
            }
            for (int yy = y + 1; yy <= y + 4; yy++) {
                b.set(x, yy, z, Blocks.AIR);
            }
        }
        if (last - first >= 4) {
            int[] mid = route.get((first + last) / 2);
            int[] col = columns.get(BlockPos.asLong(mid[0], 0, mid[1]));
            if (col != null) {
                b.set(mid[0], col[2] + 4, mid[1], FoundryBuilder.hanging(style.hangingLight()));
            }
        }
    }

    /** The cells from one point to another, along x then z (or z then x). */
    private static List<int[]> route(int x0, int z0, int x1, int z1, boolean xFirst) {
        List<int[]> out = new ArrayList<>();
        int x = x0, z = z0;
        out.add(new int[]{x, z});
        for (int leg = 0; leg < 2; leg++) {
            boolean alongX = (leg == 0) == xFirst;
            while (alongX ? x != x1 : z != z1) {
                if (alongX) {
                    x += Integer.signum(x1 - x);
                } else {
                    z += Integer.signum(z1 - z);
                }
                out.add(new int[]{x, z});
            }
        }
        return out;
    }

    /**
     * A ladder shaft from an upper room down to the room below. It drops at the point of the lower room nearest
     * the upper one's center, with a short level run to reach it; the ladder climbs a post on its north side.
     */
    private void shaft(Room upper, Room lower) {
        int px = Math.max(lower.cx - lower.hx + 1, Math.min(lower.cx + lower.hx - 1, upper.cx));
        int pz = Math.max(lower.cz - lower.hz + 2, Math.min(lower.cz + lower.hz - 1, upper.cz));
        FoundryBuilder.Style style = styleFor.apply(upper.node.k());
        // Level run from the upper room to the shaft head, if the head is outside it.
        for (int[] p : route(upper.cx, upper.cz, px, pz, true)) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    int x = p[0] + ox, z = p[1] + oz;
                    if (upper.inside(x, z)) {
                        continue;
                    }
                    floorAt(x, upper.f, z, style);
                    for (int y = upper.f + 1; y <= upper.f + 4; y++) {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
        for (int y = lower.f + 1; y <= upper.f; y++) {
            for (int ox = -1; ox <= 1; ox++) {
                for (int oz = -1; oz <= 1; oz++) {
                    b.set(px + ox, y, pz + oz, Blocks.AIR);
                }
            }
            // The post the ladder hangs on, and the ladder.
            b.mix(px, y, pz - 2, style.wall());
            b.set(px, y, pz - 1, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.SOUTH));
        }
        // Chain rails round the hole up top, open on the ladder side.
        for (int ox = -2; ox <= 2; ox++) {
            for (int oz = -2; oz <= 2; oz++) {
                if ((Math.abs(ox) == 2 || Math.abs(oz) == 2) && oz != -2
                        && level.getBlockState(new BlockPos(px + ox, upper.f + 1, pz + oz)).isAir()
                        && !level.getBlockState(new BlockPos(px + ox, upper.f, pz + oz)).isAir()) {
                    b.set(px + ox, upper.f + 1, pz + oz, Blocks.POLISHED_DEEPSLATE_WALL);
                }
            }
        }
    }

    // ---- dressing ------------------------------------------------------------------------------------------

    private void pillars(Room r) {
        if (r.kind == Kind.DESCENT) {
            return;
        }
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        Block trim = FoundryPalette.copperTrim(style.depth());
        for (int[] p : new int[][]{{-r.hx, -r.hz}, {r.hx, -r.hz}, {-r.hx, r.hz}, {r.hx, r.hz}}) {
            int x = r.cx + p[0], z = r.cz + p[1];
            if (!level.getBlockState(new BlockPos(x, r.f + 1, z)).isAir()) {
                continue;
            }
            b.set(x, r.f + 1, z, style.base());
            for (int y = r.f + 2; y < r.f + r.h; y++) {
                b.set(x, y, z, FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
            }
            b.set(x, r.f + r.h, z, trim);
        }
    }

    private void plain(Room r) {
        int f = r.f;
        if (b.chance(r.cx, f, r.cz, 2)) {
            b.set(r.cx - r.hx + 1, f + 1, r.cz + r.hz - 1, Blocks.BARREL);
        }
        if (b.chance(r.cx, f + 1, r.cz, 2)) {
            b.set(r.cx + r.hx - 1, f + 1, r.cz - r.hz + 1, Blocks.COBWEB);
        }
        if (b.chance(r.cx, f + 2, r.cz, 3)) {
            b.set(r.cx + r.hx - 1, f + 1, r.cz + r.hz - 1, Blocks.DECORATED_POT);
        }
    }

    private void loot(Room r, ResourceKey<LootTable> table) {
        int f = r.f;
        int z = r.cz - r.hz + 1;
        b.chest(r.cx, f + 1, z, table);
        b.set(r.cx - 1, f + 1, z, FoundryBuilder.candles(2));
        b.set(r.cx + 1, f + 1, z, Blocks.BARREL);
        b.set(r.cx - r.hx + 1, f + 1, r.cz + r.hz - 1, Blocks.DECORATED_POT);
    }

    /** The air gaps in a room's walls: where passages (or a crossing gallery) come in. */
    private List<int[]> openings(Room r) {
        List<int[]> out = new ArrayList<>();
        for (int x = r.cx - r.hx - 1; x <= r.cx + r.hx + 1; x++) {
            for (int z = r.cz - r.hz - 1; z <= r.cz + r.hz + 1; z++) {
                if (r.inside(x, z)) {
                    continue;
                }
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    if (level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        out.add(new int[]{x, y, z});
                    }
                }
            }
        }
        return out;
    }

    /** Lava across the floor, with a one-wide bridge from each way in to the middle. */
    private void lava(Room r) {
        int f = r.f;
        Set<Long> bridge = new HashSet<>();
        bridge.add(BlockPos.asLong(r.cx, 0, r.cz));
        for (int[] o : openings(r)) {
            int x = Math.max(r.cx - r.hx, Math.min(r.cx + r.hx, o[0]));
            int z = Math.max(r.cz - r.hz, Math.min(r.cz + r.hz, o[2]));
            while (x != r.cx) {
                bridge.add(BlockPos.asLong(x, 0, z));
                x += Integer.signum(r.cx - x);
            }
            while (z != r.cz) {
                bridge.add(BlockPos.asLong(x, 0, z));
                z += Integer.signum(r.cz - z);
            }
        }
        for (int x = r.cx - r.hx + 1; x <= r.cx + r.hx - 1; x++) {
            for (int z = r.cz - r.hz + 1; z <= r.cz + r.hz - 1; z++) {
                if (bridge.contains(BlockPos.asLong(x, 0, z))) {
                    b.set(x, f, z, FrontierRegistries.FORGE_STONE.get());
                } else if (level.getBlockState(new BlockPos(x, f + 1, z)).isAir()) {
                    b.set(x, f, z, Blocks.LAVA);
                }
            }
        }
    }

    private void webs(Room r) {
        for (int x = r.cx - r.hx + 1; x <= r.cx + r.hx - 1; x++) {
            for (int z = r.cz - r.hz + 1; z <= r.cz + r.hz - 1; z++) {
                for (int y = r.f + 1; y <= r.f + 3; y++) {
                    if (b.chance(x, y, z, 3) && level.getBlockState(new BlockPos(x, y, z)).isAir()) {
                        b.set(x, y, z, Blocks.COBWEB);
                    }
                }
            }
        }
    }

    /** A collapsed room: rubble heaps and stalactites that drop on whoever walks under them. */
    private void collapse(Room r) {
        int f = r.f;
        for (int x = r.cx - r.hx + 1; x <= r.cx + r.hx - 1; x++) {
            for (int z = r.cz - r.hz + 1; z <= r.cz + r.hz - 1; z++) {
                if (b.chance(x, f, z, 4)) {
                    b.mix(x, f + 1, z, FoundryPalette.RUBBLE);
                    if (b.chance(x, f + 1, z, 2)) {
                        b.mix(x, f + 2, z, FoundryPalette.RUBBLE);
                    }
                } else if (b.chance(x, f + r.h, z, 5)
                        && !level.getBlockState(new BlockPos(x, f + r.h + 1, z)).isAir()) {
                    b.set(x, f + r.h, z, Blocks.POINTED_DRIPSTONE.defaultBlockState()
                            .setValue(PointedDripstoneBlock.TIP_DIRECTION, Direction.DOWN)
                            .setValue(PointedDripstoneBlock.THICKNESS, DripstoneThickness.TIP));
                }
            }
        }
    }

    private void themed(Room r) {
        int f = r.f, cx = r.cx, cz = r.cz;
        int ex = r.hx - 1, ez = r.hz - 1;
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        switch (themeFor.apply(r.node.k())) {
            case WORKS -> {
                for (int z = cz - ez; z <= cz + ez; z++) {
                    b.set(cx - r.hx - 1, f + 2, z, FoundryPalette.copperGrate(style.depth()));
                    b.set(cx + r.hx + 1, f + 2, z, FoundryPalette.copperGrate(style.depth()));
                }
                b.set(cx - ex, f + 1, cz - ez, Blocks.CRAFTER);
                b.set(cx + ex, f + 1, cz - ez, Blocks.STONECUTTER);
                b.set(cx, f + 1, cz + ez, Blocks.GRINDSTONE);
            }
            case FORGE -> {
                b.set(cx - ex, f + 1, cz - ez, Blocks.LAVA_CAULDRON);
                b.set(cx + ex, f + 1, cz - ez, Blocks.ANVIL);
                b.set(cx - ex, f + 1, cz + ez, Blocks.BLAST_FURNACE);
                b.set(cx + ex, f + 1, cz + ez, Blocks.WATER_CAULDRON);
            }
            case DEEP -> {
                for (int[] p : new int[][]{{-ex, -ez}, {ex, -ez}, {-ex, ez}, {ex, ez}}) {
                    b.set(cx + p[0], f, cz + p[1], Blocks.AMETHYST_BLOCK);
                    b.set(cx + p[0], f + 1, cz + p[1], Blocks.AMETHYST_CLUSTER);
                }
                b.set(cx, f + 1, cz, Blocks.SOUL_CAMPFIRE);
            }
        }
    }

    /**
     * A dead-end vault: two good chests behind Cast Lock bars across its way in. If anything else turned out
     * to cut into it, it stays an open loot room instead, so a lock never blocks a through route.
     */
    private void vault(Room r) {
        List<int[]> gaps = openings(r);
        Set<Long> columns = new HashSet<>();
        gaps.forEach(g -> columns.add(BlockPos.asLong(g[0], 0, g[2])));
        if (columns.size() > 3) {
            r.kind = Kind.LOOT;
            loot(r, loot);
            return;
        }
        int f = r.f;
        b.chest(r.cx - 1, f + 1, r.cz, VAULT_LOOT);
        b.chest(r.cx + 1, f + 1, r.cz, VAULT_LOOT);
        b.set(r.cx, f + 1, r.cz, Blocks.GILDED_BLACKSTONE);
        for (int[] g : gaps) {
            level.setBlock(new BlockPos(g[0], g[1], g[2]), FrontierRegistries.CAST_LOCK.get().defaultBlockState(),
                    Block.UPDATE_CLIENTS);
        }
    }

    /** Takes out anything an overlapping neighbour's dressing left inside a room. */
    private void clearClutter(Room r) {
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                for (int y = r.f + 1; y <= r.f + r.h; y++) {
                    BlockPos p = new BlockPos(x, y, z);
                    if (!level.getBlockState(p).isAir() && !level.getBlockState(p).is(Blocks.LADDER)) {
                        b.set(x, y, z, Blocks.AIR);
                    }
                }
            }
        }
    }

    /** The room under the main stair: the way in, lit cold, with corner braziers. */
    private void entryHall(Room r) {
        FoundryBuilder.Style style = styleFor.apply(0);
        Block trim = FoundryPalette.copperTrim(style.depth());
        int f = r.f;
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                int ring = (int) Math.round(Math.sqrt((x - r.cx) * (x - r.cx) + (z - r.cz) * (z - r.cz)));
                if (ring == 5) {
                    b.set(x, f, z, trim);
                }
            }
        }
        for (int[] p : new int[][]{{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
            int x = r.cx + p[0] * (r.hx - 1), z = r.cz + p[1] * (r.hz - 1);
            b.set(x, f + 1, z, FrontierRegistries.CHISELED_FORGE_STONE.get());
            b.set(x, f + 2, z, Blocks.SOUL_CAMPFIRE);
            b.set(r.cx + p[0] * 4, f + r.h, r.cz + p[1] * 4, FoundryBuilder.hanging(Blocks.SOUL_LANTERN));
        }
    }

    /**
     * The Descent: a Resonance chamber, cold blue light, the Mechanist's cell and the gate on its dais.
     * Returns {gate, mechanist}.
     */
    private BlockPos[] descentChamber(Room r) {
        FoundryBuilder.Style style = styleFor.apply(r.node.k());
        int f = r.f, cx = r.cx, cz = r.cz;
        Block grate = FoundryPalette.copperGrate(style.depth());
        Block trim = FoundryPalette.copperTrim(style.depth());
        // Pilasters every four blocks and glowing vents between them, where the walls are still whole.
        for (int t = -r.hx; t <= r.hx; t += 2) {
            for (int[] p : new int[][]{{t, -r.hz - 1, 0, -1}, {t, r.hz + 1, 0, 1}, {-r.hx - 1, t, -1, 0},
                    {r.hx + 1, t, 1, 0}}) {
                int x = cx + p[0], z = cz + p[1];
                if (!level.getBlockState(new BlockPos(x, f + 3, z)).isAir() && Math.floorMod(t, 4) == 2) {
                    b.set(x, f + 3, z, grate);
                    b.set(x + p[2], f + 3, z + p[3], Blocks.SEA_LANTERN);
                }
            }
        }
        for (int[] p : new int[][]{{-r.hx, -r.hz}, {r.hx, -r.hz}, {-r.hx, r.hz}, {r.hx, r.hz}}) {
            for (int y = f + 1; y <= f + r.h; y++) {
                b.set(cx + p[0], y, cz + p[1], y == f + r.h ? trim : FrontierRegistries.FORGE_STONE.get());
            }
        }
        // The Mechanist's cell on the west wall, with her workbench.
        for (int z = cz - 2; z <= cz + 2; z++) {
            for (int dy = 1; dy <= 3; dy++) {
                b.set(cx - 4, f + dy, z, Blocks.IRON_BARS);
            }
        }
        b.set(cx - 6, f + 1, cz - 2, Blocks.SMITHING_TABLE);
        b.set(cx - 6, f + 1, cz + 2, Blocks.BARREL);
        b.set(cx - 6, f + 2, cz + 2, FoundryBuilder.candles(1));
        b.chest(cx + 3, f + 1, cz - 5, FoundryBuilder.LOWER_LOOT);
        b.chest(cx + 3, f + 1, cz + 5, FoundryBuilder.LOWER_LOOT);
        // Amethyst growing in the corners: Starfall residue.
        for (int[] p : new int[][]{{-6, -6}, {6, -6}, {-6, 6}, {6, 6}}) {
            b.set(cx + p[0], f, cz + p[1], Blocks.AMETHYST_BLOCK);
            b.set(cx + p[0], f + 1, cz + p[1], Blocks.AMETHYST_CLUSTER);
        }
        // The gate on a dais of crying obsidian, flanked by soul-fire braziers, under a ring of soul lanterns.
        for (int x = cx + 3; x <= cx + 6; x++) {
            for (int z = cz - 2; z <= cz + 2; z++) {
                b.set(x, f, z, Math.abs(z - cz) == 2 || x == cx + 3 ? FrontierRegistries.FORGE_BRICKS.get()
                        : Blocks.CRYING_OBSIDIAN);
            }
        }
        for (int z : new int[]{cz - 2, cz + 2}) {
            b.set(cx + 5, f + 1, z, Blocks.POLISHED_BLACKSTONE_WALL);
            b.set(cx + 5, f + 2, z, Blocks.SOUL_CAMPFIRE);
        }
        b.set(cx + 6, f + 3, cz, Blocks.END_ROD);
        for (int[] p : new int[][]{{0, -4}, {0, 4}, {-2, 0}, {2, 0}}) {
            b.set(cx + p[0], f + r.h, cz + p[1], FoundryBuilder.hanging(Blocks.SOUL_LANTERN));
        }
        BlockPos gate = new BlockPos(cx + 5, f + 1, cz);
        level.setBlock(gate, FrontierRegistries.DESCENT_GATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        return new BlockPos[]{gate, new BlockPos(cx - 5, f + 1, cz)};
    }
}
