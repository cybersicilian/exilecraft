package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.AttackEntityEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Initial in-world forge repair: hold gear in the main hand and its repair material in the off hand. */
public final class GearEvents {
    @SubscribeEvent
    public void attack(AttackEntityEvent event) {
        if (BrokenGear.isBroken(event.getEntity().getMainHandItem())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (BrokenGear.isBroken(event.getItemStack())) {
            event.getToolTip().add(Component.translatable("exile_core.gear.broken").withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    public void repair(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !event.getLevel().getBlockState(event.getPos()).is(BlockTags.ANVIL)) return;
        ItemStack gear = event.getEntity().getMainHandItem();
        ItemStack material = event.getEntity().getOffhandItem();
        if (!gear.isDamageableItem() || !gear.isDamaged() || !BrokenGear.managed(gear)
                || material.isEmpty() || !gear.getItem().isValidRepairItem(gear, material)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (BrokenGear.repair(gear, material, ExileSkills.level(player, Skill.SMITHING))
                && !player.hasInfiniteMaterials()) material.shrink(1);
    }
}
