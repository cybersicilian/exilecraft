package org.thecelestialworkshop.celestisynth.common.registry;

import org.thecelestialworkshop.celestisynth.Celestisynth;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.RangedAttribute;
import net.neoforged.neoforge.event.entity.EntityAttributeModificationEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.neoforged.neoforge.registries.DeferredHolder;

public class CSAttributes {
    public static final DeferredRegister<Attribute> ATTRIBUTES = DeferredRegister.create(Registries.ATTRIBUTE, Celestisynth.MODID);

    public static final DeferredHolder<Attribute, Attribute> CELESTIAL_DAMAGE = createDefaultRangedAttribute("celestial_damage", 1);
    public static final DeferredHolder<Attribute, Attribute> CELESTIAL_DAMAGE_REDUCTION = createDefaultRangedAttribute("celestial_damage_reduction", 1);

    public static void modifyEntityAttributes(EntityAttributeModificationEvent event) {
        event.getTypes().forEach((entity) -> {
            for (var attribute : ATTRIBUTES.getEntries()) {
                event.add(entity, attribute);
            }
        });
    }

    public static DeferredHolder<Attribute, Attribute> createDefaultRangedAttribute(String id, double defaultValue) {
        return ATTRIBUTES.register(id, () -> new RangedAttribute("attribute.celestisynth." + id, defaultValue, -1024.0, 1024.0));
    }
}
