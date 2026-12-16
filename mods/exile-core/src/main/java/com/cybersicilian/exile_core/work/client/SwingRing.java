package com.cybersicilian.exile_core.work.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.cue.client.CueRenderer;
import com.cybersicilian.exile_core.work.Swing;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * The ring that closes on a station's dial while its player works in time ({@link Swing}): it starts wide as a stroke
 * lands and touches the dial's rim one tempo later, when the next stroke should. Steel with no swing, brass once it is
 * found, gilt when it is full; a stroke in time flashes the rim. No figures, and only the striker sees it.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class SwingRing {
    /** Where it starts and the dial's rim it closes on ({@link CueRenderer#dial}). */
    static final float WIDE = 0.46f, RIM = 0.205f, THICK = 0.022f;
    /** Ticks it rests on the rim before it is gone, and the flash's length. */
    static final long REST_MS = 200, FLASH_MS = 180;
    /** By depth: steel, brass, gilt. */
    private static final int[] METAL = {0xA7B0B8, 0xC9974A, 0xFFDC7A};
    /** The dial's height over the block's centre once risen ({@link CueRenderer}). */
    private static final double RISE = 0.9;

    private record Live(Swing.Ring ring, long born) {}

    @Nullable
    private static Live live;

    private SwingRing() {}

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        Live l = live;
        if (l == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        long age = System.currentTimeMillis() - l.born, close = l.ring.ticks() * 50L;
        if (mc.level == null || age > close + REST_MS) {
            live = null;
            return;
        }
        if (mc.options.hideGui) return;
        Camera cam = e.getCamera();
        Vec3 eye = cam.getPosition(), at = Vec3.atCenterOf(l.ring.pos());
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(at.x - eye.x, at.y - eye.y + RISE, at.z - eye.z);
        pose.mulPose(cam.rotation());
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        int metal = METAL[Mth.clamp(l.ring.depth(), 0, METAL.length - 1)];
        float closed = Math.min(1f, age / (float) close), inner = Mth.lerp(closed, WIDE, RIM);
        // faint while wide, solid as it nears the rim: the eye catches it when it matters
        int alpha = (int) (Mth.lerp(closed, 0.25f, 1f) * 255);
        CueRenderer.ring(v, pose.last().pose(), inner, inner + THICK, alpha << 24 | metal, 0f, 1f, 40);
        if (l.ring.timed() && age < FLASH_MS) {
            int flash = (int) ((1f - age / (float) FLASH_MS) * 230);
            CueRenderer.ring(v, pose.last().pose(), RIM, RIM + THICK * 2, flash << 24 | metal, 0f, 1f, 40);
        }
        pose.popPose();
        buffers.endBatch(RenderType.debugQuads());
    }

    /** Mod-bus wiring: the packet's client hook. */
    @EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        private Setup() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) {
            Swing.onRing = ring -> live = new Live(ring, System.currentTimeMillis());
        }
    }
}
