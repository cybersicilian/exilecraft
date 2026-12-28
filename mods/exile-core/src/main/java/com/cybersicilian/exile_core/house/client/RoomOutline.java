package com.cybersicilian.exile_core.house.client;

import com.cybersicilian.exile_core.house.RoomCard;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * The room's outline on entry (docs/mockups/room-card.html, panel 4): when the room card changes, a faint gilt line
 * traces the edge of the room's floor for a moment, seen only by the player who walked in. It shows what the scanner
 * counts as the room, and at once where a gap lets it run on. Off with {@code outline = false} in the panel's config.
 */
final class RoomOutline {
    /** How long it shows in full, then how long it fades. */
    private static final long SHOW_MS = 1500, FADE_MS = 500;
    /** Dusk's gilt highlight. */
    private static final float R = 0xF0 / 255f, G = 0xD5 / 255f, B = 0x8E / 255f, ALPHA = 0.7f;
    /** Just above the floor, so the line isn't lost in it. */
    private static final double LIFT = 0.03;

    /** The edges worked out for the card they belong to. */
    private record Edges(RoomCard card, List<double[]> segments) {}

    private static Edges edges = new Edges(RoomCard.NONE, List.of());
    /** The room last outlined and when: a card that changes in the same room (its warmth, a machine) doesn't flash it again. */
    private static long lastKey, enteredAt;
    private static String lastType = "";

    private RoomOutline() {}

    static void init() { NeoForge.EVENT_BUS.addListener(RoomOutline::draw); }

    private static void draw(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        RoomCard card = RoomCard.current();
        if (card.key() != lastKey || !card.room().equals(lastType)) {
            lastType = card.room();
            lastKey = card.key();
            enteredAt = System.currentTimeMillis();
        }
        long age = System.currentTimeMillis() - enteredAt;
        if (card.none() || age > SHOW_MS + FADE_MS || !RoomPanelConfig.outline() || Minecraft.getInstance().options.hideGui) return;
        if (edges.card() != card) edges = new Edges(card, segments(card.more().outline()));
        if (edges.segments().isEmpty()) return;
        float a = ALPHA * (age <= SHOW_MS ? 1f : Mth.clamp(1f - (age - SHOW_MS) / (float) FADE_MS, 0f, 1f));
        Vec3 eye = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(-eye.x, -eye.y, -eye.z);
        PoseStack.Pose p = pose.last();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        // A short sweep fans out from the entry point. Keep the entire contour visible throughout.
        var player = Minecraft.getInstance().player;
        Vec3 feet = player == null ? eye : player.position();
        double radius = age * 0.013;
        for (double[] s : edges.segments()) {
            float dx = (float) (s[3] - s[0]), dz = (float) (s[5] - s[2]);
            double distance = Math.sqrt(feet.distanceToSqr(s[0], s[1], s[2]));
            float crest = (float) Math.max(0, 1 - Math.abs(radius - distance) / 1.25);
            if (crest > 0) {
                float rise = 0.22f * crest;
                for (int i = 0; i <= 3; i += 3) {
                    lines.addVertex(p, (float) s[i], (float) s[i+1], (float) s[i+2]).setColor(R,G,B,a).setNormal(p,0,1,0);
                    lines.addVertex(p, (float) s[i], (float) s[i+1]+rise, (float) s[i+2]).setColor(1f,1f,0.9f,a*crest).setNormal(p,0,1,0);
                }
            }
            lines.addVertex(p, (float) s[0], (float) s[1], (float) s[2]).setColor(R, G, B, a).setNormal(p, dx, 0, dz);
            lines.addVertex(p, (float) s[3], (float) s[4], (float) s[5]).setColor(R, G, B, a).setNormal(p, dx, 0, dz);
        }
        buffers.endBatch(RenderType.lines());
        pose.popPose();
    }

    /** Each side of a floor cell with no floor beside it at that height: x0 y z0 x1 y z1. */
    private static List<double[]> segments(List<Long> floor) {
        Set<Long> cells = new HashSet<>(floor);
        List<double[]> out = new ArrayList<>();
        for (long packed : floor) {
            BlockPos c = BlockPos.of(packed);
            double y = c.getY() + LIFT, x = c.getX(), z = c.getZ();
            for (Direction d : Direction.Plane.HORIZONTAL) {
                if (cells.contains(c.relative(d).asLong())) continue;
                switch (d) {
                    case NORTH -> out.add(new double[] {x, y, z, x + 1, y, z});
                    case SOUTH -> out.add(new double[] {x, y, z + 1, x + 1, y, z + 1});
                    case WEST -> out.add(new double[] {x, y, z, x, y, z + 1});
                    case EAST -> out.add(new double[] {x + 1, y, z, x + 1, y, z + 1});
                    default -> { }
                }
            }
        }
        return out;
    }
}
