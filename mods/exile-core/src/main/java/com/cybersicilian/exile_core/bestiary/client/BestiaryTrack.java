package com.cybersicilian.exile_core.bestiary.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * The creatures a Bestiary page tracks (#2555): one click on the eye by a page's title, and every living one of that
 * kind within {@link #RANGE} blocks wears a gilt eye over its head, seen through walls, for this player alone. Another
 * click lets it go. Kept while the game is joined; forgotten on leaving the world. Client side.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class BestiaryTrack {
    /** How far a tracked creature's eye is seen. */
    static final double RANGE = 64;
    private static final String[] EYE = {"..###..", ".#...#.", "#..#..#", ".#...#.", "..###.."};
    private static final float PIXEL = 0.06f, EDGE = 0.35f, ABOVE = 0.6f;

    private static final Set<EntityType<?>> TRACKED = new HashSet<>();
    private static final List<LivingEntity> nearby = new ArrayList<>();
    private static ClientLevel scanned;

    private BestiaryTrack() {}

    /** Whether the creature of this entity type id is tracked. */
    public static boolean tracked(String entity) {
        ResourceLocation id = ResourceLocation.tryParse(entity);
        return id != null && BuiltInRegistries.ENTITY_TYPE.getOptional(id).filter(TRACKED::contains).isPresent();
    }

    /** Tracks the creature, or lets it go. */
    public static void toggle(String entity) {
        ResourceLocation id = ResourceLocation.tryParse(entity);
        if (id == null) return;
        BuiltInRegistries.ENTITY_TYPE.getOptional(id).ifPresent(type -> {
            if (!TRACKED.remove(type)) TRACKED.add(type);
            invalidate();
        });
    }

    /** The eye drawn on the page, a pixel to each of its dots, {@code colour} in ARGB; 7 by 5. */
    static void icon(net.minecraft.client.gui.GuiGraphics g, int x, int y, int colour) {
        for (int r = 0; r < EYE.length; r++) {
            for (int i = 0; i < EYE[r].length(); i++) if (EYE[r].charAt(i) == '#') g.fill(x + i, y + r, x + i + 1, y + r + 1, colour);
        }
    }

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        TRACKED.clear();
        invalidate();
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post e) { invalidate(); }

    private static void invalidate() {
        nearby.clear();
        scanned = null;
    }

    /** Scan lazily once per client tick, even with many render passes. Never scan for a hidden HUD. */
    private static void collect(ClientLevel level, LivingEntity viewer) {
        if (scanned == level) return;
        nearby.clear();
        for (Entity who : level.entitiesForRendering()) {
            if (who instanceof LivingEntity living && TRACKED.contains(who.getType())
                    && who.distanceToSqr(viewer) <= RANGE * RANGE && living.isAlive()) nearby.add(living);
        }
        scanned = level;
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || TRACKED.isEmpty() || mc.level == null
                || mc.player == null || mc.options.hideGui) return;
        collect(mc.level, mc.player);
        if (nearby.isEmpty()) return;
        Vec3 c = e.getCamera().getPosition();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float bob = Mth.sin((mc.level.getGameTime() + pt) * 0.1f) * 0.05f;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
        for (LivingEntity who : nearby) {
            if (!who.isAlive() || who.distanceToSqr(mc.player) > RANGE * RANGE) continue;
            Vec3 at = who.getPosition(pt).add(0, who.getBbHeight() + ABOVE, 0);
            pose.pushPose();
            pose.translate(at.x - c.x, at.y - c.y + bob, at.z - c.z);
            pose.mulPose(e.getCamera().rotation());
            pose.scale(PIXEL, PIXEL, PIXEL);
            sign(out, pose.last().pose(), EDGE, 0, DuskArt.opaque(Dusk.PANEL));
            sign(out, pose.last().pose(), 0, 0.2f, DuskArt.opaque(Dusk.GILT_HI));
            pose.popPose();
        }
        buffers.endBatch(RenderType.textBackgroundSeeThrough());
    }

    /** The eye's pixels, its foot at the origin, each grown by {@code edge}. */
    private static void sign(VertexConsumer out, Matrix4f m, float edge, float z, int argb) {
        for (int r = 0; r < EYE.length; r++) {
            for (int i = 0; i < EYE[r].length(); i++) {
                if (EYE[r].charAt(i) != '#') continue;
                float x0 = i - EYE[r].length() / 2f - edge, x1 = x0 + 1 + 2 * edge;
                float y0 = EYE.length - 1 - r - edge, y1 = y0 + 1 + 2 * edge;
                out.addVertex(m, x0, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
                out.addVertex(m, x0, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
                out.addVertex(m, x1, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
                out.addVertex(m, x1, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
            }
        }
    }
}
