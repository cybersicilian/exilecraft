package com.cybersicilian.exile_core.naming;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** A name tag named from the hand (no anvil, no XP) names a mob; a blank name clears it (#897). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class NameTagGameTest {
    private NameTagGameTest() {}

    @GameTest(template = "empty")
    public static void aTagNamedInHandNamesAMob(GameTestHelper helper) {
        ServerPlayer player = MockPlayers.join(helper, "namer");
        try {
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.NAME_TAG));
            helper.assertTrue(NameTags.rename(player, InteractionHand.MAIN_HAND, "  Bessie "), "a name tag in hand");
            ItemStack tag = player.getMainHandItem();
            helper.assertTrue("Bessie".equals(tag.getHoverName().getString()), "the tag reads Bessie");
            Cow cow = helper.spawn(EntityType.COW, new BlockPos(1, 2, 1));
            tag.interactLivingEntity(player, cow, InteractionHand.MAIN_HAND);
            helper.assertTrue(cow.hasCustomName() && "Bessie".equals(cow.getCustomName().getString()), "the cow is Bessie");

            ItemStack second = new ItemStack(Items.NAME_TAG);
            player.setItemInHand(InteractionHand.MAIN_HAND, second);
            NameTags.rename(player, InteractionHand.MAIN_HAND, "Daisy");
            NameTags.rename(player, InteractionHand.MAIN_HAND, " ");
            helper.assertFalse(player.getMainHandItem().has(DataComponents.CUSTOM_NAME), "a blank name clears it");
            helper.assertFalse(NameTags.rename(player, InteractionHand.OFF_HAND, "x"), "nothing to name in the off hand");
            helper.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }
}
