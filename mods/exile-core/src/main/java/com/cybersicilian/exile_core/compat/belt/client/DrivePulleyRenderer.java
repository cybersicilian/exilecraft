package com.cybersicilian.exile_core.compat.belt.client;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.belt.BeltDriveHolder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.simibubi.create.content.kinetics.belt.BeltBlock;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.BeltSlope;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * The drive pulley in the world (#2680): brass motor drums with copper coil bands on both ends of the pulley's axle,
 * and a copper fan on the far end that turns with the belt's drive speed, so a running, stopped or reversed pulley
 * reads from across the room. The near drum's end carries the plate ({@code BeltDrivePanel}); a fitted beam face
 * stands as a small photovoltaic panel over the fan's drum, so a beam pulley reads apart from a wire one (#3160). Drawn after Create's
 * belt renderer ({@code mixin/compat/create/BeltDriveRenderMixin}), with or without Flywheel; the models are
 * {@code models/block/works/drive_pulley_drums} and {@code _fan}, laid out as the belt runs north (axle east-west),
 * textured from the works sheet (brass, coil, copper). Client only.
 */
public final class DrivePulleyRenderer {
    static final ModelResourceLocation DRUMS = model("drive_pulley_drums"), FAN = model("drive_pulley_fan"),
            BEAM_FACE = model("drive_pulley_beam_face");
    /** Degrees a tick per RPM: 360 a turn, 60 s a minute, 20 ticks a second. */
    private static final float DEGREES_PER_RPM_TICK = 360f / 60f / 20f;

    private DrivePulleyRenderer() {}

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "block/works/" + name));
    }

    /** Loads the three models with the rest. Call while the client loads, only with Create. */
    public static void register(IEventBus modBus) {
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            e.register(DRUMS);
            e.register(FAN);
            e.register(BEAM_FACE);
        });
    }

    /** Draws the drums and the turning fan on a segment that holds a drive pulley; nothing on any other. */
    public static void draw(BeltBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(be instanceof BeltDriveHolder h) || h.exile$pulley() == null || be.getLevel() == null) return;
        BlockState state = be.getBlockState();
        if (!state.hasProperty(BeltBlock.HORIZONTAL_FACING)) return;
        Direction facing = state.getValue(BeltBlock.HORIZONTAL_FACING);
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing.toYRot()));
        if (state.hasProperty(BeltBlock.SLOPE) && state.getValue(BeltBlock.SLOPE) == BeltSlope.SIDEWAYS) {
            pose.mulPose(Axis.ZP.rotationDegrees(90));   // a belt on its side turns its axle upright
        }
        pose.translate(-0.5, -0.5, -0.5);
        ModelBlockRenderer painter = Minecraft.getInstance().getBlockRenderer().getModelRenderer();
        part(painter, pose, buffers, DRUMS, light);
        if (h.exile$pulley().beam()) part(painter, pose, buffers, BEAM_FACE, light);   // a Belt Mk2 face over the fan end (#3160)
        float angle = (be.getLevel().getGameTime() + partial) * h.exile$driveRpm() * DEGREES_PER_RPM_TICK;
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.XP.rotationDegrees(angle % 360f));
        pose.translate(-0.5, -0.5, -0.5);
        part(painter, pose, buffers, FAN, light);
        pose.popPose();
    }

    private static void part(ModelBlockRenderer painter, PoseStack pose, MultiBufferSource buffers, ModelResourceLocation at, int light) {
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(at);
        painter.renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null, model, 1f, 1f, 1f, light, OverlayTexture.NO_OVERLAY);
    }
}
