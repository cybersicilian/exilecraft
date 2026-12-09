package com.cybersicilian.exile_command.role.growth;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.levelgen.structure.BoundingBox;

/**
 * Where a cavern town's kit is cut and what shape each part takes (#2759, docs/cavern-towns.md § The kit as built). Free
 * of the world, so a test reads it: the parts are planned from the chamber's box or the hub's hall ({@link HubHollow}),
 * the rock as generation reads it ({@link CavernSite.Rock}) and the boxes to keep clear of (the buildings, the mouth, the
 * lift); {@link CavernKitPiece} lays them chunk by chunk in the lead people's dressing ({@link CavernKit}).
 *
 * <p>Each part is a {@link Bay} on a wall face: {@code (x, z)} is the face's first block of rock at the floor,
 * {@code into} points into the rock. Its cells are given in the bay's own frame: {@code lat} along the face (to
 * {@code into}'s clockwise side), {@code d} out of the rock (0 the face, negative into the rock, positive into the open)
 * and {@code y} over the floor.
 * <ul>
 * <li>{@link Part#ROOMS}: a room cut behind a framed door at the floor; where the cave is tall enough, a ledge over it (a
 * railed gallery cut into the face, lamps under its lip) reached by a stair cut along the face, and a second room behind
 * the ledge. Each room has a hung door, a bed, a store and a hung lamp.</li>
 * <li>{@link Part#FARM}: an open alcove with a framed front, a cistern trough along its front and three terraces of soil
 * and cave crop stepping up to the back, glowing plants hung from its roof.</li>
 * <li>{@link Part#BRIDGE}: a railed plank deck from the face across a chasm the site's crossing found, tunnelled through
 * the rock between, lamps on its posts.</li>
 * </ul>
 */
public final class CavernKitPlan {
    /** A hub hangs no porch deeper than this; it opens the hall's ragged wall in front of a bay. */
    static final int PORCH = 3;
    /** Rooms' shared floor-to-ledge rise: the ledge's walking floor stands this far over the town's. */
    static final int LEDGE = 5;
    /** How far a bridge looks out from the face, the rock it tunnels at most before the drop, and its longest span. */
    static final int REACH = 28, TUNNEL = 8, MIN_SPAN = 3, MAX_SPAN = 20;
    /** A lamp on every this many posts of a bridge. */
    static final int POST_EVERY = 6;

    enum Part { ROOMS, FARM, BRIDGE }

    enum Role {
        AIR, PAVING, FLOOR, TRIM, PLANKS, RAIL, STEP, LAMP_HUNG, LAMP_STOOD, ROPE, BED_FOOT, BED_HEAD, STORE, WATER, SOIL, CROP, GLOW,
        /** A room's door, its two halves: a hung door makes the cut room a room to the room scan, so it can be let (#2784). */
        DOOR_LOW, DOOR_HIGH
    }

    /** One block of a part in the bay's frame; {@code row} is a farm terrace's index for its soil and crop. */
    record Cell(int lat, int d, int y, Role role, int row) {
    }

    /** A part on a wall face. {@code tiers}: rooms with a ledge; {@code porch}: the hall's wall is opened in front; {@code length}: a bridge's. */
    record Bay(Part part, int x, int z, Direction into, int floor, boolean tiers, boolean porch, int length) {
        Direction along() {
            return into.getClockWise();
        }

        BlockPos at(int lat, int d, int y) {
            Direction a = along();
            return new BlockPos(x - into.getStepX() * d + a.getStepX() * lat, floor + y, z - into.getStepZ() * d + a.getStepZ() * lat);
        }

        BlockPos at(Cell c) {
            return at(c.lat(), c.d(), c.y());
        }

        /** The extents in the bay's frame: lat, d and y, low and high. */
        int[] extent() {
            int front = porch ? PORCH : 0;
            return switch (part) {
                case ROOMS -> new int[] {porch ? -4 : -3, porch ? 11 : 10, tiers ? -8 : -5, front, -1, tiers || porch ? 8 : 3};
                case FARM -> new int[] {porch ? -6 : -5, porch ? 6 : 5, -5, front, -2, 6};
                case BRIDGE -> new int[] {-2, 2, -length, Math.min(front, 2), -1, porch ? 6 : 2};
            };
        }

