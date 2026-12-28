package com.cybersicilian.exile_core.ledger.client;

import com.cybersicilian.exile.rules.RoomFloors;
import com.cybersicilian.exile.rules.Storeys;
import com.cybersicilian.exile_core.house.HouseData;
import com.cybersicilian.exile_core.house.RoomLevels;
import com.cybersicilian.exile_core.ledger.LedgerView;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The home's floors sorted into storeys, each a sheet of the plan; a room with a stair or a hall in it is on several. */
final class HomeLevels {
    /** One floor cell: the room it is in, its height in half blocks, and what it is. */
    record Cell(int room, int height, RoomFloors.Kind kind) {}

    /** One storey: its floors by packed cell, its ladders, and the cells open to the storey below. */
    record Sheet(Map<Integer, Cell> floors, Set<Integer> ladders, Map<Integer, Integer> open) {}

    private static LedgerView.Home read;
    private static HomeLevels of;

    static void clear() {
        read = null;
        of = null;
    }

    final Storeys storeys;
    private final List<Sheet> sheets = new ArrayList<>();
    private final int[][] area;

    /** The home's levels, read once for each time the book opens. */
    static HomeLevels of(LedgerView.Home h) {
        if (read != h) {
            of = new HomeLevels(h);
            read = h;
        }
        return of;
    }

    private HomeLevels(LedgerView.Home h) {
        List<RoomLevels> rooms = new ArrayList<>();
        Map<Integer, Integer> lying = new HashMap<>();
        for (LedgerView.HomeRoom r : h.rooms()) {
            RoomLevels l = levels(r.room());
            rooms.add(l);
            for (int i = 0; i < l.size(); i++) if (l.kind(i) == RoomFloors.Kind.FLOOR) lying.merge(l.height(i), 1, Integer::sum);
        }
        storeys = Storeys.of(lying);
        area = new int[rooms.size()][storeys.count()];
        for (int s = 0; s < storeys.count(); s++) sheets.add(sheet(rooms, s));
    }

    /** A room last scanned before floors were read: its plan, all at one height. */
    private static RoomLevels levels(HouseData.Room r) {
        if (r.levels().size() > 0 || r.bounds().length < 6) return r.levels();
        int[] floors = new int[r.plan().length];
        java.util.Arrays.fill(floors, 2 * r.bounds()[1] << 14 | (r.bounds()[4] - r.bounds()[1] + 1) << 4);
        return new RoomLevels(r.plan(), floors);
    }

    private Sheet sheet(List<RoomLevels> rooms, int s) {
        int main = storeys.mains()[s];
        Sheet out = new Sheet(new HashMap<>(), new HashSet<>(), new HashMap<>());
        for (int r = 0; r < rooms.size(); r++) {
            RoomLevels l = rooms.get(r);
            for (int i = 0; i < l.size(); i++) {
                int h = l.height(i), top = h + 2 * l.clear(i);
                if (l.kind(i) == RoomFloors.Kind.LADDER) {
                    if (storeys.at(h) == s || h < main && top >= main) out.ladders.add(l.cells()[i]);
                } else if (storeys.at(h) != s) {
                    if (h < main && top >= main + 2) out.open.put(l.cells()[i], r);
                } else {
                    Cell c = new Cell(r, h, l.kind(i));
                    // two floors of one storey over each other: the one nearer the storey's own is drawn
                    out.floors.merge(l.cells()[i], c, (a, b) -> Math.abs(a.height - main) <= Math.abs(b.height - main) ? a : b);
                }
            }
        }
        out.open.keySet().removeAll(out.floors.keySet());
        out.floors.values().forEach(c -> area[c.room][s]++);
        return out;
    }

    Sheet sheet(int storey) { return sheets.get(storey); }

    int top() { return storeys.count() - 1; }

    boolean on(int room, int storey) { return area[room][storey] > 0; }

    /** The storey most of the room's floor is on. */
    int home(int room) {
        int best = 0;
        for (int s = 1; s < storeys.count(); s++) if (area[room][s] > area[room][best]) best = s;
        return best;
    }

    /** The storey that something standing at block height {@code y} is drawn on. */
    int at(int y) { return storeys.at(2 * y); }
}
