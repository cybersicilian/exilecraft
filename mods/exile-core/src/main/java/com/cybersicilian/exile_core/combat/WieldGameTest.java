package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import com.cybersicilian.exile.rules.AimSpread;
import net.minecraft.world.phys.Vec3;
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

/** Waiting for the swing preserves every effect on a first sword. */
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
    public static void sightAndProjectileAgree(GameTestHelper helper) {
        Vec3 level = new Vec3(0, 0, 3);
        var sight = new AimSpread.Offset(.08, .03);
        Vec3 ray = RangedAim.aim(level, sight, 0);
        helper.assertTrue(Math.abs(ray.length() - 3) < 1e-6, "preserve launch speed");
        helper.assertTrue(Math.abs(-ray.x / ray.z - sight.right()) < 1e-6
                && Math.abs(ray.y / ray.z - sight.up()) < 1e-6, "project onto the sight, including screen right");
        Vec3 vertical = RangedAim.aim(new Vec3(0, 3, 0), sight, 0);
        helper.assertTrue(vertical.x < 0 && vertical.z < 0 && Math.abs(vertical.length() - 3) < 1e-6,
                "looking straight up retains the yaw basis");
        helper.assertTrue(RangedAim.aim(level, AimSpread.Offset.CENTRE, 0).equals(level), "true at centre");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void freshSwordIsSlowAndSharp(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Holder<Enchantment> sharp = sharpness(helper);
        ItemStack sword = heldSword(player, sharp);
        Wielding.refresh(player);
        var speed = player.getAttribute(Attributes.ATTACK_SPEED).getModifier(Wielding.SPEED);
        if (speed == null || speed.amount() >= 0) {
            helper.fail("Warrior 1 with a diamond sword should be slowed, got " + speed);
            return;
        }
        helper.assertTrue(sword.getEnchantmentLevel(sharp) == 5
                && EnchantmentHelper.getItemEnchantmentLevel(sharp, sword) == 5, "Sharpness on the first swing");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setItemInHand(InteractionHand.OFF_HAND, sword);
        Wielding.refresh(player);
        helper.assertTrue(sword.getEnchantmentLevel(sharp) == 5, "Sharpness in the other hand");
        helper.assertTrue(player.getAttribute(Attributes.ATTACK_SPEED).getModifier(Wielding.SPEED) == null,
                "putting the sword away clears the slowdown");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void skilledSwordIsFullStrength(GameTestHelper helper) {
        ServerPlayer player = player(helper);
        Holder<Enchantment> sharp = sharpness(helper);
        ItemStack sword = heldSword(player, sharp);
        Wielding.refresh(player);
        ExileXp.of(player).progress().addXp(Skill.WARRIOR, XpCurve.xpForLevel(WieldLevels.rating(sword)));
        player.tickCount = 20; // the once-a-second recheck
        Wielding.refresh(player);
        if (player.getAttribute(Attributes.ATTACK_SPEED).getModifier(Wielding.SPEED) != null) {
            helper.fail("The slow modifier should be gone once Warrior meets the handling rating");
            return;
        }
        if (sword.getEnchantmentLevel(sharp) != 5 || EnchantmentHelper.getItemEnchantmentLevel(sharp, sword) != 5) {
            helper.fail("Sharpness should read 5 once skilled, got " + sword.getEnchantmentLevel(sharp));
            return;
        }
        helper.succeed();
    }
}
