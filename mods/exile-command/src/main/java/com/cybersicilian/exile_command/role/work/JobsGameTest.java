package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_commons.world.TownClock;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.work.WorkCrateBlock;
import com.cybersicilian.exile_core.work.WorkCrateBlockEntity;
import com.cybersicilian.exile_core.work.WorkMark;
import com.cybersicilian.exile_core.work.WorkRegistry;
import net.minecraft.world.item.Items;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.BiFunction;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The new districts' work (docs/townsfolk-jobs.md, #3613, #3614), each planner asked and its job stroked by hand, so
 * no test waits on a walk: a fisher by open water lands a catch; a gardener picks a ripe bush and leaves the bush; a
 * hunter takes game past a pair of a kind and leaves the pair.
 */
@GameTestHolder(ExileCommand.MODID)
@PrefixGameTestTemplate(false)
public final class JobsGameTest {
    private JobsGameTest() {
    }

    /** Flat grass, a town on it, a district of {@code kind} painted over the whole floor, and the body run with them. */
    private static void on(GameTestHelper h, String name, DistrictKind kind, Runnable ground, BiConsumer<ServerLevel, Districts.District> body) {
        during(h, name, kind, ground, (level, district) -> {
            body.accept(level, district);
            return null;
        });
    }

    private static final int HUNT_LIMIT = 60 * (Hunting.DRAW + DistrictHand.STROKE) + Hunting.SETTLE + 40;

