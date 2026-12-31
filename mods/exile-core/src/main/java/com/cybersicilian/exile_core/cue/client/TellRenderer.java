package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Tells;
import com.cybersicilian.exile_core.cue.Verb;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.blaze3d.vertex.PoseStack;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Tells at rest (docs/diegetic-tells.md, layer 2), drawn for the looker alone: over the block their crosshair rests on,
 * its brass dial on the left and, on the right, the steel mark of what to do next ({@link Verb}) with a ghost of the
 * thing, or the brass mark of why it can't ({@link Why}). The server sends a reading twice a second while they look
 * and a fold when they look away; a click glance or refusal at the same block draws instead of it.
 */
public final class TellRenderer {
    /** A tell lasts this long past its last reading, so a dropped packet never blinks it out. */
    static final long LINGER_MS = 900;
    /** How far apart the dial and the mark stand, either side of the block's centre line. */
    static final float SPREAD = 0.22f;
    /** The mark is drawn a little smaller than a refusal's, so the dial leads. */
    static final float MARK_SCALE = 0.72f;

    /** The tell on screen: the reading, when it popped in, when it was last sent, the needle it settled from. */
    private record Live(Tells.Show show, long born, long seen, float from, boolean folding, boolean dial) {
        float needle(long now) {
            return Mth.lerp(Mth.clamp((now - seen) / (float) CueRenderer.SETTLE_MS, 0f, 1f), from, show.share());
        }
    }

    @Nullable
    private static Live live;
    // The animation may expire during a slow tick. Keep one baseline until fold or disconnect.
    @Nullable private static Tells.Show last;

    private TellRenderer() {}

    public static void init() {
        Tells.onShow = TellRenderer::show;
        Tells.onRefresh = TellRenderer::refresh;
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> clear());
        NeoForge.EVENT_BUS.addListener(TellRenderer::render);
    }

    /**
     * The next-step key the block at {@code pos} last told (Tells.key), while its tell stands; null otherwise. A process's
     * card lights its step by it (HintCards, docs/diegetic-tells.md layer 3).
     */
    public static @Nullable String step(BlockPos pos) {
        Live l = live;
        return l == null || l.folding || !l.show.pos().equals(pos) || l.show.step().isEmpty() ? null : l.show.step();
    }

    static void clear() { live = null; last = null; }

    static void refresh(Tells.Refresh msg) {
        if (last != null && last.pos().equals(msg.pos())) show(last);
    }

    static void show(Tells.Show s) {
        long now = System.currentTimeMillis();
        Live was = live;
        boolean same = was != null && was.show.pos().equals(s.pos()) && !was.folding;
        if (!s.on()) {
            if (last != null && last.pos().equals(s.pos())) last = null;
            if (same) live = new Live(was.show, was.born, now, was.needle(now), true, was.dial);
            return;
        }
        last = s;
        boolean dial = s.dialed() && !CueRenderer.hasCabinet(Minecraft.getInstance(), s.pos());
        live = new Live(s, same ? was.born : now, now, same ? was.needle(now) : 0f, false, dial);
    }

    static void render(RenderLevelStageEvent e) {
        Live l = live;
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || l == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis(), age = now - l.born, since = now - l.seen;
        long life = l.folding ? CueRenderer.POP_MS * 2 : LINGER_MS;
        if (since > life) {
            live = null;
            return;
        }
        Vec3 at = Vec3.atCenterOf(l.show.pos());
        if (!l.dial && l.show.slip().isEmpty() && l.show.reason() == null && l.show.mark() == null) return;
        if (clicked(at)) return;
        float scale = age < CueRenderer.POP_MS ? age / (float) CueRenderer.POP_MS
                : since > life - CueRenderer.POP_MS * 2 ? (life - since) / (CueRenderer.POP_MS * 2f) : 1f;
        scale = Mth.clamp(scale, 0f, 1f);

        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(at.x - c.x, at.y - c.y + 0.75, at.z - c.z);
        pose.mulPose(cam.rotation());
        pose.scale(scale, scale, scale);
        draw(pose, buffers, mc, l, now, age);
        pose.popPose();
        buffers.endBatch();
    }

    private static void draw(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Live l, long now, long age) {
        Tells.Show s = l.show;
        Why why = s.reason();
        Verb verb = s.mark();
        ResourceLocation mark = why != null ? why.sprite() : verb != null ? verb.sprite() : null;
        boolean both = l.dial && mark != null;
        if (l.dial) {
            pose.pushPose();
            pose.translate(both ? -SPREAD : 0, 0, 0);
            CueRenderer.dial(pose, buffers, mc, s.tint(), s.holds(), age, l.needle(now));
            pose.popPose();
        }
        if (!s.slip().isEmpty()) SlipPaper.draw(pose, buffers, mc, s.slip());   // sneaking: the figures on paper (layer 4)
        if (mark == null) return;
        pose.pushPose();
        pose.translate(both ? SPREAD : 0, Mth.sin(age / 260f) * 0.02f, 0);
        pose.scale(MARK_SCALE, MARK_SCALE, MARK_SCALE);
        WhyMark.sprite(pose.last().pose(), buffers.getBuffer(RenderType.entityCutoutNoCull(mark)));
        if (!s.ghosts().isEmpty()) {
            pose.translate(WhyMark.GHOST_AT, 0, 0);
            CueRenderer.ghost(pose, buffers, mc, s.ghosts(), age);
        }
        pose.popPose();
    }

    /** True when a click glance or refusal stands at this block; it speaks for the block until it fades. */
    private static boolean clicked(Vec3 at) {
        for (CueRenderer.Live c : CueRenderer.LIVE) if (c.show().at().distanceToSqr(at) < 1.0) return true;
        return false;
    }
}