        /** The beds' heads of a room bay's rooms: the floor room's at y 0, the ledge room's at {@link #LEDGE}. */
        List<Cell> beds() {
            return cells().stream().filter(c -> c.role() == Role.BED_HEAD).toList();
        }

        BoundingBox box() {
            int[] e = extent();
            BlockPos a = at(e[0], e[2], e[4]), b = at(e[1], e[3], e[5]);
            return BoundingBox.fromCorners(a, b);
        }

        /** Every block it sets, later cells over earlier ones at the same spot, in laying order. */
        List<Cell> cells() {
            Map<Long, Cell> out = new LinkedHashMap<>();
            Sink s = (lat, d, y, role, row) -> {
                long key = BlockPos.asLong(lat, y, d);
                out.remove(key);
                out.put(key, new Cell(lat, d, y, role, row));
            };
            switch (part) {
                case ROOMS -> rooms(s);
                case FARM -> farm(s);
                case BRIDGE -> bridge(s);
            }
            return new ArrayList<>(out.values());
        }

        private void porch(Sink s, int lo, int hi, int depth, int high) {
            if (!porch) return;
            for (int lat = lo; lat <= hi; lat++) {
                for (int d = 1; d <= depth; d++) {
                    s.put(lat, d, -1, Role.PAVING);
                    for (int y = 0; y <= high; y++) s.put(lat, d, y, Role.AIR);
                }
            }
        }

        private void rooms(Sink s) {
            porch(s, -4, 11, PORCH, 8);
            door(s, 0, 0);
            room(s, -1, -5, 0);
            if (!tiers) return;
            int g = LEDGE;
            for (int lat = -3; lat <= 5; lat++) {
                for (int d = 0; d >= -2; d--) {
                    s.put(lat, d, g - 1, Role.FLOOR);
                    for (int y = g; y <= g + 2; y++) s.put(lat, d, y, Role.AIR);
                }
                if (lat <= 4) s.put(lat, 0, g, Role.RAIL);
            }
            // The stair cut along the face, rising toward the ledge's open end.
            for (int i = 0; i < g; i++) {
                for (int d = 0; d >= -1; d--) {
                    s.put(10 - i, d, i, Role.STEP);
                    for (int y = i + 1; y <= i + 3; y++) s.put(10 - i, d, y, Role.AIR);
                }
            }
            s.put(-2, -2, g + 2, Role.LAMP_HUNG);
            s.put(3, -2, g + 2, Role.LAMP_HUNG);
            door(s, -3, g);
            room(s, -4, -8, g);
        }

        private void door(Sink s, int d, int y) {
            for (int h = 0; h <= 2; h++) {
                s.put(-1, d, y + h, Role.TRIM);
                s.put(1, d, y + h, Role.TRIM);
            }
            s.put(0, d, y, Role.DOOR_LOW);
            s.put(0, d, y + 1, Role.DOOR_HIGH);
            s.put(0, d, y + 2, Role.TRIM);
        }

        private void room(Sink s, int near, int far, int y0) {
            for (int lat = -2; lat <= 2; lat++) {
                for (int d = near; d >= far; d--) {
                    s.put(lat, d, y0 - 1, Role.FLOOR);
                    for (int y = y0; y <= y0 + 2; y++) s.put(lat, d, y, Role.AIR);
                }
            }
            s.put(0, (near + far) / 2, y0 + 2, Role.LAMP_HUNG);
            s.put(-2, far + 1, y0, Role.BED_FOOT);
            s.put(-2, far, y0, Role.BED_HEAD);
            s.put(2, far, y0, Role.STORE);
        }

        private void farm(Sink s) {
            porch(s, -6, 6, PORCH, 6);
            for (int lat = -4; lat <= 4; lat++) {
                for (int d = 0; d >= -5; d--) {
                    s.put(lat, d, -1, Role.PAVING);
                    for (int y = 0; y <= 4; y++) s.put(lat, d, y, Role.AIR);
                }
            }
            for (int lat = -5; lat <= 5; lat++) s.put(lat, 0, 5, Role.TRIM);
            for (int y = 0; y <= 4; y++) {
                s.put(-5, 0, y, Role.TRIM);
                s.put(5, 0, y, Role.TRIM);
            }
            // The cistern: a trough of water along the front, lined and floored with trim.
            for (int lat = -4; lat <= 4; lat++) {
                s.put(lat, -1, -2, Role.TRIM);
                s.put(lat, -1, -1, Math.abs(lat) == 4 ? Role.TRIM : Role.WATER);
            }
            // Three terraces stepping up to the back: soil and crop, each a block higher than the one before.
            for (int t = 0; t < 3; t++) {
                int d = -2 - t;
                for (int lat = -3; lat <= 3; lat++) {
                    for (int y = -1; y < t - 1; y++) s.put(lat, d, y, Role.PLANKS);
                    s.put(lat, d, t - 1, Role.SOIL, t);
                    s.put(lat, d, t, Role.CROP, t);
                }
            }
            for (int lat = -3; lat <= 3; lat += 2) {
                s.put(lat, -2, 4, Role.GLOW);
                s.put(lat, -3, 4, Role.GLOW);
            }
            s.put(0, -1, 4, Role.LAMP_HUNG);
        }

