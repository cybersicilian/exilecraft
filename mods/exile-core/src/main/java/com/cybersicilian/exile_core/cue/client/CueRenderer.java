package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.panel.BlockPlates;
import com.cybersicilian.exile_core.multiblock.panel.MachinePlates;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Matrix4f;

/**
 * Draws {@link Cue}s in the world: ghost items that bob up over a block and shrink away, and the brass glance dial.
 * Both face the camera, are small (under half a block) and gone in about two seconds; nothing is drawn on the HUD.
 */
public final class CueRenderer {
    public static final long WANT_MS = 1800, NAMED_MS = 3000, GLANCE_MS = 2200, CYCLE_MS = 700, POP_MS = 160;
    static final int MAX_LIVE = 6;

    static final long SETTLE_MS = 350;

    /**
     * A cue on screen: {@code born} drives the pop-in, rise and item cycle; {@code seen} is the last time the server
     * sent it, which keeps it alive; the needle settles from {@code from} toward the value it was last sent.
     */
    record Live(Cue.Show show, long born, long seen, float from) {
        /** The needle's share now: settling from where it stood toward the value last sent. */
        float needle(long now) { return Mth.lerp(Mth.clamp((now - seen) / (float) SETTLE_MS, 0f, 1f), from, show.value()); }

        long life() { return show.kind() == 2 ? GLANCE_MS : show.named() ? NAMED_MS : WANT_MS; }
    }

    static final List<Live> LIVE = new ArrayList<>();
    /** When the calorie bar should stop shuddering (read by the food HUD). */
    public static long shudderUntil;

    private CueRenderer() {}

    public static void init() {
        Cue.onShow = CueRenderer::show;
        NeoForge.EVENT_BUS.addListener(CueRenderer::render);
    }

    /** Resolve once per reading, including a part away from the controller and an offset host face. */
    static boolean hasCabinet(Minecraft mc, BlockPos pos) {
        if (mc == null || mc.level == null || !mc.level.isLoaded(pos)) return false;
        var level = mc.level;
        if (FormedParts.isFormed(level.getBlockState(pos)))
            return FormedParts.loadedMaster(level, pos).flatMap(m -> MachinePlates.of(m.data())).isPresent();
        if (MachinePlates.at(level, pos).isPresent()) return true;
        return mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK
                && hit.getBlockPos().equals(pos)
                && BlockPlates.owner(level, pos, hit.getDirection(), hit.getLocation()).isPresent();
    }

