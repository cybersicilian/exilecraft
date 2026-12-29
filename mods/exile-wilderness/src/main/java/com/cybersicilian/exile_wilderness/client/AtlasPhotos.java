package com.cybersicilian.exile_wilderness.client;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.places.PhotoNetwork;
import com.cybersicilian.exile_wilderness.world.places.PlaceMaps.Label;
import com.cybersicilian.exile_wilderness.world.places.PlaceSync;
import com.cybersicilian.exile_wilderness.world.places.PlaceView.Kind;
import com.cybersicilian.exile_wilderness.world.places.PlaceView;
import com.mojang.blaze3d.platform.NativeImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** A visitor's own views. Like RoomViewCapture, read only the world pass before the HUD.
 * Only a negotiated Jev comparison sends pictures. The atlas still decides which labels are visible. */
@EventBusSubscriber(modid = ExileWilderness.MODID, value = Dist.CLIENT)
public final class AtlasPhotos {
    private static final boolean CAPTURE = !Boolean.getBoolean("exile.atlas.noCapture");
    private static final int WIDTH = PlaceView.WIDTH, HEIGHT = PlaceView.HEIGHT;
    private static PhotoContest contest;
    private static PhotoContest challenger;
    private static String lastDimension;
    private static PlaceAlbum album;
    private static boolean unavailable, writing, armed;
    private static PlaceView waiting;
    private static int settled, cooldown;
    private static ResourceLocation texture;
    private static Path shown;
    private static Target last;
    private static Path matched;

    record Target(Label label, String text, int x, int z) {}

