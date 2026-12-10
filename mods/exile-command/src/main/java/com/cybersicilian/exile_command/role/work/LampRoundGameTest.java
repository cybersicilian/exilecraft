package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.LampDay;
import com.cybersicilian.exile_command.role.growth.TownBuilds;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The town clock and the lamplighter (#2758, docs/cavern-towns.md § Living below): a town with lamps lives by its
 * lamp-day in Commons ({@code TownClock}, {@code CavernClock}) while a town without keeps the sun over it; a lamplighter
 * walks the lamps and turns them one by one to the hour; with no lamplighter the lamps turn on their own.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class LampRoundGameTest {
    private static final BlockPos CENTER = new BlockPos(6, 1, 6);
    /** Lamps on the air three blocks up, at three corners of the field: a walk between them. */
    private static final List<BlockPos> LAMPS = List.of(new BlockPos(1, 3, 1), new BlockPos(10, 3, 2), new BlockPos(4, 3, 10));

    private LampRoundGameTest() {
    }

    /** A town at the centre of the field with the lamps hung at {@code lit}; returns its builds. */
    private static TownBuilds.Town lit(GameTestHelper h, SettlementData.Town town, int lit) {
        for (int x = 0; x < 12; x++) for (int z = 0; z < 12; z++) h.setBlock(x, 0, z, Blocks.STONE);
        TownBuilds.Town t = TownBuilds.get(h.getLevel()).town(town.settlement.id);
        t.lamps.clear();
        for (BlockPos l : LAMPS) {
            h.setBlock(l, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, lit));
            t.lamps.add(h.absolutePos(l));
        }
        return t;
    }

    private static SettlementData.Town town(GameTestHelper h, String name) {
        return SettlementData.get(h.getLevel().getServer()).found(h.getLevel(), h.absolutePos(CENTER), name);
    }

    /** The other of a lamp's two hand-set levels. */
    private static int other(int lit) {
        return lit == LampDay.DAY ? LampDay.NIGHT : LampDay.DAY;
    }

    private static int level(GameTestHelper h, BlockPos lamp) {
        return h.getBlockState(lamp).getValue(LightBlock.LEVEL);
    }

    @GameTest(template = "field", timeoutTicks = 20)
    public static void aTownWithLampsLivesByItsLampDay(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town cavern = town(h, "Lampclock");
        TownBuilds.Town builds = lit(h, cavern, LampDay.NIGHT);
        double own = TownClock.own(level, cavern);
        h.assertTrue(!Double.isNaN(own) && own == LampDay.timeOfDay(level, builds),
                "a town with lamps should keep its lamp-day as its clock, keeps " + own);
        long day = TownClock.dayTime(level, cavern);
        h.assertTrue(Math.floorMod(day, 24000L) == DayPlan.dayTicks(own) && day / 24000L == level.getDayTime() / 24000L,
                "the town's day time should be the world's day with the lamp-day's hour, is " + day);

        SettlementData.Town plain = SettlementData.get(level.getServer()).found(level, h.absolutePos(CENTER.east(4)), "Bellclock");
        h.assertTrue(Double.compare(TownClock.own(level, plain), TownClock.localSun(level, plain)) == 0,
                "a town without lamps should keep the local sun over it (#2781), or the world clock where the sun is not local");
        TownClock.Source midnight = (l, t) -> t == plain ? 0.5 : Double.NaN;
        TownClock.install(midnight);
        try {
            h.assertTrue(DayPlan.at(TownClock.dayTime(level, plain), 0) == DayPlan.Phase.SLEEP && TownClock.night(level, plain),
                    "a town whose own clock says midnight should be abed and at night");
        } finally {
            TownClock.remove(midnight);
        }

        TownspersonEntity lighter = h.spawn(RoleGameTest.townsperson(), CENTER);
        lighter.setOutfit(Duties.LAMPLIGHTER);
        lighter.setHome(h.absolutePos(CENTER));
        int want = LampDay.target(own);
        for (BlockPos l : LAMPS) LampDay.turn(level, h.absolutePos(l), want);
        h.assertFalse(TownClock.CALLED_OUT.test(level, lighter), "a lamplighter whose lamps are at the hour should be left abed");
        LampDay.turn(level, h.absolutePos(LAMPS.get(0)), other(want));
        h.assertTrue(TownClock.CALLED_OUT.test(level, lighter), "a lamplighter whose lamps are due should be called out of bed");
        builds.lamps.clear();
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 1600)
    public static void aLamplighterWalksTheLampsToTheHour(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Wickwalk");
        TownBuilds.Town builds = lit(h, town, LampDay.NIGHT);
        int want = LampDay.target(LampDay.timeOfDay(level, builds));
        for (BlockPos l : LAMPS) h.setBlock(l, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, other(want)));
        TownspersonEntity lighter = h.spawn(RoleGameTest.townsperson(), CENTER);
        lighter.setOutfit(Duties.LAMPLIGHTER);
        lighter.setHome(h.absolutePos(CENTER));
        Townsperson books = new Townsperson(lighter.getUUID(), null);
        books.profession = Duties.LAMPLIGHTER;
        town.settlement.people.add(books); // on the books and in the world: LampDay leaves the lamps to them
        Roles.set(lighter, RoleKind.WORKER);
        Map<BlockPos, Long> turnedAt = new HashMap<>();
        boolean[] seen = new boolean[2]; // a lantern in hand; the roster's lighting task
        h.onEachTick(() -> {
            if (lighter.getMainHandItem().is(Items.LANTERN)) seen[0] = true;
            if (Roles.task(lighter) == Task.LIGHTING) seen[1] = true;
            for (BlockPos l : LAMPS) if (level(h, l) == want) turnedAt.putIfAbsent(l, level.getGameTime());
        });
        h.succeedWhen(() -> {
            for (BlockPos l : LAMPS) h.assertTrue(level(h, l) == want, "the lamp at " + l.toShortString() + " is not turned to " + want);
            h.assertTrue(seen[0] && seen[1], "the lamplighter should go round lantern in hand (lantern " + seen[0] + ", lighting " + seen[1] + ")");
            h.assertTrue(new HashSet<>(turnedAt.values()).size() > 1, "the lamps should be turned one by one, not all at once");
            builds.lamps.clear();
            town.settlement.people.remove(books);
        });
    }

    @GameTest(template = "field", timeoutTicks = 400)
    public static void withNoLamplighterTheLampsTurnOnTheirOwn(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = town(h, "Selfwick");
        TownBuilds.Town builds = lit(h, town, LampDay.NIGHT);
        int now = LampDay.level(LampDay.timeOfDay(level, builds));
        for (BlockPos l : LAMPS) h.setBlock(l, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, now == LampDay.DAY ? LampDay.NIGHT : LampDay.DAY));
        h.succeedWhen(() -> {
            int lit = LampDay.level(LampDay.timeOfDay(level, builds));
            for (BlockPos l : LAMPS) h.assertTrue(level(h, l) == lit, "the lamp at " + l.toShortString() + " did not turn to " + lit + " on its own");
            builds.lamps.clear();
        });
    }
}
