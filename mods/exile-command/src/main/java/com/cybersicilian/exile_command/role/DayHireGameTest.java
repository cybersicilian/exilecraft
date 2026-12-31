package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.order.Order;
import com.cybersicilian.exile_command.order.Orders;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.skill.Commanding;
import com.cybersicilian.exile_command.squad.Payday;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.Payroll;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class DayHireGameTest {
    private DayHireGameTest() {}

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    /** A player can hire someone between the Crew preview and the arrival of a WORK order. */
    @GameTest(template = "field")
    public static void aDayHireKeepsTheHandUntilRelease(GameTestHelper h) {
        var hatch = new BlockPos(2, 1, 4);
        h.setBlock(hatch, PotteryRegistry.KILN_HATCH.get());
        var level = h.getLevel();
        var at = h.absolutePos(hatch);
        var hand = h.spawn(townsperson(), new BlockPos(4, 1, 1));
        hand.setOutfit("builder");
        var town = SettlementData.get(level.getServer()).found(level, h.absolutePos(new BlockPos(6, 1, 6)), "Daysend");
        var resident = new Townsperson(hand.getUUID(), null);
        resident.profession = "builder";
        town.settlement.people.add(resident);
        var boss = MockPlayers.join(h, "dayboss");
        var officer = MockPlayers.join(h, "dayofficer");
        try {
            var employer = Characters.id(boss);
            var other = officer.getUUID();
            var order = Order.hold(hand.blockPosition()).by(other);
            hand.setData(CommandRegistries.ORDER, order);
            var role = Roles.role(hand);
            h.assertTrue(Orders.canWork(hand) && Commanding.giver(hand) == officer
                    && Sight.commandable(hand, officer) && Payday.owes(hand), "missing original offer");
            long wage = Payroll.dayWage(boss, hand).orElseThrow().wage();
            h.assertTrue(wage > 0 && !Purse.free(boss), "expected a paid day hire");
            Purse.add(boss, wage);
            long funds = Purse.balance(boss) + town.settlement.market.treasury();
            long pocket = resident.purse;
            h.assertTrue(Payroll.hireForDay(boss, hand).isEmpty(), "day hire failed");
            var contract = Payroll.contract(level, hand).orElseThrow();
            h.assertTrue(Roles.followingEmployer(hand) && !Orders.canWork(hand), "hired hand still offered");
            h.assertTrue(!Roles.permitsOrder(hand, other) && !Roles.permitsOrder(hand, null)
                    && Roles.permitsOrder(hand, boss.getUUID()), "day hire obeyed the wrong character");
            h.assertTrue(!Sight.commandable(hand, officer) && Sight.commandable(hand, boss)
                    && Commanding.giver(hand) == null && !Payday.owes(hand), "old squad still directing or charging the hand");
            h.assertTrue(!com.cybersicilian.exile_commons.town.Workforce.held(town.settlement, resident).isEmpty(),
                    "town priorities still editable");
            h.assertTrue(Orders.workStation(level, boss, List.of(hand), at) == 0, "accepted stale preview");
            h.assertTrue(!Roles.tryAssign(hand, at, employer)
                    && !Roles.tryHireForDistrict(hand, at, at.north(), employer), "bypassed the preview");
            h.assertTrue(hand.hasData(CommandRegistries.ORDER) && order.equals(hand.getData(CommandRegistries.ORDER))
                    && Roles.role(hand) == role && Roles.station(hand).isEmpty() && !resident.employed(),
                    "refusal changed the old assignment");
            h.assertTrue(Payroll.contract(level, hand).filter(contract::equals).isPresent(), "lost the day contract");
            h.assertTrue(Payroll.releaseHand(boss, hand) && !Roles.followingEmployer(hand)
                    && Roles.permitsOrder(hand, other) && Commanding.giver(hand) == officer
                    && Payday.owes(hand) && Orders.canWork(hand),
                    "hand did not return on release");
            h.assertTrue(Orders.workStation(level, boss, List.of(hand, hand), at) == 1
                    && resident.employed() && Roles.station(hand).filter(at::equals).isPresent()
                    && !hand.hasData(CommandRegistries.ORDER), "duplicate or missing station assignment");
            h.assertTrue(Payroll.hireForDay(boss, hand).isPresent(), "second hire took a station worker");
            h.assertValueEqual(pocket + wage, resident.purse, "paid the wrong wage");
            h.assertValueEqual(funds - wage, Purse.balance(boss) + town.settlement.market.treasury(),
                    "a refusal or release changed the cost");
            h.succeed();
        } finally {
            Payroll.releaseHand(boss, hand);
            MockPlayers.leave(officer);
            MockPlayers.leave(boss);
        }
    }
}
