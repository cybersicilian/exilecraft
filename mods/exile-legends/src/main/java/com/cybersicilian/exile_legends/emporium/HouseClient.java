package com.cybersicilian.exile_legends.emporium;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.common.NeoForge;

final class HouseClient {
    private HouseClient() {}

    static void init(IEventBus bus) {
        bus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(HouseOfBoul.DELEGATE.get(), EmporiumClient.RhevRenderer::new));
        NeoForge.EVENT_BUS.addListener(HouseClient::subtitle);
        HouseCast.init();
    }

    /** The captions live only as long as the actors. No chat, replay entry, diary or seen-scene mark. */
    private static void subtitle(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.level.dimension() != HouseOfBoul.LEVEL) return;
        HouseCast.caption(event);
        if (!HouseRooms.GALLERY.closerToCenterThan(mc.player.position(), 5)) return;
        var cast = mc.level.getEntitiesOfClass(BoulDelegate.class, mc.player.getBoundingBox().inflate(28));
        if (cast.isEmpty()) return;
        int index = cast.getFirst().beat();
        if (index < 0 || index >= HouseRules.SCRIPT.size()) return;
        var beat = HouseRules.SCRIPT.get(index);
        if (beat.line().isEmpty()) return;
        caption(event,beat.speaker(),"“"+beat.line()+"”");
    }

    static void caption(RenderGuiEvent.Post event, String speaker, String text) {
        Minecraft mc = Minecraft.getInstance();
        var g = event.getGuiGraphics();
        int mid = g.guiWidth() / 2;
        var lines = mc.font.split(Component.literal(text), Math.max(80, g.guiWidth() - 36));
        int y = g.guiHeight() - 57 - 11 * lines.size();
        int half = 10 + lines.stream().mapToInt(mc.font::width).max().orElse(48) / 2;
        g.fill(mid-half, y-5, mid+half, y+14+11*lines.size(), 0xDB130F16);
        g.drawCenteredString(mc.font, speaker, mid, y, 0xFFD28B);
        for (var line : lines) g.drawCenteredString(mc.font, line, mid, y += 11, 0xFFF5DE);
    }
}
