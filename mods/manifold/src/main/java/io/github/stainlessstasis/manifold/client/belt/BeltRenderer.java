package io.github.stainlessstasis.manifold.client.belt;

import com.mojang.blaze3d.vertex.VertexConsumer;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltClientLane;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltLane;
import io.github.stainlessstasis.manifold.factory_component.PayloadItems;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltBlock;
import io.github.stainlessstasis.manifold.factory_component.belt.BeltBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import io.github.stainlessstasis.manifold.port.client.GeometryCollector;
import io.github.stainlessstasis.manifold.util.BeltConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.*;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * 1.21.1 port (FORK.md): 26.1 splits a block entity renderer into extractRenderState and submit; 1.21.1 has one
 * render call, so render() runs upstream's extract into a per-entity {@link BeltRenderState} and then its submit.
 * Items are drawn with the ItemRenderer instead of 26.1's ItemStackRenderState. Flywheel visuals replace this (#1147).
 */
public class BeltRenderer implements BlockEntityRenderer<BeltBlockEntity> {
    private static final float Z_FIGHTING_ADJUSTMENT = 0.001f;

    private final ItemRenderer itemRenderer;
    // One render state per belt (26.1 keeps it per render pass); weak so unloaded belts drop theirs.
    private final Map<BeltBlockEntity, BeltRenderState> renderStates = new WeakHashMap<>();
    private final Vector3f scratchP0 = new Vector3f();
    private final Vector3f scratchP1 = new Vector3f();
    private final Vector3f scratchP2 = new Vector3f();
    private final Vector3f scratchP3 = new Vector3f();

    public BeltRenderer(BlockEntityRendererProvider.Context context) {
        this.itemRenderer = context.getItemRenderer();
    }

    @Override
    public void render(
            @NotNull BeltBlockEntity blockEntity, float partialTick, @NotNull PoseStack poseStack,
            @NotNull MultiBufferSource bufferSource, int packedLight, int packedOverlay
    ) {
        BeltRenderState renderState = renderStates.computeIfAbsent(blockEntity, unused -> new BeltRenderState());
        renderState.lightCoords = packedLight;
        Vec3 cameraPosition = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
        extractRenderState(blockEntity, renderState, partialTick, cameraPosition);
        submit(renderState, poseStack, new GeometryCollector(bufferSource), blockEntity.getLevel());
    }

    private void extractRenderState(
            BeltBlockEntity blockEntity, BeltRenderState renderState, float partialTick, Vec3 cameraPosition
    ) {

        BlockState ownState = blockEntity.getBlockState();
        renderState.shape = ownState.getValue(BeltBlock.SHAPE);
        renderState.reversed = ownState.getValue(BeltBlock.REVERSED);
        renderState.cornerSegments = BeltGeometry.segmentsForDistance(
                cameraPosition.distanceToSqr(Vec3.atCenterOf(blockEntity.getBlockPos()))
        );

        float baseOffset = blockEntity.getBaseScrollOffset();
        if (!blockEntity.isFrontJammed()) {
            baseOffset += (float) (blockEntity.getSpeed() * partialTick);
        }
        renderState.scrollOffset = (float) BeltRenderUtils.wrap01(baseOffset);

        BeltClientLane lane = blockEntity.getSyncedLane();
        List<BlockPos> laneBlocks = lane.blocks();
        int laneSize = laneBlocks.size();
        int index = blockEntity.getSyncedSegment();

        renderState.neighborBeforeShape = null;
        renderState.neighborAfterShape = null;

        if (index < 0) {
            renderState.items.clear();
            return;
        }

        Level level = blockEntity.getLevel();
        if (level != null) {
            if (index > 0) {
                BlockState before = level.getBlockState(laneBlocks.get(index - 1));
                if (before.hasProperty(BeltBlock.SHAPE)) renderState.neighborBeforeShape = before.getValue(BeltBlock.SHAPE);
            }
            if (index < laneSize - 1) {
                BlockState after = level.getBlockState(laneBlocks.get(index + 1));
                if (after.hasProperty(BeltBlock.SHAPE)) renderState.neighborAfterShape = after.getValue(BeltBlock.SHAPE);
            }
        }

        BeltClientLane.Motion motion = blockEntity.getSyncedMotion();
        if (motion == null) {
            renderState.items.clear();
            return;
        }
        double elapsed = blockEntity.getTicksSinceSync() + partialTick;
        updateItems(renderState, lane.items(), motion.sample(elapsed, blockEntity.getSpeed()), index);
    }

