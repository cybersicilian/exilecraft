package com.cybersicilian.exile_core.vitals;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;

/**
 * A crystal shard: set it on a face and it grows ({@link GrowingCrystal}). A Stamina Shard carried also charges as
 * you spend stamina ({@link Crystals#spent}), and turns into a Stamina Crystal when full.
 */
public class ShardItem extends BlockItem {
    private static final String CHARGE = "exile_charge";
    final Crystals.Kind kind;

    public ShardItem(Crystals.Kind kind, Block block, Properties properties) {
        super(block, properties);
        this.kind = kind;
    }

    static float charge(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getFloat(CHARGE);
    }

    static void setCharge(ItemStack stack, float charge) {
        CustomData.update(DataComponents.CUSTOM_DATA, stack, (CompoundTag t) -> t.putFloat(CHARGE, charge));
    }

    @Override
    public boolean isBarVisible(ItemStack stack) { return kind == Crystals.Kind.STAMINA && charge(stack) > 0; }

    @Override
    public int getBarWidth(ItemStack stack) { return Math.round(13f * Math.min(1f, charge(stack) / Crystals.CHARGE)); }

    @Override
    public int getBarColor(ItemStack stack) { return kind.colour; }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
        if (kind == Crystals.Kind.STAMINA) {
            lines.add(Component.translatable("item_text.exile_core.stamina_shard.charge",
                    Math.round(100f * charge(stack) / Crystals.CHARGE)).withStyle(ChatFormatting.GRAY));
        }
    }
}
