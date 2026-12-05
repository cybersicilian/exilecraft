package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.atlas.AtlasFinder;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.sounds.SoundEvents;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * M opens the atlas you carry, wherever it is (its Curios slot first, then the inventory), as using it from the hand
 * does (Ian, 2026-12-04: the atlas is the pack's map, so M is its key). Without an atlas M does nothing. Superb
 * Warfare's tactical map shares M but opens only with its Tactical Terminal worn, and first, so M never opens both.
 */
@EventBusSubscriber(modid = ExileWilderness.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class AtlasKey {
    static final KeyMapping KEY = new KeyMapping("key.exile_wilderness.atlas", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_M, "key.categories.exile_core");

    private AtlasKey() {
    }

    @SubscribeEvent
    static void register(RegisterKeyMappingsEvent event) {
        event.register(KEY);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    private static void tick() {
        boolean pressed = false;
        while (KEY.consumeClick()) {
            pressed = true;
        }
        Minecraft mc = Minecraft.getInstance();
        if (!pressed || mc.player == null || mc.screen != null || AtlasFinder.find(mc.player).isEmpty()) {
            return;
        }
        mc.player.playSound(SoundEvents.BOOK_PAGE_TURN, 1.0f, 0.9f);
        AtlasScreen.open(null);
    }
}
