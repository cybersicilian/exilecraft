package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_wilderness.entity.WildEntities;
import com.cybersicilian.exile_wilderness.entity.sea.SeaCreature;
import com.cybersicilian.exile_wilderness.world.sea.Fathom;
import com.cybersicilian.exile_wilderness.world.tread.FloorRoute;
import com.cybersicilian.exile_wilderness.world.tread.TreadFloor;
import com.cybersicilian.exile_wilderness.world.tread.TreadRoutes;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** Materializes a single persistent trader and pack crab for each finished road. */
final class TreadCaravans {
    private static final int EVERY = 200;
    private TreadCaravans() {}

    static UUID identity(ServerLevel level, TreadRoutes.Road road, String role) {
        String name = level.dimension().location() + ":tread:" + TreadRoutes.key(road.from(), road.to()) + ":" + role;
        return UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8));
    }

    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !level.dimension().equals(Fathom.LEVEL)
                || level.players().isEmpty() || level.getGameTime() % EVERY != 0) return;
        TreadRoutes ledger = TreadRoutes.get(level);
        List<TreadRoutes.Road> roads = ledger.roads();
        if (roads.isEmpty()) return;
        TreadRoutes.Road road = roads.get((int) Math.floorMod(level.getGameTime() / EVERY, roads.size()));
        if (!ledger.built(road) || ledger.hasCaravan(road)) return;
        BlockPos at = road.points().get(0);
        if (!level.hasChunk(at.getX() >> 4, at.getZ() >> 4) || !level.isPositionEntityTicking(at)) return;
        TreadFloor floor = new TreadFloor(level, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE);
        var point = new FloorRoute.Point(at.getX(), at.getY(), at.getZ());
        if (floor.check(point, point) != FloorRoute.Cell.OPEN) return;
        UUID id = identity(level, road, "trader");
        if (level.getEntity(id) != null) { ledger.markCaravan(road); return; }
        TreadTrader trader = RoadsInit.TREAD_TRADER.get().create(level);
        if (trader == null) return;
        trader.setUUID(id);
        trader.bind(road);
        trader.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        trader.setCustomName(Component.literal(ledger.stations().getOrDefault(road.from().asLong(), "Tread") + " Trader"));
        trader.setPersistenceRequired();
        if (!level.addFreshEntity(trader)) return;
        ledger.markCaravan(road); // saved entity keeps its own offers and position when its chunk unloads
        BlockPos crabAt = crabSite(floor, at);
        if (crabAt == null) return;
        SeaCreature crab = WildEntities.SEA_CREATURES.get(SeaCreature.Kind.PACK_CRAB).get().create(level);
        if (crab == null) return;
        crab.setUUID(identity(level, road, "crab"));
        crab.moveTo(crabAt.getX() + 0.5, crabAt.getY(), crabAt.getZ() + 0.5, 0, 0);
        crab.setPersistenceRequired();
        if (level.addFreshEntity(crab)) crab.setLeashedTo(trader, true);
    }

    /** A 1.6-block-wide crab needs a clear footprint; never force a chunk to make one. */
    private static BlockPos crabSite(TreadFloor floor, BlockPos near) {
        for (BlockPos center : List.of(near.east(2), near.west(2), near.north(2), near.south(2))) {
            boolean clear = true;
            for (int dx = -1; dx <= 1 && clear; dx++) for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = center.offset(dx, 0, dz);
                var at = new FloorRoute.Point(p.getX(), p.getY(), p.getZ());
                if (floor.check(at, at) != FloorRoute.Cell.OPEN) { clear = false; break; }
            }
            if (clear) return center;
        }
        return null;
    }
}
