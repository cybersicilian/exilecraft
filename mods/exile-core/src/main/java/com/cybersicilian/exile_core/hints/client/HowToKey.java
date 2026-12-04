package com.cybersicilian.exile_core.hints.client;

import com.cybersicilian.exile_core.hints.HowTo;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.HitResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The How-to key: H, looking at a block, stands its how-to cards again ({@link HowTo}). H because it was free in
 * every situation and reads as "how to" (docs/feedback.md, "How a process is taught").
 */
public final class HowToKey {
    static final KeyMapping KEY = new KeyMapping("key.exile_core.how_to", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.exile_core");

    private HowToKey() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            Minecraft mc = Minecraft.getInstance();
            boolean pressed = false;
            while (KEY.consumeClick()) pressed = true;
            if (pressed && mc.player != null && mc.screen == null && mc.hitResult != null
                    && mc.hitResult.getType() == HitResult.Type.BLOCK) {
                PacketDistributor.sendToServer(new HowTo());
            }
        });
    }
}
