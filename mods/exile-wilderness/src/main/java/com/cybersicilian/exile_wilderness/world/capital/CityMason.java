package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityPlan.Room;
import com.cybersicilian.exile_wilderness.city.CityStyle;
import com.cybersicilian.exile_wilderness.city.CityStyle.Shell;
import com.cybersicilian.exile_wilderness.city.Rect;
import com.cybersicilian.exile_wilderness.city.Side;
import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Builds a capital's buildings from their plans: foundation, a floor per storey, outer walls (ground storey in the
 * shell's wall, upper storeys in its upper, corners and floor bands in its frame), windows every third cell where a
 * room meets the wall, partition walls with doorways between rooms, the front door, the ladder up through the
 * storeys, and the roof: gable, crenellated, flat, spire, dome, tent, or none (a pen).
 */
final class CityMason {
    private final CityCanvas c;
    private final CityStyle s;
    private final ResourceLocation palette;

    CityMason(CityCanvas c, CityPlan plan) {
        this.c = c;
        this.s = plan.style();
        this.palette = ResourceLocation.parse(s.palette());
    }

    void build(Building b) {
        if (!c.touches(b.rect().grow(2))) {
            return;
        }
        Shell sh = s.shells().get(b.kind().shell());
        Rect r = b.rect();
        int h = b.height();
        boolean pen = "none".equals(b.kind().roof());
        BlockState wall = CityCanvas.first(sh.wall(), Blocks.COBBLESTONE.defaultBlockState());
        BlockState upper = CityCanvas.first(sh.upperOr(), wall);
        BlockState frame = CityCanvas.first(sh.frame(), wall);
        BlockState floor = CityCanvas.first(sh.floor(), Blocks.SPRUCE_PLANKS.defaultBlockState());
        BlockState found = CityCanvas.first(sh.foundation(), wall);
        BlockState window = CityCanvas.first(sh.window(), Blocks.GLASS_PANE.defaultBlockState());
        int[] ladder = ladder(b);
        for (int f = 0; f < b.floors(); f++) {
            List<Room> rooms = rooms(b, f);
            int y0 = f * h;
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    boolean edge = r.edge(x, z);
                    boolean hole = f > 0 && ladder != null && x == ladder[0] && z == ladder[1];
                    c.set(x, y0 - 1, z, edge ? (f == 0 ? found : frame) : hole ? CityCanvas.AIR : floor);
                    if (edge) {
                        boolean corner = (x == r.x0() || x == r.x1()) && (z == r.z0() || z == r.z1());
                        int top = pen ? y0 + (corner ? 1 : 0) : y0 + h - 2;
                        for (int y = y0; y <= top; y++) {
                            BlockState here = corner ? frame : f == 0 ? wall : upper;
                            if (!corner && !pen && window(b, rooms, x, z, y - y0)) {
                                String outward = x == r.x0() ? "west" : x == r.x1() ? "east" : z == r.z0() ? "north" : "south";
                                here = CityCanvas.with(window, "facing", outward);
                            }
                            c.set(x, y, z, here);
                        }
                    } else if (room(rooms, x, z) == null) {
                        for (int y = y0; y <= y0 + h - 2; y++) {
                            BlockState part = upper;
                            if (y < y0 + 2 && doorway(rooms,x,z)) {
                                Side facing = room(rooms,x+1,z) != null ? Side.EAST : Side.SOUTH;
                                part = CityCanvas.with(CityCanvas.facing(doorLeaf(sh), facing),
                                        "half", y == y0 ? "lower" : "upper");
                            }
                            c.set(x,y,z,part);
                        }
                    }
                }
            }
            if (ladder != null && f < b.floors() - 1) {
                BlockState l = CityCanvas.facing(Blocks.LADDER.defaultBlockState(), b.front());
                for (int y = y0; y < y0 + h; y++) {
                    c.set(ladder[0], y, ladder[1], l);
                }
            }
        }
        door(b, sh, pen);
        int top = b.floors() * h - 1;
        switch (b.kind().roof()) {
            case "gable", "tent" -> {
                deck(r, top, frame, floor);
                if (c.section != null && !b.seat(s)) {
                    CityRoofs.cover(c, r, top, b.front(), CityRoofs.forWork(c.section, b.kind().id()),
                            CityCanvas.first(sh.roofBlock(), floor), frame);
                } else gable(r, top, CityCanvas.first(sh.roof(), floor), CityCanvas.first(sh.roofBlock(), floor), upper);
            }
            case "crenellated" -> {
                deck(r, top, frame, CityCanvas.first(sh.roofBlock(), floor));
                parapet(r, top + 1, CityCanvas.first(sh.parapet(), wall));
            }
            case "flat" -> deck(r, top, CityCanvas.first(sh.roofBlock(), floor), CityCanvas.first(sh.roofBlock(), floor));
            case "spire" -> {
                deck(r, top, frame, CityCanvas.first(sh.roofBlock(), floor));
                parapet(r, top + 1, CityCanvas.first(sh.parapet(), wall));
                spire(r, top + 1, CityCanvas.first(sh.roof(), floor), CityCanvas.first(sh.roofBlock(), floor), frame);
            }
            case "dome" -> dome(r, top, CityCanvas.first(sh.roofBlock(), floor), window, frame);
            default -> {
            }
        }
        if (!pen) {
            porchLamp(b);
        }
    }

    // ---- storeys -------------------------------------------------------------------------------------------------

    static List<Room> rooms(Building b, int floor) {
        return b.rooms().stream().filter(r -> r.floor() == floor).toList();
    }

    static Room room(List<Room> rooms, int x, int z) {
        for (Room r : rooms) {
            if (r.area().contains(x, z)) {
                return r;
            }
        }
        return null;
    }

    private static boolean doorway(List<Room> rooms, int x, int z) {
        for (Room r : rooms) {
            for (int[] d : r.doorways()) {
                if (d[0] == x && d[1] == z) {
                    return true;
                }
            }
        }
        return false;
    }

    private static int[] ladder(Building b) {
        for (Room r : b.rooms()) {
            if (r.hasLadder()) {
                return new int[] {r.ladderX(), r.ladderZ()};
            }
        }
        return null;
    }

    /** A window every third cell along a wall where a room (not a partition, not the door) lies inside. */
    private static boolean window(Building b, List<Room> rooms, int x, int z, int dy) {
        if (dy != 1 && !(dy == 2 && b.height() >= 5)) {
            return false;
        }
        if (Math.abs(x - b.doorX()) + Math.abs(z - b.doorZ()) <= 1) {
            return false;
        }
        Rect r = b.rect();
        boolean ns = z == r.z0() || z == r.z1();
        int along = ns ? x - r.x0() : z - r.z0();
        if (along % 3 != 2) {
            return false;
        }
        int ix = x == r.x0() ? x + 1 : x == r.x1() ? x - 1 : x;
        int iz = z == r.z0() ? z + 1 : z == r.z1() ? z - 1 : z;
        return room(rooms, ix, iz) != null;
    }

    private static BlockState doorLeaf(Shell sh) {
        BlockState d = CityCanvas.first(sh.door(), Blocks.SPRUCE_DOOR.defaultBlockState());
        return d.getBlock() instanceof net.minecraft.world.level.block.DoorBlock ? d : Blocks.SPRUCE_DOOR.defaultBlockState();
    }

    private void door(Building b, Shell sh, boolean pen) {
        BlockState d = pen ? CityCanvas.first(sh.door(), CityCanvas.AIR) : doorLeaf(sh);
        Side out = b.front();
        if (d.isAir() || pen) {
            c.set(b.doorX(), 0, b.doorZ(), pen ? CityCanvas.facing(d, out) : CityCanvas.AIR);
            c.set(b.doorX(), 1, b.doorZ(), CityCanvas.AIR);
            return;
        }
        BlockState lower = CityCanvas.with(CityCanvas.facing(d, out.opposite()), "half", "lower");
        c.set(b.doorX(), 0, b.doorZ(), lower);
        c.set(b.doorX(), 1, b.doorZ(), CityCanvas.with(lower, "half", "upper"));
    }

    /** A wall lamp beside the front door, outside. */
    private void porchLamp(Building b) {
        Side out = b.front();
        Side lateral = out.clockwise();
        int x = b.doorX() + out.dx + lateral.dx;
        int z = b.doorZ() + out.dz + lateral.dz;
        BlockState lamp = c.decor(palette, "lamp_wall", out, c.rnd(x, 2, z));
        if (lamp != null && c.get(x, 2, z).isAir()) {
            c.set(x, 2, z, lamp);
        }
    }

    // ---- roofs ---------------------------------------------------------------------------------------------------

    /** The top storey's ceiling: band on the walls, deck within. */
    private void deck(Rect r, int y, BlockState band, BlockState deck) {
        for (int x = r.x0(); x <= r.x1(); x++) {
            for (int z = r.z0(); z <= r.z1(); z++) {
                c.set(x, y, z, r.edge(x, z) ? band : deck);
            }
        }
    }

    private void parapet(Rect r, int y, BlockState p) {
        for (int x = r.x0(); x <= r.x1(); x++) {
            for (int z = r.z0(); z <= r.z1(); z++) {
                if (r.edge(x, z)) {
                    c.set(x, y, z, p);
                }
            }
        }
    }

    /**
     * A gable along the longer side: stairs climb from an eave a block outside each long wall to the ridge, the
     * gable ends are walled in upper, and an odd span is capped with the roof block.
     */
    private void gable(Rect r, int yb, BlockState stair, BlockState ridge, BlockState gableEnd) {
        boolean alongX = r.w() >= r.d();
        int a0 = alongX ? r.z0() : r.x0();
        int a1 = alongX ? r.z1() : r.x1();
        int l0 = (alongX ? r.x0() : r.z0()) - 1;
        int l1 = (alongX ? r.x1() : r.z1()) + 1;
        Side up = alongX ? Side.SOUTH : Side.EAST;
        for (int i = 0; ; i++) {
            int lo = a0 - 1 + i;
            int hi = a1 + 1 - i;
            if (lo > hi) {
                return;
            }
            int y = yb + i;
            for (int l = l0; l <= l1; l++) {
                if (lo == hi) {
                    put(alongX, l, y, lo, ridge);
                } else {
                    put(alongX, l, y, lo, CityCanvas.facing(stair, up));
                    put(alongX, l, y, hi, CityCanvas.facing(stair, up.opposite()));
                }
            }
            for (int a = lo + 1; a <= hi - 1 && i > 0; a++) {
                put(alongX, l0 + 1, y, a, gableEnd);
                put(alongX, l1 - 1, y, a, gableEnd);
            }
            if (hi - lo <= 1) {
                return;
            }
        }
    }

    private void put(boolean alongX, int l, int y, int a, BlockState s) {
        if (alongX) {
            c.set(l, y, a, s);
        } else {
            c.set(a, y, l, s);
        }
    }

    /** A steep spire inside the parapet: each ring a course of roof block under a course of stairs, a frame pinnacle. */
    private void spire(Rect r, int y, BlockState stair, BlockState solid, BlockState pinnacle) {
        Rect ring = r.inset(2);
        int k = 0;
        while (ring != null && ring.w() > 2 && ring.d() > 2) {
            for (int x = ring.x0(); x <= ring.x1(); x++) {
                for (int z = ring.z0(); z <= ring.z1(); z++) {
                    if (ring.edge(x, z)) {
                        c.set(x, y + 2 * k, z, solid);
                        c.set(x, y + 2 * k + 1, z, CityCanvas.facing(stair, Side.toward(ring.x0() + ring.x1() - 2 * x, ring.z0() + ring.z1() - 2 * z)));
                    }
                }
            }
            ring = ring.inset(1);
            k++;
        }
        int cx = r.cx();
        int cz = r.cz();
        for (int i = 0; i < 4; i++) {
            c.set(cx, y + 2 * k + i, cz, i == 3 ? solid : pinnacle);
        }
    }

    /**
     * A dome on the walls, a hemisphere's shell in the roof block over the top storey (no ceiling: the room looks up
     * into it), with a slit of window glass up its southern side, the observing slit.
     */
    private void dome(Rect r, int yb, BlockState shell, BlockState slit, BlockState band) {
        double cx = (r.x0() + r.x1()) / 2.0;
        double cz = (r.z0() + r.z1()) / 2.0;
        double rad = Math.min(r.w(), r.d()) / 2.0;
        for (int dy = 0; dy <= (int) Math.ceil(rad); dy++) {
            double rr = Math.sqrt(Math.max(0, rad * rad - dy * dy));
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    double d = Math.hypot(x - cx, z - cz);
                    boolean ring = dy == 0 ? d > rad - 1.5 : d <= rr + 0.5 && d > rr - 1.0;
                    if (dy > 0 && rr < 1 && d <= 0.75) {
                        ring = true; // the crown
                    }
                    if (ring) {
                        boolean inSlit = dy > 0 && Math.abs(x - cx) < 1 && z > cz;
                        c.set(x, yb + dy, z, dy == 0 && r.edge(x, z) ? band : inSlit ? slit : shell);
                    }
                }
            }
        }
    }
}
