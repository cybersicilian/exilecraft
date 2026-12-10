package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Trade orders (#1926): a keep level set on a town (from its Command Post, {@link Settlement#setKeep}) changes the next
 * day's flow along its link. Two towns about 300 blocks apart, the fed one keeping all its grain, send none; with the
 * keep level cleared, the next step sends it. Runs alone in its batch, as the link step reaches every town in the world.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradeKeepGameTest {
    private static final int APART = 280;

    private TradeKeepGameTest() {}

    @GameTest(template = "empty", batch = "town_trade_keep")
    public static void aKeepLevelChangesTheNextDaysFlow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town fed = data.found(level, here, "Keepsake test");
        SettlementData.Town hungry = data.found(level, here.offset(APART, 0, 0), "Wanting test");
        try {
            if (Settlement.SIMULATED.test(fed.settlement) || Settlement.SIMULATED.test(hungry.settlement)) {
                helper.fail("the economy database runs these towns, so their caravans trade, not this haul: run with the link off");
                return;
            }
            for (int i = 0; i < 4; i++) {
                fed.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
                hungry.settlement.people.add(new Townsperson(UUID.randomUUID(), null));
            }
            fed.settlement.market.setStock("grain", 500);
            hungry.settlement.market.addTreasury(5000);

            fed.settlement.setKeep("grain", Settlement.KEEP_ALL);
            data.stepLinks();
            helper.assertTrue(TownLinks.linksOf(data, fed.settlement.id).stream().anyMatch(l -> l.inRange()),
                    "two towns " + APART + " blocks apart opened no link that carries trade");
            helper.assertTrue(sentGrain(fed, hungry) == 0, "a town keeping all its grain sent some: " + TownLinks.flowsOf(fed.settlement.id));
            helper.assertTrue(fed.settlement.market.stock("grain") >= 500, "the kept grain should stay home");

            fed.settlement.setKeep("grain", 0);
            data.stepLinks();
            helper.assertTrue(sentGrain(fed, hungry) > 0, "with the keep level cleared, the surplus should go: " + TownLinks.flowsOf(fed.settlement.id));
            helper.succeed();
        } finally {
            data.forget(fed.settlement.id);
            data.forget(hungry.settlement.id);
        }
    }

    private static int sentGrain(SettlementData.Town from, SettlementData.Town to) {
        return TownLinks.flowsOf(from.settlement.id).stream()
                .filter(s -> s.from().equals(from.settlement.id) && s.to().equals(to.settlement.id) && "grain".equals(s.commodity()))
                .mapToInt(s -> s.units()).sum();
    }
}
