package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.CleanRoom;
import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile.rules.RoomTraits;
import com.cybersicilian.exile.rules.Spoilage;
import java.util.Set;
import net.minecraft.core.BlockPos;

/**
 * Core's room traits ({@link RoomTraits}), each from the system that already judges it, so the room typer can name a
 * greenhouse, a clean room or a cold store without knowing their rules: a room that passes the grow room's LIT test,
 * one the clean room passes (only where it has an air filter), and one whose climate keeps food as a cellar, icebox or
 * cold room does. Workroom families, hives, animals and shape are read in {@link RoomSummaries#of} itself.
 */
public final class CoreRoomTraits {
    private CoreRoomTraits() {}

    public static void init() {
        RoomSummaries.trait((level, room, s, out) -> {
            if (s.climate().lamps() > 0 && GrowRoom.judge(s, Set.of(GrowRoom.Test.LIT), GrowRooms.INSTANCE.spec(),
                    CleanRooms.INSTANCE.spec()).passes()) out.put(RoomTraits.GROW_LIT, 1);
        });
        RoomSummaries.trait((level, room, s, out) -> {
            CleanRoom.Spec spec = CleanRooms.INSTANCE.spec();
            if (s.hints().getOrDefault(spec.filterHint(), 0) > 0 && CleanRoom.judge(s, spec).clean()) out.put(RoomTraits.CLEAN, 1);
        });
        RoomSummaries.trait((level, room, s, out) -> {
            if (room.interior().isEmpty()) return;
            Pos p = room.interior().iterator().next();
            BlockPos at = new BlockPos(p.x(), p.y(), p.z());
            Spoilage.Storage keeps = RoomClimate.read(s.climate(), RoomClimates.outdoor(level, at), RoomClimates.sunNow(level, at)).storage();
            if (keeps == Spoilage.Storage.CELLAR || keeps == Spoilage.Storage.ICEBOX || keeps == Spoilage.Storage.COLD_ROOM) {
                out.put(RoomTraits.COLD_STORE, 1);
            }
        });
    }
}
