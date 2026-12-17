package com.cybersicilian.exile_core.compat.irons.focus;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Each spell focus adds its tier's spell power in the off hand, and only there (#3565). */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SpellFociGameTest {
    private SpellFociGameTest() {}

    @GameTest(template = "empty", batch = "spell_foci")
    public static void eachFocusAddsItsTiersSpellPowerInTheOffHand(GameTestHelper helper) {
        var attr = BuiltInRegistries.ATTRIBUTE.getHolder(SpellFocus.SPELL_POWER);
        if (attr.isEmpty()) { helper.fail("Iron's spell power attribute is not registered"); return; }
        for (int i = 0; i < SpellFoci.TIERS.size(); i++) {
            SpellFoci.Tier t = SpellFoci.TIERS.get(i);
            ItemStack stack = new ItemStack(SpellFoci.FOCI.get(i).get());
            ItemAttributeModifiers mods = stack.getItem().getDefaultAttributeModifiers(stack);
            double off = mods.modifiers().stream()
                    .filter(e -> e.attribute().is(SpellFocus.SPELL_POWER) && e.slot() == EquipmentSlotGroup.OFFHAND)
                    .mapToDouble(e -> e.modifier().amount()).sum();
            long elsewhere = mods.modifiers().stream().filter(e -> e.slot() != EquipmentSlotGroup.OFFHAND).count();
            helper.assertTrue(Math.abs(off - t.power()) < 1e-6, t.id() + " should add " + t.power() + " in the off hand, adds " + off);
            helper.assertTrue(elsewhere == 0, t.id() + " should add nothing outside the off hand");
            if (i > 0) helper.assertTrue(t.power() > SpellFoci.TIERS.get(i - 1).power(), t.id() + " should outdo the focus before it");
        }
        helper.succeed();
    }
}