    private AtlasPhotos() {}

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        album = null;
        contest = challenger = null;
        unavailable = writing = armed = false;
        waiting = null;
        settled = cooldown = 0;
        last = null;
        matched = null;
        release();
    }

    private static void release() {
        if (texture != null) Minecraft.getInstance().getTextureManager().release(texture);
        texture = null;
        shown = null;
    }

    private static void open(Minecraft mc) {
        var server = mc.getSingleplayerServer();
        var remote = mc.getCurrentServer();
        if (server == null && remote == null) return;
        String scope = server == null ? "server:" + remote.ip : "save:" + server.getWorldPath(LevelResource.ROOT).normalize();
        try {
            album = new PlaceAlbum(mc.gameDirectory.toPath().resolve("screenshots/atlas"), scope + "|" + mc.player.getUUID());
        } catch (IOException | RuntimeException e) {
            stop(e);
        }
    }

    private static void stop(Throwable error) {
        unavailable = true;
        ExileWilderness.LOGGER.warn("Atlas pictures unavailable this session", error);
    }

    private static boolean ready(Minecraft mc) {
        return mc.player != null && mc.level != null && mc.screen == null && mc.getOverlay() == null
                && mc.getCameraEntity() == mc.player && !mc.player.isSpectator() && mc.player.isAlive()
                && mc.player.tickCount > 40 && mc.level.hasChunkAt(mc.player.blockPosition())
                && Math.abs(mc.player.getXRot()) < 35 && !mc.player.isUnderWater();
    }

    private static PlaceView here(Minecraft mc) {
        String dim = mc.level.dimension().location().toString();
        return PlaceView.of(dim, PlaceSync.currentIn(dim));
    }

    public static void reply(PhotoNetwork.Reply reply) {
        Minecraft mc = Minecraft.getInstance();
        PhotoContest current = contest;
        if (current == null || current.id != reply.id() || !current.live()) return;
        if (reply.grant()) {
            if (!current.grant()) return;
            if (!armed && ready(mc) && current.subject.equals(here(mc)) && current.subject.equals(waiting)) {
                challenger = current;
                armed = true;
            } else contest = null;
            return;
        }
        contest = null;
        if (!reply.replace() || !current.submitted()) return;
        PlaceAlbum owner = album;
        CompletableFuture.supplyAsync(() -> {
            try {
                return current.promote();
            } catch (IOException | RuntimeException e) {
                return false;
            }
        }, Util.ioPool()).thenAcceptAsync(changed -> {
            if (changed && album == owner && current.file.equals(shown)) release();
        }, mc);
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (unavailable || writing || armed || mc.player == null || mc.level == null) return;
        if (album == null) open(mc);
        if (album == null || !CAPTURE) return;
        if (cooldown > 0) cooldown--;
        if (!ready(mc)) {
            if (settled > 0) settled = 0;
            return;
        }
        PlaceView subject = here(mc);
        if (!java.util.Objects.equals(subject, waiting)) {
            waiting = subject;
            settled = 0;
        }
        if (subject == null || cooldown > 0 || settled < 0 || ++settled < 12) return;
        settled = -1; // one lookup per arrival, not a disk poll
        Path prior = album.nearest(subject, mc.player.getBlockX(), mc.player.getBlockZ());
        if (prior == null) {
            armed = !album.full();
        } else if (PhotoContest.supported(mc)) {
            if (contest != null && contest.live()) { settled = 0; return; }
            contest = new PhotoContest(subject, prior);
            PacketDistributor.sendToServer(new PhotoNetwork.Offer(contest.id, subject.id()));
        }
    }

    @SubscribeEvent
    static void frame(RenderLevelStageEvent event) {
        if (!armed || event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL) return;
        armed = false;
        PhotoContest comparison = challenger;
        challenger = null;
        Minecraft mc = Minecraft.getInstance();
        if (!ready(mc) || !waiting.equals(here(mc)) || event.getCamera() != mc.gameRenderer.getMainCamera()) {
            settled = 0;
            return;
        }
        cooldown = 60;
        try (NativeImage frame = Screenshot.takeScreenshot(mc.getMainRenderTarget());
             NativeImage small = new NativeImage(WIDTH, HEIGHT, false)) {
            int w = frame.getWidth(), h = frame.getHeight();
            int scale = Math.min(w / 16, h / 9);
            if (scale < 1) return;
            frame.resizeSubRectTo((w - scale * 16) / 2, (h - scale * 9) / 2, scale * 16, scale * 9, small);
            if (!visible(small)) {
                if (comparison != null) contest = null;
                else settled = 0;
                return;
            }
            byte[] png = small.asByteArray();
            if (!PlaceView.accepts(png)) return;
            if (comparison == null) save(mc, album, waiting, mc.player.getBlockX(), mc.player.getBlockZ(), png);
            else if (comparison == contest && !comparison.submit(png)) contest = null;
        } catch (IOException | RuntimeException e) {
            stop(e);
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

    private static void save(Minecraft mc, PlaceAlbum owner, PlaceView subject, int x, int z, byte[] png) {
        writing = true;
        Path file = owner.target(subject, x, z);
        CompletableFuture.runAsync(() -> {
            try {
                Files.createDirectories(file.getParent());
                Files.write(file, png, StandardOpenOption.CREATE_NEW);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }, Util.ioPool()).whenCompleteAsync((ignored, error) -> {
            if (album != owner) return;
            writing = false;
            if (error != null) stop(error);
            else {
                owner.remember(subject, x, z);
                last = null;
            }
        }, mc);
    }

    private static Path lookup(Target at) {
        Kind kind = switch (at.label()) {
            case WATER -> Kind.WATER;
            case REGION, SEA -> Kind.REGION;
            case VILLAGE, CAVERN, SITE, LANDMARK -> Kind.PLACE;
            default -> null;
        };
        if (kind == null) return null;
        String name = at.text().replaceFirst(" ↓[0-9]+$", "");
        String dim = Minecraft.getInstance().level.dimension().location().toString();
        return album.nearest(new PlaceView(dim, kind, name), at.x(), at.z());
    }

    static void draw(GuiGraphics g, int[] plate, Target at, int mouseX) {
        if (album == null || at == null) return;
        String dimension = Minecraft.getInstance().level.dimension().location().toString();
        if (!at.equals(last) || !dimension.equals(lastDimension)) {
            lastDimension = dimension;
            last = at;
            matched = lookup(at);
        }
        if (matched == null) return;
        if (!matched.equals(shown)) load(matched);
        if (texture == null) return;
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

    private static void load(Path file) {
        release();
        shown = file;
        try {
            NativeImage image = NativeImage.read(PlaceAlbum.read(file));
            texture = Minecraft.getInstance().getTextureManager().register("atlas_visit", new DynamicTexture(image));
        } catch (IOException | RuntimeException e) {
            ExileWilderness.LOGGER.debug("Could not read atlas picture", e);
        }
    }
}
