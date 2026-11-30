package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.Accessories;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;

/**
 * The worn shield (Curios loaded): only shields fit its slot, a use draws it into an empty off hand only, and it goes
 * back to its slot afterwards. Registered only by {@code compat/curios/CuriosShield} (no {@code @GameTestHolder}).
 */
@PrefixGameTestTemplate(false)
public final class WornShieldGameTest {
    private WornShieldGameTest() {}

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID)
    public static void wornShieldIsDrawnAndPutBack(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.nameUUIDFromBytes("worn-shield".getBytes()), "worn-shield"));
        SlotContext slot = new SlotContext(Accessories.SHIELD, player, 0, false, true);
        helper.assertTrue(CuriosApi.getCuriosInventory(player).flatMap(i -> i.getStacksHandler(Accessories.SHIELD))
                .map(h -> h.getSlots() == 1).orElse(false), "the player has one shield slot");
        helper.assertTrue(CuriosApi.isStackValid(slot, new ItemStack(Items.SHIELD)), "a shield fits the shield slot");
        helper.assertFalse(CuriosApi.isStackValid(slot, new ItemStack(Items.IRON_SWORD)), "a sword doesn't");

        player.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.TORCH));
        WornShield.draw(player);
        helper.assertTrue(player.getOffhandItem().is(Items.TORCH), "no shield worn: the off hand is left alone");

        ItemStack shield = new ItemStack(Items.SHIELD);
        shield.setDamageValue(7);
        CuriosApi.getCuriosInventory(player).flatMap(i -> i.getStacksHandler(Accessories.SHIELD)).orElseThrow()
                .getStacks().setStackInSlot(0, shield);
        WornShield.draw(player);
        helper.assertTrue(player.getOffhandItem().is(Items.TORCH) && WornShield.worn(player).is(Items.SHIELD),
                "a full off hand never draws the shield");

        player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
        WornShield.draw(player);
        helper.assertTrue(player.getOffhandItem().is(Items.SHIELD) && player.getOffhandItem().getDamageValue() == 7,
                "an empty off hand draws the worn shield, the same stack");
        helper.assertTrue(WornShield.worn(player).isEmpty(), "the slot is empty while it is drawn");

        WornShield.putBack(player);
        helper.assertTrue(player.getOffhandItem().isEmpty() && WornShield.worn(player).getDamageValue() == 7,
                "once the block is over the shield goes back to its slot");
        helper.succeed();
    }
}
