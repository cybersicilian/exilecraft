package com.cybersicilian.exile_core.gear;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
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

    /** The skill whose station this block is: anvil and smithing table, loom, engineering bench, Arcana bench. */
    static Skill station(BlockState state) {
        if (state.is(BlockTags.ANVIL) || state.is(Blocks.SMITHING_TABLE)) return Skill.SMITHING;
        if (state.is(Blocks.LOOM)) return Skill.FARMING;
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (id.equals("engineering_bench")) return Skill.ENGINEERING;
        if (id.equals("arcana_bench")) return Skill.ARCANA;
        return null;
    }

    /** A broken shield does not block. */
    @SubscribeEvent
    public void block(LivingShieldBlockEvent event) {
        if (BrokenGear.isBroken(event.getEntity().getUseItem())) event.setCanceled(true);
    }

    @SubscribeEvent
    public void tooltip(ItemTooltipEvent event) {
        if (BrokenGear.isBroken(event.getItemStack())) {
            event.getToolTip().add((BrokenGear.intactHead(event.getItemStack())
                    ? Component.literal("Intact Head · Fit a stick at a repair station")
                    : Component.translatable("exile_core.gear.broken")).withStyle(ChatFormatting.RED));
        }
    }

    @SubscribeEvent
    public void repair(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND) return;
        Skill skill = station(event.getLevel().getBlockState(event.getPos()));
        if (skill == null) return;
        ItemStack gear = event.getEntity().getMainHandItem();
        ItemStack material = event.getEntity().getOffhandItem();
        if (!gear.isDamageableItem() || !gear.isDamaged() || !BrokenGear.managed(gear)
                || !BrokenGear.fits(gear, material)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (BrokenGear.repair(gear, material, ExileSkills.level(player, skill))
                && !player.hasInfiniteMaterials()) material.shrink(1);
    }
}
