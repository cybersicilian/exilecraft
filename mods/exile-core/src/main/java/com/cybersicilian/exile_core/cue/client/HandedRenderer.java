package com.cybersicilian.exile_core.cue.client;

import com.cybersicilian.exile_core.anim.client.BeatsClient;
import com.cybersicilian.exile_core.cue.Handed;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Draws {@link Handed}: each thing lifts off from exactly where and how it stood, turns up toward you and runs into the
 * taker's hand, following it as they move, a little smaller as it arrives. Several leave one just after another. Wall
 * time, like {@link MadeRenderer}.
 */
public final class HandedRenderer {
    static final long FLY_MS = 250, APART_MS = 25;
    static final int MAX_LIVE = 48;
    /** Its size in the hand: this share of what it was, and no bigger than this, so a log never fills your view. */
    static final float ARRIVES = 0.6f, IN_HAND = 0.2f;
    /** How far it lifts on the way, in blocks. */
    static final float ARC = 0.1f;

    private record Live(int taker, Handed.Piece piece, long leaves) {}

    private static final List<Live> LIVE = new ArrayList<>();

    // A successful beat can precede the slot update by less than one frame. Keep only the picture,
    // never a reference to a mutable inventory stack. Normal held items follow the real arm.
    private record Grip(Player player, BeatsClient.Seen beat, ItemStack item) {}
    private static final List<Grip> GRIPS = new ArrayList<>();

    public static void rememberOffhand(Player player, BeatsClient.Seen beat) {
        GRIPS.removeIf(g -> g.player == player);
        ItemStack held = player.getOffhandItem();
        if (!held.isEmpty() && GRIPS.size() < MAX_LIVE) GRIPS.add(new Grip(player, beat, held.copyWithCount(1)));
    }

    private HandedRenderer() {}

    public static void init() {
        Handed.onFly = HandedRenderer::add;
        NeoForge.EVENT_BUS.addListener(HandedRenderer::render);
    }

    static void clear() { LIVE.clear(); GRIPS.clear(); }

    static void add(Handed.Fly fly) {
        long leaves = System.currentTimeMillis();
        for (Handed.Piece p : fly.pieces()) {
            if (LIVE.size() >= MAX_LIVE) return;
            LIVE.add(new Live(fly.taker(), p, leaves));
            leaves += APART_MS;
        }
    }

    static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || (LIVE.isEmpty() && GRIPS.isEmpty())) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            clear();
            return;
        }
        long now = System.currentTimeMillis();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        int seed = 0;
        for (Iterator<Live> it = LIVE.iterator(); it.hasNext(); ) {
            Live l = it.next();
            float t = (now - l.leaves) / (float) FLY_MS;
            Vec3 hand = t >= 1 ? null : hand(mc, e.getCamera(), l.taker);
            if (hand == null) it.remove();   // there, or the taker is gone
            else draw(e.getPoseStack(), buffers, mc, e.getCamera(), l.piece, hand, Math.max(0, t), seed++);
        }
        for (Iterator<Grip> it = GRIPS.iterator(); it.hasNext(); ) {
            Grip grip = it.next();
            Player player = grip.player;
            float age = player.tickCount - grip.beat.at() + mc.getTimer().getGameTimeDeltaPartialTick(false);
            if (age >= 9 || player.level() != mc.level || BeatsClient.recent(player) != grip.beat) {
                it.remove();
                continue;
            }
            ItemStack nowHeld = player.getOffhandItem();
            if (ItemStack.isSameItem(nowHeld, grip.item)) continue;
            if (!nowHeld.isEmpty() && !nowHeld.is(Items.BUCKET) && !nowHeld.is(Items.GLASS_BOTTLE)) {
                it.remove();
                continue;
            }
            Camera camera = e.getCamera();
            Vec3 from = hand(mc, camera, player.getId(), true);
            Vec3 to = hand(mc, camera, player.getId());
            if (from == null || to == null || player.isInvisible()) continue;
            float t = MadeRenderer.smooth(Math.max(0, age / 9));
            Vec3 at = from.lerp(to, t * 0.65).add(0, 0.14 * Mth.sin(t * Mth.PI), 0);
            Vec3 local = at.subtract(camera.getPosition());
            PoseStack pose = e.getPoseStack();
            pose.pushPose();
            pose.translate(local.x, local.y, local.z);
            pose.mulPose(camera.rotation());
            float sign = player.getMainArm() == HumanoidArm.LEFT ? 1 : -1;
            pose.mulPose(new Quaternionf().rotationZ(sign * t * 1.1f));
            float size = IN_HAND * Math.min(1, 3 * (1 - t));
            pose.scale(size, size, size);
            MadeRenderer.draw(pose, buffers, mc, grip.item, LevelRenderer.getLightColor(mc.level, BlockPos.containing(at)), seed++);
            pose.popPose();
        }
        buffers.endBatch();
    }

    /** One thing at t (0..1) of its way to {@code hand}. */
    private static void draw(PoseStack pose, MultiBufferSource buffers, Minecraft mc, Camera cam, Handed.Piece p, Vec3 hand,
                             float t, int seed) {
        float e = MadeRenderer.smooth(t);
        Vec3 at = p.at().lerp(hand, e).add(0, ARC * Mth.sin(t * Mth.PI), 0), c = cam.getPosition();
        int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(at));
        pose.pushPose();
        pose.translate(at.x - c.x, at.y - c.y, at.z - c.z);
        pose.mulPose(new Quaternionf(p.turn()).slerp(cam.rotation(), e));
        float size = Mth.lerp(e, p.scale(), Math.min(p.scale() * ARRIVES, IN_HAND));
        pose.scale(size, size, size);
        MadeRenderer.draw(pose, buffers, mc, p.stack(), light, seed);
        pose.popPose();
    }

    /**
     * Where an entity's main hand is: low on that side of your own view in first person, else beside its body. Null
     * when you can't see it.
     */
    @Nullable
    static Vec3 hand(Minecraft mc, Camera cam, int id) {
        return hand(mc, cam, id, false);
    }

    @Nullable
    private static Vec3 hand(Minecraft mc, Camera cam, int id, boolean offhand) {
        Entity who = mc.level == null ? null : mc.level.getEntity(id);
        if (who == null) return null;
        float side = who instanceof LivingEntity l && l.getMainArm() == HumanoidArm.LEFT ? -1 : 1;
        if (offhand) side = -side;
        if (who == cam.getEntity() && !cam.isDetached()) {
            Vector3f way = new Vector3f(cam.getLookVector()).mul(0.6f)
                    .add(new Vector3f(cam.getLeftVector()).mul(-0.35f * side)).add(new Vector3f(cam.getUpVector()).mul(-0.4f));
            return cam.getPosition().add(way.x, way.y, way.z);
        }
        float pt = mc.getTimer().getGameTimeDeltaPartialTick(false);
        float yaw = who instanceof LivingEntity l ? Mth.rotLerp(pt, l.yBodyRotO, l.yBodyRot) : who.getViewYRot(pt);
        Vec3 ahead = Vec3.directionFromRotation(0, yaw), right = new Vec3(-ahead.z, 0, ahead.x);
        double wide = who.getBbWidth();
        return who.getPosition(pt).add(0, who.getBbHeight() * 0.45, 0).add(right.scale(0.6 * wide * side)).add(ahead.scale(0.35 * wide));
    }
}
