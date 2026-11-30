package com.cybersicilian.exile_core.cosmetics;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ResolvableProfile;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Head mugs: both recipe directions, names, and a placed mug dropping itself with its head and skin. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HeadMugGameTest {
    private HeadMugGameTest() {}

    private static ItemStack craft(GameTestHelper helper, ItemStack... grid) {
        CraftingInput input = CraftingInput.of(grid.length, 1, List.of(grid));
        return helper.getLevel().getRecipeManager().getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .map(h -> h.value().assemble(input, helper.getLevel().registryAccess()))
                .orElse(ItemStack.EMPTY);
    }

    @GameTest(template = "empty")
    public static void headAndClayMakeAMugAndBack(GameTestHelper helper) {
        ItemStack mug = craft(helper, new ItemStack(Items.ZOMBIE_HEAD), new ItemStack(Items.CLAY_BALL));
        helper.assertTrue(mug.is(HeadMugs.ITEM.get()), "zombie head + clay ball made " + mug);
        helper.assertTrue(mug.get(HeadMugs.HEAD.get()).value() == Items.ZOMBIE_HEAD, "mug forgot its head");
        helper.assertTrue(mug.getHoverName().getString().equals("Zombie Head Mug"), "name was " + mug.getHoverName().getString());
        helper.assertTrue(craft(helper, mug).is(Items.ZOMBIE_HEAD), "mug alone did not give the head back");
        helper.assertTrue(craft(helper, new ItemStack(Items.STONE), new ItemStack(Items.CLAY_BALL)).isEmpty(), "stone made a mug");
        helper.assertTrue(craft(helper, new ItemStack(Items.ZOMBIE_HEAD), new ItemStack(Items.CLAY_BALL),
                new ItemStack(Items.CLAY_BALL)).isEmpty(), "two clay balls made a mug");
        ItemStack named = new ItemStack(Items.ZOMBIE_HEAD);
        named.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal("Keepsake"));
        helper.assertTrue(craft(helper, named, new ItemStack(Items.CLAY_BALL)).isEmpty(), "custom head data would be lost");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void playerMugKeepsSkinWhenBroken(GameTestHelper helper) {
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        ResolvableProfile profile = new ResolvableProfile(new GameProfile(UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5"), "Notch"));
        head.set(DataComponents.PROFILE, profile);
        ItemStack mug = craft(helper, new ItemStack(Items.CLAY_BALL), head);
        helper.assertTrue(mug.getHoverName().getString().equals("Notch's Mug"), "name was " + mug.getHoverName().getString());

        BlockPos below = new BlockPos(1, 1, 1), at = below.above();
        helper.setBlock(below, Blocks.STONE);
        helper.setBlock(at, HeadMugs.BLOCK.get());
        BlockPos abs = helper.absolutePos(at);
        if (!(helper.getLevel().getBlockEntity(abs) instanceof HeadMugBlockEntity be)) {
            helper.fail("no mug block entity");
            return;
        }
        be.applyComponentsFromItemStack(mug);
        List<ItemStack> drops = Block.getDrops(helper.getLevel().getBlockState(abs), helper.getLevel(), abs, be);
        helper.assertTrue(drops.size() == 1 && ItemStack.isSameItemSameComponents(drops.get(0), mug), "dropped " + drops);
        helper.assertTrue(HeadMugs.headOf(drops.get(0)).get(DataComponents.PROFILE).name().orElse("").equals("Notch"),
                "uncrafted head lost its profile");

        helper.setBlock(below, Blocks.AIR);
        helper.assertBlockNotPresent(HeadMugs.BLOCK.get(), at);
        helper.succeed();
    }
}
