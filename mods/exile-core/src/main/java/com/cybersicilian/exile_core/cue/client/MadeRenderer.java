package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Made;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;

/**
 * Draws {@link Made}: the pieces lift from where they lay, turning up from flat, and draw together over the block with a
 * little arc; then what they made pops up there with a puff of its crumbs, swells past full size, settles, turns once
 * and shrinks away, or flies to the hand of whoever it was handed to. Several made things fly outward from the spot as
 * they pop. The same finish as the crafting stump's ({@code crafting/client/StumpRenderer}), timed in wall time so a slow
 * tick never stalls it. It is the world moving, not an overlay, so it draws with the HUD hidden too.
 */
public final class MadeRenderer {
    static final long GATHER_MS = 380, POP_MS = 720;
    static final int MAX_LIVE = 8;
    /** A piece's size where it lay ({@code worktop.Worktop.SCALE}) and where the pieces meet; the popup's size. */
    static final float LAID = 0.5f, MET = 0.18f, POP = 0.42f;
    /** The share of the popup after which it goes: what is left of it is about as long as {@link HandedRenderer}'s flight. */
    static final float GOES = 0.66f;

    static final class Live {
        final Made.Show show;
        final long born;
        boolean burst;

        Live(Made.Show show, long born) {
            this.show = show;
            this.born = born;
        }
    }

    static final List<Live> LIVE = new ArrayList<>();

    private MadeRenderer() {}

    public static void init() {
        Made.onShow = MadeRenderer::show;
        NeoForge.EVENT_BUS.addListener(MadeRenderer::render);
    }

    static void show(Made.Show s) {
        LIVE.add(new Live(s, System.currentTimeMillis()));
        while (LIVE.size() > MAX_LIVE) LIVE.remove(0);
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            LIVE.clear();
            return;
        }
        long now = System.currentTimeMillis();
        Camera cam = e.getCamera();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            Made.Show s = l.show;
            long gather = s.from().isEmpty() ? 0 : GATHER_MS;
            long age = now - l.born;
            if (age > gather + POP_MS) {
                it.remove();
                continue;
            }
            int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(s.over()));
            if (age < gather) {
                gather(pose, buffers, mc, cam, s, age / (float) gather, light);
            } else {
                if (!l.burst) {
                    l.burst = true;
                    crumbs(mc, s);
                }
                pop(pose, buffers, mc, cam, s, (age - gather) / (float) POP_MS, light);
            }
        }
        buffers.endBatch();
    }

    /** The pieces at t (0..1): from where they lay, flat, to the meeting spot, upright and small. */
    static void gather(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Camera cam, Made.Show s, float t, int light) {
        float e = smooth(t);
        Vec3 c = cam.getPosition(), to = s.over();
        int seed = 0;
        for (Made.Piece p : s.from()) {
            Vec3 at = p.at();
            pose.pushPose();
            pose.translate(Mth.lerp(e, at.x, to.x) - c.x, Mth.lerp(e, at.y, to.y) + 0.12 * Mth.sin(t * Mth.PI) - c.y,
                    Mth.lerp(e, at.z, to.z) - c.z);
            // a worktop item lies flat (Worktop.flat), drawn turned half round as a display draws it
            Quaternionf flat = new Quaternionf().rotationX(Mth.HALF_PI).rotateY(Mth.PI);
            pose.mulPose(flat.slerp(cam.rotation(), e));
            float sc = Mth.lerp(e, LAID, MET);
            pose.scale(sc, sc, sc);
            draw(pose, buffers, mc, p.stack(), light, seed++);
            pose.popPose();
        }
    }

    /** What was made at t (0..1): swells to 1.25, settles, turns once, shrinks away or goes to a hand; several spread outward. */
    static void pop(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Camera cam, Made.Show s, float t, int light) {
        float size = t < 0.15f ? 1.25f * t / 0.15f
                : t < 0.3f ? 1.25f - 0.25f * (t - 0.15f) / 0.15f
                : 1f;
        float going = smooth((t - GOES) / (1 - GOES));
        Vec3 hand = s.taker() == Made.NOBODY || going <= 0 ? null : HandedRenderer.hand(mc, cam, s.taker());
        float spin = 360f * smooth(t);
        Vec3 c = cam.getPosition(), at = s.over();
        int n = s.made().size();
        float out = smooth(Math.min(1f, t * 1.6f));
        for (int i = 0; i < n; i++) {
            double dx = 0, dz = 0, dy = 0.12 * t;
            if (n > 1) {   // a burst: each flies out on its own bearing, up and a little down again
                double bearing = Mth.TWO_PI * i / n;
                dx = Math.cos(bearing) * 0.4 * out;
                dz = Math.sin(bearing) * 0.4 * out;
                dy = 0.15 * Mth.sin(out * Mth.PI) - 0.1 * t;
            }
            pose.pushPose();
            Vec3 is = at.add(dx, dy, dz);
            if (hand != null) is = is.lerp(hand, going);
            pose.translate(is.x - c.x, is.y - c.y, is.z - c.z);
            pose.mulPose(cam.rotation());   // faces the camera, as the cue ghosts do
            pose.mulPose(Axis.YP.rotationDegrees(spin));
            float sc = POP * size * (n > 1 ? 0.75f : 1f);
            sc = Mth.lerp(going, sc, hand == null ? 0 : Math.min(sc, HandedRenderer.IN_HAND));
            pose.scale(sc, sc, sc);
            draw(pose, buffers, mc, s.made().get(i), light, i);
            pose.popPose();
        }
    }

    static float smooth(float k) {
        k = Mth.clamp(k, 0f, 1f);
        return k * k * (3f - 2f * k);
    }

    /** A puff of the made thing's crumbs where it pops, as the stump's craft bursts. */
    static void crumbs(Minecraft mc, Made.Show s) {
        if (s.made().isEmpty() || mc.level == null) return;
        Vec3 at = s.over();
        ItemParticleOption bits = new ItemParticleOption(ParticleTypes.ITEM, s.made().getFirst());
        for (int i = 0; i < 6; i++) {
            mc.level.addParticle(bits, at.x, at.y, at.z, (Math.random() - 0.5) * 0.12, Math.random() * 0.1,
                    (Math.random() - 0.5) * 0.12);
        }
    }

    static void draw(PoseStack pose, MultiBufferSource buffers, Minecraft mc, ItemStack stack, int light, int seed) {
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                mc.level, seed);
    }
}
