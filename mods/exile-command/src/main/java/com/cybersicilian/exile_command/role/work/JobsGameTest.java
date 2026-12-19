package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.district.Districts;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.role.RoleGameTest;
import com.cybersicilian.exile_commons.world.SettlementData;
import java.util.Optional;
import java.util.function.BiConsumer;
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
        try {
            Districts.District d = town.districts.paint(kind, c.getX() - 5, c.getZ() - 5, c.getX() + 5, c.getZ() + 5,
                    (x, z) -> true, c.getX(), c.getZ()).orElseThrow();
            body.accept(h.getLevel(), d);
        } finally {
            data.forget(town.settlement.id);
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

    @GameTest(template = "field", timeoutTicks = 40, skyAccess = true)
    public static void aHunterTakesGamePastAPairAndLeavesThePair(GameTestHelper h) {
        on(h, "Deerholt", DistrictKind.HUNTING_GROUND, () -> { }, (level, ground) -> {
            PathfinderMob hunter = h.spawn(RoleGameTest.townsperson(), new BlockPos(6, 2, 6));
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
            // A new hunter hits half the time: sixty arrows miss about once in 10^18.
            DistrictJob.Stroke end = work(level, shot.get(), hunter, 60 * (Hunting.DRAW + 2) + Hunting.SETTLE + 5);
            h.assertTrue(end == DistrictJob.Stroke.LAST, "the hunt should end with the gathering: " + end);
            h.assertTrue(Hunting.game(level, ground).size() == 2, "the pair should be left: " + Hunting.game(level, ground).size());
            h.assertTrue(shot.get().made.containsKey("minecraft:beef"), "the hunter should gather the meat: " + shot.get().made);
            h.assertTrue(Hunting.next(level, ground, 1, hunter.blockPosition()).isEmpty(), "with the pair left there is no more to take");
        });
        h.succeed();
    }
}
