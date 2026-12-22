package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.modifier.FightVerbsGameTest;
import com.cybersicilian.exile_tinkers.modifier.TinkersModifiers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * The Act 8 mining tier (#929, #860): an Enderite head is the tier-8 head and carries Displace (#1073); a manyullyn
 * head is not. With a mod that has a tier-8 ore on the runtime (-PwithCelestech), that ore refuses the manyullyn pick
 * (no drops) and yields to the Enderite one, through the real harvest check.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class TierEightGameTest {
    private TierEightGameTest() {
    }

    @GameTest(template = "empty")
    public static void enderiteIsTheTierEightHead(GameTestHelper helper) {
        ItemStack enderite = pick(helper, "exile_tinkers:enderite");
        ItemStack manyullyn = pick(helper, "tconstruct:manyullyn");
        helper.assertTrue(HeadMaterials.anyHeadIn(enderite, TierEight.HEADS), "an Enderite head is a tier-8 head");
        helper.assertFalse(HeadMaterials.anyHeadIn(manyullyn, TierEight.HEADS), "a manyullyn head is not");
        helper.assertTrue(ToolStack.from(enderite).getModifierLevel(TinkersModifiers.DISPLACE) == 1, "Enderite carries Displace");
        BlockState stone = Blocks.STONE.defaultBlockState();
        helper.assertTrue(TierEight.canHarvest(stone, manyullyn), "blocks outside the tier take any tool");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void tierEightOreRefusesALowerPick(GameTestHelper helper) {
        Block ore = BuiltInRegistries.BLOCK.getTag(TierEight.BLOCKS).flatMap(set -> set.stream().findFirst())
                .map(Holder::value).orElse(null);
        if (ore == null) {
            ExileTinkers.LOGGER.info("no tier-8 ore on this runtime; run with -PwithCelestech for the harvest check");
            helper.succeed();
            return;
        }
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 0));
        helper.setBlock(new BlockPos(1, 1, 0), ore);
        BlockState state = helper.getLevel().getBlockState(at);
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))), "tier8_test");
        player.setItemInHand(InteractionHand.MAIN_HAND, pick(helper, "tconstruct:manyullyn"));
        boolean lower = player.hasCorrectToolForDrops(state, helper.getLevel(), at);
        float lowerSpeed = player.getDigSpeed(state, at);
        player.setItemInHand(InteractionHand.MAIN_HAND, pick(helper, "exile_tinkers:enderite"));
        boolean tierEight = player.hasCorrectToolForDrops(state, helper.getLevel(), at);
        TestPlayers.remove(player);
        helper.assertFalse(lower, BuiltInRegistries.BLOCK.getKey(ore) + " refuses a manyullyn pick (speed " + lowerSpeed + ")");
        helper.assertTrue(tierEight, BuiltInRegistries.BLOCK.getKey(ore) + " yields to an Enderite pick");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void actSevenHeadsMeetTheHiveTier(GameTestHelper helper) {
        ItemStack lower = pick(helper, "tconstruct:manyullyn");
        helper.assertFalse(HeadMaterials.anyHeadIn(lower, TierEight.TIER_SEVEN_HEADS), "manyullyn is below Act 7");
        helper.assertTrue(HeadMaterials.anyHeadIn(pick(helper, "exile_tinkers:starsteel"), TierEight.TIER_SEVEN_HEADS), "starsteel is Act 7");
        helper.assertTrue(HeadMaterials.anyHeadIn(pick(helper, "exile_tinkers:enderite"), TierEight.TIER_SEVEN_HEADS), "Act 8 also clears Act 7");
        Block hive = BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse("exile_wilderness:hive_seam"));
        if (hive != Blocks.AIR) {
            BlockState state = hive.defaultBlockState();
            helper.assertFalse(TierEight.canHarvest(state, lower), "hive seam refuses manyullyn");
            helper.assertTrue(TierEight.canHarvest(state, pick(helper, "exile_tinkers:starsteel")), "hive seam takes starsteel");
            BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 0));
            helper.setBlock(new BlockPos(1, 1, 0), hive);
            TestPlayers.TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(pos), "tier7_test");
            player.setItemInHand(InteractionHand.MAIN_HAND, lower);
            boolean lowerHarvest = player.hasCorrectToolForDrops(state, helper.getLevel(), pos);
            player.setItemInHand(InteractionHand.MAIN_HAND, pick(helper, "exile_tinkers:starsteel"));
            boolean higherHarvest = player.hasCorrectToolForDrops(state, helper.getLevel(), pos);
            TestPlayers.remove(player);
            helper.assertFalse(lowerHarvest, "harvest event refuses the lower pick");
            helper.assertTrue(higherHarvest, "harvest event accepts the Act 7 pick");
        }
        helper.succeed();
    }

    private static ItemStack pick(GameTestHelper helper, String head) {
        return FightVerbsGameTest.build(helper, "tconstruct:pickaxe", head, "tconstruct:wood", "tconstruct:wood");
    }
}
