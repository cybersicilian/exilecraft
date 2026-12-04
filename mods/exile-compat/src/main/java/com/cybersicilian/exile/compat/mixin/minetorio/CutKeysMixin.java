package com.cybersicilian.exile.compat.mixin.minetorio;

import com.mojang.blaze3d.platform.InputConstants;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MineTorio keys for what the pack cut are neither registered (so Controls never lists them and no options file binds
 * them) nor bound: hand crafting (Ian, 2026-12-02), the minimap (Ian, 2026-12-03; the Wilderness atlas maps the
 * world, {@link NoMinimapMixin}) and the full map screen on M (Ian, 2026-12-04: "The M key still shows a map"; the
 * key was its only way in, #2105). A {@link KeyMapping} listens on its default key from its constructor on, registered
 * or not, so each binding is cleared as well: G, for one, is the accessories'.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.client.ClientSetup$ModBus", remap = false)
public abstract class CutKeysMixin {
    @Unique
    private static final Set<String> CUT = Set.of(
            "key.minetorio.hand_craft",
            "key.minetorio.map",
            "key.minetorio.minimap",
            "key.minetorio.minimap_smaller",
            "key.minetorio.minimap_bigger");

    @Redirect(method = "registerKeys", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/neoforged/neoforge/client/event/RegisterKeyMappingsEvent;register(Lnet/minecraft/client/KeyMapping;)V"))
    private static void exile_compat$cutKeys(RegisterKeyMappingsEvent event, KeyMapping key) {
        if (!CUT.contains(key.getName())) {
            event.register(key);
            return;
        }
        key.setKey(InputConstants.UNKNOWN);
        KeyMapping.resetMapping();
    }
}
