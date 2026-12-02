package com.cybersicilian.exile.compat.mixin.minetorio;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * MineTorio's hand crafting is cut (Ian, 2026-12-02): its key is neither registered (so Controls never lists it and no
 * options file binds it) nor bound. A {@link KeyMapping} listens on its default key, G, from its constructor on,
 * registered or not, so the binding is cleared as well: G is the accessories'.
 */
@Pseudo
@Mixin(targets = "com.projectreddog.minetorio.client.ClientSetup$ModBus", remap = false)
public abstract class NoHandCraftKeyMixin {
    @Unique
    private static final String HAND_CRAFT = "key.minetorio.hand_craft";

    @Redirect(method = "registerKeys", remap = false, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/neoforged/neoforge/client/event/RegisterKeyMappingsEvent;register(Lnet/minecraft/client/KeyMapping;)V"))
    private static void exile_compat$noHandCraftKey(RegisterKeyMappingsEvent event, KeyMapping key) {
        if (!HAND_CRAFT.equals(key.getName())) {
            event.register(key);
            return;
        }
        key.setKey(InputConstants.UNKNOWN);
        KeyMapping.resetMapping();
    }
}
