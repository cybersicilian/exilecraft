package com.cybersicilian.exile_core.body.continence.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.continence.ContinenceEvents;
import com.cybersicilian.exile_core.body.continence.ContinenceSync;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * A thin continence bar just over the calorie bar, the same width. Hidden while nearly empty so it only shows when it
 * has something to say; it turns amber when you need to go and red when it is urgent.
 */
public final class ContinenceHud {
    static final ResourceLocation LAYER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "continence");
    static final int BAR_WIDTH = 81;
    static final float SHOW_FROM = 0.25f;

    private ContinenceHud() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) -> e.registerAbove(VanillaGuiLayers.FOOD_LEVEL, LAYER, ContinenceHud::render));
    }

    static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        Player player = mc.player;
        float fill = ContinenceSync.clientFill;
        if (player == null || mc.options.hideGui || mc.gameMode == null || !mc.gameMode.canHurtPlayer()) return;
        if (player.getVehicle() instanceof LivingEntity || fill < SHOW_FROM) return;
        int right = g.guiWidth() / 2 + 91;
        int y = g.guiHeight() - mc.gui.rightHeight;
        mc.gui.rightHeight += 5;
        int x = right - BAR_WIDTH;
        g.fill(x, y + 2, right, y + 5, 0xC0201810);
        int filled = Math.round((BAR_WIDTH - 2) * Math.min(1f, fill));
        int colour = fill >= ContinenceEvents.CFG.urgentAt() ? 0xFFB03A2E
                : fill >= ContinenceEvents.CFG.needAt() ? 0xFFD08A2E : 0xFFB8A878;
        if (filled > 0) g.fill(x + 1, y + 3, x + 1 + filled, y + 4, colour);
    }
}
