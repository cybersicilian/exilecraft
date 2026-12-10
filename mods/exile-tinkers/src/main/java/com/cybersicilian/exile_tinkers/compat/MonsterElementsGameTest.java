package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import net.saksolm.monsterexpansion.capabilities.IMonsterArmor;
import net.saksolm.monsterexpansion.capabilities.IMonsterWeapon;
import net.saksolm.monsterexpansion.capabilities.ModCapabilities;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * A Fiery Tinkers sword hits Monster Expansion's hitzones as FIRE and a Freezing one as ICE, by level; a Fire
 * Protection chestplate resists FIRE (#1471).
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class MonsterElementsGameTest {
    private MonsterElementsGameTest() {
    }

    @GameTest(template = "empty")
    public static void aFierySwordHitsAsFire(GameTestHelper helper) {
        ItemStack sword = with(tool(helper, "sword"), MonsterElements.FIERY);
        int fire = ModifierUtil.getModifierLevel(sword, MonsterElements.FIERY);
        int ice = ModifierUtil.getModifierLevel(sword, MonsterElements.FREEZING);
        helper.assertTrue(fire > 0, "the sword is fiery");
        if (ice <= fire) {
            MonsterElements.Hit hit = MonsterElements.weapon(sword);
            helper.assertTrue(hit.kind() == MonsterElements.Kind.FIRE, "fiery hits as fire, got " + hit.kind());
            helper.assertTrue(hit.damage() == fire * MonsterElements.PER_LEVEL, "damage by level, got " + hit.damage());
            if (ModList.get().isLoaded("monsterexpansion")) {
                IMonsterWeapon cap = sword.getCapability(ModCapabilities.WEAPON_DATA);
                helper.assertTrue(cap != null && cap.getElementType(sword) == DamageTypes.ElementType.FIRE, "the port reads FIRE");
                helper.assertTrue(cap.getWeaponType(sword) == DamageTypes.WeaponType.SLASHING, "weapon_data's type is kept");
            }
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void aFreezingSwordHitsAsIce(GameTestHelper helper) {
        ItemStack sword = with(with(tool(helper, "sword"), MonsterElements.FREEZING), MonsterElements.FREEZING);
        int fire = ModifierUtil.getModifierLevel(sword, MonsterElements.FIERY);
        int ice = ModifierUtil.getModifierLevel(sword, MonsterElements.FREEZING);
        if (ice > fire) {
            MonsterElements.Hit hit = MonsterElements.weapon(sword);
            helper.assertTrue(hit.kind() == MonsterElements.Kind.ICE, "freezing hits as ice, got " + hit.kind());
            helper.assertTrue(hit.damage() == ice * MonsterElements.PER_LEVEL, "damage by level, got " + hit.damage());
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void fireProtectionResistsFire(GameTestHelper helper) {
        ItemStack plate = with(tool(helper, "plate_chestplate"), MonsterElements.FIRE_PROTECTION_ID);
        int level = ModifierUtil.getModifierLevel(plate, MonsterElements.FIRE_PROTECTION_ID);
        helper.assertTrue(MonsterElements.fireResist(plate) == level * MonsterElements.FIRE_PROTECTION, "fire by level");
        helper.assertTrue(MonsterElements.weapon(plate).kind() == MonsterElements.Kind.NONE, "armour lends no element");
        if (ModList.get().isLoaded("monsterexpansion")) {
            IMonsterArmor cap = plate.getCapability(ModCapabilities.ARMOR_DATA);
            helper.assertTrue(cap != null && cap.getResistance(DamageTypes.ElementType.FIRE) >= MonsterElements.FIRE_PROTECTION,
                    "the port reads the resistance");
        }
        helper.succeed();
    }

    private static ItemStack tool(GameTestHelper helper, String path) {
        var item = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", path));
        helper.assertTrue(item instanceof IModifiable, "Tinkers' " + path);
        return ToolBuildHandler.buildItemRandomMaterials((IModifiable) item, helper.getLevel().random);
    }

    private static ItemStack with(ItemStack stack, slimeknights.tconstruct.library.modifiers.ModifierId id) {
        ToolStack tool = ToolStack.from(stack);
        tool.addModifier(id, 1);
        return tool.createStack();
    }
}
