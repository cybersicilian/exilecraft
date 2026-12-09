package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.logic.Territory;
import com.cybersicilian.exile_commons.town.TownDistricts;
import com.cybersicilian.exile_commons.world.SettlementData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Districts painted from the post (#2442; docs/plans/districts.md § 8 D0): a painted district is in the towns' save
 * and loads back as it was, and a cell off the town's land is refused. With Commons loaded.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class ZoningGameTest {
    private ZoningGameTest() {}

    private static BlockPos town(GameTestHelper h, String name) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        ServerLevel level = h.getLevel();
        return SettlementData.get(level.getServer()).found(level, h.absolutePos(new BlockPos(6, 1, 6)), name).center;
    }

    @GameTest(template = "field")
    public static void aPaintedDistrictSurvivesASaveAndLoad(GameTestHelper h) {
        BlockPos hall = town(h, "Plotford");
        ServerLevel level = h.getLevel();
        Districts book = CommonsDistricts.of(level, hall).orElseThrow().districts();
        Districts.District lot = book.paint(DistrictKind.WOODLOT, hall.getX() + 20, hall.getZ() - 2, hall.getX() + 24, hall.getZ() + 2,
                (x, z) -> true, hall.getX(), hall.getZ()).orElseThrow();
        CompoundTag saved = SettlementData.get(level.getServer()).save(new CompoundTag(), level.registryAccess());
        Districts back = new Districts();
        for (Tag raw : saved.getList("towns", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) raw;
            if (t.getLong("center") == hall.asLong()) TownDistricts.load(t.getList("districts", Tag.TAG_COMPOUND), back);
        }
        Districts.District loaded = back.get(lot.id).orElse(null);
        if (loaded == null) h.fail("the woodlot should be in the save");
        if (loaded.kind != DistrictKind.WOODLOT || !loaded.name().equals(lot.name())) h.fail("it should load as it was, got " + loaded.name());
        if (loaded.cells.size() != 25 || !loaded.cells.contains(hall.getX() + 22, hall.getZ())) h.fail("its cells should load as painted");
        h.succeed();
    }

    @GameTest(template = "field")
    public static void aCellOffTheTownsLandIsRefused(GameTestHelper h) {
        BlockPos hall = town(h, "Edgemoor");
        ServerLevel level = h.getLevel();
        Territory land = CommonsPosts.territory(level, hall).orElseThrow();
        Districts.Ground ground = Zoning.ground(land, Vec3.atCenterOf(hall).add(0, 20, 0), 400);
        Districts book = CommonsDistricts.of(level, hall).orElseThrow().districts();
        int out = land.radius() + 40;
        if (book.paint(DistrictKind.FIELD, hall.getX() + out, hall.getZ(), hall.getX() + out + 3, hall.getZ() + 3, ground,
                hall.getX(), hall.getZ()).isPresent()) h.fail("ground off the town's land should be refused");
        if (book.paint(DistrictKind.FIELD, hall.getX() + 2, hall.getZ() + 2, hall.getX() + 4, hall.getZ() + 4, ground,
                hall.getX(), hall.getZ()).isEmpty()) h.fail("the town's own ground should paint");
        h.succeed();
    }
}
