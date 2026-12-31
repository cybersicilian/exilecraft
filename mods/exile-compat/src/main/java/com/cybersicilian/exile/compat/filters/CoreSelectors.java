package com.cybersicilian.exile.compat.filters;

import com.cybersicilian.exile_core.api.ExileServices;
import java.util.Optional;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/** One bridge for first-party consumers. Core and Command have no dependency on a particular filter mod. */
public final class CoreSelectors {
    private CoreSelectors() {}

    public static void install(IEventBus modBus) {
        ExileServices.installItemSelectors((level, sample) -> {
            if (!ItemRules.configured(sample)) return Optional.empty();
            var rule = ItemRules.compile(sample);
            return Optional.of(candidate -> !candidate.isEmpty()
                    && !ItemStack.isSameItemSameComponents(rule.item(), candidate) && rule.test(level, candidate));
        });
        modBus.addListener((RegisterGameTestsEvent event) -> event.register(CrateFilterGameTest.class));
    }
}