    private void updateItems(BeltRenderState state, List<BeltLane.ItemSnapshot> items,
                             BeltClientLane.Frame frame, int segment) {
        for (int i = frame.first(segment); i < frame.end(segment); i++) {
            BeltLane.ItemSnapshot item = items.get(i);
            BeltRenderState.BeltItemRenderData data = previousItem(state.items, item.id());
            if (data == null) data = buildItemRenderData(item);
            data.localT = frame.offset(i);
            state.nextItems.add(data);
        }
        List<BeltRenderState.BeltItemRenderData> previous = state.items;
        state.items = state.nextItems;
        state.nextItems = previous;
        state.nextItems.clear();
    }

    private static BeltRenderState.@Nullable BeltItemRenderData previousItem(
            List<BeltRenderState.BeltItemRenderData> items, long id) {
        for (int i = items.size() - 1; i >= 0; i--) {
            BeltRenderState.BeltItemRenderData item = items.get(i);
            if (item.id == id) return item;
        }
        return null;
    }

    private BeltRenderState.BeltItemRenderData buildItemRenderData(BeltLane.ItemSnapshot snapshot) {
        BeltRenderState.BeltItemRenderData itemRenderData = new BeltRenderState.BeltItemRenderData();
        itemRenderData.id = snapshot.id();

        ItemStack itemStack = PayloadItems.toItemStack(snapshot.itemId(), 1);
        itemRenderData.itemStack = itemStack != null ? itemStack : ItemStack.EMPTY;
        return itemRenderData;
    }

    private void submit(
            BeltRenderState renderState, PoseStack poseStack, GeometryCollector collector, @Nullable Level level
    ) {
        submitBeltStrip(renderState, poseStack, collector);

        for (BeltRenderState.BeltItemRenderData item : renderState.items) {
            submitItem(renderState, item, poseStack, collector, level);
        }
    }

    private void submitItem(
            BeltRenderState renderState, BeltRenderState.BeltItemRenderData itemRenderData,
            PoseStack poseStack, GeometryCollector collector, @Nullable Level level
    ) {
        Vec3 offset = BeltGeometry.localOffsetAt(renderState.shape, renderState.reversed, itemRenderData.localT);
        offset = offset.add(0, 0.05, 0);
        float tilt = BeltGeometry.interpolatedTilt(renderState.shape, renderState.reversed, itemRenderData.localT,
                renderState.neighborBeforeShape, renderState.neighborAfterShape);

        poseStack.pushPose();
        poseStack.translate(
                0.5 + offset.x,
                BeltGeometry.SURFACE_HEIGHT + offset.y + antiZFightingOffset(itemRenderData.localT),
                0.5 + offset.z
        );
        if (tilt != 0f) {
            if (BeltGeometry.ascendsAlongZ(renderState.shape)) poseStack.mulPose(Axis.XP.rotationDegrees(tilt));
            else poseStack.mulPose(Axis.ZP.rotationDegrees(-tilt));
        }
        poseStack.mulPose(Axis.XP.rotationDegrees(90f));
        poseStack.scale(BeltConstants.SCALE, BeltConstants.SCALE, BeltConstants.SCALE);

        if (!itemRenderData.itemStack.isEmpty()) {
            itemRenderer.renderStatic(itemRenderData.itemStack, ItemDisplayContext.FIXED, renderState.lightCoords,
                    OverlayTexture.NO_OVERLAY, poseStack, collector.buffers(), level, 0);
        }
        poseStack.popPose();
    }

    private void submitBeltStrip(BeltRenderState renderState, PoseStack poseStack, GeometryCollector collector) {
        TextureAtlasSprite sprite = BeltRenderUtils.spriteFor(renderState.shape);
        RenderType renderType = RenderType.entityCutout(sprite.atlasLocation());
        List<BeltGeometry.BeltStripQuad> quads = BeltGeometry.stripQuadsFor(renderState.shape, renderState.cornerSegments);

        boolean flip = BeltRenderUtils.needsMirror(renderState.shape, renderState.reversed);
        double phase = renderState.reversed ? renderState.scrollOffset : (1 - renderState.scrollOffset);
        int count = quads.size();
        int white = 0xFFFFFFFF;

        collector.submitCustomGeometry(poseStack, renderType, (pose, vertexConsumer) -> {
            VertexConsumer wrapped = sprite.wrap(vertexConsumer);
            for (int i = 0; i < count; i++) {
                float tStart = (float) i / count;
                float tEnd = (float) (i + 1) / count;
                BeltRenderUtils.emitArcSegment(
                        pose, wrapped, quads.get(i), tStart, tEnd, phase,
                        renderState.lightCoords, flip, white, scratchP0, scratchP1, scratchP2, scratchP3
                );
            }
        });
    }

    private static float antiZFightingOffset(double localT) {
        return (float) (localT * Z_FIGHTING_ADJUSTMENT);
    }
}
