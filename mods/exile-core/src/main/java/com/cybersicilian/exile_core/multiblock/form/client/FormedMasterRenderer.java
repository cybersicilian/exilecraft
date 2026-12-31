package com.cybersicilian.exile_core.multiblock.form.client;

import net.minecraft.client.gui.GuiGraphics;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Draws a formed machine from its master (#2298): its formed model, turned with the machine about the controller, or,
 * for a machine with no model of its own, each replaced cell's original block where it stood, so it looks exactly like
 * its frame. A model wider than three blocks is authored small and drawn at the look's body scale
 * ({@link com.cybersicilian.exile_core.multiblock.form.FormLook.Body}, #2550). The parts themselves are invisible. The body's state, signature part, trim and fitted upgrades are drawn by
 * {@link FormedBodyRenderer} (#2547); what the machine holds after, by its {@link FormedDressings}.
 */
public final class FormedMasterRenderer implements BlockEntityRenderer<FormedMasterBlockEntity> {
    private final BlockRenderDispatcher blocks;

    public FormedMasterRenderer(BlockEntityRendererProvider.Context ctx) { this.blocks = ctx.getBlockRenderDispatcher(); FrameMaterials.reset(); }

    @Override
    public void render(FormedMasterBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = be.getLevel();
        if (level == null) return;
        com.cybersicilian.exile_core.ui.client.machine.MachinePlate.draw(be, pose, buffers);   // the control part's plate (#2552)
        FacadeRenderer.draw(be,partial,pose,buffers,blocks,light);
        // Draw the authored body, adapted to its actual stock and occupied faces.
        BakedModel model = FrameMaterials.apply(be, model(be.model()));
        float formed = FormedBodyRenderer.ease(FormedBodyRenderer.forming(be.body(), level, partial));   // #2547
        light = surfaceLight(level, be.getBlockPos(), light);
        int glow = FormedBodyRenderer.light(be.body(), light);
        if (model == null || formed < 1f) frame(be, level, pose, buffers, light, model == null ? 1f + 0.12f * (1f - formed) : 1f - formed);
        pose.pushPose();
        pose.translate(0.5, model == null ? 0 : FormedBodyRenderer.DROP * (1f - formed) * (1f - formed), 0.5);   // drops and settles
        pose.mulPose(Axis.YP.rotationDegrees(-90f * be.rotation()));   // quarter turns clockwise seen from above
        pose.translate(-0.5, 0, -0.5);
        if (model != null) {
            pose.pushPose();
            FormedBodyRenderer.bodySpace(be, pose);   // a frame wider than a model's bounds: scaled about its centre (#2550)
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model,
                    1f, 1f, 1f, glow, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            if (formed >= 1f) FormedBodyRenderer.dressings(be, blocks, partial, pose, buffers, glow);   // state on the body, once it has settled
        }
        if (formed >= 1f) {
            FormedBodyRenderer.signature(be, blocks, partial, pose, buffers, glow);
            ProcessDisplay.draw(be,partial,pose,buffers,glow);
        }
        pose.popPose();
        FormedBodyRenderer.dress(be, blocks, partial, pose, buffers, light);
        FormedDressings.draw(be, partial, pose, buffers, light, overlay);
    }

    /**
     * Each replaced cell's original block where it stood, each at {@code scale} about its own middle: 1 for a machine
     * drawn as its frame, shrinking to nothing as a model takes its place while it forms (#2547). A frame registered in
     * {@link com.cybersicilian.exile_core.multiblock.form.FormedGlow} is drawn glowing while the machine works or runs hot.
     */
    private void frame(FormedMasterBlockEntity be, Level level, PoseStack pose, MultiBufferSource buffers, int light, float scale) {
        if (scale <= 0.01f) return;
        BlockPos origin = be.getBlockPos();
        boolean hot = com.cybersicilian.exile_core.multiblock.form.FormedGlow.glows(be.definition());   // a kiln's bricks (#2305)
        for (Map.Entry<BlockPos, BlockState> cell : be.originals().entrySet()) {
            BlockState state = cell.getValue();
            if (state.getRenderShape() == RenderShape.INVISIBLE) continue;
            BlockPos o = cell.getKey();
            if (state.getBlock() instanceof com.cybersicilian.exile_core.multiblock.form.MachineFrame
                    && (!level.hasChunkAt(origin.offset(o)) || !com.cybersicilian.exile_core.multiblock.form.MachineFrame
                        .clad(level.getBlockState(origin.offset(o))))) continue;
            pose.pushPose();
            pose.translate(o.getX() + 0.5, o.getY() + 0.5, o.getZ() + 0.5);
            pose.scale(scale, scale, scale);
            pose.translate(-0.5, -0.5, -0.5);
            BlockPos at = origin.offset(o);
            if (!level.hasChunkAt(at)) { pose.popPose(); continue; }
            int lit = o.equals(BlockPos.ZERO) ? light : LevelRenderer.getLightColor(level, at);
            // A formed part can be opaque even with a bright sky above its saved beam.
            if (lit == 0 && !o.equals(BlockPos.ZERO)) lit = surfaceLight(level, at, lit);
            if (hot) lit = FormedBodyRenderer.light(be.body(), lit);   // the fire inside shows through the walls
            blocks.renderSingleBlock(state, pose, buffers, lit, OverlayTexture.NO_OVERLAY);
            pose.popPose();
        }
    }

    // The controller can be an opaque cell with zero light inside. Sample its faces for the
    // shared model and fittings, keeping daylight and nearby lamps independent of one another.
    static int surfaceLight(Level level, BlockPos pos, int light) {
        int block = LightTexture.block(light);
        int sky = LightTexture.sky(light);
        BlockPos.MutableBlockPos sample = new BlockPos.MutableBlockPos();
        for (Direction face : FACES) {
            sample.setWithOffset(pos, face);
            if (!level.hasChunkAt(sample)) continue;
            int adjacent = LevelRenderer.getLightColor(level, sample);
            block = Math.max(block, LightTexture.block(adjacent));
            sky = Math.max(sky, LightTexture.sky(adjacent));
        }
        return LightTexture.pack(block, sky);
    }

    private static final Direction[] FACES = Direction.values();

    /** The baked formed model, or null when there is none (or it failed to load) and the frame is drawn instead. */
    @Nullable
    static BakedModel model(String id) {
        if (id.isEmpty()) return null;
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null) return null;
        ModelManager models = Minecraft.getInstance().getModelManager();
        BakedModel model = models.getModel(ModelResourceLocation.standalone(rl));
        return model == models.getMissingModel() ? null : model;
    }

    // A camera beside the far stack may be looking away from the controller's chunk.
    @Override
    public boolean shouldRenderOffScreen(FormedMasterBlockEntity be) {
        return !be.frameOffsets().isEmpty() || be.originals().size() > 128;
    }

    @Override
    public boolean shouldRender(FormedMasterBlockEntity be, net.minecraft.world.phys.Vec3 camera) {
        double reach = getViewDistance();
        return getRenderBoundingBox(be).distanceToSqr(camera) < reach * reach;
    }

    @Override
    public AABB getRenderBoundingBox(FormedMasterBlockEntity be) { return ProcessDisplay.bounds(be,FormedDressings.bounds(be)); }

    /** Draw only the model and its moving parts. No controller overlay, particles or world sound loop in a GUI. */
    public static boolean inset(FormedMasterBlockEntity be, GuiGraphics graphics, float phase, boolean moving) {
        var model = FrameMaterials.apply(be, model(be.model()));
        if (model == null || be.isRemoved()) return false;
        var blocks = Minecraft.getInstance().getBlockRenderer();
        PoseStack pose = graphics.pose();
        graphics.flush();
        pose.pushPose();
        try {
            pose.translate(.5, 0, .5);
            pose.mulPose(Axis.YP.rotationDegrees(-90f * be.rotation()));
            pose.translate(-.5, 0, -.5);
            var buffers = graphics.bufferSource();
            pose.pushPose();
            FormedBodyRenderer.bodySpace(be, pose);
            blocks.getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model,
                    1f, 1f, 1f, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY);
            pose.popPose();
            FormedBodyRenderer.dressings(be, blocks, 0, pose, buffers, LightTexture.FULL_BRIGHT, phase,moving);
            FormedBodyRenderer.signature(be, blocks, 0, pose, buffers, LightTexture.FULL_BRIGHT, phase);
            ProcessDisplay.draw(be,0,pose,buffers,LightTexture.FULL_BRIGHT);
            // GuiGraphics.flush() disables the depth test. Flush the inset directly so rear faces
            // stay behind the body. The following pin is intentionally on top.
            buffers.endBatch();
        } finally {
            pose.popPose();
        }
        return true;
    }
}
