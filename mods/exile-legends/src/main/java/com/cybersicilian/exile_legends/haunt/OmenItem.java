package com.cybersicilian.exile_legends.haunt;

import java.util.List;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;

/**
 * A carved stone omen ({@code exile_legends:omen}, #3240): dropped by delve lords and found in hoards, set into a
 * Haunt Lantern's frame to shape the next run and widen its hoard by one roll.
 */
public final class OmenItem extends Item {
    public static final String KEY = "omen";

    public OmenItem(Properties properties) {
        super(properties);
    }

    public static ItemStack of(OmenTable.OmenDef def) {
        return ofId(def.id());
    }

    public static ItemStack ofId(ResourceLocation id) {
        ItemStack stack = new ItemStack(HauntInit.OMEN.get());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString(KEY, id.toString()));
        return stack;
    }

    public static Optional<ResourceLocation> omenId(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof OmenItem)) return Optional.empty();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) return Optional.empty();
        CompoundTag tag = data.copyTag();
        if (!tag.contains(KEY)) return Optional.empty();
        return Optional.ofNullable(ResourceLocation.tryParse(tag.getString(KEY)));
    }

    @Override
    public Component getName(ItemStack stack) {
        Optional<ResourceLocation> id = omenId(stack);
        if (id.isPresent()) {
            return Component.translatable("omen." + id.get().getNamespace() + "." + id.get().getPath());
        }
        return super.getName(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, context, tooltip, flag);
        omenId(stack).ifPresent(id -> tooltip.add(
                Component.translatable("omen." + id.getNamespace() + "." + id.getPath() + ".desc")
                        .withStyle(ChatFormatting.GRAY)));
    }
}
