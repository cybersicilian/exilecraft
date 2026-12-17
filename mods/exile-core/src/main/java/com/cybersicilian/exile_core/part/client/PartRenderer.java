package com.cybersicilian.exile_core.part.client;

import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.bus.api.IEventBus;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.entity.BlockEntityType;
import java.util.function.Supplier;
import java.util.function.Function;
import com.cybersicilian.exile_core.part.Moves;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.Turned;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Draws a block's moving parts where its state puts them ({@link Moves}) and the things it holds where they are kept
 * ({@link Shows}); the rest of the block is its plain model. One renderer for every block: each gives its {@link Moving}s.
 */
public class PartRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    /**
     * Blocks within which what a block holds is drawn. Past it each thing is three pixels or less, and a town's stalls,
     * posts and stores drew dozens of items a frame each (Exilecraft FPS passes, 2 and 4 Dec); moving parts show to the
     * block entity's full range.
     */
    public static final double DETAIL = 24;
    private final Function<BlockState, List<Moving>> moving;

    /** {@code moving}: the parts of a block in that state (several blocks may share a block entity type). */
    public PartRenderer(Function<BlockState, List<Moving>> moving) { this.moving = moving; }

    /** Draws {@code type}'s blocks with these parts. Call while the mod loads. */
    public static <T extends BlockEntity> void register(IEventBus modBus, Supplier<? extends BlockEntityType<T>> type, List<Moving> moving) {
        register(modBus, type, s -> moving, moving);
    }

    /** As {@link #register}, for blocks sharing a type: {@code by} picks a block's parts, {@code all} is every one. */
    public static <T extends BlockEntity> void register(IEventBus modBus, Supplier<? extends BlockEntityType<T>> type,
                                                        Function<BlockState, List<Moving>> by, List<Moving> all) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> e.registerBlockEntityRenderer(type.get(), ctx -> new PartRenderer<>(by)));
        load(modBus, all);
    }

    /** Loads the parts' models (and those they stand on) with the rest. */
    public static void load(IEventBus modBus, List<Moving> moving) {
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            for (Moving m : moving) for (Moving on = m; on != null; on = on.on()) e.register(on.model());
        });
    }

    @Override
    public void render(T be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        double now = be.getLevel().getGameTime() + (double) partial;
        pose.pushPose();
        face(be, pose);
        if (be instanceof Moves moves) for (Moving m : moving.apply(be.getBlockState())) part(moves, m, now, pose, buffers, light);
        if (be instanceof Shows shows && near(be)) items(be, shows.shown(now), now, pose, buffers, light);
        pose.popPose();
    }

    /**
     * A block's moving parts, for a block whose renderer is its own (a cauldron's liquid, a vise's work): call it
     * with the pose at the block's corner, before anything else is drawn.
     */
    public static void moving(BlockEntity be, List<Moving> parts, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(be instanceof Moves moves) || be.getLevel() == null || parts.isEmpty()) return;
        double now = be.getLevel().getGameTime() + (double) partial;
        pose.pushPose();
        face(be, pose);
        for (Moving m : parts) part(moves, m, now, pose, buffers, light);
        pose.popPose();
    }

    /** Whether the camera is within {@link #DETAIL} of the block, so the things it holds are worth drawing. */
    public static boolean near(BlockEntity be) {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition().closerThan(be.getBlockPos().getCenter(), DETAIL);
    }

    /** What a {@link Shows} block holds, where it is kept: for a block whose renderer is its own (a bench's shelf). */
    public static void shows(BlockEntity be, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(be instanceof Shows shows) || be.getLevel() == null) return;
        List<Shows.Shown> shown = shows.shown();
        double now = be.getLevel().getGameTime() + (double) Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        pose.pushPose();
        face(be, pose);
        items(be, shown, now, pose, buffers, light);
        pose.popPose();
    }

    /** Turns the pose so texels as the block faces north land where the block faces. */
    private static void face(BlockEntity be, PoseStack pose) {
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - Turned.facing(be.getBlockState()).toYRot()));
        pose.translate(-0.5, 0, -0.5);
    }

    /** Parts may reach past the block (a sight, an awning's blind, a barrel). */
    @Override
    public AABB getRenderBoundingBox(T be) { return new AABB(be.getBlockPos()).inflate(1); }

    private static void part(Moves be, Moving m, double now, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        float share = place(be, m, now, pose);
        int tint = m.look().tint(share);
        float glow = m.look().glow(share);
        int lit = glow <= 0 ? light : LightTexture.pack(Math.max(LightTexture.block(light), Math.round(15 * glow)), LightTexture.sky(light));
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(m.model());
        ModelBlockRenderer painter = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        painter.renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model, ((tint >> 16) & 255) / 255f,
                ((tint >> 8) & 255) / 255f, (tint & 255) / 255f, lit, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }

    /** Moves the pose to the part's place (after what it stands on); returns its share. */
    private static float place(Moves be, Moving m, double now, PoseStack pose) {
        if (m.on() != null) place(be, m.on(), now, pose);
        float share = m.drive().at(be, m.part(), now);
        m.motion().apply(pose, share);
        return share;
    }

    /** What it holds, each new thing coming down into its place ({@link Arrivals}). */
    private static void items(BlockEntity be, List<Shows.Shown> shown, double now, PoseStack pose, MultiBufferSource buffers, int light) {
        float[] settled = Arrivals.settled(be, shown, now);
        for (int i = 0; i < settled.length; i++) item(be, shown.get(i), settled[i], pose, buffers, light);
    }

    private static void item(BlockEntity be, Shows.Shown s, float settled, PoseStack pose, MultiBufferSource buffers, int light) {
        if (s.stack().isEmpty()) return;
        pose.pushPose();
        pose.translate(s.x() / 16, s.y() / 16 + Arrivals.above(settled), s.z() / 16);
        pose.mulPose(Axis.YP.rotationDegrees(s.yRot()));
        pose.mulPose(Axis.XP.rotationDegrees(s.xRot()));
        pose.mulPose(Axis.ZP.rotationDegrees(s.zRot()));
        float size = s.scale() * Arrivals.size(settled);
        pose.scale(size, size, size);
        Minecraft.getInstance().getItemRenderer().renderStatic(s.stack(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY,
                pose, buffers, be.getLevel(), (int) be.getBlockPos().asLong());
        pose.popPose();
    }
}
