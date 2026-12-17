package com.cybersicilian.exile_core.work.client;

import com.cybersicilian.exile.rules.work.Cadence;
import com.cybersicilian.exile.rules.work.Cadence.Hit;
import com.cybersicilian.exile.rules.work.Phrase;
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
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import org.joml.Matrix4f;

/**
 * The rings that close on a station's dial while its player works in time ({@link Swing}). Every ring closes at the same
 * speed and touches the rim on its beat, the next one following it in, so a phrase's long and short beats are seen before
 * they come. A bead on the rim for each beat of the phrase lights as it is struck; the last one sends them all outward.
 * Steel with no swing, brass once it is found, gilt when it is full. No figures, and only the striker sees it.
 *
 * <p>The click is judged here the moment it is made, by the same rule as the server's ({@link Cadence}), and the server's
 * word then settles it, so nothing on screen waits for the connection. A click that was no stroke (a piece loaded) gets
 * no word back, and the swing goes back to what it was.
 */
@EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT)
public final class SwingRing {
    /** How far out a ring is one tempo before its beat, and the dial's rim it closes on ({@link CueRenderer#dial}). */
    static final float WIDE = 0.46f, RIM = 0.205f, THICK = 0.022f;
    /** How long the answer to a stroke and a flourish show, and how long a ring that was let go takes to fade. */
    private static final long FLASH_MS = 240, FLOURISH_MS = 520, FADE_MS = 300;
    /** A guess the server has not settled by now was no stroke. */
    private static final long UNSETTLED_MS = 700;
    /** This many rushed strokes running with no swing is a held button, which wants no rings. */
    private static final int HELD = 3;
    private static final int TICK_MS = 50, WHITE = 0xFFF6DC;
    /** By depth: steel, brass, gilt. */
    private static final int[] METAL = {0xA7B0B8, 0xC9974A, 0xFFDC7A};
    /** The dial's height over the block's centre once risen ({@link CueRenderer}). */
    private static final double RISE = 0.9;

    /** A swing as it stands since the stroke at {@code at} (wall time); the cadence's own clock is not used. */
    private record Live(Swing.Ring ring, long at) {
        int gap(int ahead) { return ring.phrase().gap(ring.beat() + ahead, ring.tempo()); }

        int metal() { return METAL[new Cadence(ring.run(), 0).depth()]; }
    }

    @Nullable private static Live live;
    /** What {@link #live} was before a click here was judged, until the server has settled it. */
    @Nullable private static Live before;
    /** The block that was clicked for this swing's strokes: a big station's may not be the one the ring stands on. */
    @Nullable private static BlockPos handle;
    private static BlockPos clicked = BlockPos.ZERO;
    private static long clickedAt;
    private static int rushed;

    private SwingRing() {}

    /** The stroke is answered as it is made. */
    @SubscribeEvent
    public static void click(PlayerInteractEvent.RightClickBlock e) {
        if (!e.getLevel().isClientSide() || e.getEntity() != Minecraft.getInstance().player) return;
        long now = System.currentTimeMillis();
        if (now - clickedAt < TICK_MS && e.getPos().equals(clicked)) return;   // the other hand, on the same click
        clicked = e.getPos().immutable();
        clickedAt = now;
        Live l = live;
        if (l == null || before != null || !clicked.equals(handle)) return;
        Swing.Ring r = l.ring;
        long waited = Math.round((now - l.at) / (double) TICK_MS);
        Cadence was = new Cadence(r.run(), 0, r.beat()), is = was.stroke(waited, r.tempo(), r.window(), r.phrase());
        Hit hit = was.hit(waited, r.tempo(), r.window(), r.phrase());
        if (!hit.inTime()) return;   // nothing to celebrate: the server's word is soon enough
        before = l;
        show(new Live(new Swing.Ring(r.pos(), r.tempo(), r.window(), r.phrase(), is.run(), is.beat(), hit,
                was.flourish(waited, r.tempo(), r.window(), r.phrase())), now), r.beat());
    }

    /** The server's word on a stroke. */
    private static void settle(Swing.Ring ring) {
        long now = System.currentTimeMillis();
        boolean guessed = before != null && live != null && live.ring.pos().equals(ring.pos()) && live.ring.hit().inTime() && ring.hit().inTime();
        long at = now - clickedAt < UNSETTLED_MS ? clickedAt : now;
        if (guessed) at = live.at;
        int beat = live == null ? 0 : live.ring.beat();
        before = null;
        handle = now - clickedAt < UNSETTLED_MS ? clicked : ring.pos();
        rushed = ring.hit() == Hit.RUSHED && ring.run() == 0 ? rushed + 1 : 0;
        Live next = new Live(ring, at);
        if (guessed || !ring.hit().inTime()) live = next;
        else show(next, beat);
    }

