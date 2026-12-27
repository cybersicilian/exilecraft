package com.cybersicilian.exile_wilderness.world.tread;

import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Installs each road point at most once when its real floor is available. */
public final class TreadBuilder {
    private static final int EVERY = 20, BATCH = 32;
    private static final Map<ServerLevel, Cursor> CURSORS = new WeakHashMap<>();
    private TreadBuilder() {}
    public static void onServerStopped() { CURSORS.clear(); }
    private static final class Cursor { int road, point; }

    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Fathom.LEVEL)) return;
        if (level.players().isEmpty()) { CURSORS.remove(level); return; }
        if (level.getGameTime() % EVERY != 0) return;
        TreadRoutes ledger = TreadRoutes.get(level);
        List<TreadRoutes.Road> roads = ledger.roads();
        if (roads.isEmpty()) return;
        Cursor cursor = CURSORS.computeIfAbsent(level, ignored -> new Cursor());
        TreadFloor floor = new TreadFloor(level, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE);
        for (int count = 0; count < BATCH; count++) {
            cursor.road = Math.floorMod(cursor.road, roads.size());
            TreadRoutes.Road road = roads.get(cursor.road);
            if (cursor.point >= road.points().size()) { cursor.road++; cursor.point = 0; continue; }
            int i = cursor.point++;
            if (!ledger.installed(road, i) && install(level, floor, road.points(), i)) ledger.markInstalled(road, i);
        }
    }

    static boolean install(ServerLevel level, TreadFloor floor, List<BlockPos> path, int index) {
        // Block type and terrain shape cannot establish who placed a block. Existing worlds
        // have no trustworthy provenance ledger, so even natural-looking floor and water
        // must remain untouched. Leave the route point uninstalled for future reconciliation.
        return false;
    }
}
