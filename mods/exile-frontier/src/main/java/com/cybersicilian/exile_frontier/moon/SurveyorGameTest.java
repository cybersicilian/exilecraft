package com.cybersicilian.exile_frontier.moon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.selenarch.StarwatchDish;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.gametest.ChunkHold;
import com.cybersicilian.exile_frontier.gametest.TestEnd;
import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Surveyor's report-or-not outcome (#1164), headless, on a bare dish (a tether stone and the gimbal where an
 * unturned Shelf has them): a live transmitter over a live dish sends for its full window and wakes the observatory;
 * each answer (mast cut, no dish, out of range, a block in the line, a redstone jam, the gimbal mined) breaks the
 * link; and blows aimed at its upper part cut the mast, while a blow on the hull does not.
 */
@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class SurveyorGameTest {
    private SurveyorGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = SurveyorEntity.SEND_TICKS + 120, batch = "moon_surveyor_report")
    public static void aLiveLinkReportsAndWakesTheObservatory(GameTestHelper helper) {
        Dish dish = Dish.build(helper);
        SurveyorEntity surveyor = dish.surveyor(Vec3.atCenterOf(dish.gimbal()).add(0.0, SurveyorEntity.PERCH, 0.0));
        int[] sending = {0};
        helper.startSequence()
                .thenExecute(surveyor::spot)
                .thenWaitUntil(() -> {
                    if (surveyor.sending()) sending[0]++;
                    helper.assertTrue(surveyor.reported(), "it never reported over a live link");
                })
                .thenExecute(() -> {
                    helper.assertTrue(sending[0] >= SurveyorEntity.SEND_TICKS - 2, "it sent for only " + sending[0] + " ticks");
                    helper.assertTrue(FoundryData.get(dish.level().getServer()).hasFlag(StarwatchDish.WOKEN),
                            "the report did not wake the observatory");
                    helper.assertFalse(surveyor.sending(), "it kept sending after the report");
                    helper.assertTrue(surveyor.mode() == SurveyorEntity.Mode.SURVEY, "it did not go back to its survey");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "moon_surveyor_answers")
    public static void everyAnswerBreaksTheLink(GameTestHelper helper) {
        Dish dish = Dish.build(helper);
        ServerLevel level = dish.level();
        BlockPos gimbal = dish.gimbal();
        Vec3 from = Vec3.atCenterOf(gimbal).add(0.0, SurveyorEntity.PERCH, 0.0);
        helper.startSequence()
                .thenExecute(() -> {
                    helper.assertTrue(gimbal.equals(StarwatchDish.dishAt(level, dish.tether())), "the dish was not found from the tether");
                    expect(helper, SurveyorLink.Link.REACHES, SurveyorLink.test(level, from, true, gimbal), "a live link");
                    expect(helper, SurveyorLink.Link.MAST_CUT, SurveyorLink.test(level, from, false, gimbal), "a cut mast");
                    expect(helper, SurveyorLink.Link.NO_DISH, SurveyorLink.test(level, from, true, null), "no dish");
                    expect(helper, SurveyorLink.Link.OUT_OF_RANGE,
                            SurveyorLink.test(level, from.add(0.0, SurveyorLink.RANGE, 0.0), true, gimbal), "too far");
                    level.setBlock(gimbal.above(3), Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
                    expect(helper, SurveyorLink.Link.BLOCKED, SurveyorLink.test(level, from, true, gimbal), "a block in the line");
                    level.setBlock(gimbal.above(3), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    level.setBlock(gimbal.east(), Blocks.REDSTONE_BLOCK.defaultBlockState(), Block.UPDATE_ALL);
                    expect(helper, SurveyorLink.Link.JAMMED, SurveyorLink.test(level, from, true, gimbal), "a redstone jam");
                    level.setBlock(gimbal.east(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    expect(helper, SurveyorLink.Link.REACHES, SurveyorLink.test(level, from, true, gimbal), "the jam lifted");
                    level.setBlock(gimbal, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    expect(helper, SurveyorLink.Link.BROKEN, SurveyorLink.test(level, from, true, gimbal), "the gimbal mined");
                    helper.assertTrue(StarwatchDish.dishAt(level, dish.tether()) == null, "a mined dish was still found");
                })
                .thenSucceed();
    }

    @GameTest(template = "empty", timeoutTicks = 40, batch = "moon_surveyor_mast")
    public static void blowsOnTheMastCutIt(GameTestHelper helper) {
        Dish dish = Dish.build(helper);
        Vec3 at = Vec3.atBottomCenterOf(dish.tether()).add(0.0, 3.0, 0.0);
        SurveyorEntity surveyor = dish.surveyor(at);
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(at.x, at.y, at.z + 3.0, 0.0F, 0.0F);
        TestEnd.then(helper, () -> dish.level().getServer().getPlayerList().remove(player));
        helper.startSequence()
                .thenExecute(() -> {
                    float body = surveyor.getMaxHealth() * SurveyorEntity.MAST_SHARE;
                    strike(surveyor, player, 0.1, body);
                    helper.assertTrue(surveyor.mastUp(), "a blow on the hull cut the mast");
                    strike(surveyor, player, 0.95, body * 0.6F);
                    helper.assertTrue(surveyor.mastUp(), "one light blow on the mast cut it");
                    strike(surveyor, player, 0.95, body * 0.6F);
                    helper.assertFalse(surveyor.mastUp(), "blows on the mast did not cut it");
                    helper.assertTrue(surveyor.isAlive(), "cutting the mast killed it");
                    helper.assertTrue(surveyor.mode() == SurveyorEntity.Mode.DOWNED, "with its mast cut it still flew");
                    expect(helper, SurveyorLink.Link.MAST_CUT,
                            SurveyorLink.test(dish.level(), surveyor.mastTip(), surveyor.mastUp(), dish.gimbal()), "after the cut");
                })
                .thenSucceed();
    }

    /** {@code player} looks at {@code height} up the Surveyor and strikes it for {@code amount}. */
    private static void strike(SurveyorEntity surveyor, ServerPlayer player, double height, float amount) {
        surveyor.invulnerableTime = 0;
        player.lookAt(EntityAnchorArgument.Anchor.EYES, surveyor.position().add(0.0, surveyor.getBbHeight() * height, 0.0));
        surveyor.hurt(surveyor.damageSources().playerAttack(player), amount);
    }

    private static void expect(GameTestHelper helper, SurveyorLink.Link want, SurveyorLink.Link got, String what) {
        helper.assertTrue(want == got, what + ": " + got + ", not " + want);
    }

    /** A bare dish: the tether stone over the test and the gimbal where an unturned Shelf has it, its chunks held. */
    private record Dish(GameTestHelper helper, ServerLevel level, BlockPos tether, BlockPos gimbal) {
        static Dish build(GameTestHelper helper) {
            ServerLevel level = helper.getLevel();
            BlockPos tether = helper.absolutePos(new BlockPos(1, 2, 1)).immutable();
            BlockPos gimbal = StarwatchDish.planDish(tether);
            ChunkHold.box(level, new ChunkPos(tether), new ChunkPos(gimbal)).untilEnd(helper);
            level.setBlock(tether, Blocks.LODESTONE.defaultBlockState(), Block.UPDATE_ALL);
            level.setBlock(gimbal, Blocks.WAXED_CUT_COPPER.defaultBlockState(), Block.UPDATE_ALL);
            AABB around = new AABB(Vec3.atCenterOf(tether), Vec3.atCenterOf(gimbal)).inflate(32.0);
            TestEnd.then(helper, () -> {
                level.getEntitiesOfClass(SurveyorEntity.class, around).forEach(Entity::discard);
                for (BlockPos p : new BlockPos[] {tether, gimbal, gimbal.above(3), gimbal.east()}) {
                    level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                }
            });
            return new Dish(helper, level, tether, gimbal);
        }

        /** A Surveyor at {@code at}, bound to this dish. */
        SurveyorEntity surveyor(Vec3 at) {
            SurveyorEntity surveyor = MoonFauna.SURVEYOR.get().create(level);
            helper.assertTrue(surveyor != null, "no Surveyor made");
            surveyor.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
            surveyor.post(tether, gimbal);
            level.addFreshEntity(surveyor);
            return surveyor;
        }
    }
}
