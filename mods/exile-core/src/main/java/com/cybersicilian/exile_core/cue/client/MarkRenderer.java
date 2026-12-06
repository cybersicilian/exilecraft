package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Marks.Mark;
import com.cybersicilian.exile_core.ui.client.dusk.Dusk;
import com.cybersicilian.exile_core.ui.client.dusk.DuskArt;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/** The client half of {@link Marks}: a gilt sign over the head, gone while the person's speech bubble is up. */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class MarkRenderer {
    private static final String[] OFFER = {".##.", ".##.", ".##.", ".##.", ".##.", "....", ".##."};
    private static final String[] READY = {".###.", "##.##", "...##", "..##.", ".##..", ".....", ".##.."};
    private static final String[] SHOP = {".###.", "#...#", "#.#.#", "#...#", ".###."};
    private static final float PIXEL = 0.055f, SHOP_PIXEL = 0.04f, EDGE = 0.35f;
    /** Shops are common, so their coin shows only this near. */
    private static final double SHOP_RANGE = 12;
    /** {@code Mark.values()} clones its array on every call; marks are drawn every frame (#1880). */
    private static final Mark[] MARKS = Mark.values();

    private static Map<Integer, Integer> near = Map.of();

    static {
        Marks.onNear = n -> near = Map.copyOf(n.marks());
    }

    private MarkRenderer() {}

    @SubscribeEvent
    static void onLogout(ClientPlayerNetworkEvent.LoggingOut e) {
        near = Map.of();
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || near.isEmpty() || mc.level == null
                || mc.player == null || mc.options.hideGui) return;
        Vec3 c = e.getCamera().getPosition();
        float pt = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        float bob = Mth.sin((mc.level.getGameTime() + pt) * 0.12f) * 0.04f;
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        near.forEach((id, ordinal) -> {
            Entity who = mc.level.getEntity(id);
            Mark mark = MARKS[Mth.clamp(ordinal, 0, MARKS.length - 1)];
            if (who == null || mark == Mark.NONE || SpeechRenderer.LIVE.containsKey(id)) return;
            if (mark == Mark.SHOP && who.distanceToSqr(mc.player) > SHOP_RANGE * SHOP_RANGE) return;
            Vec3 at = SpeechRenderer.top(who, pt);
            float px = mark == Mark.SHOP ? SHOP_PIXEL : PIXEL;
            pose.pushPose();
            pose.translate(at.x - c.x, at.y - c.y + bob, at.z - c.z);
            pose.mulPose(e.getCamera().rotation());
            pose.scale(px, px, px);
            String[] rows = switch (mark) {
                case READY -> READY;
                case OFFER, ALARM -> OFFER;
                default -> SHOP;
            };
            VertexConsumer out = buffers.getBuffer(RenderType.textBackground());
            sign(out, pose.last().pose(), rows, EDGE, 0, DuskArt.opaque(Dusk.PANEL));
            sign(out, pose.last().pose(), rows, 0, 0.2f, DuskArt.opaque(switch (mark) {
                case SHOP -> Dusk.LINE;
                case ALARM -> Dusk.HEALTH;
                default -> Dusk.GILT_HI;
            }));
            pose.popPose();
        });
        buffers.endBatch(RenderType.textBackground());
    }

    /** The sign's pixels, its foot at the origin, each grown by {@code edge}. */
    private static void sign(VertexConsumer out, Matrix4f m, String[] rows, float edge, float z, int argb) {
        for (int r = 0; r < rows.length; r++) {
            for (int i = 0; i < rows[r].length(); i++) {
                if (rows[r].charAt(i) != '#') continue;
                float x0 = i - rows[r].length() / 2f - edge, x1 = x0 + 1 + 2 * edge;
                float y0 = rows.length - 1 - r - edge, y1 = y0 + 1 + 2 * edge;
                out.addVertex(m, x0, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
                out.addVertex(m, x0, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
                out.addVertex(m, x1, y0, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
                out.addVertex(m, x1, y1, z).setColor(argb).setLight(LightTexture.FULL_BRIGHT);
            }
        }
    }
}
