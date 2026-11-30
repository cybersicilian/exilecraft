package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Gear asks for skill: an under-skilled diamond sword swings slower and loses its enchantments; a skilled one does not. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class WieldGameTest {
    private WieldGameTest() {}

    /** A fresh fake player: the mock server player runs the login event, which First Aid answers with a packet nobody receives. */
    private static ServerPlayer player(GameTestHelper helper) {
        return FakePlayerFactory.get(helper.getLevel(), new GameProfile(UUID.randomUUID(), "wield-test"));
    }

    private static Holder<Enchantment> sharpness(GameTestHelper helper) {
        return helper.getLevel().registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.SHARPNESS);
    }

    private static ItemStack heldSword(ServerPlayer player, Holder<Enchantment> sharp) {
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(sharp, 5);
        player.setItemInHand(InteractionHand.MAIN_HAND, sword);
        return sword;
    }

    @GameTest(template = "empty")
    public static void underSkilledSwordIsSlowAndPlain(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Holder<Enchantment> sharp = sharpness(helper);
        ItemStack sword = heldSword(player, sharp);
        Wielding.refresh(player);
        var speed = player.getAttribute(Attributes.ATTACK_SPEED).getModifier(Wielding.SPEED);
        if (speed == null || speed.amount() >= 0) {
            helper.fail("Blades 1 with a diamond sword should be slowed, got " + speed);
            return;
        }
        if (sword.getEnchantmentLevel(sharp) != 0 || EnchantmentHelper.getItemEnchantmentLevel(sharp, sword) != 0) {
            helper.fail("Sharpness should read 0 while under-skilled");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void skilledSwordIsFullStrength(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Holder<Enchantment> sharp = sharpness(helper);
        ItemStack sword = heldSword(player, sharp);
        Wielding.refresh(player);
        ExileXp.of(player).progress().addXp(Skill.WARRIOR, XpCurve.xpForLevel(WieldLevels.required(sword)));
        player.tickCount = 20; // the once-a-second recheck
        Wielding.refresh(player);
        if (player.getAttribute(Attributes.ATTACK_SPEED).getModifier(Wielding.SPEED) != null) {
            helper.fail("The slow modifier should be gone once Blades reaches the sword's level");
            return;
        }
        if (sword.getEnchantmentLevel(sharp) != 5 || EnchantmentHelper.getItemEnchantmentLevel(sharp, sword) != 5) {
            helper.fail("Sharpness should read 5 once skilled, got " + sword.getEnchantmentLevel(sharp));
            return;
        }
        helper.succeed();
    }
}