        private void bridge(Sink s) {
            if (porch) {
                for (int lat = -2; lat <= 2; lat++) {
                    for (int d = 1; d <= 2; d++) {
                        s.put(lat, d, -1, Role.PAVING);
                        for (int y = 0; y <= 6; y++) s.put(lat, d, y, Role.AIR);
                    }
                }
            }
            for (int i = 0; i <= length; i++) {
                int d = -i;
                for (int lat = -2; lat <= 2; lat++) {
                    s.put(lat, d, -1, Role.PLANKS);
                    for (int y = Math.abs(lat) == 2 ? 1 : 0; y <= 2; y++) s.put(lat, d, y, Role.AIR);
                }
                s.put(-2, d, 0, Role.ROPE);
                s.put(2, d, 0, Role.ROPE);
                if (i % POST_EVERY == POST_EVERY / 2) {
                    s.put(-2, d, 1, Role.LAMP_STOOD);
                    s.put(2, d, 1, Role.LAMP_STOOD);
                }
            }
        }
    }

    @FunctionalInterface
    interface Sink {
        void put(int lat, int d, int y, Role role, int row);

        default void put(int lat, int d, int y, Role role) {
            put(lat, d, y, role, 0);
        }
    }

    /** How many rooms, farms and bridges (at most; only over a real chasm) each size cuts. */
    static int[] counts(Settlements.Size size) {
        return switch (size) {
            case STEADING -> new int[] {1, 1, 1};
            case HAMLET -> new int[] {4, 2, 2};
            case HUB -> new int[] {8, 4, 3};
        };
    }

    private CavernKitPlan() {
    }

    /** The order parts are placed in: a farm after every second room, so a small chamber still gets one of each. */
    static List<Part> wants(Settlements.Size size) {
        int[] n = counts(size);
        List<Part> out = new ArrayList<>();
        int rooms = n[0], farms = n[1];
        while (rooms > 0 || farms > 0) {
            if (rooms > 0) {
                out.add(Part.ROOMS);
                rooms--;
            }
            if (farms > 0) {
                out.add(Part.FARM);
                farms--;
            }
            if (rooms > 0) {
                out.add(Part.ROOMS);
                rooms--;
            }
        }
        return out;
    }

    /**
     * The kit round a hamlet's or steading's chamber: bridges first (from each wall's middle, where a chasm lies beyond),
     * then rooms and farms along the walls, each clear of {@code keepOut} (the mouth, the buildings) and of each other,
     * its door and stair foot clear of the chamber's edge lamps. Rooms get their ledge where the chamber is 8 high.
     */
    static List<Bay> chamber(BoundingBox b, int floor, Settlements.Size size, List<BoundingBox> keepOut, CavernSite.Rock rock) {
        boolean tiers = tiers(b, floor);
        List<Bay> out = new ArrayList<>();
        List<BoundingBox> taken = new ArrayList<>(keepOut);
        int bridges = counts(size)[2];
        for (Direction into : FACES) {
            if (bridges == 0) break;
            int[] w = wall(b, into);
            int mid = (w[1] + w[2]) / 2;
            Bay probe = new Bay(Part.BRIDGE, faceX(b, into, mid), faceZ(b, into, mid), into, floor, false, false, 0);
            OptionalInt len = span(rock, probe.x(), probe.z(), into, floor);
            if (len.isEmpty()) continue;
            Bay bridge = new Bay(Part.BRIDGE, probe.x(), probe.z(), into, floor, false, false, len.getAsInt());
            if (fits(bridge, taken)) {
                out.add(bridge);
                taken.add(bridge.box());
                bridges--;
            }
        }
        for (Part want : wants(size)) {
            Bay placed = onChamber(b, floor, want, taken);
            if (placed == null) continue;
            out.add(placed);
            taken.add(placed.box());
        }
        return out;
    }

