package com.cybersicilian.exile_core.alchemy.client;

import com.cybersicilian.exile_core.alchemy.QuickDrink;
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
 * The quick-drink key (#2930): drinks a flask from the belt ({@link QuickDrink}) with the weapon still in hand. Y,
 * because on foot nothing else claims it: Superb Warfare's towing key has Y only aboard its vehicles (priority 7 in
 * exile_keys/pack.json), so the two never meet (pack/tools/keybinds/keybinds.py checks it).
 */
public final class QuickDrinkKey {
    static final KeyMapping KEY = new KeyMapping("key.exile_core.quick_drink", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Y, "key.categories.exile_core");

    private QuickDrinkKey() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(KEY));
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick(Minecraft.getInstance()));
    }

    private static void tick(Minecraft mc) {
        boolean pressed = false;
        while (KEY.consumeClick()) pressed = true;   // one drink a tick however often it was pressed
        if (pressed && mc.player != null && mc.screen == null) PacketDistributor.sendToServer(new QuickDrink());
    }
}
