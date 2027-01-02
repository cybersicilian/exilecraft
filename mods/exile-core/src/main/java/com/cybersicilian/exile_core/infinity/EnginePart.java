package com.cybersicilian.exile_core.infinity;

import com.cybersicilian.exile_core.ExileCore;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/** Fixed registry identities for the construction stock and specialist processes. */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public enum EnginePart {
    STARSTEEL_PLATE, DRAWSTEEL_PLATE, BEARING_RACE, CARBIDE_ROLLER, UNFINISHED_BEARING,
    GRAVITATIONAL_BEARING, CRYOGENIC_COOLANT, CONDENSED_ATMOSPHERE, STARFIRE_TEMPERED_ALLOY,
    RESONANCE_INSULATOR, FOLDED_SPACE, RECORDED_MATTER_PATTERN, REINFORCED_STARSTEEL_GIRDER,
    PRISMIUM_FIELD_COIL, INSULATED_CONDUIT, CRYOGENIC_CONDUIT, RESONANCE_CAPACITOR,
    QUANTUM_REGULATOR, SYNTHETIC_BLANK, CUT_LENS, POLISHED_LENS, CONTAINMENT_LENS, ARTIFICIAL_SINGULARITY;

    public final ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name().toLowerCase(Locale.ROOT));

    public ItemStack stack() { return new ItemStack(BuiltInRegistries.ITEM.get(id)); }

    @SubscribeEvent
    public static void register(RegisterEvent event) {
        event.register(Registries.ITEM, helper -> {
            for (EnginePart part : values()) helper.register(part.id, new Item(new Item.Properties()));
        });
    }
}
