package com.cybersicilian.exile_core.compat.computercraft;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * A turtle hits with its tool's own attack damage (#534). CC: Tweaked's fake player never ticks, so the tool it holds
 * never adds its attribute modifiers and every tool turtle hits for the base 1.0 times the upgrade's
 * {@code damageMultiplier}. For a tool in {@link #TOOLS} (the Tinkers tools the pack's turtle upgrades take) the
 * damage is the base plus the tool's main-hand attack modifiers, as a player holding it would deal; the pack's
 * upgrades set the multiplier to 1. CC's own upgrades (diamond tools, which the pack cuts) keep CC's numbers.
 */
public final class TurtleToolStats {
    /** Tools whose stats a turtle uses, one sub-tag per job; the exile-progression data pack fills it beside its
     *  Tinkers turtle upgrades (tools/progression/generators/computers). Empty without the pack: CC's numbers. */
    public static final TagKey<Item> TOOLS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "turtle_tools"));

    private TurtleToolStats() {}

    /** The attack damage a turtle holding {@code tool} deals before the upgrade's multiplier. */
    public static double attackDamage(double base, ItemStack tool) {
        if (tool.isEmpty() || !tool.is(TOOLS)) return base;
        double[] add = {0}, scaleBase = {0}, scaleTotal = {1};
        tool.forEachModifier(EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.value() != Attributes.ATTACK_DAMAGE.value()) return;
            double amount = modifier.amount();
            AttributeModifier.Operation op = modifier.operation();
            if (op == AttributeModifier.Operation.ADD_VALUE) add[0] += amount;
            else if (op == AttributeModifier.Operation.ADD_MULTIPLIED_BASE) scaleBase[0] += amount;
            else scaleTotal[0] *= 1 + amount;
        });
        double withAdds = base + add[0];
        return Math.max(0, (withAdds + withAdds * scaleBase[0]) * scaleTotal[0]);
    }
}
