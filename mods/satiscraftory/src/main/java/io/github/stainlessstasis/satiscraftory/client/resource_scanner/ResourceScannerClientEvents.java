package io.github.stainlessstasis.satiscraftory.client.resource_scanner;

import io.github.stainlessstasis.manifold.client.radial_menu.RadialMenuOption;
import io.github.stainlessstasis.manifold.client.radial_menu.RadialMenuScreen;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.SatiscraftoryConfig;
import io.github.stainlessstasis.satiscraftory.item.ResourceScannerItem;
import io.github.stainlessstasis.satiscraftory.resource_scan.OreKinds;
import io.github.stainlessstasis.satiscraftory.network.serverbound.SelectScanTargetPacket;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

@EventBusSubscriber(modid = Satiscraftory.MODID, value = Dist.CLIENT)
public final class ResourceScannerClientEvents {

    @SubscribeEvent
    static void onLogin(ClientPlayerNetworkEvent.LoggingIn event) {
        ClientResourceScanState.clear();
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut event) {
        // Minecraft.disconnect fires this on the render thread, even without a player.
        ClientResourceScanState.clear();
        ScanEffectRenderer.INSTANCE.close();
    }

    @SubscribeEvent
    static void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide() && event.getEntity() == Minecraft.getInstance().player) {
            ClientResourceScanState.clear();
        }
    }


    @SubscribeEvent
    static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getKeyMapping() != mc.options.keyUse) return;

        LocalPlayer player = mc.player;
        if (player == null) return;
        if (!(player.getMainHandItem().getItem() instanceof ResourceScannerItem)) return;

        event.setCanceled(true);
        openRadialMenu();
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return; // 1.21.1 port: 26.1 AfterLevel
        int scanRange = SatiscraftoryConfig.RESOURCE_SCANNER_RANGE.get();
        scanRange = Math.min(scanRange, 2048);
        double scanDurationTicks = scanRange / ClientResourceScanState.PING_SPEED_BLOCKS_PER_TICK;
        float scanDurationMillis = (float) (scanDurationTicks / 20f * 1000f);
        ScanEffectRenderer.INSTANCE.render(scanRange, scanDurationMillis, event.getProjectionMatrix(),
                event.getModelViewMatrix(), event.getCamera().getPosition());
    }

    private static void openRadialMenu() {
        // Every kind of ore in the common tags (#c:ores/<kind>, #1271); the server gets the kind's name.
        var options = OreKinds.kinds().stream()
                .map(kind -> new RadialMenuOption<>(kind, kind.icon(), kind.icon().getHoverName()))
                .toList();

        RadialMenuScreen.open(options, (OreKinds.Kind selected) ->
                PacketDistributor.sendToServer(new SelectScanTargetPacket(selected.name()))
        );
    }
}
