package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.RoomScan;
import com.cybersicilian.exile.rules.RoomSummary;
import com.cybersicilian.exile.rules.growth.Commission;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomTypeRules;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_core.world.LevelBlockGrid;
import com.cybersicilian.exile_core.world.RoomSummaries;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.Map;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * A commissioned building gives its trades a place (docs/commissions.md, #3619): one planned building of each kind
 * (the fixtures in {@code structure/commission_test/}, made by the pack's Wayworks helper in the crown tradition at
 * 11 by 9) is stood in a town as that town's finished commission and the town's rooms are read again; the town must
 * have gained the work room of every trade the kind houses, a bedroom for a cottage and a storehouse for a
 * storehouse. The planner furnishes a building as one great room that reads by its commonest furniture (a smithy as
 * an apothecary, a bakehouse as a library), so the town goes by what it commissioned ({@code CommonsDeeds}); the
 * helper's {@code FITTINGS} add what a room rule asks for. A failure lists each kind with its rooms as the furniture
 * alone reads them. The inn is read only where the bar's mod is loaded.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class CommissionRoomsGameTest {
    private CommissionRoomsGameTest() {
    }

    @GameTest(template = "field", timeoutTicks = 200, batch = "commission_rooms")
    public static void everyCommissionedKindScansAsItsTradesWorkRoom(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        BlockPos lo = new BlockPos(0, -2, -2), hi = new BlockPos(34, 16, 16);
        com.cybersicilian.exile_core.gametest.Arena.forceLoad(h, lo, hi);
        RaiseGameTest.ownGround(h, lo, hi);
        BlockPos hall = h.absolutePos(new BlockPos(6, 2, 6));
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town town = data.found(level, hall, "Outlineham");
        TownBuilds.Town builds = TownBuilds.get(level).town(town.settlement.id);
        builds.growth.noProjectsUntil = Long.MAX_VALUE;
        TownTemplates kept = TownTemplates.get(level);
        List<String> wrong = new ArrayList<>();
        try {
            RaiseGameTest.loadTown(level, hall);
            for (Commission.Kind kind : Commissions.KINDS) {
                // An inn's bar, tables and chairs are other mods' blocks: without them no room can read as a tavern.
                if (kind.id().equals("inn") && !BuiltInRegistries.BLOCK.containsKey(ResourceLocation.parse("brewery:bar_counter"))) continue;
                for (int x = 14; x <= 32; x++) {
                    for (int z = -1; z <= 15; z++) {
                        for (int y = 0; y <= 16; y++) h.setBlock(x, y, z, y == 0 ? Blocks.STONE : y == 1 ? Blocks.DIRT : Blocks.AIR);
                    }
                }
                ResourceLocation fixture = ExileCommand.id("commission_test/" + kind.id());
                Optional<StructureTemplate> plan = level.getStructureManager().get(fixture);
                if (plan.isEmpty()) {
                    wrong.add(kind.id() + ": no fixture");
                    continue;
                }
                Map<RoomType, Integer> before = read(level, town);
                BlockPos at = h.absolutePos(new BlockPos(16, 1, 1));       // its floor replaces the topsoil
                plan.get().placeInWorld(level, at, at, new StructurePlaceSettings(), level.random, 2);
                Blueprint bp = kept.commission(town.settlement.id, fixture, new BlockPos(plan.get().getSize()), 0, kind.id(), kind.trades(), Optional.empty());
                builds.sites.put("test", new TownBuilds.Site("test", bp.id(), "commissioned", at, Rotation.NONE, 0, true));
                Map<RoomType, Integer> after = read(level, town);
                builds.sites.remove("test");
                List<String> lacking = new ArrayList<>();
                if (kind.home() && gained(before, after, RoomType.BEDROOM) <= 0) lacking.add("bedroom");
                if (kind.store() && gained(before, after, RoomType.STOREHOUSE) <= 0) lacking.add("storehouse");
                for (String trade : kind.trades()) {
                    Profession job = DailyTick.professions.get(trade);
                    if (job != null && gained(before, after, job.workRoom()) <= 0) lacking.add(trade + " wants " + job.workRoom().id());
                }
                if (!lacking.isEmpty()) wrong.add(kind.id() + " lacks " + lacking + "; by furniture alone: " + rooms(level, at, plan.get().getSize()));
            }
        } finally {
            builds.sites.remove("test");
            data.forget(town.settlement.id);
        }
        if (!wrong.isEmpty()) h.fail("commissioned kinds that give their trades no place:\n  " + String.join("\n  ", wrong));
        h.succeed();
    }

    private static Map<RoomType, Integer> read(ServerLevel level, SettlementData.Town town) {
        TownRooms.clearCache();
        TownRooms.refresh(level, town);
        return new EnumMap<>(town.settlement.rooms);
    }

    private static int gained(Map<RoomType, Integer> before, Map<RoomType, Integer> after, RoomType type) {
        return after.getOrDefault(type, 0) - before.getOrDefault(type, 0);
    }

    /** Every enclosed room with a cell in the building's box, a line each: its type by furniture, and the furniture. */
    private static List<String> rooms(ServerLevel level, BlockPos at, Vec3i size) {
        LevelBlockGrid grid = new LevelBlockGrid(level);
        Set<Pos> seen = new HashSet<>();
        List<String> lines = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(1, 1, 1), at.offset(size.getX() - 2, size.getY() - 2, size.getZ() - 2))) {
            Pos cell = new Pos(p.getX(), p.getY(), p.getZ());
            if (seen.contains(cell) || !level.getBlockState(p).isAir() || level.getBlockState(p.below()).isAir()) continue;
            RoomScan.Room room = RoomScan.scan(grid, cell, RoomScan.DEFAULT_MAX_VOLUME);
            seen.addAll(room.interior());
            seen.add(cell);
            if (!room.enclosed()) continue;
            RoomSummary summary = RoomSummaries.of(level, room);
            RoomType type = RoomTypeRules.classify(summary).best();
            lines.add(type.id() + " (" + summary.volume() + " cells) " + summary.furniture() + " work " + summary.workBlocks());
        }
        return lines;
    }
}
