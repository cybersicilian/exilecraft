package com.cybersicilian.exile_core.client.perf;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;

final class MenuMemory {
    static void init() {
        boolean caves = PerfProfiles.launchOption("caveEffects", false);
        boolean heap = PerfProfiles.launchOption("menuHeap", PerfProfiles.compact());
        if (!heap && !caves) return;
        var window = new MenuHeap.Window();
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post tick) -> {
            var mc = Minecraft.getInstance();
            boolean idle = mc.getOverlay() == null && !mc.hasSingleplayerServer() && mc.getConnection() == null
                    && (mc.screen instanceof TitleScreen || mc.screen instanceof JoinMultiplayerScreen);
            if (idle && mc.level == null && caves) CavePostChain.releaseAtMenu();
            if (heap && window.ready(mc.level != null, idle, System.nanoTime())) window.start();
        });
    }
}
