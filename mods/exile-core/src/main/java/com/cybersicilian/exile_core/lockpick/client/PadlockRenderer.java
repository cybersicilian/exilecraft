package com.cybersicilian.exile_core.lockpick.client;

import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.lockpick.LockItems;
import com.cybersicilian.exile_core.lockpick.LockSight;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * A padlock on every door, trapdoor, gate and container known to keep this player out (#1449, item 4), so a lock is
 * read before it is tried. The padlock is the lock item of its make, hung on the face toward the player: at the handle
 * on a door, on top of a flat trapdoor, a little above the middle elsewhere (a chest's latch). Only the locks this
 * client knows ({@link LockSightClient}, at most {@value LockSightClient#MAX}) within {@value #RANGE} blocks are
 * drawn, so a frame's cost is the locks near the player, never the blocks in view.
 */
public final class PadlockRenderer {
    /** How far off a padlock is still drawn. */
    static final double RANGE = 16;
    /** The padlock's size, and how far it stands off the face. */
    static final float SCALE = 0.45f, LIFT = 0.03f;
    /** A door's handle height on its lower half. */
    static final double HANDLE = 0.95;

    private static final Map<LockTier, ItemStack> PICTURES = new EnumMap<>(LockTier.class);

    /** Where on a block the padlock hangs (from the block's corner) and which way it faces. */
    record Face(Vec3 at, Direction normal) {}

    private PadlockRenderer() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(PadlockRenderer::render);
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || LockSightClient.KNOWN.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Level level = mc.level;
        if (level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        long now = level.getGameTime(), day = level.getDayTime();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        boolean drew = false;
        for (Map.Entry<Long, LockSightClient.Entry> en : LockSightClient.KNOWN.entrySet()) {
            LockSight sight = en.getValue().sight();
            if (sight == null || !sight.access(now, day).keepsOut()) continue;
            BlockPos pos = BlockPos.of(en.getKey());
            if (pos.getCenter().distanceToSqr(cam) > RANGE * RANGE) continue;
            if (!Locks.lockable(level, pos)) continue;
            draw(mc, level, pose, buffers, pos, level.getBlockState(pos), picture(sight.tier()), cam);
            drew = true;
        }
        if (drew) buffers.endBatch();
    }

    private static void draw(Minecraft mc, Level level, PoseStack pose, MultiBufferSource buffers, BlockPos pos, BlockState s,
            ItemStack padlock, Vec3 cam) {
        VoxelShape shape = s.getShape(level, pos);
        AABB box = shape.isEmpty() ? new AABB(0, 0, 0, 1, 1, 1) : shape.bounds();
        Face f = face(s, box, cam.subtract(pos.getX(), pos.getY(), pos.getZ()));
        pose.pushPose();
        pose.translate(pos.getX() + f.at().x - cam.x, pos.getY() + f.at().y - cam.y, pos.getZ() + f.at().z - cam.z);
        if (f.normal() == Direction.UP) pose.mulPose(Axis.XP.rotationDegrees(-90));
        pose.mulPose(Axis.YP.rotationDegrees(f.normal() == Direction.UP ? 180 : 180 - f.normal().toYRot()));
        pose.scale(SCALE, SCALE, SCALE);
        int light = LevelRenderer.getLightColor(level, pos.relative(f.normal()));
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof net.minecraft.world.level.block.FenceGateBlock)
            light=LightTexture.pack(Math.max(9,LightTexture.block(light)),LightTexture.sky(light));
        mc.getItemRenderer().renderStatic(padlock, ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers,
                level, 0);
        pose.popPose();
    }

    /**
     * The face the padlock hangs on, toward {@code eye} (from the block's corner): the top of anything lying flat (a
     * closed trapdoor), a broad face of anything thin (a door, a gate, an open trapdoor), else the side nearest the eye.
     */
    static Face face(BlockState s, AABB box, Vec3 eye) {
        Vec3 c = box.getCenter();
        boolean door = s.getBlock() instanceof DoorBlock;
        if (box.getYsize() < 0.5 && !door) return new Face(new Vec3(c.x, box.maxY + LIFT, c.z), Direction.UP);
        boolean thinX = box.getXsize() < 0.5, thinZ = box.getZsize() < 0.5;
        boolean alongX = thinX != thinZ ? thinX : Math.abs(eye.x - c.x) > Math.abs(eye.z - c.z);
        double y = door ? HANDLE : box.minY + box.getYsize() * 0.6;
        if (alongX) {
            boolean east = eye.x > c.x;
            return new Face(new Vec3(east ? box.maxX + LIFT : box.minX - LIFT, y, c.z), east ? Direction.EAST : Direction.WEST);
        }
        boolean south = eye.z > c.z;
        return new Face(new Vec3(c.x, y, south ? box.maxZ + LIFT : box.minZ - LIFT), south ? Direction.SOUTH : Direction.NORTH);
    }

    private static ItemStack picture(LockTier tier) {
        return PICTURES.computeIfAbsent(tier, t -> new ItemStack(LockItems.lock(t)));
    }
}
