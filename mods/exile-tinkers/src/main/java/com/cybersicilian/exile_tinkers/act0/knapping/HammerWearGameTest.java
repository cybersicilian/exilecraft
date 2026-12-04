package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Hammerstone wear (#221) on the game test server ({@code ./gradlew :exile-tinkers:runGameTestServer}): the first
 * strike splits one stone off the stack with its knapping row's {@code hammer_uses} as durability, the rest of the
 * stack moves to another slot, a worn stone does not stack with fresh ones, and it breaks on its last use.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class HammerWearGameTest {
    private HammerWearGameTest() {}

    @GameTest(template = "empty")
    public static void hammerstoneWearsAndBreaks(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "knap_" + id.toString().substring(0, 8)));
        p.getInventory().clearContent();
        p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.FLINT, 5));
        int uses = KnapTable.hammerUses(new ItemStack(Items.FLINT));
        HammerWear.strike(p, InteractionHand.MAIN_HAND);
        ItemStack worn = p.getMainHandItem();
        if (worn.getCount() != 1 || worn.getMaxDamage() != uses || worn.getDamageValue() != 1) {
            throw new GameTestAssertException("first strike should leave one flint at 1/" + uses + ", got " + worn.getCount()
                    + " at " + worn.getDamageValue() + "/" + worn.getMaxDamage());
        }
        if (p.getInventory().countItem(Items.FLINT) != 5) throw new GameTestAssertException("the rest of the stack went missing");
        if (ItemStack.isSameItemSameComponents(worn, new ItemStack(Items.FLINT))) {
            throw new GameTestAssertException("a worn hammerstone would stack with fresh flint");
        }
        for (int i = 1; i < uses; i++) HammerWear.strike(p, InteractionHand.MAIN_HAND);
        if (!p.getMainHandItem().isEmpty()) throw new GameTestAssertException("the hammerstone should break on use " + uses);
        if (p.getInventory().countItem(Items.FLINT) != 4) throw new GameTestAssertException("breaking should cost only the worn stone");
        h.succeed();
    }
}
