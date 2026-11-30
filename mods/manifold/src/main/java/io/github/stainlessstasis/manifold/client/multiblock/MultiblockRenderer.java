package io.github.stainlessstasis.manifold.client.multiblock;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import io.github.stainlessstasis.manifold.client.block_preview.PlacementPreview;
import io.github.stainlessstasis.manifold.client.model.HorizontallyCenteredModel;
import io.github.stainlessstasis.manifold.client.model.PoweredFactoryModel;
import io.github.stainlessstasis.manifold.factory_power.PowerableFactoryBlockEntity;
import io.github.stainlessstasis.manifold.multiblock.MultiblockShape;
import net.minecraft.client.Minecraft;
import io.github.stainlessstasis.manifold.port.client.StatefulModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.MultiBufferSource;
import io.github.stainlessstasis.manifold.port.client.GeometryCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import io.github.stainlessstasis.manifold.port.client.BlockEntityRenderState;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * 1.21.1 port (FORK.md): 26.1's extract/submit pair runs inside one 1.21.1 render call, with a fresh render state
 * from {@link #createRenderState()} each frame. Models are {@link StatefulModel}s (26.1's {@code Model<S>}).
 */
public abstract class MultiblockRenderer<T extends BlockEntity, S extends MultiblockRenderState> implements BlockEntityRenderer<T> {
    /** 26.1's EntityModel.MODEL_Y_OFFSET (the 1.501 a living-entity renderer translates by). */
    private static final float MODEL_Y_OFFSET = -1.501f;

    protected abstract MultiblockShape shape();
    public abstract ResourceLocation getTexture();
    public abstract StatefulModel<S> getModel();
    public abstract @NotNull S createRenderState();

    protected MultiblockRenderer(BlockEntityType<T> blockEntityType) {
        MultiblockPreviewRegistry.register(blockEntityType, this);
    }

    @Override
    public void render(
            @NotNull T blockEntity, float partialTick, @NotNull PoseStack poseStack,
            @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay
    ) {
        S renderState = createRenderState();
        renderState.lightCoords = packedLight;
        Vec3 cameraPosition = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        extractRenderState(blockEntity, renderState, partialTick, cameraPosition);
        submit(renderState, poseStack, new GeometryCollector(bufferSource));
    }

    public void extractRenderState(@NotNull T blockEntity, @NotNull S renderState, float partialTick, @NotNull Vec3 cameraPosition) {
        BlockEntityRenderState.extractBase(blockEntity, renderState, renderState.lightCoords);
        renderState.facing = blockEntity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);
        if (blockEntity.hasLevel()) {
            @SuppressWarnings("DataFlowIssue") // null checked above
            long gameTime = blockEntity.getLevel().getGameTime();
            renderState.gameTime = gameTime;
            renderState.ageInTicks = gameTime + partialTick;
        }

        if (blockEntity instanceof PowerableFactoryBlockEntity<?> powerableFactoryBlockEntity) {
            renderState.powerIndicatorState = powerableFactoryBlockEntity.getPowerIndicatorState();
        }
    }

    protected Vec3 getModelOffset() {
        return new Vec3(0, MODEL_Y_OFFSET, 0);
    }

    private void applyTransform(PoseStack poseStack, Direction facing) {
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        poseStack.scale(-1, -1, 1);
        Vec3 offset = getModelOffset();
        poseStack.translate(offset.x, offset.y, offset.z);
    }

    private void applyGuiTransform(PoseStack poseStack, Direction facing) {
        poseStack.translate(0.5, 0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        Vec3 offset = getModelOffset();
        poseStack.translate(offset.x, offset.y, offset.z);
    }

    public void submit(@NotNull S renderState, @NotNull PoseStack poseStack, @NotNull GeometryCollector collector) {
        poseStack.pushPose();
        applyTransform(poseStack, renderState.facing);
        collector.submitModel(getModel(), renderState, poseStack, getTexture(), renderState.lightCoords, OverlayTexture.NO_OVERLAY);
        submitPowerIndicator(renderState, poseStack);
        poseStack.popPose();
    }

    private void submitPowerIndicator(S renderState, PoseStack poseStack) {
        if (!(getModel() instanceof PoweredFactoryModel<S> model)) {
            return;
        }

        ModelPart indicatorPart = model.getPowerIndicatorPart();
        if (indicatorPart == null) return;

        int tintColor = renderState.powerIndicatorState.color.getRGB();

        MultiBufferSource.BufferSource bufferSource = Minecraft.getInstance().renderBuffers().bufferSource();
        VertexConsumer vertexConsumer = bufferSource.getBuffer(RenderType.entityCutout(getTexture()));

        poseStack.pushPose();
        for (ModelPart ancestor : model.getPowerIndicatorAncestry()) {
            ancestor.translateAndRotate(poseStack);
        }
        indicatorPart.visible = true;
        indicatorPart.render(poseStack, vertexConsumer, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, tintColor);
        indicatorPart.visible = false;
        poseStack.popPose();

        bufferSource.endBatch(RenderType.entityCutout(getTexture()));
    }

    /**
     * In-world placement preview, see {@link PlacementPreview}
     */
    public void submitPreview(PoseStack poseStack, GeometryCollector collector, Direction facing, int lightCoords, int tintColor) {
        S renderState = createRenderState();
        renderState.facing = facing;
        renderState.lightCoords = lightCoords;

        poseStack.pushPose();
        applyTransform(poseStack, facing);
        collector.submitModel(
                getModel(), renderState, poseStack,
                RenderType.entityTranslucent(getTexture()),
                lightCoords, OverlayTexture.NO_OVERLAY, tintColor
        );
        poseStack.popPose();
    }

    public void submitGuiPreviewToBuffer(PoseStack poseStack, MultiBufferSource bufferSource, Direction facing, int lightCoords, int tintColor, float spinDegrees) {
        S renderState = createRenderState();
        renderState.facing = facing;
        renderState.lightCoords = lightCoords;

        poseStack.pushPose();
        applyGuiTransform(poseStack, facing);
        poseStack.mulPose(Axis.YP.rotationDegrees(spinDegrees));
        if (getModel() instanceof HorizontallyCenteredModel centeredModel) {
            Vec3 center = centeredModel.getHorizontalCenter();
            poseStack.translate(-center.x, 0, -center.z);
        }
        getModel().setupAnim(renderState);
        VertexConsumer buffer = bufferSource.getBuffer(RenderType.entityTranslucent(getTexture()));
        getModel().renderToBuffer(poseStack, buffer, lightCoords, OverlayTexture.NO_OVERLAY, tintColor);
        poseStack.popPose();
    }

    @Override
    public @NotNull AABB getRenderBoundingBox(@NotNull T blockEntity) {
        BlockPos origin = blockEntity.getBlockPos();
        Direction facing = blockEntity.getBlockState().getValue(BlockStateProperties.HORIZONTAL_FACING);

        AABB box = null;
        for (BlockPos pos : shape().absoluteAllPositions(origin, facing)) {
            AABB cell = new AABB(pos);
            box = (box == null) ? cell : box.minmax(cell);
        }
        return box != null ? box : BlockEntityRenderer.super.getRenderBoundingBox(blockEntity);
    }

    @Override
    public boolean shouldRenderOffScreen(@NotNull T blockEntity) {
        return true;
    }

    public static final float DEFAULT_MODEL_SCALE = 16f;
    public float getModelGuiScale() {
        return DEFAULT_MODEL_SCALE;
    }
}