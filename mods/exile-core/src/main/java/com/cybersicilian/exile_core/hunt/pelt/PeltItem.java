package com.cybersicilian.exile_core.hunt.pelt;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A pelt, named for its species ("Tiger Pelt", "Salted Tiger Pelt"). */
public final class PeltItem extends Item {
    public PeltItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation species = stack.get(Pelts.SPECIES.get());
        if (species == null) return super.getName(stack);
        String key = stack.has(Pelts.SALTED.get()) ? "item.exile_core.pelt.salted" : "item.exile_core.pelt.of";
        return Pelts.type(species).<Component>map(t -> Component.translatable(key, t.getDescription()))
                .orElseGet(() -> super.getName(stack));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> lines, TooltipFlag flag) {
        String key = stack.has(Pelts.SALTED.get()) ? "item.exile_core.pelt.salted.tip" : "item.exile_core.pelt.tip";
        lines.add(Component.translatable(key).withStyle(ChatFormatting.GRAY));
    }
}
