package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Real work replaces abstract output (#2453): a farmer in a town whose field real hands worked today makes no daily
 * grain figure; in a town whose field nobody has worked, the farmer keeps the figure (never leave a hole). A smith who
 * worked their town's smithy today (#2467) makes no abstract ingots; a town whose smith worked none keeps the figure.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class RealWorkGameTest {
    private RealWorkGameTest() {
    }

    /** A finished job of one cell on the field. */
    private static final class Done extends DistrictJob {
        Done() {
            units = 1;
        }

        @Override
        BlockPos at() {
            return BlockPos.ZERO;
        }

        @Override
        Stroke stroke(ServerLevel level, PathfinderMob hand) {
            return Stroke.NONE;
        }
    }

    /** A town with a farmhouse, one farmer and a field; {@code worked}: a hand finished a job there today. */
    private static double grain(GameTestHelper h, String name, boolean worked) {
        BlockPos c = h.absolutePos(new BlockPos(worked ? 4 : 8, 1, 6));
        SettlementData data = SettlementData.get(h.getLevel().getServer());
        SettlementData.Town town = data.found(h.getLevel(), c, name);
        try {
            Districts.District field = town.districts.paint(DistrictKind.FIELD, c.getX() - 4, c.getZ() - 4, c.getX() + 4, c.getZ() + 4,
                    (x, z) -> true, c.getX(), c.getZ()).orElseThrow();
            Settlement s = town.settlement;
            s.people.clear();
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = "farmer";
            s.people.add(p);
            s.rooms.put(RoomType.FARMHOUSE, 1);
            if (worked) DistrictYields.record(h.getLevel(), town.center, field, new Done(), UUID.randomUUID());
            return s.step(DailyTick.goods, DailyTick.professions, UUID::randomUUID, Optional::empty).produced().getOrDefault("grain", 0.0);
        } finally {
            data.forget(town.settlement.id);
        }
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aWorkedFieldReplacesTheFarmersGrainFigure(GameTestHelper h) {
        double real = grain(h, "Tilledby", true), figure = grain(h, "Fallowby", false);
        h.assertTrue(real == 0, "a town whose field was worked should make no abstract grain, made " + real);
        h.assertTrue(figure > 0, "a town whose field nobody worked should keep the farmer's figure, made " + figure);
        h.succeed();
    }

    /** A town with a workshop, one smith and ore and fuel in its market; {@code worked}: a smith did real work at a forge. */
    private static double ingots(GameTestHelper h, String name, boolean worked) {
        BlockPos c = h.absolutePos(new BlockPos(worked ? 4 : 8, 1, 6));
        SettlementData data = SettlementData.get(h.getLevel().getServer());
        SettlementData.Town town = data.found(h.getLevel(), c, name);
        try {
            Settlement s = town.settlement;
            s.people.clear();
            Townsperson p = new Townsperson(UUID.randomUUID(), null);
            p.profession = "smith";
            s.people.add(p);
            s.rooms.put(RoomType.WORKSHOP, 1);
            s.market.addStock("ore", 50);
            s.market.addStock("fuel", 50);
            if (worked) {
                PathfinderMob smith = h.spawn(com.cybersicilian.exile_command.role.RoleGameTest.townsperson(), new BlockPos(4, 1, 6));
                TradeStations.worked(h.getLevel(), smith, c.east(2), town.center, "smith");
            }
            return s.step(DailyTick.goods, DailyTick.professions, UUID::randomUUID, Optional::empty).produced().getOrDefault("ingots", 0.0);
        } finally {
            data.forget(town.settlement.id);
        }
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aWorkedSmithyReplacesTheSmithsIngotFigure(GameTestHelper h) {
        double real = ingots(h, "Anvilby", true), figure = ingots(h, "Coldforge", false);
        h.assertTrue(real == 0, "a town whose smith worked the smithy should make no abstract ingots, made " + real);
        h.assertTrue(figure > 0, "a town whose smith worked no station should keep the figure, made " + figure);
        h.succeed();
    }
}
