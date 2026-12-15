package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.trade.TownTrade;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Needs;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Towns live off each other (#29's done check, #2938): two towns about 300 blocks apart open a link and the fed one
 * sends grain down it to the hungry one ({@link TownLinks}, {@link TownTrade#haul}), and an unhappy townsperson sets out
 * for the happier town with a free bedroom and is taken into its ledger at the gate ({@link DailyTick#migrate},
 * {@code TownspersonEntity.MigrationGoal}). Each runs alone in its batch: the daily link step reaches every town in the
 * test world, and found towns are forgotten when the test ends.
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class MigrationGameTest {
    private MigrationGameTest() {}

    /** Distance between the trading towns: about 300 blocks, a trail's reach once paths wind (Transport.DETOUR). */
    private static final int TRADE_APART = 280;
    /** The migrant's destination sits this far off, so both ends stay in loaded, ticking ground. */
    private static final int MIGRATE_APART = 20;

    private static Townsperson resident(SettlementData.Town town, double needs) {
        Townsperson p = new Townsperson(UUID.randomUUID(), null);
        set(p.needs, needs);
        town.settlement.people.add(p);
        return p;
    }

    private static void set(Needs n, double v) {
        n.food = n.home = n.work = n.safety = n.community = v;
    }

    @GameTest(template = "empty", batch = "town_links_trade")
    public static void linkedTownsSendSurplusFood(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town fed = data.found(level, here, "Granary test");
        SettlementData.Town hungry = data.found(level, here.offset(TRADE_APART, 0, 0), "Famine test");
        try {
            if (Settlement.SIMULATED.test(fed.settlement) || Settlement.SIMULATED.test(hungry.settlement)) {
                helper.fail("the economy database runs these towns, so their caravans trade, not this haul: run with the link off");
                return;
            }
            for (int i = 0; i < 4; i++) {
                resident(fed, 50);
                resident(hungry, 50);
            }
            fed.settlement.market.setStock("grain", 500);
            hungry.settlement.market.addTreasury(5000);
            double before = hungry.settlement.market.stock("grain");

            data.stepLinks();

            Transport.Link link = null;
            for (Transport.Link l : data.links()) {
                boolean ours = l.a.equals(fed.settlement.id) && l.b.equals(hungry.settlement.id)
                        || l.a.equals(hungry.settlement.id) && l.b.equals(fed.settlement.id);
                if (ours) link = l;
            }
            helper.assertTrue(link != null, "two towns " + TRADE_APART + " blocks apart opened no link");
            helper.assertTrue(link.inRange(), "their link carries no trade: " + link.built + ", " + link.length + " blocks");
            boolean sent = TownLinks.lastHaul().stream().anyMatch(s -> s.from().equals(fed.settlement.id)
                    && s.to().equals(hungry.settlement.id) && "grain".equals(s.commodity()) && s.units() > 0);
            helper.assertTrue(sent, "the fed town sent no grain to the hungry one: " + TownLinks.lastHaul());
            helper.assertTrue(hungry.settlement.market.stock("grain") > before, "the hungry town's grain didn't rise");
            helper.succeed();
        } finally {
            data.forget(fed.settlement.id);
            data.forget(hungry.settlement.id);
        }
    }

    @GameTest(template = "empty", batch = "town_migration", timeoutTicks = 200)
    public static void anUnhappyTownspersonMovesToTheHappierTown(GameTestHelper helper) {
        // Only the template's own chunk ticks entities: the destination, a chunk or two east, has to be made to tick as
        // well, or the migrant set down at its gate never runs the goal that takes them in.
        com.cybersicilian.exile_core.gametest.Arena.whenLoaded(helper, new BlockPos(-2, 0, -2),
                new BlockPos(1 + MIGRATE_APART + 2, 4, 4), () -> movesToTheHappierTown(helper));
    }

    private static void movesToTheHappierTown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos here = helper.absolutePos(new BlockPos(1, 2, 1));
        SettlementData.Town from = data.found(level, here, "Dreary test");
        SettlementData.Town to = data.found(level, here.offset(MIGRATE_APART, 0, 0), "Cheery test");
        Townsperson leaver = resident(from, 0);
        resident(to, 100);
        to.settlement.freeBedrooms = 1;

        TownspersonEntity body = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (body == null) {
            data.forget(from.settlement.id);
            data.forget(to.settlement.id);
            helper.fail("no townsperson could be made");
            return;
        }
        body.setUUID(leaver.id);
        body.moveTo(here.getX() + 0.5, here.getY(), here.getZ() + 0.5, 0F, 0F);
        body.setHome(here);
        level.addFreshEntity(body);

        DailyTick.migrate(level, data, from, leaver.id);
        if (!to.settlement.id.equals(body.migrationTown())) {
            body.discard();
            data.forget(from.settlement.id);
            data.forget(to.settlement.id);
            helper.fail("the unhappy townsperson didn't set out for the happier town with a bed: " + body.migrationTown());
            return;
        }
        // The walk itself is the navigator's; put them at the gate and let their migration goal take them in.
        body.teleportTo(to.center.getX() + 0.5, to.center.getY(), to.center.getZ() + 0.5);
        helper.succeedWhen(() -> {
            helper.assertTrue(to.settlement.person(leaver.id).isPresent(), "the happier town hasn't taken them in");
            helper.assertTrue(from.settlement.person(leaver.id).isEmpty(), "they're still on the old town's ledger");
            helper.assertTrue(to.settlement.freeBedrooms == 0, "their new bedroom is still free");
            helper.assertTrue(!body.isMigrating(), "they're still on the road");
            body.discard();
            data.forget(from.settlement.id);
            data.forget(to.settlement.id);
        });
    }
}
