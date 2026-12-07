package com.cybersicilian.exile_tinkers.artefact.client;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.artefact.ArtefactItems;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import slimeknights.tconstruct.library.client.model.TinkerItemProperties;
import slimeknights.tconstruct.library.tools.item.ranged.ModifiableCrossbowItem;

/**
 * The model predicates an Artefact's borrowed form model reads (#2509): broken, charging and charge for every one (a
 * sword's block pose, a bow's draw), and the loaded ammo for a crossbow, as Neo Tinkers registers them for its own tools.
 * The repeater form (#2488) is not an Artefact but wears the same crossbow model, so it gets the crossbow's too.
 */
@EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ArtefactItemProperties {
    private ArtefactItemProperties() {}

    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> ArtefactItems.items().forEach(holder -> {
            Item item = holder.get();
            if (item instanceof ModifiableCrossbowItem) TinkerItemProperties.registerCrossbowProperties(item);
            else TinkerItemProperties.registerToolProperties(item);
        }));
        // The repeater (#2488) borrows the crossbow's model too: its draw and its racked bolt.
        e.enqueueWork(() -> TinkerItemProperties.registerCrossbowProperties(
                com.cybersicilian.exile_tinkers.registry.TinkersItems.REPEATER.get()));
    }
}
