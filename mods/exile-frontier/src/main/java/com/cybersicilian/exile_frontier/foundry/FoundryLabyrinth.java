package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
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
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * The Sunken Foundry's labyrinth: an irregular three-dimensional maze under the Keeper's Hall, sealed until
 * the Keeper falls, with the Descent to the Undergarden at its far end.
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
 *
 * <p>This class lays the maze out and runs the build; {@link LabyrinthCarver} cuts it from the stone and
 * {@link LabyrinthRooms} dresses each room by its kind. The top layer is the Keeper's prison (Ian, 2026-12-01:
 * it should read as a dungeon): lined walls, ribbed corridors, cell blocks, ossuaries and archive stacks, lit by
 * candles in pools. The layers under it are the working forge and the deep.
 */
final class FoundryLabyrinth {
    /** What a layer was for: the Keeper's prison at the top, the working forge, the deep at the bottom. */
    enum Theme { PRISON, FORGE, DEEP }

    enum Kind { PLAIN, LOOT, LAVA, WEBS, COLLAPSE, THEMED, VAULT, ENTRY, DESCENT, CELLS, OSSUARY, STACKS, ATRIUM }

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

    final FoundryBuilder b;
    final ServerLevel level;
    final long seed;
    final int top;
    final int layers;
    final IntFunction<FoundryBuilder.Style> styleFor;
    final IntFunction<Theme> themeFor;
    private final Map<Node, Room> rooms = new LinkedHashMap<>();
    /** Fewer reachable rooms than this and the layout is redone from the next seed. */
    static final int MIN_ROOMS = 24;
    private static final int MAX_LAYOUT_TRIES = 8;

    /**
     * @param top the top of the stone block; the first layer's rooms sit below it
     * @param styleFor the dressing for each layer, 0 at the top
     */
    FoundryLabyrinth(FoundryBuilder builder, ServerLevel level, long seed, int top, int maxLayers,
                     IntFunction<FoundryBuilder.Style> styleFor, IntFunction<Theme> themeFor) {
        this.b = builder;
        this.level = level;
        this.seed = seed;
        this.top = top;
        int l = maxLayers;
        while (l > 2 && top < lowestTop(level.getMinBuildHeight(), l)) {
            l--;
        }
        this.layers = l;
        this.styleFor = styleFor;
        this.themeFor = themeFor;
    }

    /**
     * The lowest top of the stone block that still holds {@code layers} layers, the last one's floor four blocks over
     * the world's floor at {@code minBuild} ({@link #floorOf}).
     */
    static int lowestTop(int minBuild, int layers) {
        return minBuild + 1 + 4 + 10 + LAYER * (layers - 1);
    }

    /** The first (top) layer's floor: the entry room under the main stair. */
    int entryFloor() {
        return floorOf(0);
    }

    int floorOf(int k) {
        return top - 10 - LAYER * k;
    }

    int bottom() {
        return floorOf(layers - 1) - 3;
    }

