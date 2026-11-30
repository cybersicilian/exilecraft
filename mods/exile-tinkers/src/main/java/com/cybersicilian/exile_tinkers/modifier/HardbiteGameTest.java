package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_frontier.gametest.TestPlayers;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Adamant's verb, Hardbite (#934): a head that mines faster the more blast-resistant the block, little on stone and
 * most on obsidian. The modifier is checked on a cobalt pickaxe (adamant comes from Oritech, which the dev runtime
 * lacks); with Oritech loaded, an adamant head must carry it.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class HardbiteGameTest {
    static final ModifierId HARDBITE = new ModifierId(ExileTinkers.id("hardbite"));

    private HardbiteGameTest() {
    }

    @GameTest(template = "empty")
    public static void hardbiteBitesHardestOnObsidian(GameTestHelper helper) {
        TestPlayers.TestPlayer player = TestPlayers.spawn(helper, Vec3.atBottomCenterOf(helper.absolutePos(new BlockPos(0, 1, 0))), "hardbite_test");
        ItemStack plain = FightVerbsGameTest.build(helper, "tconstruct:pickaxe", "tconstruct:cobalt", "tconstruct:wood", "tconstruct:wood");
        ItemStack biting = plain.copy();
        ToolStack.from(biting).addModifier(HARDBITE, 1);
        BlockPos at = helper.absolutePos(new BlockPos(1, 1, 0));
        float stone = speed(player, plain, Blocks.STONE.defaultBlockState(), at);
        float stoneBit = speed(player, biting, Blocks.STONE.defaultBlockState(), at);
        float obsidian = speed(player, plain, Blocks.OBSIDIAN.defaultBlockState(), at);
        float obsidianBit = speed(player, biting, Blocks.OBSIDIAN.defaultBlockState(), at);
        helper.assertTrue(stoneBit < stone * 1.2F, "little gain on stone: " + stone + " -> " + stoneBit);
        helper.assertTrue(obsidianBit > obsidian * 2F, "a deep bite on obsidian: " + obsidian + " -> " + obsidianBit);
        TestPlayers.remove(player);
        if (ModList.get().isLoaded("oritech")) {
            ItemStack adamant = FightVerbsGameTest.build(helper, "tconstruct:pickaxe", "exile_tinkers:adamant", "tconstruct:wood", "tconstruct:wood");
            helper.assertTrue(ToolStack.from(adamant).getModifierLevel(HARDBITE) == 1, "an adamant head gives Hardbite");
        }
        helper.succeed();
    }

    private static float speed(TestPlayers.TestPlayer player, ItemStack tool, BlockState state, BlockPos pos) {
        player.setItemInHand(InteractionHand.MAIN_HAND, tool);
        return player.getDigSpeed(state, pos);
    }
}
