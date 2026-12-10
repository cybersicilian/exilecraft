package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.MotionVerbs;
import com.cybersicilian.exile_core.alchemy.Tensile;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The tensile draught's flip key (#2927): falls up to the ceiling, or drops back down ({@link Tensile}). Semicolon,
 * because no binding in the pack holds it (pack/tools/keybinds/keybinds.py checks it); the key sends only while the
 * draught is on or the player is already flipped, so off the draught it does nothing at all.
 */
public final class TensileKey {
    static final KeyMapping KEY = new KeyMapping("key.exile_core.flip_gravity", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_SEMICOLON, "key.categories.exile_core");

    private TensileKey() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
    }

    private static void tick(Minecraft mc) {
        boolean pressed = false;
        while (KEY.consumeClick()) pressed = true;   // one flip a tick however often it was pressed
        if (!pressed || mc.player == null || mc.screen != null) return;
        if (MotionVerbs.clientHas(Tensile.TENSILE) || Tensile.flipped(mc.player)) PacketDistributor.sendToServer(new Tensile.Flip());
    }
}
