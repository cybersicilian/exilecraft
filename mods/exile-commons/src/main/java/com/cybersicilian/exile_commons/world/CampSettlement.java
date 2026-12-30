package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.FoundingCrew;
import com.cybersicilian.exile_commons.town.RoomVerbs;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;

/** A signed migration order. Reserve a surveyed public bunk, settle the existing camper first, then feed arrivals. */
public final class CampSettlement {
    private CampSettlement() {}

    /** Do not count a private house or a bed in another town as a place we may offer. */
    private static boolean lodge(SettlementData.Town town, BlockPos p) {
        return town.placedRooms.stream().anyMatch(r -> r.freeBed() && r.owner() == null && r.holds(p)
                && RoomVerbs.lodges(RoomType.byId(r.type())));
    }

    private static void assigned(SettlementData.Town town) {
        var s = town.settlement;
        s.freeBeds = Math.max(0, s.freeBeds - 1);
        s.freeBedrooms = Math.max(0, s.freeBedrooms - 1);
    }

    /** Only touched, public food in the same town can be offered. Same-thread preview and extraction, single stack. */
    public static int food(ServerLevel level, SettlementData.Town town) {
        return ExileServices.stockpiles().takeFixedNear(level, town.center, range(town), CampInvitations::plainMeal,
                FoundingCrew.LIMIT * FoundingCrew.MEALS, true).getCount();
    }

    private static int range(SettlementData.Town town) {
        // A square completely inside the town, including the roped yards. Never pass a settlement boundary.
        return Math.min(32, (int) (town.radius() / Math.sqrt(2)));
    }

    /** At most one move per check. No dawn catch-up and no invites into unloaded ground. */
    static boolean welcome(ServerLevel level, SettlementData.Town town) {
        var s = town.settlement;
        if (!s.crew.homestead() || !s.crew.active() || !CampInvitations.stands(level, town)
                || town.placedRooms.stream().noneMatch(r -> r.freeBed() && RoomVerbs.lodges(RoomType.byId(r.type()))))
            return false;
        var camper = s.people.stream().filter(p -> s.crew.holds(p.id) && p.post == null && p.bed == null)
                .findFirst().orElse(null);
        if (camper == null && (s.crew.places(s) == 0 || CampInvitations.landing(level, town.center) == null)) return false;
        if (camper != null && !(level.getEntity(camper.id) instanceof TownspersonEntity)) return false;
        var poi = level.getPoiManager();
        var at = poi.getInRange(h -> h.is(PoiTypes.HOME), town.center, town.radius(), PoiManager.Occupancy.HAS_SPACE)
                .map(PoiRecord::getPos).filter(p -> lodge(town, p) && CampInvitations.spare(level, town, p))
                .min(Comparator.<BlockPos>comparingDouble(town.center::distSqr).thenComparingLong(BlockPos::asLong))
                .orElse(null);
        if (at == null || camper == null && food(level, town) < FoundingCrew.MEALS) return false;
        if (poi.take(h -> h.is(PoiTypes.HOME), (h, p) -> p.equals(at), at, 1).isEmpty()) return false;
        if (camper != null) {
            ((TownspersonEntity) level.getEntity(camper.id)).setBed(at);
            assigned(town);
            return true;
        }
        long revision = s.crew.revision();
        UUID id = UUID.randomUUID();
        var stores = ExileServices.stockpiles();
        var paid = stores.takeFixedNear(level, town.center, range(town), CampInvitations::plainMeal, FoundingCrew.MEALS, false);
        if (paid.getCount() != FoundingCrew.MEALS || !s.crew.admit(s, id, at.asLong(), revision)) {
            poi.release(at);
            if (!paid.isEmpty()) {
                var rest = stores.putFixedNear(level, town.center, range(town), paid, false);
                if (!rest.isEmpty()) net.minecraft.world.level.block.Block.popResource(level, town.center.above(), rest);
            }
            return false;
        }
        assigned(town);
        TownEvents.arrived(s, s.person(id).orElseThrow());
        return true;
    }
}
