package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.PhotoNetwork;
import com.cybersicilian.exile_wilderness.world.places.PhotoUpload;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import com.cybersicilian.exile_wilderness.world.places.PlaceView.Kind;
import com.cybersicilian.exile_wilderness.world.places.PlaceView;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Capture only the world pass before the hand and HUD. The current map preview is
 * transient. The server keeps the album and grants one upload per eligible visit. */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class AtlasPhotos {
    private static final boolean CAPTURE = !Boolean.getBoolean("exile.atlas.noCapture")
            && !Boolean.getBoolean("exile.atlas.localOnly");
    private static final int WIDTH = PlaceView.WIDTH, HEIGHT = PlaceView.HEIGHT;
    private static PhotoNetwork.Arrival waiting;
    private static int serial, offer, armed, settled, cooldown, attempts;
    private static long offeredAt;
    private static String lastDimension;
    private static ResourceLocation texture;
    private static Target last;
    private static int looking;
    private static long nextLook, retryAt;

    record Target(Label label, String text, int x, int z) {}

    private AtlasPhotos() {}

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        waiting = null;
        offer = armed = settled = cooldown = attempts = 0;
        nextLook = 0;
        invalidate();
    }

    private static void invalidate() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(texture);
        texture = null;
        last = null;
        looking = 0;
        retryAt = 0;
    }

    private static boolean ready(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.screen == null && mc.getOverlay() == null
                && mc.getCameraEntity() == mc.player && !mc.player.isSpectator() && mc.player.isAlive()
                && mc.player.tickCount > 40 && mc.level.hasChunkAt(mc.player.blockPosition())
                && Math.abs(mc.player.getXRot()) < 35 && !mc.player.isUnderWater();
    }

    public static void arrived(PhotoNetwork.Arrival arrival) {
        waiting = arrival.subject().isEmpty() ? null : arrival;
        offer = armed = settled = attempts = 0;
    }

    private static boolean present(Minecraft mc) {
        return waiting != null && waiting.dimension().equals(mc.level.dimension().location().toString());
    }

    public static void grant(PhotoNetwork.Grant grant) {
        if (grant.id() != offer || offer == 0) return;
        offer = 0;
        Minecraft mc = Minecraft.getInstance();
        if (Util.getMillis() - offeredAt < 10000 && ready(mc) && present(mc))
            armed = grant.id();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (!CAPTURE || armed != 0 || mc.player == null || mc.level == null) return;
        if (cooldown > 0) cooldown--;
        if (!present(mc) || cooldown > 0 || settled < 0) return;
        if (!ready(mc)) { settled = 0; return; }
        if (++settled < 12) return;
        settled = -1;
        var listener = mc.getConnection();
        if (listener == null || !listener.hasChannel(PhotoNetwork.Offer.TYPE)
                || !listener.hasChannel(PhotoNetwork.Part.TYPE) || !listener.hasChannel(PhotoNetwork.Grant.TYPE)) return;
        var connection = listener.getConnection();
        if (!connection.isMemoryConnection() && !connection.isEncrypted()) return;
        offer = ++serial;
        offeredAt = Util.getMillis();
        cooldown = 65;
        PacketDistributor.sendToServer(new PhotoNetwork.Offer(offer, waiting.subject()));
    }

    @SubscribeEvent
    static void frame(RenderLevelStageEvent event) {
        if (armed == 0 || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        int id = armed;
        armed = 0;
        Minecraft mc = Minecraft.getInstance();
        if (!ready(mc) || !present(mc) || event.getCamera() != mc.gameRenderer.getMainCamera()) {
            settled = 0;
            return;
        }
        try (NativeImage frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
             NativeImage small = new NativeImage(WIDTH, HEIGHT, false)) {
            int w = frame.getWidth(), h = frame.getHeight();
            int scale = Math.min(w / 16, h / 9);
            if (scale < 1) return;
            frame.resizeSubRectTo((w - scale * 16) / 2, (h - scale * 9) / 2, scale * 16, scale * 9, small);
            if (!visible(small)) {
                if (++attempts < 3) settled = 0;
                return;
            }
            byte[] png = small.asByteArray();
            if (PlaceView.accepts(png)) PhotoUpload.send(png, (offset, part) ->
                    PacketDistributor.sendToServer(new PhotoNetwork.Part(id, offset, png.length, part)));
        } catch (IOException | RuntimeException e) {
            ExileWilderness.LOGGER.debug("Could not capture atlas picture", e);
        }
    }

    // Skip frames still fading in or looking into a solid wall.
    private static boolean visible(NativeImage image) {
        int light = 0, dark = 765;
        for (int y = 8; y < HEIGHT; y += 16) for (int x = 8; x < WIDTH; x += 16) {
            int rgb = image.getPixelRGBA(x, y);
            int sum = (rgb & 255) + (rgb >> 8 & 255) + (rgb >> 16 & 255);
            light = Math.max(light, sum);
            dark = Math.min(dark, sum);
        }
        return light > 135 && light - dark > 90;
    }

    public static void picture(PhotoNetwork.Picture picture) {
        if (picture.id() == 0) { invalidate(); return; }
        if (picture.id() != looking) return;
        looking = 0;
        if (!PlaceView.accepts(picture.png())) return;
        try {
            // The byte array overload uses LWJGL’s small native stack. Use a stream for full PNGs.
            NativeImage image = NativeImage.read(new ByteArrayInputStream(picture.png()));
            texture = Minecraft.getInstance().getTextureManager().register("atlas_visit", new DynamicTexture(image));
        } catch (IOException | RuntimeException e) {
            ExileWilderness.LOGGER.debug("Could not read atlas picture", e);
        }
    }

    static void draw(GuiGraphics g, int[] plate, Target at, int mouseX) {
        Minecraft mc = Minecraft.getInstance();
        if (at == null || mc.level == null) return;
        String dimension = mc.level.dimension().location().toString();
        if (!at.equals(last) || !dimension.equals(lastDimension)) {
            invalidate();
            lastDimension = dimension;
            last = at;
        }
        if (texture == null) {
            long now = Util.getMillis();
            if (now < nextLook || now < retryAt) return;
            retryAt = now + 5000;
            var listener = mc.getConnection();
            if (listener == null || !listener.hasChannel(PhotoNetwork.Look.TYPE)
                    || !listener.hasChannel(PhotoNetwork.Picture.TYPE)) return;
            Kind kind = PlaceView.kind(at.label());
            String name = at.text().replaceFirst(" ↓[0-9]+$", "");
            if (name.isBlank() || name.length() > 128) return;
            nextLook = now + 300;
            looking = ++serial;
            PacketDistributor.sendToServer(new PhotoNetwork.Look(looking, name, kind.ordinal(), at.x(), at.z()));
            return;
        }
        int unit = Math.min(9, Math.min((plate[2] - plate[0] - 12) / 30, (plate[3] - plate[1] - 20) / 18));
        if (unit < 2) return;
        int w = 16 * unit, h = 9 * unit;
        int x = mouseX < (plate[0] + plate[2]) / 2 ? plate[2] - w - 5 : plate[0] + 5;
        int y = (plate[1] + plate[3] - h) / 2;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(0, 0, 110);
        g.fill(x - 3, y - 3, x + w + 3, y + h + 3, AtlasScreen.INK);
        g.fill(x - 2, y - 2, x + w + 2, y + h + 2, AtlasScreen.PAGE);
        g.blit(texture, x, y, 0, 0, w, h, w, h);
        pose.popPose();
    }
}