    /** A stroke in time: the thump is the striker's own, the moment it lands. */
    private static void show(Live next, int beat) {
        live = next;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        BlockPos pos = next.ring.pos();
        mc.level.playLocalSound(pos, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), SoundSource.BLOCKS,
                next.ring.hit() == Hit.TRUE ? Swing.THUMP * 1.6f : Swing.THUMP, Swing.pitch(beat), false);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (live == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Minecraft mc = Minecraft.getInstance();
        long now = System.currentTimeMillis();
        if (before != null && now - live.at > UNSETTLED_MS) {
            live = before;
            before = null;
        }
        Live l = live;
        long age = now - l.at, wait = l.gap(0) * (long) TICK_MS, last = wait + l.ring.window() * (long) TICK_MS;
        if (mc.level == null || age > last + FADE_MS) {
            live = null;
            return;
        }
        if (mc.options.hideGui || rushed >= HELD) return;
        Camera cam = e.getCamera();
        Vec3 eye = cam.getPosition(), at = Vec3.atCenterOf(l.ring.pos());
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        pose.pushPose();
        pose.translate(at.x - eye.x, at.y - eye.y + RISE, at.z - eye.z);
        pose.mulPose(cam.rotation());
        VertexConsumer v = buffers.getBuffer(RenderType.debugQuads());
        Matrix4f m = pose.last().pose();
        float fade = age <= last ? 1 : 1 - (age - last) / (float) FADE_MS;
        beads(v, m, l, age, fade);
        closing(v, m, l, wait - age, fade);
        closing(v, m, l, wait + l.gap(1) * (long) TICK_MS - age, fade * 0.45f);
        answer(v, m, l, age);
        pose.popPose();
        buffers.endBatch(RenderType.debugQuads());
    }

    /** A ring {@code left} milliseconds from its beat: faint far out, solid at the rim, and resting there once it has come. */
    private static void closing(VertexConsumer v, Matrix4f m, Live l, long left, float strength) {
        float out = Math.max(0, left) / (float) (l.ring.tempo() * TICK_MS);
        if (out >= 1.6f) return;
        float inner = Mth.lerp(out, RIM, WIDE);
        // the rim warms as the ring comes within reach: now is in time
        boolean reach = left <= l.ring.window() * (long) TICK_MS;
        ring(v, m, inner, THICK * (reach ? 1.4f : 1), l.metal(), strength * Mth.clamp(1.15f - out * 0.85f, 0, 1));
    }

    /** One bead to a beat round the rim, as far apart as the beats are long; struck ones are lit. */
    private static void beads(VertexConsumer v, Matrix4f m, Live l, long age, float fade) {
        Phrase phrase = l.ring.phrase();
        int beats = phrase.beats(), whole = 0;
        for (int i = 0; i < beats; i++) whole += phrase.gap(i, l.ring.tempo());
        boolean done = l.ring.flourish() && age < FLOURISH_MS;
        float fly = done ? ease(age / (float) FLOURISH_MS) : 0, turn = 0;
        for (int i = 0; i < beats; i++) {
            turn += phrase.gap(i, l.ring.tempo()) / (float) whole;
            boolean lit = done || i < l.ring.beat();
            float half = lit ? 0.022f : 0.016f, r = RIM + 0.045f + 0.2f * fly;
            int rgb = lit ? l.metal() : 0x8A7350;
            CueRenderer.ring(v, m, r, r + (lit ? 0.036f : 0.024f), alpha(fade * (1 - fly) * (lit ? 1 : 0.7f)) | rgb, turn - half, turn + half, 3);
        }
    }

    /** The answer to a stroke: a flash on the rim for a good one, a bright ring thrown outward for a true one. */
    private static void answer(VertexConsumer v, Matrix4f m, Live l, long age) {
        if (l.ring.flourish() && age < FLOURISH_MS) {
            float t = ease(age / (float) FLOURISH_MS);
            ring(v, m, Mth.lerp(t, RIM, WIDE * 1.1f), THICK * 1.6f * (1 - t), WHITE, 1 - t);
        }
        if (!l.ring.hit().inTime() || age >= FLASH_MS) return;
        float t = ease(age / (float) FLASH_MS);
        boolean clean = l.ring.hit() == Hit.TRUE;
        ring(v, m, clean ? RIM + 0.09f * t : RIM, THICK * (clean ? 2.4f : 1.6f) * (1 - t * 0.6f), clean ? WHITE : l.metal(), 0.9f * (1 - t));
    }

    private static void ring(VertexConsumer v, Matrix4f m, float inner, float thick, int rgb, float strength) {
        if (strength > 0.01f) CueRenderer.ring(v, m, inner, inner + thick, alpha(strength) | rgb, 0f, 1f, 40);
    }

    private static int alpha(float strength) { return (int) (Mth.clamp(strength, 0, 1) * 255) << 24; }

    /** Quick off the mark and slow to settle. */
    private static float ease(float t) { return 1 - (1 - t) * (1 - t) * (1 - t); }

    /** Mod-bus wiring: the packet's client hook. */
    @EventBusSubscriber(modid = ExileCore.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        private Setup() {}

        @SubscribeEvent
        public static void setup(FMLClientSetupEvent e) { Swing.onRing = SwingRing::settle; }
    }
}