    /** Whether a chamber is tall enough for its rooms' ledges. */
    static boolean tiers(BoundingBox chamber, int floor) {
        return chamber.maxY() - 1 - floor >= LEDGE + 2;
    }

    /**
     * The first free face of a chamber's walls for one part, clear of {@code taken} and of the edge lamps; null when
     * none is left. Generation fills the walls with it, and a growing town digs its next room bay with it (#2784).
     */
    static Bay onChamber(BoundingBox b, int floor, Part want, List<BoundingBox> taken) {
        boolean tiers = tiers(b, floor);
        for (Direction into : FACES) {
            int[] w = wall(b, into);
            for (int c = w[1]; c <= w[2]; c++) {
                Bay bay = new Bay(want, faceX(b, into, c), faceZ(b, into, c), into, floor, tiers, false, 0);
                BoundingBox bb = bay.box();
                boolean onX = into.getAxis() == Direction.Axis.Z;   // the wall runs along x
                int lo = onX ? bb.minX() : bb.minZ(), hi = onX ? bb.maxX() : bb.maxZ();
                if (lo > w[1] && hi < w[2] && fits(bay, taken) && clearOfLamps(bay, b)) return bay;
            }
        }
        return null;
    }

    /**
     * The kit round a hub's hall: each part on the hall's wall where a ray from the middle along a face's axis first
     * meets rock at the floor, a porch opened in front (the wall is ragged), clear of {@code keepOut} (the buildings'
     * chamber, the lift) and of each other. Every room has its ledge: the hall's walls stand 8 straight.
     */
    static List<Bay> hall(HubHollow shape, Settlements.Size size, List<BoundingBox> keepOut, CavernSite.Rock rock) {
        List<Bay> out = new ArrayList<>();
        List<BoundingBox> taken = new ArrayList<>(keepOut);
        int bridges = counts(size)[2];
        for (Direction into : FACES) {
            for (int lat : new int[] {0, -24, 24}) {
                if (bridges == 0) break;
                int[] f = face(shape, into, lat);
                if (f == null) continue;
                OptionalInt len = span(rock, f[0], f[1], into, shape.floor());
                if (len.isEmpty()) continue;
                Bay bridge = new Bay(Part.BRIDGE, f[0], f[1], into, shape.floor(), false, true, len.getAsInt());
                if (fits(bridge, taken)) {
                    out.add(bridge);
                    taken.add(bridge.box());
                    bridges--;
                }
            }
        }
        for (Part want : wants(size)) {
            Bay placed = onHall(shape, want, taken, LATS);
            if (placed == null) continue;
            out.add(placed);
            taken.add(placed.box());
        }
        return out;
    }

    /** Where along a hall's faces generation tries a part, and the finer run a growing hub tries for a new room bay (#2784). */
    static final int[] LATS = {0, -20, 20, -40, 40}, GROW_LATS = {0, -8, 8, -16, 16, -24, 24, -32, 32, -40, 40, -48, 48};

    /** The first free face of a hub's hall for one part, trying {@code lats} in order, each on every face; null when none is free. */
    static Bay onHall(HubHollow shape, Part want, List<BoundingBox> taken, int[] lats) {
        for (int lat : lats) {
            for (Direction into : FACES) {
                int[] f = face(shape, into, lat);
                if (f == null) continue;
                Bay bay = new Bay(want, f[0], f[1], into, shape.floor(), true, true, 0);
                if (fits(bay, taken)) return bay;
            }
        }
        return null;
    }

    /** The faces in the order parts try them. */
    static final Direction[] FACES = {Direction.EAST, Direction.SOUTH, Direction.WEST, Direction.NORTH};

    /**
     * A chamber's wall facing {@code into}: the fixed coordinate of its face (the box's edge, its first rock) and the
     * span along it ({@code lo}, {@code hi}) in the coordinate that {@code into}'s clockwise side runs along.
     */
    static int[] wall(BoundingBox b, Direction into) {
        return switch (into) {
            case EAST -> new int[] {b.maxX(), b.minZ(), b.maxZ()};
            case WEST -> new int[] {b.minX(), b.minZ(), b.maxZ()};
            case SOUTH -> new int[] {b.maxZ(), b.minX(), b.maxX()};
            default -> new int[] {b.minZ(), b.minX(), b.maxX()};
        };
    }

