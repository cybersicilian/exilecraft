package com.cybersicilian.exile_core.hunt;

import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.component.ResolvableProfile;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** Event glue for hunt trophies: counting kills, keeping a trophy's species when it is taken down, its tooltip. */
final class HuntEvents {
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onBanner(net.neoforged.neoforge.event.level.BlockEvent.EntityPlaceEvent event) {
        FlyingBanners.placed(event);
    }

    /** Last, so a death another mod cancels (a totem, a revive) counts as no kill. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDeath(LivingDeathEvent e) {
        if (e.getEntity().level().isClientSide()) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) return;
        if (!HuntTrophies.earnsTrophies(e.getEntity().getType())) return;
        HuntTrophies.recordKill(player, e.getEntity());
    }

    /**
     * A player killed by another player drops their own head (Ian, 2026-11-29: Players Drop Heads, whose data pack has
     * no NeoForge 1.21.1 build). Deaths to mobs, falls or oneself drop none, so a head is a duel's trophy, not a toll.
     */
    @SubscribeEvent
    public void onPlayerDrops(LivingDropsEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer victim) || victim instanceof FakePlayer) return;
        if (!(e.getSource().getEntity() instanceof ServerPlayer killer) || killer instanceof FakePlayer || killer == victim) return;
        ItemStack head = new ItemStack(Items.PLAYER_HEAD);
        head.set(DataComponents.PROFILE, new ResolvableProfile(victim.getGameProfile()));
        e.getDrops().add(new ItemEntity(victim.level(), victim.getX(), victim.getY(), victim.getZ(), head));
    }

    /**
     * A mounted trophy's block entity keeps the species, but the vanilla banner and head loot tables copy only their
     * own components; put the species back on the dropped item.
     */
    @SubscribeEvent
    public void onDrops(BlockDropsEvent e) {
        Optional<ResourceLocation> species = HuntTrophies.species(e.getBlockEntity());
        if (species.isEmpty()) return;
        int score = HuntTrophies.score(e.getBlockEntity());
        for (ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            if (stack.is(e.getState().getBlock().asItem()) && !stack.has(HuntTrophies.TROPHY.get())) {
                stack.set(HuntTrophies.TROPHY.get(), species.get());
                if (score > 0) stack.set(HuntTrophies.TROPHY_SCORE.get(), score);
                return;
            }
        }
    }

    /** Client only in practice: says what the trophy wards, and its score under {@code hunting.trophy_score}. */
    @SubscribeEvent
    public void onTooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        HuntTrophies.species(stack).flatMap(BuiltInRegistries.ENTITY_TYPE::getOptional).ifPresent(type -> {
            e.getToolTip().add(Component.translatable("exile_core.hunt.tooltip", type.getDescription())
                    .withStyle(ChatFormatting.GRAY));
            if (com.cybersicilian.exile_core.skills.FightSync.clientHas(
                    com.cybersicilian.exile_core.skills.HuntingPerks.TROPHY_SCORE)) {
                int score = HuntTrophies.score(stack);
                if (score > 0) {
                    e.getToolTip().add(Component.translatable("exile_core.hunt.trophy_score", score)
                            .withStyle(ChatFormatting.GOLD));
                }
            }
        });
    }
}
