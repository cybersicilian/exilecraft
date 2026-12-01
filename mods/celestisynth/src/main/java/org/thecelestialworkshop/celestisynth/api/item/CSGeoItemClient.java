package org.thecelestialworkshop.celestisynth.api.item;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import org.thecelestialworkshop.celestisynth.client.renderers.item.CSGeoWeaponRenderer;
import org.thecelestialworkshop.celestisynth.common.registry.CSItems;

/** Client only: gives every {@link CSGeoItem} its GeckoLib renderer. Call from the mod-bus {@link RegisterClientExtensionsEvent}. */
public final class CSGeoItemClient {
    private CSGeoItemClient() {
    }

    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        for (DeferredHolder<Item, ? extends Item> entry : CSItems.ITEMS.getEntries()) {
            Item item = entry.get();
            if (item instanceof CSGeoItem) event.registerItem(extensions(), item);
        }
    }

    private static <T extends Item & CSGeoItem> IClientItemExtensions extensions() {
        return new IClientItemExtensions() {
            private CSGeoWeaponRenderer<T> renderer;

            @Override
            public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (this.renderer == null) this.renderer = new CSGeoWeaponRenderer<>();
                return this.renderer;
            }

            @Override
            public HumanoidModel.ArmPose getArmPose(LivingEntity entityLiving, InteractionHand hand, ItemStack itemStack) {
                return HumanoidModel.ArmPose.ITEM;
            }
        };
    }
}
