package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A commissioned building gives its trades a place (docs/commissions.md, #3619): one planned building of each kind
 * (the fixtures in {@code structure/commission_test/}, made by the pack's Wayworks helper in the crown tradition at
 * 11 by 9) is stood in a town, the town's rooms are read, and every trade the kind houses must find its work room; a
 * cottage must give a bedroom and a storehouse a storehouse. A failure lists each kind with the rooms it was read as.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CommissionRoomsGameTest {
    private CommissionRoomsGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 200, batch = "commission_rooms")
    public static void everyCommissionedKindScansAsItsTradesWorkRoom(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos a = new BlockPos(0, -2, -2), b = new BlockPos(34, 16, 16);
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, a, b);
        RaiseGameTest.ownGround(h, a, b);
        BlockPos hall = h.absolutePos(new BlockPos(6, 2, 6));
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town town = data.found(level, hall, "Outlineham");
        List<String> wrong = new ArrayList<>();
        try {
            RaiseGameTest.loadTown(level, hall);
            for (Commission.Kind kind : Commissions.KINDS) {
                for (int x = 14; x <= 32; x++) {
                    for (int z = -1; z <= 15; z++) {
                        for (int y = 0; y <= 16; y++) h.setBlock(x, y, z, y == 0 ? Blocks.STONE : y == 1 ? Blocks.DIRT : Blocks.AIR);
                    }
                }
                Optional<StructureTemplate> plan = level.getStructureManager().get(ExileCommand.id("commission_test/" + kind.id()));
                if (plan.isEmpty()) {
                    wrong.add(kind.id() + ": no fixture");
                    continue;
                }
                BlockPos at = h.absolutePos(new BlockPos(16, 1, 1));       // its floor replaces the topsoil
                plan.get().placeInWorld(level, at, at, new StructurePlaceSettings(), level.random, 2);
                TownRooms.clearCache();
                TownRooms.refresh(level, town);
                Map<RoomType, Integer> rooms = town.settlement.rooms;
                List<String> lacking = new ArrayList<>();
                if (kind.home() && rooms.getOrDefault(RoomType.BEDROOM, 0) <= 0) lacking.add("bedroom");
                if (kind.store() && rooms.getOrDefault(RoomType.STOREHOUSE, 0) <= 0) lacking.add("storehouse");
                for (String trade : kind.trades()) {
                    Profession job = DailyTick.professions.get(trade);
                    if (job != null && rooms.getOrDefault(job.workRoom(), 0) <= 0) lacking.add(trade + " wants " + job.workRoom().id());
                }
                if (!lacking.isEmpty()) wrong.add(kind.id() + " read as " + rooms + ", lacking " + lacking);
            }
        } finally {
            data.forget(town.settlement.id);
        }
        if (!wrong.isEmpty()) h.fail("commissioned kinds that give their trades no place:\n  " + String.join("\n  ", wrong));
        h.succeed();
    }
}
