package io.github.stainlessstasis.manifold.client.block_preview;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.stainlessstasis.manifold.port.client.GeometryCollector;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/**
 * 1.21.1 port (FORK.md): 26.1 collects BlockStateModelParts; here the block's BakedModel quads are gathered per face
 * and written with putBulkData, tinted.
 */
public final class BlockPreviewSubmission {
    /// the seed vanilla's block renderer uses for model variants
    private static final long MODEL_SEED = 42L;

    private BlockPreviewSubmission() {}

    /**
     * @return false if the model for {@code previewState} has no model parts; true otherwise
     */
    public static boolean submit(
            PoseStack poseStack, GeometryCollector collector, ClientLevel level,
            BlockState previewState, BlockPos origin, Color tint
    ) {
        BakedModel model = Minecraft.getInstance().getBlockRenderer().getBlockModel(previewState);
        List<BakedQuad> parts = collectQuads(model, previewState);
        if (parts.isEmpty()) return false;

        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        float ox = (float) (origin.getX() - camPos.x);
        float oy = (float) (origin.getY() - camPos.y);
        float oz = (float) (origin.getZ() - camPos.z);

        poseStack.pushPose();
        poseStack.translate(ox, oy, oz);
        collector.submitCustomGeometry(
                poseStack,
                RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS, false),
                (pose, buffer) -> emitParts(pose, buffer, parts, tint.getRGB())
        );
        poseStack.popPose();
        return true;
    }
    
    public static void submitBox(PoseStack poseStack, GeometryCollector collector, BlockPos origin, Color tint) {
        Vec3 camPos = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();

        poseStack.pushPose();
        poseStack.translate(origin.getX() - camPos.x, origin.getY() - camPos.y, origin.getZ() - camPos.z);
        collector.submitCustomGeometry(
                poseStack,
                RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS, false),
                (pose, buffer) -> emitBoxQuads(pose, buffer, FULL_CUBE, tint)
        );
        poseStack.popPose();
    }

    private static final AABB FULL_CUBE = new AABB(0, 0, 0, 1, 1, 1);
    private static final ResourceLocation BOX_TEX = ResourceLocation.withDefaultNamespace("block/white_concrete");

    private static void emitBoxQuads(PoseStack.Pose pose, VertexConsumer buffer, AABB box, Color color) {
        TextureAtlasSprite sprite = Minecraft.getInstance().getTextureAtlas(TextureAtlas.LOCATION_BLOCKS).apply(BOX_TEX);

        int a = color.getAlpha(), r = color.getRed(), g = color.getGreen(), b = color.getBlue();
        float u = sprite.getU0(), v = sprite.getV0();
        float x0 = (float) box.minX, y0 = (float) box.minY, z0 = (float) box.minZ;
        float x1 = (float) box.maxX, y1 = (float) box.maxY, z1 = (float) box.maxZ;

        emitFace(pose, buffer, u, v, r, g, b, a, x0, y0, z0, x1, y0, z0, x1, y1, z0, x0, y1, z0, 0, 0, -1);  // north
        emitFace(pose, buffer, u, v, r, g, b, a, x1, y0, z1, x0, y0, z1, x0, y1, z1, x1, y1, z1, 0, 0, 1);   // south
        emitFace(pose, buffer, u, v, r, g, b, a, x0, y0, z1, x0, y0, z0, x0, y1, z0, x0, y1, z1, -1, 0, 0);  // west
        emitFace(pose, buffer, u, v, r, g, b, a, x1, y0, z0, x1, y0, z1, x1, y1, z1, x1, y1, z0, 1, 0, 0);   // east
        emitFace(pose, buffer, u, v, r, g, b, a, x0, y1, z0, x1, y1, z0, x1, y1, z1, x0, y1, z1, 0, 1, 0);   // top
        emitFace(pose, buffer, u, v, r, g, b, a, x0, y0, z1, x1, y0, z1, x1, y0, z0, x0, y0, z0, 0, -1, 0);  // bottom
    }

    private static void emitFace(
            PoseStack.Pose pose, VertexConsumer buffer,
            float u, float v,
            int r, int g, int b, int a,
            float x0, float y0, float z0, float x1, float y1, float z1,
            float x2, float y2, float z2, float x3, float y3, float z3,
            float nx, float ny, float nz
    ) {
        buffer.addVertex(pose, x0, y0, z0).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x1, y1, z1).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x2, y2, z2).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
        buffer.addVertex(pose, x3, y3, z3).setColor(r, g, b, a).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightTexture.FULL_BRIGHT).setNormal(pose, nx, ny, nz);
    }

    private static List<BakedQuad> collectQuads(BakedModel model, BlockState state) {
        List<BakedQuad> quads = new ArrayList<>();
        RandomSource random = RandomSource.create(MODEL_SEED);
        for (Direction direction : Direction.values()) {
            random.setSeed(MODEL_SEED);
            quads.addAll(model.getQuads(state, direction, random, ModelData.EMPTY, null));
        }
        random.setSeed(MODEL_SEED);
        quads.addAll(model.getQuads(state, null, random, ModelData.EMPTY, null));
        return quads;
    }

    private static void emitParts(PoseStack.Pose pose, VertexConsumer buffer, List<BakedQuad> quads, int argbTint) {
        float a = ((argbTint >>> 24) & 0xFF) / 255f, r = ((argbTint >>> 16) & 0xFF) / 255f;
        float g = ((argbTint >>> 8) & 0xFF) / 255f, b = (argbTint & 0xFF) / 255f;
        for (BakedQuad quad : quads) {
            buffer.putBulkData(pose, quad, r, g, b, a, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
        }
    }
}
