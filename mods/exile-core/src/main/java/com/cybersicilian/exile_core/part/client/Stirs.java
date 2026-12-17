package com.cybersicilian.exile_core.part.client;

import com.cybersicilian.exile_core.part.Stir;
import com.mojang.blaze3d.vertex.PoseStack;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Draws {@link Stir}: for a quarter of a second the block's own model is drawn over itself, swelling and settling, or
 * shaking if it is a strand. The block in the chunk stays as it is, so only what stands out past it shows and nothing is
 * rebuilt. Only blocks stirring this moment are looked at: at rest this is one empty-map check a frame.
 */
final class Stirs {
    /** Most at once; past it the oldest is let go. */
    private static final int MOST = 16;
    /** A copy that would lie this close to the block itself isn't drawn: the two would flicker. */
    private static final float LEAST = 0.003f;

    private record Live(Stir.Kind kind, long born) {}

    private static final Map<BlockPos, Live> LIVE = new LinkedHashMap<>();

    private Stirs() {}

    static void init() {
        Stir.onShow = s -> {
            LIVE.remove(s.pos());
            LIVE.put(s.pos(), new Live(s.kind(), Util.getMillis()));
            if (LIVE.size() > MOST) LIVE.remove(LIVE.keySet().iterator().next());
        };
        NeoForge.EVENT_BUS.addListener(Stirs::render);
    }

    private static long lasts(Stir.Kind kind) {
        return switch (kind) { case THUMP -> 260; case BULGE -> 380; case PLUCK -> 450; case TUG -> 320; };
    }

    private static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || LIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) {
            LIVE.clear();
            return;
        }
        long now = Util.getMillis();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        List<RenderType> used = new ArrayList<>(2);
        for (Iterator<Map.Entry<BlockPos, Live>> it = LIVE.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<BlockPos, Live> at = it.next();
            Live live = at.getValue();
            float t = (now - live.born) / (float) lasts(live.kind);
            if (t >= 1) {
                it.remove();
                continue;
            }
            BlockPos pos = at.getKey();
            BlockState state = level.getBlockState(pos);
            if (state.getRenderShape() != RenderShape.MODEL) continue;
            pose.pushPose();
            pose.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            if (move(pose, live.kind, t)) draw(mc, level, pos, state, pose, buffers, used);
            pose.popPose();
        }
        for (RenderType t : used) buffers.endBatch(t);
    }

    /** Moves the pose to where the block stands {@code t} through its stir; false when that is where it always stands. */
    private static boolean move(PoseStack pose, Stir.Kind kind, float t) {
        float fades = (1 - t) * (1 - t) * Math.min(1, t * 8);
        return switch (kind) {
            case THUMP -> swell(pose, 0.03f * fades * Math.abs(Mth.cos(t * Mth.TWO_PI)), 0.06f * fades * Math.abs(Mth.sin(t * Mth.TWO_PI)));
            case BULGE -> swell(pose, 0.1f * fades * Math.abs(Mth.cos(t * Mth.TWO_PI)), 0.05f * fades * Math.abs(Mth.sin(t * Mth.TWO_PI)));
            case PLUCK -> shake(pose, 0.07f * fades * Mth.sin(t * 7 * Mth.TWO_PI));
            case TUG -> shake(pose, 0.035f * fades * Mth.sin(t * 5 * Mth.TWO_PI));
        };
    }

    /** Wider and taller by these shares, its foot where it stands. */
    private static boolean swell(PoseStack pose, float wide, float tall) {
        if (Math.max(wide, tall) < LEAST) return false;
        pose.translate(0.5, 0, 0.5);
        pose.scale(1 + Math.max(wide, LEAST), 1 + Math.max(tall, LEAST), 1 + Math.max(wide, LEAST));
        pose.translate(-0.5, 0, -0.5);
        return true;
    }

    private static boolean shake(PoseStack pose, float off) {
        if (Math.abs(off) < LEAST) return false;
        pose.translate(off, off * 0.7f, -off);
        return true;
    }

    private static void draw(Minecraft mc, ClientLevel level, BlockPos pos, BlockState state, PoseStack pose,
                             MultiBufferSource buffers, List<RenderType> used) {
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        ModelData data = model.getModelData(level, pos, state, level.getModelData(pos));
        long seed = state.getSeed(pos);
        for (RenderType layer : model.getRenderTypes(state, RandomSource.create(seed), data)) {
            RenderType type = RenderTypeHelper.getMovingBlockRenderType(layer);
            if (!used.contains(type)) used.add(type);
            mc.getBlockRenderer().getModelRenderer().tesselateBlock(level, model, state, pos, pose, buffers.getBuffer(type), false,
                    RandomSource.create(seed), seed, OverlayTexture.NO_OVERLAY, data, layer);
        }
    }
}
