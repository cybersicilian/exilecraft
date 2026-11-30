package com.cybersicilian.exile_tinkers.look;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A look template: carry it onto a piece of armor in any inventory slot (worn pieces too) and right-click to put its
 * look on; right-click again to take it off. Like a bundle, so one template dresses a whole set in one click per piece
 * and is never used up. Left-click still swaps as usual.
 */
public final class LookTemplateItem extends Item {
    public LookTemplateItem(Properties properties) {
        super(properties);
    }

    @Override
    public boolean overrideStackedOnOther(ItemStack template, Slot slot, ClickAction action, Player player) {
        ResourceLocation look = Looks.of(template);
        if (action != ClickAction.SECONDARY || look == null || !slot.allowModification(player)) {
            return false;
        }
        ItemStack armor = slot.getItem();
        if (!Looks.toggle(armor, look)) {
            return false;
        }
        slot.setChanged();
        player.playSound(SoundEvents.ARMOR_EQUIP_GENERIC.value(), 0.8F, Looks.of(armor) == null ? 0.8F : 1.1F);
        return true;
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation look = Looks.of(stack);
        return look == null ? super.getName(stack)
                : Component.translatable("item.exile_tinkers.look_template.named", Looks.name(look));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.exile_tinkers.look_template.description").withStyle(ChatFormatting.GRAY));
    }
}
