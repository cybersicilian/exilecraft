package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.TownGround;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownVehicles;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Yard vehicles are the town's (#1860): drawn about town nothing happens, drawn off its ground or broken after a
 * player's blow it is a theft (the town's safety dips, as for any counted theft), and a player's own cart is never
 * counted. A minecart marked as a yard's stands in for a cart, so no vehicle mod is needed.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class YardTheftGameTest {
    private static final BlockPos AT = new BlockPos(1, 2, 1);

    private YardTheftGameTest() {}

    private static SettlementData.Town town(GameTestHelper h, String name) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), name);
        LawData.get(level.getServer()).temper(town.settlement.id, Charter.Temper.FAIR);
        return town;
    }

    private static Entity cart(GameTestHelper h, SettlementData.Town town) {
        Entity cart = h.spawn(EntityType.MINECART, AT.east(2));
        if (town != null) TownVehicles.markYard(cart, town.settlement.id, cart.blockPosition());
        return cart;
    }

    @GameTest(template = "empty")
    public static void drawingAYardCartOffTheTownsGroundIsTheft(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Yard Test");
        ServerPlayer p = MockPlayers.join(h, "yard_thief");
        try {
            Entity yard = cart(h, town), own = cart(h, null);
            double safety = town.settlement.safety;
            if (YardTheft.carriedOff(level, yard, p) || town.settlement.safety != safety) {
                h.fail("drawing a yard cart about town is helping, not theft");
                return;
            }
            BlockPos away = town.center.east(TownGround.RADIUS + 16);
            own.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
            if (YardTheft.carriedOff(level, own, p)) {
                h.fail("a player's own cart is never stolen");
                return;
            }
            yard.setPos(away.getX() + 0.5, away.getY(), away.getZ() + 0.5);
            if (!YardTheft.carriedOff(level, yard, p) || town.settlement.safety >= safety) {
                h.fail("a yard cart drawn off the town's ground is a theft the town feels: safety " + town.settlement.safety);
                return;
            }
            if (TownVehicles.townOf(yard).isPresent() || YardTheft.carriedOff(level, yard, p)) {
                h.fail("a stolen cart is off the yard's books and stolen only once");
                return;
            }
            yard.discard();
            own.discard();
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }

    @GameTest(template = "empty")
    public static void breakingAYardCartIsTheft(GameTestHelper h) {
        SettlementData.Town town = town(h, "Broken Yard Test");
        ServerPlayer p = MockPlayers.join(h, "yard_breaker");
        try {
            Entity yard = cart(h, town);
            double safety = town.settlement.safety;
            YardTheft.struck(yard, p);
            yard.discard(); // broken: it leaves the level destroyed, just after the blow
            if (town.settlement.safety >= safety) {
                h.fail("a yard cart broken after a player's blow is a theft the town feels: safety " + town.settlement.safety);
                return;
            }
            h.succeed();
        } finally {
            MockPlayers.leave(p);
        }
    }
}
