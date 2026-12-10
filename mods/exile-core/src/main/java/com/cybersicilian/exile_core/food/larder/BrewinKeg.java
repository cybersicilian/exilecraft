package com.cybersicilian.exile_core.food.larder;

import java.util.List;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;

/**
 * Brewin' and Chewin's keg on the cellar's board (#2731). Its clock is its {@code fermentTime} of
 * {@code fermentTimeTotal}, both int fields of {@code KegBlockEntity} that count up to the whole (read off Brewin' and
 * Chewin' 4.5.0's class, #2739), and what it ferments is the
 * result of its {@code lastRecipeID}, which {@code KegFermentingMixin} hands over ({@link LastFerment}). A ferment that
 * ends as a fluid is poured by hand into mugs; the courier carries only what the keg's bottom face gives.
 */
final class BrewinKeg extends Ferment {
    BrewinKeg() {
        super("brewinandchewin", "keg", List.of("fermentTime"), List.of("fermentTimeTotal"));
    }

    @Override
    ItemStack brewing(ServerLevel level, BlockEntity be) {
        ResourceLocation id = be instanceof LastFerment k ? k.exile$lastFerment() : null;
        if (id == null) return ItemStack.EMPTY;
        return level.getRecipeManager().byKey(id)
                .map(h -> h.value().getResultItem(level.registryAccess()).copy())
                .orElse(ItemStack.EMPTY);
    }
}
