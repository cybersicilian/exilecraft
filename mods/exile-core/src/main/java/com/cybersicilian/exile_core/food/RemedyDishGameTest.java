package com.cybersicilian.exile_core.food;

import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.ExileBody;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #80's last cure: a Remedy Cook's dish is the medicinal dish, so eating one cures an infected wound and leaves other
 * sicknesses to their own cures. A fake player stands in, as in {@code body/BodyCallersGameTest}.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class RemedyDishGameTest {
    private RemedyDishGameTest() {}

    @GameTest(template = "empty")
    public static void aRemedyDishCuresInfection(GameTestHelper helper) {
        ServerPlayer player = FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "remedy_eater"));
        ExileBody.sicken(player, Sickness.INFECTION);
        ExileBody.sicken(player, Sickness.FOOD_POISONING);
        helper.assertTrue(ExileBody.data(player).sicknesses().active(Sickness.INFECTION), "the wound did not infect");
        CookingPerks.mend(player);
        helper.assertFalse(ExileBody.data(player).sicknesses().active(Sickness.INFECTION), "a remedy dish left the infection");
        helper.assertTrue(ExileBody.data(player).sicknesses().active(Sickness.FOOD_POISONING),
                "a remedy dish cured food poisoning, which is the purging draught's");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void butcheryPreservesOtherDropsAndCannotRecut(GameTestHelper h) {
        if (!net.neoforged.fml.ModList.get().isLoaded("farmersdelight")) { h.succeed(); return; }
        var loot = new java.util.ArrayList<net.minecraft.world.item.ItemStack>();
        var raw = new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHICKEN, 2);
        var stamp = new FoodStamp(7, 1, 15, 3, 4, true);
        raw.set(ExileFood.STAMP.get(),stamp);
        loot.add(raw);
        loot.add(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.FEATHER));
        CookingPerks.dress(loot);
        CookingPerks.dress(loot);
        h.assertTrue(loot.size()==3 && loot.getFirst().getCount()==4, "Two chickens yield four cuts only once");
        h.assertTrue(loot.getFirst().get(ExileFood.STAMP.get()).batchDay()==7, "Cutting preserves age");
        h.assertTrue(loot.get(1).is(net.minecraft.world.item.Items.BONE_MEAL) && loot.get(1).getCount()==2,
                "Every dressed bird yields its bone meal");
        h.assertTrue(loot.getLast().is(net.minecraft.world.item.Items.FEATHER),"Non-meat loot survives");
        h.assertTrue(!CookingPerks.isRoot(new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BAKED_POTATO)),
                "Baked dishes are not clamp roots");
        h.succeed();
    }
}
