package com.cybersicilian.exile_command.role;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Wages;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.CoinItem;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Payroll;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.pottery.KilnHatchBlock;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Worker role and its wage (docs/station-work.md, #689, #690): a townsperson hired to a kiln hatch takes the
 * day's wage from coins in its in crate (change goes back, the wage into the town's treasury) and fires the kiln from
 * its in crate into its out crate; with no coins there it waits unpaid and the kiln stays cold; released, it goes back
 * to the role its job gives it and off the station.
 *
 * <p>The kiln is a brick box round a 3x3x3 chamber; the hatch sits in its north face beside the west edge, so the in
 * crate stands in front of it and the out crate in the edge cell beside it (a box's edges aren't wall).
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class StationHandGameTest {
    private static final BlockPos HATCH = new BlockPos(1, 2, 4);
    private static final BlockPos IN = HATCH.north(), OUT = HATCH.west();
    /** Most burn ticks the test runs the kiln through at once (a firing is thousands of ticks). */
    private static final int BURN_CAP = 40000;

    private StationHandGameTest() {
    }

    @SuppressWarnings("unchecked")
    private static EntityType<TownspersonEntity> townsperson() {
        return (EntityType<TownspersonEntity>) BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.parse("exile_commons:townsperson"));
    }

    private static void kiln(GameTestHelper h) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        for (int x = 0; x <= 4; x++)
            for (int y = 0; y <= 4; y++)
                for (int z = 4; z <= 8; z++) {
                    boolean inside = x >= 1 && x <= 3 && y >= 1 && y <= 3 && z >= 5 && z <= 7;
                    h.setBlock(new BlockPos(x, y, z), inside ? Blocks.AIR : Blocks.BRICKS);
                }
        h.setBlock(HATCH, PotteryRegistry.KILN_HATCH.get().defaultBlockState().setValue(KilnHatchBlock.FACING, Direction.NORTH));
    }

    private static WorkCrateBlockEntity crate(GameTestHelper h, BlockPos at, WorkMark mark, ItemStack... stock) {
        h.setBlock(at, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, mark));
        WorkCrateBlockEntity crate = (WorkCrateBlockEntity) h.getBlockEntity(at);
        for (int i = 0; i < stock.length; i++) crate.worker().setStackInSlot(i, stock[i]);
        return crate;
    }

    /** A town round the field with the worker on its books as a builder. */
    private static SettlementData.Town town(GameTestHelper h, TownspersonEntity worker, String name) {
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer())
                .found(h.getLevel(), h.absolutePos(new BlockPos(6, 1, 6)), name);
        Townsperson p = new Townsperson(worker.getUUID(), null);
        p.profession = "builder";
        town.settlement.people.add(p);
        return town;
    }

    private static TownspersonEntity worker(GameTestHelper h) {
        TownspersonEntity worker = h.spawn(townsperson(), new BlockPos(4, 1, 1));
        worker.setOutfit("builder");
        return worker;
    }

    /** The copper value of the good coins in a crate. */
    private static long coins(WorkCrateBlockEntity crate) {
        long n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) {
            if (crate.getItem(i).getItem() instanceof CoinItem c) n += c.kind.value * crate.getItem(i).getCount();
        }
        return n;
    }

    private static int count(WorkCrateBlockEntity crate, Item item) {
        int n = 0;
        for (int i = 0; i < crate.getContainerSize(); i++) if (crate.getItem(i).is(item)) n += crate.getItem(i).getCount();
        return n;
    }

    @GameTest(template = "field", timeoutTicks = 1600)
    public static void aPaidWorkerFiresAKilnFromItsInCrateIntoItsOutCrate(GameTestHelper h) {
        kiln(h);
        WorkCrateBlockEntity in = crate(h, IN, WorkMark.IN, new ItemStack(Items.SAND, 32), new ItemStack(Items.CHARCOAL, 64),
                new ItemStack(Items.WHEAT, 8), new ItemStack(Items.FLINT_AND_STEEL),
                new ItemStack(CommonsRegistries.coin(Coins.Kind.SAPPHIRE)));
        WorkCrateBlockEntity out = crate(h, OUT, WorkMark.OUT);
        TownspersonEntity worker = worker(h);
        SettlementData.Town town = town(h, worker, "Kilnby");
        Townsperson booked = town.settlement.person(worker.getUUID()).orElseThrow();
        long wage = town.settlement.wage(booked, DailyTick.professions, DailyTick.goods);
        long treasury = town.settlement.market.treasury();
        Roles.assign(worker, h.absolutePos(HATCH), UUID.randomUUID());
        if (Roles.role(worker) != RoleKind.WORKER || Roles.station(worker).isEmpty() || !booked.employed()) {
            h.fail("Assigning should make a hired worker with a station, got " + Roles.role(worker));
            return;
        }
        KilnHatchBlockEntity hatch = (KilnHatchBlockEntity) h.getBlockEntity(HATCH);
        boolean[] lit = {false};
        h.succeedWhen(() -> {
            if (hatch.lit()) {
                lit[0] = true;
                // The worker lit it; burn the firing down now rather than wait most of a day.
                if (h.getLevel().getGameTime() % 100 != 0) {
                    BlockPos at = h.absolutePos(HATCH);
                    for (int i = 0; i < BURN_CAP && hatch.lit(); i++) {
                        KilnHatchBlockEntity.serverTick(h.getLevel(), at, h.getLevel().getBlockState(at), hatch);
                    }
                }
            }
            h.assertTrue(lit[0], "the worker should load and light the kiln (task " + Roles.task(worker) + ", sand left "
                    + count(in, Items.SAND) + ")");
            h.assertTrue(count(out, Items.GLASS) == 32, "the out crate should hold the 32 glass, has " + count(out, Items.GLASS)
                    + " (task " + Roles.task(worker) + ")");
            h.assertTrue(count(in, Items.SAND) == 0 && count(in, Items.FLINT_AND_STEEL) == 1,
                    "the sand should all be in the kiln and the flint and steel back in the in crate");
            h.assertTrue(town.settlement.market.treasury() == treasury + wage, "the treasury should rise by the wage of "
                    + wage + ", from " + treasury + " to " + town.settlement.market.treasury());
            h.assertTrue(coins(in) == Coins.SAPPHIRE - wage, "the in crate should hold the sapphire bead's change, "
                    + (Coins.SAPPHIRE - wage) + " copper, has " + coins(in));
        });
    }

    @GameTest(template = "field", timeoutTicks = 200)
    public static void anUnpaidWorkerWaitsAndTheKilnStaysCold(GameTestHelper h) {
        kiln(h);
        WorkCrateBlockEntity in = crate(h, IN, WorkMark.IN, new ItemStack(Items.SAND, 32), new ItemStack(Items.CHARCOAL, 64),
                new ItemStack(Items.WHEAT, 8), new ItemStack(Items.FLINT_AND_STEEL));
        crate(h, OUT, WorkMark.OUT);
        TownspersonEntity worker = worker(h);
        SettlementData.Town town = town(h, worker, "Stingeby");
        Townsperson booked = town.settlement.person(worker.getUUID()).orElseThrow();
        Roles.assign(worker, h.absolutePos(HATCH), UUID.randomUUID());
        KilnHatchBlockEntity hatch = (KilnHatchBlockEntity) h.getBlockEntity(HATCH);
        h.runAfterDelay(120, () -> {
            if (Roles.task(worker) != Task.UNPAID) {
                h.fail("With no coins in the in crate the worker should wait unpaid, is " + Roles.task(worker));
            } else if (count(in, Items.SAND) != 32 || hatch.lit() || !hatch.pieces().isEmpty()) {
                h.fail("An unpaid worker shouldn't load or light the kiln; sand left " + count(in, Items.SAND));
            } else if (booked.employment == null || booked.employment.account.unpaidStreak() != 1) {
                h.fail("One unpaid day should be counted once, however often payday is tried");
            } else {
                h.succeed();
            }
        });
    }

    /** The third unpaid day: the worker quits, and the employer finds it in their Ledger Notes, even away (#694). */
    @GameTest(template = "field")
    public static void aWorkerWhoQuitsUnpaidIsNotedInTheEmployersLedger(GameTestHelper h) {
        kiln(h);
        crate(h, IN, WorkMark.IN);
        crate(h, OUT, WorkMark.OUT);
        TownspersonEntity worker = worker(h);
        SettlementData.Town town = town(h, worker, "Skintby");
        Townsperson booked = town.settlement.person(worker.getUUID()).orElseThrow();
        UUID employer = UUID.randomUUID();   // nobody online: the note must wait for them
        h.assertTrue(Payroll.hire(h.getLevel(), worker, h.absolutePos(HATCH), employer), "the town should hire the worker");
        long today = Payroll.today(h.getLevel());
        booked.employment.account = new Wages.Account(today - 3, today - 1, Wages.QUIT_AFTER - 1);
        h.assertTrue(Payroll.payday(h.getLevel(), worker) == Payroll.Pay.QUIT, "a third unpaid day should end the job");
        h.assertTrue(LedgerNotes.of(h.getLevel().getServer(), employer).stream()
                        .anyMatch(n -> "exile_commons.ledger.note.worker_quit".equals(n.key())),
                "the employer's Ledger Notes should say the worker left");
        h.succeed();
    }

    @GameTest(template = "field", batch = "perk_verbs")
    public static void aTransferPreservesPaidAndUnpaidShifts(GameTestHelper h) {
        kiln(h);
        var level = h.getLevel();
        var worker = worker(h);
        var town = town(h, worker, "Shift Yard");
        var boss = MockPlayers.join(h, "Manager");
        var rival = MockPlayers.join(h, "Visitor");
        try {
            var person = town.settlement.person(worker.getUUID()).orElseThrow();
            var from = h.absolutePos(HATCH);
            var second = new BlockPos(7, 2, 3);
            h.setBlock(second, PotteryRegistry.KILN_HATCH.get());
            var to = h.absolutePos(second);
            var crews = com.cybersicilian.exile_core.api.CrewAccess.get();
            var id = worker.getUUID();
            var employer = Characters.id(boss);
            long day = Payroll.today(level);
            Roles.assign(worker, from, employer);
            var owing = new Wages.Account(day - 2, day - 1, 1);
            person.employment.account = owing;
            h.assertTrue(!crews.assign(boss, to, id), "transfer offered before earning the perk");
            ExileXp.of(boss).progress().restorePerk("middle_management.restructuring");
            ExileXp.of(rival).progress().restorePerk("middle_management.restructuring");
            h.assertTrue(!crews.assign(rival, to, id) && !crews.assign(boss, from, id)
                    && crews.hands(boss, to).stream().anyMatch(row -> row.id().equals(id) && !row.on()),
                    "same station, other employer or missing move");
            h.assertTrue(crews.assign(boss, to, id) && person.employment.account.equals(owing)
                    && person.employment.employer.equals(employer) && Roles.station(worker).orElseThrow().equals(to)
                    && Payroll.station(level, worker).orElseThrow().equals(to), "transfer forgot arrears or split the station");
            person.employment.account = owing.settle(day, true).account();
            long treasury = town.settlement.market.treasury();
            h.assertTrue(crews.assign(boss, from, id) && Payroll.payday(level, worker) == Payroll.Pay.PAID
                    && town.settlement.market.treasury() == treasury
                    && SettlementData.loadPerson(SettlementData.savePerson(person)).employment.account.paidOn(day),
                    "transfer repeated or forgot the paid shift");
        } finally {
            Roles.unassign(worker);
            SettlementData.get(level.getServer()).forget(town.settlement.id);
            MockPlayers.leave(rival);
            MockPlayers.leave(boss);
        }
        h.succeed();
    }

    /** A day's wage paid from the in crate trains the employer's Middle Management, once that day (#1008). */
    @GameTest(template = "field")
    public static void aPaidWageTrainsTheEmployersMiddleManagement(GameTestHelper h) {
        kiln(h);
        crate(h, IN, WorkMark.IN, new ItemStack(CommonsRegistries.coin(Coins.Kind.SAPPHIRE)));
        crate(h, OUT, WorkMark.OUT);
        TownspersonEntity worker = worker(h);
        SettlementData.Town town = town(h, worker, "Wageby");
        ServerPlayer boss = MockPlayers.join(h, "foreman");
        try {
            Skill mm = Skill.require("middle_management");
            long before = ExileXp.of(boss).xp(mm);
            h.assertTrue(Payroll.hire(h.getLevel(), worker, h.absolutePos(HATCH), Characters.id(boss)), "the town should hire the worker");
            h.assertTrue(Payroll.payday(h.getLevel(), worker) == Payroll.Pay.PAID, "the sapphire bead should pay the day");
            long paid = ExileXp.of(boss).xp(mm);
            h.assertTrue(paid > before, "paying a worker's wage should train the employer's Middle Management");
            long treasury = town.settlement.market.treasury();
            Roles.assign(worker, h.absolutePos(HATCH), Characters.id(boss));
            h.assertTrue(Payroll.payday(h.getLevel(), worker) == Payroll.Pay.PAID, "repeat WORK lost the shift");
            Roles.unassign(worker);
            Townsperson booked = town.settlement.person(worker.getUUID()).orElseThrow();
            Townsperson restored = SettlementData.loadPerson(SettlementData.savePerson(booked));
            town.settlement.hire(restored, h.absolutePos(HATCH).asLong(), "minecraft:overworld",
                    Characters.id(boss), Payroll.today(h.getLevel()));
            h.assertTrue(restored.employment.account.paidOn(Payroll.today(h.getLevel())), "save lost the paid shift");
            Roles.assign(worker, h.absolutePos(HATCH), Characters.id(boss));
            h.assertTrue(Payroll.payday(h.getLevel(), worker) == Payroll.Pay.PAID, "rehire lost the shift");
            h.assertValueEqual(treasury, town.settlement.market.treasury(), "charged for the same shift twice");
            h.assertValueEqual(paid, ExileXp.of(boss).xp(mm), "a day already paid should train nothing more");
            h.succeed();
        } finally {
            MockPlayers.leave(boss);
        }
    }

    @GameTest(template = "field")
    public static void aReleasedWorkerGoesBackToItsJobsRole(GameTestHelper h) {
        kiln(h);
        TownspersonEntity worker = worker(h);
        Townsperson booked = town(h, worker, "Letgoby").settlement.person(worker.getUUID()).orElseThrow();
        Roles.assign(worker, h.absolutePos(HATCH), UUID.randomUUID());
        Roles.unassign(worker);
        if (Roles.role(worker) != RoleKind.MENDER || Roles.station(worker).isPresent() || booked.employed()) {
            h.fail("A released builder should be a mender again with no station and off the payroll, got " + Roles.role(worker));
            return;
        }
        Roles.set(worker, RoleKind.GUARD);
        Roles.unassign(worker);
        if (Roles.role(worker) != RoleKind.GUARD) {
            h.fail("Releasing someone who isn't a worker should leave their role alone");
            return;
        }
        h.succeed();
    }
}
