package com.cybersicilian.exile_core.stack;

import com.cybersicilian.exile.rules.stack.StackSizes;
import net.minecraft.core.component.DataComponents;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.ModifyDefaultComponentsEvent;

/** Runs after other component listeners so every registered stackable default gets true x4. */
@EventBusSubscriber(modid = "exile_core", bus = EventBusSubscriber.Bus.MOD)
public final class StackComponents {
    private StackComponents() {}

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void modifyDefaults(ModifyDefaultComponentsEvent event) {
        event.getAllItems().forEach(item -> {
            int original = item.components().getOrDefault(DataComponents.MAX_STACK_SIZE, 1);
            if (original > 1) {
                event.modify(item, patch -> patch.set(DataComponents.MAX_STACK_SIZE, StackSizes.defaultSize(original)));
            }
        });
    }
}
