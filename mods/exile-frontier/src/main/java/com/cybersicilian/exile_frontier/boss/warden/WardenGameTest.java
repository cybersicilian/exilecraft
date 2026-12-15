package com.cybersicilian.exile_frontier.boss.warden;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.boss.sense.NoiseField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Warden rework's rules (docs/bosses/09-warden.md § GameTests; #2292): who it hears, the hit that clears you, the
 * lance's line and the Triple Lance's clear patch, and the layer on vanilla's Warden (the bell's Warden is tagged, has
 * no brain of its own, cannot be hurt while it comes up, and the city takes back what is placed).
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WardenGameTest {
    private WardenGameTest() {
    }

    private static NoiseField.Source hear(NoiseField field, Map<UUID, Vec3> where, long now) {
        return field.hear(Vec3.ZERO, where, id -> 1.0, id -> false, now);
    }

    @GameTest(template = "empty", batch = "warden")
    public static void theLoudestIsHeardAndAChallengerMustBeatItByFifteen(GameTestHelper helper) {
        NoiseField field = new NoiseField();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID();
        Map<UUID, Vec3> where = new HashMap<>();
        where.put(a, new Vec3(4, 0, 0));
        where.put(b, new Vec3(0, 0, 4));
        field.add(a, 40.0F);
        field.add(b, 30.0F);
        helper.assertTrue(a.equals(hear(field, where, 0).player()), "the loudest source was not heard");
        field.add(b, 20.0F); // 50 against 40: louder, but not by 15
        helper.assertTrue(a.equals(hear(field, where, 1).player()), "a challenger 10 louder took its attention");
        field.add(b, 10.0F); // 60 against 40
        helper.assertTrue(b.equals(hear(field, where, 2).player()), "a challenger 20 louder did not take its attention");
        field.quiet(b, 45.0F); // 15: under the hearing line
        helper.assertTrue(a.equals(hear(field, where, 3).player()), "a source gone quiet was still held");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "warden")
    public static void aHardHitClearsYouForFortyTicks(GameTestHelper helper) {
        NoiseField field = new NoiseField();
        UUID a = UUID.randomUUID();
        Map<UUID, Vec3> where = Map.of(a, new Vec3(3, 0, 0));
        field.add(a, 80.0F);
        helper.assertTrue(hear(field, where, 0) != null, "a loud player was not heard");
        field.clear(a, 0, 40);
        helper.assertTrue(field.noise(a) == 0.0F, "a hard hit did not zero the noise");
        field.add(a, 90.0F);
        helper.assertTrue(hear(field, where, 39) == null, "a cleared player was heard inside 40 ticks");
        helper.assertTrue(hear(field, where, 41) != null, "a cleared player was never heard again");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "warden")
    public static void aDecoyIsHeardWhereItLands(GameTestHelper helper) {
        NoiseField field = new NoiseField();
        field.decoy(new Vec3(5, 0, 5), 80.0F, 0, 60);
        NoiseField.Source heard = hear(field, Map.of(), 10);
        helper.assertTrue(heard != null && heard.player() == null, "a rung bell was not heard");
        helper.assertTrue(hear(field, Map.of(), 61) == null, "a decoy outlasted its 60 ticks");
        helper.succeed();
    }

    @GameTest(template = "empty", batch = "warden")
    public static void aStepOffTheLockedLineClearsTheLance(GameTestHelper helper) {
        Vec3 from = new Vec3(0, 0, 0), target = new Vec3(10, 0, 0);
        LancePlan.Beam beam = LancePlan.fan(from, target, 1, List.of()).get(0);
        helper.assertTrue(beam.strikes(target), "the lance missed the spot it locked on");
        helper.assertTrue(!beam.strikes(target.add(0, 0, 2)), "two blocks off the line still struck");
        helper.assertTrue(beam.strikes(new Vec3(20, 0, 0.5)), "the lance did not run on past its target");
        helper.succeed();
    }

    /**
     * A Triple Lance that fires leaves a clear patch, every time. Where the struck player's own Sound Marks cover every
     * patch the Warden holds the volley instead (Ian, 2026-12-14: the first run showed "always fires and always leaves
     * a patch" cannot be kept, about 1 fight in 250). So: a planned fan always has its patch, a hold is only ever the
     * marks' doing (the same shot with no marks is never held), and holds stay rare.
     */
    @GameTest(template = "empty", batch = "warden")
    public static void theTripleLanceAlwaysLeavesAClearPatch(GameTestHelper helper) {
        Random random = new Random(2292);
        int held = 0;
        for (int run = 0; run < 500; run++) {
            Vec3 from = new Vec3(random.nextDouble() * 10 - 5, 0, random.nextDouble() * 10 - 5);
            double a = random.nextDouble() * Math.PI * 2, r = 6 + random.nextDouble() * 12;
            Vec3 target = from.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            List<Vec3> marks = new ArrayList<>();
            for (int i = 0; i < 4; i++) { // the struck player's own trail
                marks.add(target.add(random.nextDouble() * 6 - 3, 0, random.nextDouble() * 6 - 3));
            }
            List<LancePlan.Beam> fan = LancePlan.fan(from, target, 3, marks);
            if (fan.isEmpty()) {
                held++;
            } else {
                helper.assertTrue(fan.size() == 3, "a Triple Lance is three beams");
                helper.assertTrue(LancePlan.clearPatch(fan, target, marks) != null,
                        "run " + run + ": a volley was planned with no clear 2 x 2 patch within 3 blocks of the target");
            }
            List<LancePlan.Beam> unmarked = LancePlan.fan(from, target, 3, List.of());
            helper.assertTrue(unmarked.size() == 3 && LancePlan.clearPatch(unmarked, target, List.of()) != null,
                    "run " + run + ": with no Sound Marks the volley was held or left no patch");
        }
        helper.assertTrue(held <= 10, "the Triple Lance was held in " + held + " of 500 shots: a hold should be rare");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 60, batch = "warden")
    public static void theBellsWardenIsALayerOnVanillas(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos bell = helper.absolutePos(new BlockPos(1, 2, 1));
        level.setBlockAndUpdate(bell, WardenRegistry.SCULK_TUNING_BELL.get().defaultBlockState());
        WardenFight fight = WardenFight.summon(level, bell);
        helper.assertTrue(fight != null, "the bell's Warden was not made");
        Entity e = level.getEntity(fight.boss);
        helper.assertTrue(e instanceof Warden, "the fight is not laid over a vanilla Warden");
        Warden warden = (Warden) e;
        helper.assertTrue(warden.getTags().contains(WardenFight.TAG), "the bell's Warden is not tagged");
        helper.assertTrue(warden.isNoAi(), "vanilla's brain still runs under the layer");
        helper.assertTrue(LayerFights.of(warden, WardenFight.class) == fight, "the fight is not kept by its Warden");
        helper.assertTrue(fight.bossHurt(level, warden, level.damageSources().generic(), 10.0F) == 0.0F,
                "it could be hurt while it came up");
        helper.assertTrue(WardenFight.ofBell(level, bell) == fight, "the bell does not know its fight");
        // What is placed in the plaza is noted, to go back as sculk vein.
        BlockPos put = bell.offset(2, 0, 0);
        level.setBlockAndUpdate(put, Blocks.COBBLESTONE.defaultBlockState());
        fight.placed(level, put, null);
        helper.assertTrue(fight.placed.has(put), "a placed block was not noted");
        helper.runAtTickTime(20, () -> {
            LayerFights.of(level).end(level, fight.boss);
            helper.assertTrue(!level.getBlockState(put).is(Blocks.COBBLESTONE), "the city did not take the placed block back");
            warden.discard();
            level.setBlockAndUpdate(bell, Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(put, Blocks.AIR.defaultBlockState());
            helper.succeed();
        });
    }
}
