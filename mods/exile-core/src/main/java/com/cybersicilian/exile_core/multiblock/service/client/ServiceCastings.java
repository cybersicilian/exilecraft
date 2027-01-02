package com.cybersicilian.exile_core.multiblock.service.client;

import java.util.Map;
import net.minecraft.resources.ResourceLocation;

/** Generated from service_castings.json by tools/multiblocks/service_castings.py. */
final class ServiceCastings {
    private ServiceCastings() {}
    record Profile(String face, String deck) {}
    static final Map<ResourceLocation, Profile> CAPS = Map.ofEntries(
            Map.entry(ResourceLocation.parse("create:encased_fan"), new Profile("fan", "deck_bellows")),
            Map.entry(ResourceLocation.parse("create:brass_casing"), new Profile("chamber", "deck_shafts")),
            Map.entry(ResourceLocation.parse("minecraft:copper_grate"), new Profile("exchanger", "deck_coils")),
            Map.entry(ResourceLocation.parse("create:millstone"), new Profile("recovery", "deck_stones")),
            Map.entry(ResourceLocation.parse("create:fluid_tank"), new Profile("condenser", "deck_coils")),
            Map.entry(ResourceLocation.parse("create:item_vault"), new Profile("vessel", "deck_reservoir")),
            Map.entry(ResourceLocation.parse("create:chute"), new Profile("chute", "deck_rollers")),
            Map.entry(ResourceLocation.parse("exile_core:installation_indexing_carriage"), new Profile("indexer", "deck_rollers")),
            Map.entry(ResourceLocation.parse("exile_core:installation_separator_spindle"), new Profile("spindle", "deck_stones")),
            Map.entry(ResourceLocation.parse("exile_core:installation_split_anvil"), new Profile("anvil", "deck_shafts")),
            Map.entry(ResourceLocation.parse("exile_core:installation_brine_manifold"), new Profile("manifold", "deck_reservoir")),
            Map.entry(ResourceLocation.parse("exile_core:installation_induction_cradle"), new Profile("induction", "deck_coils")),
            Map.entry(ResourceLocation.parse("exile_core:installation_resistance_bank"), new Profile("resistor", "deck_fins")),
            Map.entry(ResourceLocation.parse("exile_core:installation_reflux_head"), new Profile("reflux", "deck_reservoir")));
}
