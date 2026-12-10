package com.cybersicilian.exile.compat.mixin.everycomp;

import net.mehvahdjukaar.moonlight.api.platform.RegHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.level.ItemLike;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Every Compat hands its dedicated tab's items to every creative tab's contents event, and Moonlight's
 * {@code ItemToTabEvent.add(ResourceKey, ItemLike...)} makes a default stack of each (twice: to check it, then to add it)
 * before its NeoForge {@code addItems} drops them for not being that event's tab. That showed in the slow Creative
 * inventory opens of #3076; the call is now made only on the dedicated tab's own event (#3082). The module and general
 * tab callbacks ({@code registerItemsToExistingTabs}) are untouched, and on the matching tab the call is the same.
 *
 * <p>Pinned against Every Compat 1.21-2.11.62 and Moonlight 1.21.1-3.8.5 ({@code EveryCompat.registerItemsToTabs}, its one
 * {@code add(ResourceKey, ItemLike[])} call). {@code require = 0}: a version without that call loads unpatched.
 */
@Pseudo
@Mixin(targets = "net.mehvahdjukaar.every_compat.EveryCompat", remap = false)
abstract class DedicatedTabOnlyMixin {
    @Redirect(method = "registerItemsToTabs", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/mehvahdjukaar/moonlight/api/platform/RegHelper$ItemToTabEvent;add(Lnet/minecraft/resources/ResourceKey;[Lnet/minecraft/world/level/ItemLike;)V"))
    private static void exile_compat$onlyItsTab(RegHelper.ItemToTabEvent event, ResourceKey<CreativeModeTab> tab, ItemLike[] items) {
        if (BuiltInRegistries.CREATIVE_MODE_TAB.get(tab) == event.getTab()) event.add(tab, items);
    }
}
