package com.cybersicilian.exile_tinkers.modifier;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.animal.Pig;
import net.minecraft.world.entity.monster.Husk;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.helper.ToolAttackUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Immersive Armors' set gimmicks as Tinkers modifiers (docs/gear/immersive-armors.md): Aegis (divine) turns one hit
 * and then recharges, and never turns a hit with no attacker; Withering (wither, R3) withers a weapon's target and keeps
 * Wither I off whoever wears it; Fur-lined (the fur prefab, #1363) keeps its wearer from freezing.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class SetGimmickGameTest {
    private SetGimmickGameTest() {
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void aegisTurnsOneHitThenRecharges(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        Husk attacker = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(3, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, withModifier(helper, "tconstruct:plate_chestplate", TinkersModifiers.AEGIS));
        DamageSource hit = helper.getLevel().damageSources().mobAttack(attacker);
        float full = wearer.getHealth();

        wearer.hurt(helper.getLevel().damageSources().fall(), 1);
        helper.assertTrue(wearer.getHealth() < full, "a fall is never turned");
        float afterFall = wearer.getHealth();
        wearer.invulnerableTime = 0;
        wearer.hurt(hit, 2);
        helper.assertTrue(wearer.getHealth() == afterFall, "the first hit glances off");
        wearer.invulnerableTime = 0;
        wearer.hurt(hit, 2);
        helper.assertTrue(wearer.getHealth() < afterFall, "the next hit lands while the ward recharges");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void witheringWithersTheTarget(GameTestHelper helper) {
        Husk wielder = helper.spawnWithNoFreeWill(EntityType.HUSK, new BlockPos(1, 1, 1));
        Pig target = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(2, 1, 1));
        ItemStack stack = withModifier(helper, "tconstruct:sword", TinkersModifiers.WITHERING);
        wielder.setItemInHand(InteractionHand.MAIN_HAND, stack);
        ToolAttackUtil.attackEntity(ToolStack.from(stack), wielder, InteractionHand.MAIN_HAND, target,
                ToolAttackUtil.NO_COOLDOWN, false);
        helper.assertTrue(target.hasEffect(MobEffects.WITHER), "a Withering hit withers the target");
        helper.succeed();
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void witheringArmorKeepsWitherOff(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        wearer.setItemSlot(EquipmentSlot.CHEST, withModifier(helper, "tconstruct:plate_chestplate", TinkersModifiers.WITHERING));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        // The wearer's immunity is set when its equipment change is seen, on its next tick.
        helper.runAfterDelay(5, () -> {
            wearer.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
            bare.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 0));
            helper.assertTrue(bare.hasEffect(MobEffects.WITHER), "a bare pig takes Wither I");
            helper.assertTrue(!wearer.hasEffect(MobEffects.WITHER), "Withering armor keeps Wither I off");
            helper.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 40)
    public static void furLiningKeepsTheColdOff(GameTestHelper helper) {
        Pig wearer = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(1, 1, 1));
        wearer.setItemSlot(EquipmentSlot.FEET, withModifier(helper, "tconstruct:plate_boots", FurLining.FUR_LINED));
        Pig bare = helper.spawnWithNoFreeWill(EntityType.PIG, new BlockPos(3, 1, 1));
        helper.assertTrue(bare.canFreeze(), "a bare pig can freeze");
        helper.assertTrue(!wearer.canFreeze(), "one fur-lined piece keeps the cold off");
        helper.succeed();
    }

    private static ItemStack withModifier(GameTestHelper helper, String itemId, ModifierId modifier) {
        ResourceLocation id = ResourceLocation.parse(itemId);
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, itemId + " is a Tinkers tool");
        IModifiable item = (IModifiable) BuiltInRegistries.ITEM.get(id);
        ItemStack stack = ToolBuildHandler.buildItemRandomMaterials(item, helper.getLevel().random);
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(modifier, 1);
        tool.updateStack(stack);
        helper.assertTrue(tool.getModifierLevel(modifier) == 1, itemId + " carries " + modifier);
        return stack;
    }

}
