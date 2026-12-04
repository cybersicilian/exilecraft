package com.cybersicilian.exile_core.hunt;

import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Event glue for hunt trophies: counting kills, keeping a trophy's species when it is taken down, its tooltip. */
final class HuntEvents {
    /** Last, so a death another mod cancels (a totem, a revive) counts as no kill. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDeath(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!HuntTrophies.earnsTrophies(e.getEntity().getType())) return;
        HuntTrophies.recordKill(player, e.getEntity());
    }

    /**
     * A mounted trophy's block entity keeps the species, but the vanilla banner and head loot tables copy only their
     * own components; put the species back on the dropped item.
     */
    @SubscribeEvent
    public void onDrops(BlockDropsEvent e) {
        Optional<ResourceLocation> species = HuntTrophies.species(e.getBlockEntity());
        if (species.isEmpty()) return;
        for (ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.is(e.getState().getBlock().asItem()) && !stack.has(HuntTrophies.TROPHY.get())) {
                stack.set(HuntTrophies.TROPHY.get(), species.get());
                return;
            }
        }
    }

    /** Client only in practice: says what the trophy wards. */
    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent e) {
        HuntTrophies.species(e.getItemStack()).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional).ifPresent(type ->
                e.getToolTip().add(Component.translatable("exile_core.hunt.tooltip", type.getDescription())
                        .withStyle(ChatFormatting.GRAY)));
    }
}
