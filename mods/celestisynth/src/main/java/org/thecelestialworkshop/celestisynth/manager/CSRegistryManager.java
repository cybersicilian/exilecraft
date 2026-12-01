package org.thecelestialworkshop.celestisynth.manager;

import net.neoforged.bus.api.IEventBus;
import org.thecelestialworkshop.celestisynth.common.capabilities.CSEntityCapabilityProvider;
import org.thecelestialworkshop.celestisynth.common.registry.*;

public final class CSRegistryManager {

    static void registerRegistries(IEventBus modBus) {
        CSAttributes.ATTRIBUTES.register(modBus);
        CSEntityTypes.ENTITY_TYPES.register(modBus);
        CSItems.ITEMS.register(modBus);
        CSBlocks.BLOCKS.register(modBus);
        CSParticleTypes.PARTICLE_TYPES.register(modBus);
        CSSoundEvents.SOUND_EVENTS.register(modBus);
        CSFeatures.FEATURES.register(modBus);
        CSStructures.STRUCTURE_TYPE.register(modBus);
        CSStructures.STRUCTURE_PIECE.register(modBus);
        CSCreativeTabs.CREATIVE_MODE_TABS.register(modBus);
        CSMobEffects.MOB_EFFECTS.register(modBus);
        CSStructureModifiers.STRUCTURE_MODIFIER_SERIALIZERS.register(modBus);
        CSEntityCapabilityProvider.ATTACHMENT_TYPES.register(modBus);
    }
}