    int layerOf(int y) {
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
        Room atrium = pickAtrium(entry, descent);
        if (atrium != null) {
            atrium.kind = Kind.ATRIUM;
            atrium.hx = 5;
            atrium.hz = 5;
            atrium.h = 7;
        }

        LabyrinthCarver carver = new LabyrinthCarver(this);
        LabyrinthRooms dressing = new LabyrinthRooms(this);
        carver.solid();
        for (Room r : rooms.values()) {
            if (r != entry && r != descent) {
                carver.carveRoom(r);
            }
        }
        Set<List<Room>> done = new HashSet<>();
        for (Room r : rooms.values()) {
            for (Room o : r.links) {
                if (done.add(List.of(r, o)) && done.add(List.of(o, r)) && !r.shafts.contains(o)) {
                    carver.passage(r, o);
                }
            }
        }
        // The two special rooms go in last, so neighbours that overlap them don't leave steps in their floors.
        carver.carveRoom(entry);
        carver.carveRoom(descent);

        for (Room r : rooms.values()) {
            if (r.kind == Kind.PLAIN) {
                r.kind = pickKind(r, rng);
            }
            if (r != descent && themeFor.apply(r.node.k()) == Theme.PRISON) {
                carver.line(r); // the prison's rooms get a dressed face before they're furnished
            }
        }
        BlockPos[] descentPoints = null;
        List<Room> order = new ArrayList<>(rooms.values());
        order.remove(descent); // dressed last, so no neighbour's cobweb or barrel lands in the chamber
        order.add(descent);
        for (Room r : order) {
            BlockPos[] points = dressing.dress(r);
            if (points != null) {
                descentPoints = points;
            }
        }
        // Shafts last, so no dressing lands in a ladder's way.
        done.clear();
        for (Room r : rooms.values()) {
            for (Room o : r.shafts) {
                if (done.add(List.of(r, o)) && done.add(List.of(o, r))) {
                    carver.shaft(r.node.k() < o.node.k() ? r : o, r.node.k() < o.node.k() ? o : r);
                }
            }
        }
        carver.runnels(new FoundryAccents(b));
        b.addHall(new FoundryBuilder.Hall(entry.cx - entry.hx, entry.f + 1, entry.cz - entry.hz,
                entry.cx + entry.hx, entry.f + entry.h, entry.cz + entry.hz));
        ExileFrontier.LOG.info("Foundry labyrinth: {} rooms on {} layers, Descent at {} {} {}", rooms.size(), layers,
                descent.cx, descent.f, descent.cz);
        return new Result(entry, descentPoints[0], descentPoints[1], bottom());
    }

    /** Picks one central layer-0 room (not entry or descent) above a layer-1 room to serve as the two-story Atrium (#1198). */
    private Room pickAtrium(Room entry, Room descent) {
        if (layers < 2) return null;
        Room best = null;
        int bestDist = Integer.MAX_VALUE;
        for (Room r : rooms.values()) {
            if (r == entry || r == descent || r.node.k() != 0) continue;
            Room below = rooms.get(new Node(r.node.i(), r.node.j(), 1));
            if (below == null || below == descent) continue;
            int dist = Math.abs(r.node.i()) + Math.abs(r.node.j());
            if (dist > 0 && dist < bestDist) {
                bestDist = dist;
                best = r;
            }
        }
        return best;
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
                        int shape = rng.nextInt(10);
                        if (shape < 2) {
                            // Long vaulted gallery hall breaking up the square grid (#1198)
                            boolean eastWest = rng.nextBoolean();
                            int longHalf = 5 + rng.nextInt(2);
                            r.hx = eastWest ? longHalf : 2;
                            r.hz = eastWest ? 2 : longHalf;
                            r.h = 6;
                        } else {
                            int big = shape == 2 ? 2 : 0;
                            r.hx = 2 + rng.nextInt(3) + big;
                            r.hz = 2 + rng.nextInt(3) + big;
                            r.h = 4 + rng.nextInt(3);
                        }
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
                if (!r.links.contains(c[0]) && rng.nextInt(100) < (sameLayer ? 11 : 5)) {
                    connect(r, c[0], c[1] != null);
                }
            }
        }
    }

    /** The rooms one link away: level neighbours (weighted up), the room straight below or above, sloping galleries. */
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
        if (themeFor.apply(r.node.k()) == Theme.PRISON) {
            // The Keeper's prison: cell blocks, the crew's bones, the order's books; fewer bare rooms, no lava.
            // Those three furnish the floor, so a room with a ladder through it takes a lighter kind.
            boolean clear = r.shafts.isEmpty();
            if (roll < 14) return Kind.PLAIN;
            if (roll < 24) return Kind.LOOT;
            if (roll < 44) return clear ? Kind.CELLS : Kind.PLAIN;
            if (roll < 60) return clear ? Kind.OSSUARY : Kind.COLLAPSE;
            if (roll < 69) return clear ? Kind.STACKS : Kind.WEBS;
            if (roll < 80) return Kind.WEBS;
            if (roll < 91) return Kind.COLLAPSE;
            return Kind.THEMED;
        }
        if (roll < 38) return Kind.PLAIN;
        if (roll < 48) return Kind.LOOT;
        if (roll < 60) return r.shafts.isEmpty() ? Kind.LAVA : Kind.PLAIN;
        if (roll < 72) return Kind.WEBS;
        if (roll < 82) return Kind.COLLAPSE;
        return Kind.THEMED;
    }

}
