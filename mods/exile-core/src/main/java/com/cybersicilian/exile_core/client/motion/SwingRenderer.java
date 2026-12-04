package com.cybersicilian.exile_core.client.motion;

import com.cybersicilian.exile.rules.motion.Hinge;
import com.cybersicilian.exile.rules.motion.SwingTiming;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

/**
 * Draws each swinging panel turning about its hinge, after the block entities and before translucent blocks (so water
 * in front still covers it). The quads are the block's own baked model, lit by the light at its position and drawn
 * with the moving-block render types, as a falling block is.
 */
final class SwingRenderer {
    private static final Direction[] FACES = {null, Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH,
            Direction.WEST, Direction.EAST};
    private static final double QUARTER = Math.PI / 2;
    private static final double PX = 1 / 16.0;
    private static final double EPS = 1e-4;

    private SwingRenderer() {}

    /** Which pose a quad is drawn with. */
    @FunctionalInterface
    private interface QuadPose {
        PoseStack.Pose of(BakedQuad quad);
    }

    static void onRender(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_BLOCK_ENTITIES || Swings.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null) return;
        double now = Swings.now();
        Vec3 cam = e.getCamera().getPosition();
        PoseStack pose = e.getPoseStack();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        List<RenderType> used = new ArrayList<>(2);
        for (Swing s : Swings.active()) {
            double eased = SwingTiming.ease(s.progress(now));
            BlockPos pos = s.pos();
            int light = LevelRenderer.getLightColor(level, pos);
            pose.pushPose();
            pose.translate(pos.getX() - cam.x, pos.getY() - cam.y, pos.getZ() - cam.z);
            switch (s.motion()) {
                case Swing.Whole w -> {
                    PoseStack.Pose turned = turned(pose, w.hinge().axis(), w.hinge().pivotX(), w.hinge().pivotY(),
                            w.hinge().pivotZ(), w.hinge().sign() * eased * QUARTER);
                    emit(mc, level, pos, s.from(), light, q -> turned, buffers, used);
                }
                case Swing.Leaves l -> {
                    double angle = (l.opening() ? eased : 1 - eased) * QUARTER;
                    PoseStack.Pose still = pose.last().copy();
                    PoseStack.Pose left = leaf(pose, l.alongX(), PX, l.leftSign() * angle);
                    PoseStack.Pose right = leaf(pose, l.alongX(), 1 - PX, l.rightSign() * angle);
                    emit(mc, level, pos, l.closed(), light, q -> switch (part(q, l.alongX())) {
                        case 1 -> left;
                        case 2 -> right;
                        default -> still;
                    }, buffers, used);
                }
            }
            pose.popPose();
        }
        for (RenderType t : used) buffers.endBatch(t);
    }

    private static PoseStack.Pose leaf(PoseStack pose, boolean alongX, double postAt, double angle) {
        return alongX ? turned(pose, Hinge.Axis.Y, postAt, 0.5, 0.5, angle) : turned(pose, Hinge.Axis.Y, 0.5, 0.5, postAt, angle);
    }

    /** A copy of the current pose turned by {@code angle} about {@code axis} through the pivot. */
    private static PoseStack.Pose turned(PoseStack pose, Hinge.Axis axis, double px, double py, double pz, double angle) {
        pose.pushPose();
        pose.translate(px, py, pz);
        float a = (float) angle;
        pose.mulPose(switch (axis) {
            case X -> new Quaternionf().rotationX(a);
            case Y -> new Quaternionf().rotationY(a);
            case Z -> new Quaternionf().rotationZ(a);
        });
        pose.translate(-px, -py, -pz);
        PoseStack.Pose out = pose.last().copy();
        pose.popPose();
        return out;
    }

    /**
     * A gate quad's part, from its vertices along the gate: 0 a post (all within 2 px of an end), 1 the left leaf,
     * 2 the right. Vanilla's leaf bars have no end faces, so nothing of a leaf lies wholly inside a post's span.
     */
    private static int part(BakedQuad q, boolean alongX) {
        int[] v = q.getVertices();
        int stride = DefaultVertexFormat.BLOCK.getVertexSize() / 4;
        int offset = alongX ? 0 : 2;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE, sum = 0;
        for (int i = 0; i < 4; i++) {
            double a = Float.intBitsToFloat(v[i * stride + offset]);
            min = Math.min(min, a);
            max = Math.max(max, a);
            sum += a;
        }
        if (max <= 2 * PX + EPS || min >= 1 - 2 * PX - EPS) return 0;
        return sum / 4 < 0.5 ? 1 : 2;
    }

    private static void emit(Minecraft mc, ClientLevel level, BlockPos pos, BlockState state, int light, QuadPose poser,
            MultiBufferSource buffers, List<RenderType> used) {
        BakedModel model = mc.getBlockRenderer().getBlockModel(state);
        long seed = state.getSeed(pos);
        RandomSource rand = RandomSource.create(seed);
        for (RenderType chunkType : model.getRenderTypes(state, rand, ModelData.EMPTY)) {
            RenderType type = RenderTypeHelper.getMovingBlockRenderType(chunkType);
            if (!used.contains(type)) used.add(type);
            VertexConsumer out = buffers.getBuffer(type);
            for (Direction face : FACES) {
                rand.setSeed(seed);
                for (BakedQuad q : model.getQuads(state, face, rand, ModelData.EMPTY, chunkType)) {
                    float r = 1, g = 1, b = 1;
                    if (q.isTinted()) {
                        int c = mc.getBlockColors().getColor(state, level, pos, q.getTintIndex());
                        r = (c >> 16 & 255) / 255f;
                        g = (c >> 8 & 255) / 255f;
                        b = (c & 255) / 255f;
                    }
                    out.putBulkData(poser.of(q), q, r, g, b, 1f, light, OverlayTexture.NO_OVERLAY);
                }
            }
        }
    }
}