    /** Keep the town registered until the last game tick, including failure and timeout paths. */
    private static void during(GameTestHelper h, String name, DistrictKind kind, Runnable ground,
                               BiFunction<ServerLevel, Districts.District, BooleanSupplier> body) {
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 12; z++) {
                h.setBlock(x, 0, z, Blocks.STONE);
                h.setBlock(x, 1, z, Blocks.GRASS_BLOCK);
                for (int y = 2; y < 6; y++) h.setBlock(x, y, z, Blocks.AIR);
            }
        }
        ground.run();
        BlockPos c = h.absolutePos(new BlockPos(6, 2, 6));
        SettlementData data = SettlementData.get(h.getLevel().getServer());
        SettlementData.Town town = data.found(h.getLevel(), c, name);
        TownClock.Source morning = (level, t) -> t == town ? level.dimensionType().timeOfDay(4000L) : Double.NaN;
        Runnable cleanup = () -> {
            TownClock.remove(morning);
            data.forget(town.settlement.id);
        };
        TownClock.install(morning);
        boolean scheduled = false;
        try {
            Districts.District d = town.districts.paint(kind, c.getX() - 5, c.getZ() - 5, c.getX() + 5, c.getZ() + 5,
                    (x, z) -> true, c.getX(), c.getZ()).orElseThrow();
            BooleanSupplier tick = body.apply(h.getLevel(), d);
            if (tick == null) return;
            h.onEachTick(() -> {
                boolean finished = true;
                try {
                    h.assertTrue(h.getTick() < HUNT_LIMIT - 2, "the hunt never finished");
                    finished = tick.getAsBoolean();
                } finally {
                    if (finished) cleanup.run();
                }
            });
            scheduled = true;
        } finally {
            if (!scheduled) cleanup.run();
        }
    }

    /** Strokes a job until it ends, as its hand would over time; the last stroke's answer. */
    private static DistrictJob.Stroke work(ServerLevel level, DistrictJob job, PathfinderMob hand, int most) {
        DistrictJob.Stroke s = DistrictJob.Stroke.WALK;
        for (int i = 0; i < most; i++) {
            s = job.stroke(level, hand);
            if (s == DistrictJob.Stroke.LAST || s == DistrictJob.Stroke.NONE) break;
        }
        return s;
    }

    @GameTest(template = "field", timeoutTicks = 40, skyAccess = true)
    public static void aFisherByOpenWaterLandsACatch(GameTestHelper h) {
        on(h, "Bankside", DistrictKind.FISHERY, () -> {
            for (int x = 2; x < 6; x++) for (int z = 2; z < 6; z++) h.setBlock(x, 1, z, Blocks.WATER);
        }, (level, fishery) -> {
            PathfinderMob fisher = h.spawn(RoleGameTest.townsperson(), new BlockPos(7, 2, 4));
            Optional<DistrictJob> cast = Fishing.next(level, fishery, 1, fisher.blockPosition());
            h.assertTrue(cast.isPresent(), "a fishery with sixteen cells of water should give a cast");
            DistrictJob.Stroke end = work(level, cast.get(), fisher, Fishing.WAIT + Fishing.SPREAD + 10);
            h.assertTrue(end == DistrictJob.Stroke.LAST && !cast.get().made.isEmpty(), "the cast should land a fish: " + end + " " + cast.get().made);
        });
        on(h, "Drybank", DistrictKind.FISHERY, () -> { }, (level, fishery) ->
                h.assertTrue(Fishing.next(level, fishery, 1, h.absolutePos(new BlockPos(6, 2, 6))).isEmpty(), "a fishery with no water gives no cast"));
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = 40, skyAccess = true)
    public static void aGardenerPicksARipeBushAndLeavesIt(GameTestHelper h) {
        BlockPos bush = new BlockPos(4, 2, 4);
        on(h, "Berrywick", DistrictKind.GARDEN,
                () -> h.setBlock(bush, Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3)),
                (level, garden) -> {
                    PathfinderMob gardener = h.spawn(RoleGameTest.townsperson(), new BlockPos(5, 2, 4));
                    Optional<DistrictJob> round = Gardening.next(level, garden, gardener.blockPosition());
                    h.assertTrue(round.isPresent(), "a garden with a ripe bush should give a round");
                    work(level, round.get(), gardener, 20);
                    h.assertTrue(round.get().made.containsKey("minecraft:sweet_berries"), "the round should pick berries: " + round.get().made);
                    h.assertBlockPresent(Blocks.SWEET_BERRY_BUSH, bush);
                    h.assertTrue(h.getBlockState(bush).getValue(SweetBerryBushBlock.AGE) < 3, "the picked bush should be set back");
                });
        h.succeed();
    }

    @GameTest(template = "field", timeoutTicks = HUNT_LIMIT, skyAccess = true)
    public static void aHunterChoosesWorkAndDeliversBeef(GameTestHelper h) {
        during(h, "Hartwood", DistrictKind.HUNTING_GROUND, () -> { }, (level, ground) -> {
            BlockPos tools = new BlockPos(5, 2, 6), output = new BlockPos(9, 2, 9);
            h.setBlock(tools, Blocks.BARREL);
            var box = (BarrelBlockEntity) h.getBlockEntity(tools);
            box.setItem(0, new ItemStack(Items.BOW));
            h.setBlock(output, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
            var crate = (WorkCrateBlockEntity) h.getBlockEntity(output);
            for (BlockPos pos : java.util.List.of(new BlockPos(4, 2, 4), new BlockPos(8, 2, 4), new BlockPos(6, 2, 8))) {
                h.spawn(EntityType.COW, pos).setNoAi(true);
            }
            var hunter = h.spawn(RoleGameTest.townsperson(), new BlockPos(6, 2, 6));
            hunter.setOutfit("hunter");
            h.assertTrue(Roles.role(hunter) == RoleKind.DISTRICT && Roles.station(hunter).isEmpty(), "hunter needs district work");
            h.assertTrue(Hunting.spare(level, ground) == 1, "one spare cow before the shift");
            boolean[] drew = {false};
            return () -> {
                drew[0] |= RoleGoal.goalOf(hunter).filter(g -> g.id().equals("hunt_game")).isPresent()
                        && hunter.getMainHandItem().is(Items.BOW) && box.countItem(Items.BOW) == 0;
                if (h.getTick() >= HUNT_LIMIT - 4) h.fail("drew=" + drew[0] + " " + RoleGameTest.doing(h, hunter));
                if (crate.countItem(Items.BEEF) == 0) return false;
                h.assertTrue(drew[0], "hunter must choose the job and fetch the bow");
                h.assertTrue(Hunting.game(level, ground).size() == 2 && Hunting.spare(level, ground) == 0, "keep a pair");
                h.succeed();
                return true;
            };
        });
    }

    @GameTest(template = "field", timeoutTicks = HUNT_LIMIT, skyAccess = true)
    public static void aHunterTakesGamePastAPairAndLeavesThePair(GameTestHelper h) {
        during(h, "Deerholt", DistrictKind.HUNTING_GROUND, () -> { }, (level, ground) -> {
            PathfinderMob hunter = h.spawn(RoleGameTest.townsperson(), new BlockPos(6, 2, 6));
            hunter.setNoAi(true);
            BlockPos p = new BlockPos(9, 2, 9);
            h.setBlock(p, WorkRegistry.WORK_CRATE.get().defaultBlockState().setValue(WorkCrateBlock.MARK, WorkMark.OUT));
            WorkCrateBlockEntity out = (WorkCrateBlockEntity) h.getBlockEntity(p);
            h.assertTrue(DistrictStock.outCrate(level, ground).filter(h.absolutePos(p)::equals).isPresent(), "missing out crate");
            for (int i = 0; i < 2; i++) {
                Cow cow = h.spawn(EntityType.COW, new BlockPos(4 + i * 4, 2, 4));
                cow.setNoAi(true);
            }
            h.assertTrue(Hunting.next(level, ground, 1, hunter.blockPosition()).isEmpty(), "a pair of a kind is never hunted");
            Cow third = h.spawn(EntityType.COW, new BlockPos(6, 2, 8));
            third.setNoAi(true);
            h.assertTrue(Hunting.spare(level, ground) == 1, "three cows leave one to take: " + Hunting.spare(level, ground));
            Optional<DistrictJob> shot = Hunting.next(level, ground, 1, hunter.blockPosition());
            h.assertTrue(shot.isPresent(), "a third cow should give a shot");
            // Allow real entity ticks for death and drops, with the level-one hand's cadence between arrows.
            DistrictJob job = shot.get();
            int[] wait = {0};
            return () -> {
                if (wait[0] > 0) {
                    wait[0]--;
                    return false;
                }
                DistrictJob.Stroke end = job.stroke(level, hunter);
                if (end == DistrictJob.Stroke.WALK) return false;
                if (end == DistrictJob.Stroke.MORE) {
                    wait[0] = DistrictHand.STROKE - 1;
                    return false;
                }
                h.assertTrue(end == DistrictJob.Stroke.LAST, "the hunt should end with the gathering: " + end);
                h.assertTrue(Hunting.game(level, ground).size() == 2, "the pair should be left");
                long beef = job.made.getOrDefault("minecraft:beef", 0L);
                h.assertTrue(beef > 0 && out.countItem(Items.BEEF) == beef,
                        "the crate should hold all the gathered beef: " + job.made + " crate=" + out.countItem(Items.BEEF));
                h.assertTrue(Hunting.next(level, ground, 1, hunter.blockPosition()).isEmpty(), "leave the pair");
                h.succeed();
                return true;
            };
        });
    }
}
