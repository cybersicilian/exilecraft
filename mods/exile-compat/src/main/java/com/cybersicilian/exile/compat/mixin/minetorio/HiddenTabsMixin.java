package com.cybersicilian.exile.compat.mixin.minetorio;

import java.util.Set;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * The row of tabs MineTorio draws beside the inventory and its own screens leaves out what the pack cut (Ian,
 * 2026-12-02): hand crafting, the power suit and research. {@code ScreenTabs} places a tab by its ordinal and neither
 * draws nor clicks one placed before 0, so a hidden tab is placed there and those after it close up.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.client.ScreenTabs", remap = false)
public abstract class HiddenTabsMixin {
    /** Names in {@code ScreenTabs.Tab} the row leaves out. */
    @Unique
    private static final Set<String> HIDDEN = Set.of("HAND_CRAFT", "ARMOR", "RESEARCH");

    @Redirect(method = {"slot", "pageOf"}, remap = false, require = 2, at = @At(value = "INVOKE", remap = false,
            target = "Lcom/projectreddog/minetorio/client/ScreenTabs$Tab;ordinal()I"))
    private static int exile_compat$place(@Coerce Enum<?> tab) {
        if (HIDDEN.contains(tab.name())) return -1;
        int place = 0;
        for (Object each : tab.getDeclaringClass().getEnumConstants()) {
            if (each == tab) break;
            if (!HIDDEN.contains(((Enum<?>) each).name())) place++;
        }
        return place;
    }
}
