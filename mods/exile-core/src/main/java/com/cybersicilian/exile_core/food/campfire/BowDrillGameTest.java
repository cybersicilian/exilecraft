package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.GameType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The bow drill lights what flint and steel lights: fire on a bare floor, a cold campfire and a candle in place, and
 * nothing when aimed at the sky. The fake player is creative, so every draw catches and costs nothing; the
 * chance and the calories are {@code CampRules}' and {@code BowDrillItem}'s own.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class BowDrillGameTest {
    private static final BlockPos FLOOR = new BlockPos(1, 1, 1);
    private static final BlockPos SPOT = FLOOR.above();
    private static final GameProfile DRILLER =
            new GameProfile(java.util.UUID.fromString("b0d1e000-0000-4000-8000-00000000d211"), "bow_drill_test");

    private BowDrillGameTest() {}

    /** A creative player standing two blocks over {@link #SPOT}, looking straight down (or up, for the sky). */
    private static ServerPlayer drillerOver(GameTestHelper helper, float pitch) {
        // a FakePlayer, not makeMockServerPlayerInLevel: the mock's connection rejects NeoForge's attachment sync
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), DRILLER);
        player.gameMode.changeGameModeForPlayer(GameType.CREATIVE);
        Vec3 feet = Vec3.atBottomCenterOf(helper.absolutePos(SPOT.above(2)));
        player.moveTo(feet.x, feet.y, feet.z, 0f, pitch);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(CampfireRegistry.BOW_DRILL.get()));
        return player;
    }

    private static void draw(GameTestHelper helper, ServerPlayer player) {
        ItemStack drill = player.getMainHandItem();
        drill.getItem().finishUsingItem(drill, helper.getLevel(), player);
    }

    @GameTest(template = "empty")
    public static void setsFireOnTheFloor(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(SPOT, Blocks.AIR);
        draw(helper, drillerOver(helper, 90f));
        helper.assertBlockPresent(Blocks.FIRE, SPOT);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lightsAColdCampfire(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(SPOT, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false));
        draw(helper, drillerOver(helper, 90f));
        helper.assertBlockProperty(SPOT, CampfireBlock.LIT, true);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void lightsACandle(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(SPOT, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.LIT, false));
        draw(helper, drillerOver(helper, 90f));
        helper.assertBlockProperty(SPOT, BlockStateProperties.LIT, true);
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void nothingToLightInTheSky(GameTestHelper helper) {
        helper.setBlock(FLOOR, Blocks.STONE);
        helper.setBlock(SPOT, Blocks.AIR);
        ServerPlayer player = drillerOver(helper, -90f);
        if (BowDrillItem.target(helper.getLevel(), player) != null) {
            helper.fail("The drill found something to light while aimed at the open sky");
            return;
        }
        draw(helper, player);
        BlockState spot = helper.getBlockState(SPOT);
        if (!spot.isAir()) {
            helper.fail("Drilling at the sky changed the floor spot to " + spot);
            return;
        }
        helper.succeed();
    }
}
