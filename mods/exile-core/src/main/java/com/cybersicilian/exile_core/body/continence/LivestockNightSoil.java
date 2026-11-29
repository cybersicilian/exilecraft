package com.cybersicilian.exile_core.body.continence;

import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Fed livestock leave manure for the soil (Design tab: Climate, soil and living things), as night soil, the one
 * fertiliser: an adult in {@link #LIVESTOCK} fed its breeding food drops one at its feet. Once per feeding, since an
 * animal in love takes no more food until it has bred and its cooldown has passed (#439).
 */
public final class LivestockNightSoil {
    public static final TagKey<EntityType<?>> LIVESTOCK = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "leaves_night_soil"));

    /** Fires before vanilla's {@code Animal.mobInteract}, so it checks the same rule that feeding will pass. */
    @SubscribeEvent
    public void onFeed(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || !(event.getTarget() instanceof Animal animal)) return;
        if (!animal.getType().is(LIVESTOCK) || !animal.isFood(event.getItemStack())) return;
        if (animal.getAge() != 0 || !animal.canFallInLove()) return;
        Block.popResource(event.getLevel(), animal.blockPosition(), ContinenceEvents.nightSoil(1));
    }
}