    /**
     * The face's x for a bay centred at {@code along} on the wall (its z when the wall runs along z). A bay's lat runs
     * to {@code into}'s clockwise side, which on WEST and SOUTH runs against the coordinate, so a bay is fitted to its
     * wall by its box, not by its extents.
     */
    static int faceX(BoundingBox b, Direction into, int along) {
        return into.getAxis() == Direction.Axis.X ? wall(b, into)[0] : along;
    }

    static int faceZ(BoundingBox b, Direction into, int along) {
        return into.getAxis() == Direction.Axis.Z ? wall(b, into)[0] : along;
    }

    /** Clear of every box (inflated by one) already taken. */
    static boolean fits(Bay bay, List<BoundingBox> taken) {
        BoundingBox box = bay.box().inflatedBy(1);
        for (BoundingBox t : taken) if (box.intersects(t)) return false;
        return true;
    }

    /** A chamber bay's door and stair foot are not blocked by the chamber's edge lamps ({@link CavernPiece#lamps}). */
    static boolean clearOfLamps(Bay bay, BoundingBox chamber) {
        int[] front = bay.part() == Part.ROOMS ? new int[] {-1, 0, 1, 9, 10, 11} : new int[] {-1, 0, 1};
        for (int lat : front) {
            BlockPos p = bay.at(lat, 1, 1);
            boolean edge = p.getX() == chamber.minX() + 1 || p.getX() == chamber.maxX() - 1
                    || p.getZ() == chamber.minZ() + 1 || p.getZ() == chamber.maxZ() - 1;
            if (edge && Math.floorMod(p.getX() + p.getZ(), CavernPiece.LIGHT_EVERY) == 0) return false;
        }
        return true;
    }

    /** Where a ray from the hall's middle, offset {@code lat} along the face, first meets rock at the floor; null if never. */
    static int[] face(HubHollow shape, Direction into, int lat) {
        Direction a = into.getClockWise();
        int x = shape.x() + a.getStepX() * lat, z = shape.z() + a.getStepZ() * lat;
        if (!shape.open(x, shape.floor(), z)) return null;
        for (int r = 1; r <= HubHollow.RADIUS + 4; r++) {
            int px = x + into.getStepX() * r, pz = z + into.getStepZ() * r;
            if (!shape.open(px, shape.floor(), pz)) return new int[] {px, pz};
        }
        return null;
    }

    /**
     * How long a bridge from a face at ({@code x}, {@code z}) must run along {@code into} to cross a chasm at the floor's
     * height: through at most {@link #TUNNEL} blocks of rock or any walkable floor, over a drop of {@link CavernSite#DROP}
     * or more from {@link #MIN_SPAN} to {@link #MAX_SPAN} across, to floor or rock again on the far side, plus a block to
     * land on. Empty where there is no such chasm within {@link #REACH}, or water or lava lies in the way.
     */
    static OptionalInt span(CavernSite.Rock rock, int x, int z, Direction into, int floor) {
        int rockRun = 0, across = 0;
        for (int s = 1; s <= REACH; s++) {
            int px = x + into.getStepX() * s, pz = z + into.getStepZ() * s;
            CavernSite.Cell at = rock.at(px, floor, pz);
            if (at == CavernSite.Cell.WATER || at == CavernSite.Cell.LAVA) return OptionalInt.empty();
            boolean drop = at == CavernSite.Cell.OPEN && falls(rock, px, floor, pz);
            if (across == 0) {
                if (drop) across = 1;
                else if (at == CavernSite.Cell.SOLID && ++rockRun > TUNNEL) return OptionalInt.empty();
                continue;
            }
            if (drop || at == CavernSite.Cell.OPEN && rock.at(px, floor - 1, pz) != CavernSite.Cell.SOLID) {
                if (++across > MAX_SPAN) return OptionalInt.empty();
                continue;
            }
            return across >= MIN_SPAN ? OptionalInt.of(s + 1) : OptionalInt.empty();
        }
        return OptionalInt.empty();
    }

    private static boolean falls(CavernSite.Rock rock, int x, int floor, int z) {
        for (int y = floor - 1; y >= floor - CavernSite.DROP; y--) if (rock.at(x, y, z) != CavernSite.Cell.OPEN) return false;
        return true;
    }
}
