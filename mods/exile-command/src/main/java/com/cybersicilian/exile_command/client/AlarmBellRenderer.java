package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.post.AlarmBellBlock;
import com.cybersicilian.exile_command.post.AlarmBellBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Draws the alarm bell and its clapper where they hang, rocking side to side under the arm after a toll. */
public final class AlarmBellRenderer implements BlockEntityRenderer<AlarmBellBlockEntity> {
    private static final ModelResourceLocation BELL = model("alarm_bell_bell"), CLAPPER = model("alarm_bell_clapper");
    /** Where the bell hangs (blocks): the underside of the arm. */
    private static final float HANGS = 13 / 16f;

    private static ModelResourceLocation model(String name) { return ModelResourceLocation.standalone(ExileCommand.id("block/" + name)); }

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(CommandRegistries.ALARM_BELL_BE.get(), ctx -> new AlarmBellRenderer()));
        modBus.addListener((ModelEvent.RegisterAdditional e) -> {
            e.register(BELL);
            e.register(CLAPPER);
        });
    }

    @Override
    public void render(AlarmBellBlockEntity be, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (be.getLevel() == null) return;
        double now = be.getLevel().getGameTime() + (double) partial;
        float facing = be.getBlockState().getValue(AlarmBellBlock.FACING).toYRot();
        draw(BELL, facing, be.bell(now), pose, buffers, light);
        draw(CLAPPER, facing, be.clapper(now), pose, buffers, light);
    }

    /** A part turned to face as the block does, leaning about the line its arm runs along. */
    private static void draw(ModelResourceLocation part, float facing, float lean, PoseStack pose, MultiBufferSource buffers, int light) {
        pose.pushPose();
        pose.translate(0.5, HANGS, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(180 - facing));
        pose.mulPose(Axis.ZP.rotationDegrees(lean));
        pose.translate(-0.5, -HANGS, -0.5);
        Minecraft mc = Minecraft.getInstance();
        mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(Sheets.cutoutBlockSheet()), null,
                mc.getModelManager().getModel(part), 1, 1, 1, light, OverlayTexture.NO_OVERLAY);
        pose.popPose();
    }
}
