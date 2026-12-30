package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Trade orders (#1926): a keep level set on a town (from its Command Post, {@link Settlement#setKeep}) changes the next
 * day's flow along its link. Two towns about 300 blocks apart, the fed one keeping all its grain, send none; with the
 * keep level cleared, the next step sends it. Runs alone in its batch, as the link step reaches every town in the world.
 *
 * <p>The two towns are founded {@link #FAR} blocks from the test's plot, past the reach of any link. Finished tests'
 * towns stay on the books beside the plot, and they come first in the link step: any of them with grain to spare (its
 * books count every test's stores on its wide ground) fed the hungry town along its own link before the pair under
 * test was reached, so the hungry town was no longer short and the freed surplus had nowhere to go ("the surplus
 * should go: []", rerun passes 2 and 5). A town is its books and a centre, so nothing out there need be loaded.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TradeKeepGameTest {
    private static final int APART = 280;
    /** Farther from the grid's leftover towns than any link reaches (a river link, the longest open here, is 1024). */
    private static final int FAR = 4000;

    private TradeKeepGameTest() {}

    @GameTest(template = "empty", batch = "town_trade_keep")
    public static void aKeepLevelChangesTheNextDaysFlow(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(1, 2, 1)).offset(0, 0, FAR);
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
            // A surveyed store, now unloaded. The transfer must survive the next recount.
            fed.shelves.reconcile(Map.of("grain", 500L));
            hungry.settlement.market.addTreasury(5000);

            fed.settlement.setKeep("grain", Settlement.KEEP_ALL);
            data.stepLinks();
            helper.assertTrue(TownLinks.linksOf(data, fed.settlement.id).stream()
                            .anyMatch(l -> l.inRange() && (l.a.equals(hungry.settlement.id) || l.b.equals(hungry.settlement.id))),
                    "two towns " + APART + " blocks apart opened no link that carries trade" + state(data, fed, hungry));
            helper.assertTrue(sentGrain(fed, hungry) == 0, "a town keeping all its grain sent some: " + TownLinks.flowsOf(fed.settlement.id));
            helper.assertTrue(fed.settlement.market.stock("grain") >= 500, "the kept grain should stay home");

            helper.assertTrue(fed.shelves.available("grain", 500) == 500, "the blocked order spent grain");
            fed.settlement.setKeep("grain", 0);
            data.stepLinks();
            helper.assertTrue(sentGrain(fed, hungry) > 0, "with the keep level cleared, the surplus should go: "
                    + TownLinks.flowsOf(fed.settlement.id) + state(data, fed, hungry));
            int sent = sentGrain(fed, hungry);
            var checkpoint = new CompoundTag();
            fed.shelves.write(checkpoint);
            var restored = new StoreCount();
            restored.read(checkpoint);
            helper.assertTrue(restored.available("grain", 500) == 500 - sent,
                    "reopening the stall would count exported grain as unsold");
            helper.assertTrue(restored.collect(64, (good, units) -> {
                helper.assertTrue(good.equals("grain"), "a different good was spent");
                restored.moved(good, -units);
                return units;
            }) == sent, "the seller must give up the whole dispatch, including road loss");
            helper.assertTrue(restored.collect(64, (good, units) -> units) == 0, "freight paid twice");
            helper.assertTrue(hungry.shelves.collect(64, (good, units) -> units) == 0, "buyer charged for dispatch");
            helper.succeed();
        } finally {
            data.forget(fed.settlement.id);
            data.forget(hungry.settlement.id);
        }
    }

    /** Both towns' grain, what each wants, their links and what reached the hungry town, for a failure message. */
    private static String state(SettlementData data, SettlementData.Town fed, SettlementData.Town hungry) {
        StringBuilder out = new StringBuilder(" [");
        DailyTick.goods.get("grain").ifPresentOrElse(grain -> out.append("grain: fed holds ").append(fed.settlement.market.stock("grain"))
                .append(" and wants ").append(fed.settlement.target(grain)).append(", keeps ").append(fed.settlement.keep(grain))
                .append("; hungry holds ").append(hungry.settlement.market.stock("grain")).append(" and wants ")
                .append(hungry.settlement.target(grain)).append(", treasury ").append(hungry.settlement.market.treasury()),
                () -> out.append("no grain in the goods table"));
        out.append("; fed's links:");
        for (var l : TownLinks.linksOf(data, fed.settlement.id)) {
            boolean pair = l.a.equals(hungry.settlement.id) || l.b.equals(hungry.settlement.id);
            out.append(' ').append(pair ? "to hungry" : "to another town").append(" length ").append(l.length).append(' ')
                    .append(l.built).append(l.inRange() ? " in range" : " out of range").append(l.trunk ? " trunk" : "").append(',');
        }
        int towns = 0;
        for (SettlementData.Town t : data.towns()) towns++;
        out.append(" what reached or left hungry: ").append(TownLinks.flowsOf(hungry.settlement.id)).append("; ").append(towns)
                .append(" towns on the books]");
        return out.toString();
    }

    private static int sentGrain(SettlementData.Town from, SettlementData.Town to) {
        return TownLinks.flowsOf(from.settlement.id).stream()
                .filter(s -> s.from().equals(from.settlement.id) && s.to().equals(to.settlement.id) && "grain".equals(s.commodity()))
                .mapToInt(s -> s.units()).sum();
    }
}
