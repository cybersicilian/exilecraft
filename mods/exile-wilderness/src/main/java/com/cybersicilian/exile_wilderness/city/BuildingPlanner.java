package com.cybersicilian.exile_wilderness.city;

import com.cybersicilian.exile_wilderness.city.CityPlan.Room;
import com.cybersicilian.exile_wilderness.city.CityStyle.BuildingKind;
import com.cybersicilian.exile_wilderness.city.CityStyle.RoomTemplate;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Splits a building into rooms: on each storey, its rooms side by side along the building's long axis, a partition
 * wall between each pair with a doorway in its middle; the front door opens into whichever ground-floor room it
 * reaches; a ladder in one back corner climbs every storey through a hole in each floor.
 */
public final class BuildingPlanner {
    /** Narrowest a room may be along the split. */
    static final int MIN_ROOM = 3;

    private BuildingPlanner() {
    }

    public static List<Room> rooms(CityStyle style, BuildingKind kind, Rect rect, Side front, int doorX, int doorZ,
                                   int floors, Random rnd) {
        Rect in = rect.inset(1);
        List<Room> out = new ArrayList<>();
        if (in == null || in.w() < MIN_ROOM || in.d() < MIN_ROOM) {
            return out;
        }
        boolean alongX = in.w() >= in.d();
        // The ladder: the back corner at the low end of the long axis, which the first room on every storey holds.
        Side back = front.opposite();
        int lx = alongX ? in.x0() : (back == Side.EAST ? in.x1() : in.x0());
        int lz = alongX ? (back == Side.SOUTH ? in.z1() : in.z0()) : in.z0();
        boolean ladder = floors > 1;
        for (int f = 0; f < floors; f++) {
            List<String> names = new ArrayList<>(kind.roomsOn(f));
            int length = alongX ? in.w() : in.d();
            while (names.size() > 1 && length - (names.size() - 1) < MIN_ROOM * names.size()) {
                names.remove(names.size() - 1);
            }
            if (names.isEmpty()) {
                continue;
            }
            double total = names.stream().mapToDouble(n -> style.rooms().get(n).share()).sum();
            int usable = length - (names.size() - 1);
            int start = alongX ? in.x0() : in.z0();
            List<Rect> parts = new ArrayList<>();
            for (int i = 0; i < names.size(); i++) {
                int size = i == names.size() - 1 ? (alongX ? in.x1() : in.z1()) - start + 1
                        : Math.max(MIN_ROOM, (int) Math.round(usable * style.rooms().get(names.get(i)).share() / total));
                int remainingMin = (names.size() - 1 - i) * (MIN_ROOM + 1);
                size = Math.min(size, (alongX ? in.x1() : in.z1()) - start + 1 - remainingMin);
                parts.add(alongX ? new Rect(start, in.z0(), start + size - 1, in.z1()) : new Rect(in.x0(), start, in.x1(), start + size - 1));
                start += size + 1;
            }
            if (f == 0) {
                clearDoor(parts, alongX ? doorX : doorZ, alongX);
            }
            int airHeight = kind.height() - 1;
            for (int i = 0; i < parts.size(); i++) {
                Rect area = parts.get(i);
                List<int[]> doorways = new ArrayList<>();
                if (f == 0 && touches(area, doorX, doorZ)) {
                    doorways.add(new int[] {doorX, doorZ});
                }
                if (i > 0) {
                    doorways.add(partitionDoor(parts.get(i - 1), area, alongX));
                }
                if (i < parts.size() - 1) {
                    doorways.add(partitionDoor(area, parts.get(i + 1), alongX));
                }
                boolean hasLadder = ladder && area.contains(lx, lz);
                RoomTemplate t = style.rooms().get(names.get(i));
                List<CityPlan.Fit> fits = Furnisher.furnish(t, area, doorways, hasLadder ? new int[] {lx, lz} : null,
                        airHeight, rnd);
                out.add(new Room(out.size(), names.get(i), f, area, airHeight, List.copyOf(doorways), fits,
                        hasLadder ? lx : Integer.MIN_VALUE, hasLadder ? lz : Integer.MIN_VALUE));
            }
        }
        return out;
    }

    /** Moves any partition that would meet the front wall at the door one cell aside, so the door opens on a room. */
    static void clearDoor(List<Rect> parts, int door, boolean alongX) {
        for (int i = 0; i + 1 < parts.size(); i++) {
            Rect a = parts.get(i);
            Rect b = parts.get(i + 1);
            int wall = alongX ? a.x1() + 1 : a.z1() + 1;
            if (wall != door) {
                continue;
            }
            int shift = (alongX ? a.w() : a.d()) > MIN_ROOM ? -1 : 1;
            if (alongX) {
                parts.set(i, new Rect(a.x0(), a.z0(), a.x1() + shift, a.z1()));
                parts.set(i + 1, new Rect(b.x0() + shift, b.z0(), b.x1(), b.z1()));
            } else {
                parts.set(i, new Rect(a.x0(), a.z0(), a.x1(), a.z1() + shift));
                parts.set(i + 1, new Rect(b.x0(), b.z0() + shift, b.x1(), b.z1()));
            }
        }
    }

    /** Whether a wall cell (x, z) borders the area. */
    static boolean touches(Rect area, int x, int z) {
        return !area.contains(x, z) && area.grow(1).contains(x, z)
                && (x >= area.x0() && x <= area.x1() || z >= area.z0() && z <= area.z1());
    }

    /** The doorway in the partition between two neighbouring parts: the wall cell midway along it. */
    static int[] partitionDoor(Rect a, Rect b, boolean alongX) {
        return alongX ? new int[] {a.x1() + 1, a.cz()} : new int[] {a.cx(), a.z1() + 1};
    }
}
