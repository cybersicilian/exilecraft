package com.cybersicilian.exile_ramps;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;

/** A ramp, named after its material: "Oak Planks Ramp". The material rides on the stack as {@link RampRegistry#MATERIAL}. */
public class RampItem extends BlockItem {
    public RampItem(Block block, Properties properties) {
        super(block, properties);
    }

    /** One ramp made of {@code stairs}. */
    public static ItemStack of(Block stairs) {
        ItemStack stack = new ItemStack(RampRegistry.RAMP_ITEM.get());
        stack.set(RampRegistry.MATERIAL.get(), stairs);
        return stack;
    }

    /** The stairs this stack is made of. */
    public static Block materialOf(ItemStack stack) {
        Block stairs = stack.get(RampRegistry.MATERIAL.get());
        return stairs != null ? stairs : RampMaterial.DEFAULT;
    }

    @Override
    public Component getName(ItemStack stack) {
        return RampMaterial.rampName(materialOf(stack));
    }
}
