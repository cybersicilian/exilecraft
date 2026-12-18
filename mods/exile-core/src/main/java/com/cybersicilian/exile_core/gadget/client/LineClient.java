package com.cybersicilian.exile_core.gadget.client;

import com.cybersicilian.exile.rules.gadget.Hooks;
import com.cybersicilian.exile.rules.gadget.V;
import com.cybersicilian.exile_core.gadget.ClientLines;
import com.cybersicilian.exile_core.gadget.Lines;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Grappling lines on a client ({@link Lines}): the local player is moved along their own line by its hook's rule
 * ({@link Hooks#step}), and every known line is drawn from its holder to where it holds, sagging when slack.
 */
public final class LineClient {
    /** Rope colours by hook: hemp, silk, tarred cord, sinew, steel cable, void. */
    private static final int[] COLOURS = {0xFFB89A62, 0xFFE9E4D4, 0xFF5B4A3A, 0xFFC98F6B, 0xFF9AA3AD, 0xFF8A5CD6};
    private static final int SEGMENTS = 16;
    private static boolean jumpWas;

    private LineClient() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(LineClient::tick);
        NeoForge.EVENT_BUS.addListener(LineClient::render);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ClientLines.HELD.clear());
    }

    /** Where a line holds now: its caught creature's middle while that creature is in sight, else where it caught. */
    private static Vec3 anchor(ClientLines.Held line, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Entity caught = line.target >= 0 && mc.level != null ? mc.level.getEntity(line.target) : null;
        return caught == null ? line.anchor : caught.getPosition(partial).add(0, caught.getBbHeight() / 2, 0);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        boolean jump = mc.options.keyJump.isDown() && mc.screen == null;
        boolean pressed = jump && !jumpWas;
        jumpWas = jump;
        ClientLines.Held line = ClientLines.HELD.get(p.getId());
        if (line == null || !line.draws) return;
        Vec3 at = anchor(line, 1f), tie = Lines.tie(p);
        // a winch reads the held key, the others let go on the press
        boolean jumps = line.hook.verb() == Hooks.Verb.REEL ? jump : pressed;
        Hooks.Step step = Hooks.step(line.hook, AloftClient.of(tie), AloftClient.of(p.getDeltaMovement()), AloftClient.of(at),
                line.length, line.reach, jumps, mc.options.keyShift.isDown() && mc.screen == null);
        V v = step.velocity();
        p.setDeltaMovement(v.x(), v.y(), v.z());
        p.resetFallDistance();
        line.length = step.length();
        if (step.release()) {
            ClientLines.HELD.remove(p.getId());
            PacketDistributor.sendToServer(new Lines.Release());
        }
    }

    private static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ClientLines.HELD.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 cam = event.getCamera().getPosition();
        PoseStack poses = event.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        RenderType type = RenderType.debugLineStrip(3.0);
        for (var entry : ClientLines.HELD.entrySet()) {
            Entity holder = mc.level.getEntity(entry.getKey());
            if (holder == null) continue;
            ClientLines.Held line = entry.getValue();
            Vec3 from = holder.getPosition(partial).add(0, holder.getBbHeight() * 0.6, 0);
            Vec3 to = anchor(line, partial);
            double slack = Math.max(0, line.length - from.distanceTo(to));
            int colour = COLOURS[Math.min(COLOURS.length - 1, Hooks.ALL.indexOf(line.hook))];
            VertexConsumer out = buffers.getBuffer(type);
            PoseStack.Pose pose = poses.last();
            for (int i = 0; i <= SEGMENTS; i++) {
                float t = i / (float) SEGMENTS;
                double sag = slack * 0.5 * 4 * t * (1 - t);
                out.addVertex(pose, (float) (Mth.lerp(t, from.x, to.x) - cam.x), (float) (Mth.lerp(t, from.y, to.y) - sag - cam.y),
                        (float) (Mth.lerp(t, from.z, to.z) - cam.z)).setColor(colour);
            }
            buffers.endBatch(type);
        }
    }
}