    static void show(Cue.Show s) {
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        // Keep refusals and item requests. A duplicate glance would also hide the next-step mark.
        if (s.kind() == Cue.GLANCE && s.reason() == null && hasCabinet(mc, BlockPos.containing(s.at()))) return;
        switch (s.kind()) {
            case 0, 1, 4, Cue.UPGRADE -> {   // no, want, mark: dust where you tried
                if (mc.level != null) {
                    for (int i = 0; i < 4; i++) {
                        mc.level.addParticle(ParticleTypes.SMOKE, s.at().x + (Math.random() - 0.5) * 0.4,
                                s.at().y + 0.45, s.at().z + (Math.random() - 0.5) * 0.4, 0, 0.01, 0);
                    }
                }
                if (s.kind() == 4 || s.kind() == 0 && s.reason() == null) return;
            }
            case 3 -> {
                shudderUntil = now + 900;
                return;
            }
            default -> {}
        }
        // one cue per spot: a newer look at the same block replaces the old one. Held use repeats every 4 ticks, so a
        // repeat of the same kind still on screen carries on (no pop-in, the needle moves on from where it stood)
        // instead of popping in and sweeping up from zero each time.
        Live carried = null;
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            if (l.show.at().distanceToSqr(s.at()) >= 0.25) continue;
            if (l.show.kind() == s.kind() && now - l.seen < l.life()
                    && (s.kind() == Cue.UPGRADE || l.show.reason() == null && s.reason() == null)) carried = l;
            it.remove();
        }
        LIVE.add(carried == null ? new Live(s, now, now, 0f) : new Live(s, carried.born, now, carried.needle(now)));
        while (LIVE.size() > MAX_LIVE) LIVE.remove(0);
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.options.hideGui) return;
        long now = System.currentTimeMillis();
        Camera cam = e.getCamera();
        Vec3 c = cam.getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            Cue.Show s = l.show;
            long life = l.life();
            long age = now - l.born, since = now - l.seen;
            if (since > life) {
                it.remove();
                continue;
            }
            // pop in, hold while it keeps being sent, shrink away once it stops
            float scale = age < POP_MS ? age / (float) POP_MS : since > life - POP_MS * 2 ? (life - since) / (POP_MS * 2f) : 1f;
            scale = Mth.clamp(scale, 0f, 1f);
            float rise = Math.min(1f, age / 500f) * 0.15f;
            pose.pushPose();
            pose.translate(s.at().x - c.x, s.at().y - c.y + 0.75 + rise, s.at().z - c.z);
            pose.mulPose(cam.rotation());   // face the camera
            pose.scale(scale, scale, scale);
            draw(pose, buffers, mc, s, age, l.needle(now));
            pose.popPose();
        }
        buffers.endBatch();
    }

    /**
     * One cue's face, in a pose already at its spot and facing the viewer: the why-mark, the ghost of what's wanted or
     * shown, or the dial at {@code needle}. The world's cues and a Ponder scene's (compat/ponder/SceneCues) both draw it.
     */
    public static void draw(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Cue.Show s, long age, float needle) {
        if (s.reason() != null) WhyMark.draw(pose, buffers, mc, s, age);
        else if (s.kind() == Cue.SNEAK_PRICE) {
            pose.pushPose();
            ghost(pose, buffers, mc, s.items(), age);
            pose.popPose();
            WhyMark.name(pose, buffers, mc.font, Component.translatable("exile_core.crafting.cell_pay",
                    mc.options.keyShift.getTranslatedKeyMessage(), mc.options.keyUse.getTranslatedKeyMessage()));
        } else if (s.kind() == Cue.WANT || s.kind() == Cue.SHOW) ghost(pose, buffers, mc, s.items(), age);
        else dial(pose, buffers, mc, s, age, needle);
    }

    /**
     * A ghost of what's wanted, cycling through the options, gently bobbing; a ghost sent with a count over one (a
     * hauler's fetch, #2818) carries it at its lower right, as an item's count sits in a slot.
     */
    static void ghost(PoseStack pose, MultiBufferSource buffers, Minecraft mc, List<ItemStack> items, long age) {
        if (items.isEmpty()) return;
        ItemStack stack = items.get((int) (age / CYCLE_MS) % items.size());
        float bob = Mth.sin(age / 260f) * 0.03f;
        pose.translate(0, bob, 0);
        pose.scale(0.42f, 0.42f, 0.42f);
        mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, LightTexture.FULL_BRIGHT,
                OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
        if (stack.getCount() > 1) {
            pose.pushPose();
            pose.translate(0.2f, -0.2f, 0.05f);
            pose.scale(0.05f, -0.05f, 0.05f);   // font units, y down, as a name tag is drawn
            mc.font.drawInBatch(String.valueOf(stack.getCount()), 0, 0, 0xFFFFFFFF, true, pose.last().pose(), buffers,
                    net.minecraft.client.gui.Font.DisplayMode.NORMAL, 0, LightTexture.FULL_BRIGHT);
            pose.popPose();
        }
    }

    /** The brass dial with a clockwise sweep in the measure's tint and the held thing inside. */
    static void dial(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Cue.Show s, long age, float shown) {
        dial(pose, buffers, mc, s.tint(), s.items(), age, shown);
    }

    /** A click glance or resting tell for a block without mounted instruments. */
    public static void dial(PoseStack pose, MultiBufferSource buffers, Minecraft mc, int tint, List<ItemStack> items, long age, float shown) {
        // the needle settles on its value over a third of a second, like a gauge (Live.needle)
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        ItemStack stack = items.isEmpty() ? ItemStack.EMPTY : items.get((int) (age / CYCLE_MS) % items.size());
        DialFace.draw(v, m, 0.2f, tint, shown, false, stack.isEmpty() ? DialFace.mark(tint) : DialFace.Mark.ITEM);
        if (!stack.isEmpty()) {
            pose.pushPose();
            pose.translate(0, 0, 0.02f);   // local +z faces the camera
            pose.scale(0.17f, 0.17f, 0.17f);
            mc.getItemRenderer().renderStatic(stack, ItemDisplayContext.GUI, LightTexture.FULL_BRIGHT,
                    OverlayTexture.NO_OVERLAY, pose, buffers, mc.level, 0);
            pose.popPose();
        }
    }

    /** A flat annulus from {@code inner} to {@code outer}, between turns {@code from} and {@code to} (0 at the top, clockwise). */
    public static void ring(VertexConsumer v, Matrix4f m, float inner, float outer, int argb, float from, float to, int steps) {
        float a = (argb >>> 24) / 255f, r = (argb >> 16 & 0xFF) / 255f, g = (argb >> 8 & 0xFF) / 255f, b = (argb & 0xFF) / 255f;
        for (int i = 0; i < steps; i++) {
            float t0 = Mth.lerp(i / (float) steps, from, to) * Mth.TWO_PI;
            float t1 = Mth.lerp((i + 1) / (float) steps, from, to) * Mth.TWO_PI;
            float s0 = Mth.sin(t0), c0 = Mth.cos(t0), s1 = Mth.sin(t1), c1 = Mth.cos(t1);
            v.addVertex(m, s0 * inner, c0 * inner, 0f).setColor(r, g, b, a);
            v.addVertex(m, s0 * outer, c0 * outer, 0f).setColor(r, g, b, a);
            v.addVertex(m, s1 * outer, c1 * outer, 0f).setColor(r, g, b, a);
            v.addVertex(m, s1 * inner, c1 * inner, 0f).setColor(r, g, b, a);
        }
    }
}
