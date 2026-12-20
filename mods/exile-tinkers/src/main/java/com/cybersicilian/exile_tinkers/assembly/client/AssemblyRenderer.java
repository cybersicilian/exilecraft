package com.cybersicilian.exile_tinkers.assembly.client;

import com.cybersicilian.exile.rules.assembly.Fitting;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.assembly.Assembly;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlock;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import org.joml.Matrix4f;

/**
 * Draws a bench at work. A chalk line runs straight away from the smith down the middle: the line the tool should
 * lie along. Before the head is seated the laid parts lie side by side, and the tool they make hangs over them,
 * swinging with the sway ({@link Fitting#sway}): strike when it hangs over the line. Once seated the tool lies on the
 * bench, turned off the line by its tilt, a little wobble still in it, and sinking a step with each drive.
 */
public class AssemblyRenderer implements BlockEntityRenderer<AssemblyBlockEntity> {
    /** Degrees of turn per step of tilt. */
    static final float STEP_DEGREES = 7.0F;
    private static final float HOVER = 0.32F;
    private static final float SEATED = 0.035F;
    private static final float PER_DRIVE = 0.045F;

    public AssemblyRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(AssemblyBlockEntity bench, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        Level level = bench.getLevel();
        if (level == null) {
            return;
        }
        Direction right = bench.getBlockState().getValue(AssemblyBlock.FACING);
        Fitting.Joint joint = bench.joint();
        double sway = Fitting.sway(level.getGameTime() + partialTick, bench.phase());
        pose.pushPose();
        pose.translate(0.5, 0.0, 0.5);
        // local +x is away from the smith, local +z to their right
        pose.mulPose(Axis.YP.rotationDegrees(-right.toYRot()));
        chalkLine(pose, buffers);
        ItemStack tool = bench.preview();
        if (!joint.seated()) {
            loose(bench.parts(), level, pose, buffers, light, overlay);
            if (!tool.isEmpty()) {
                lay(tool, HOVER, (float) (sway * Fitting.SEAT_SWING * STEP_DEGREES), level, pose, buffers, light,
                        overlay);
            }
        } else if (!tool.isEmpty()) {
            int left = Math.max(0, joint.drives() - joint.driven());
            float wobble = joint.locked() ? 0.0F : (float) (sway * 0.5 * STEP_DEGREES);
            lay(tool, SEATED + left * PER_DRIVE, joint.tilt() * STEP_DEGREES + wobble, level, pose, buffers, light,
                    overlay);
        }
        pose.popPose();
    }

    /** The laid parts, flat on the bench side by side across the smith's view. */
    private static void loose(List<ItemStack> parts, Level level, PoseStack pose, MultiBufferSource buffers,
                              int light, int overlay) {
        int n = parts.size();
        double spacing = Math.min(0.22, 1.1 / Math.max(1, n - 1));
        for (int i = 0; i < n; i++) {
            pose.pushPose();
            pose.translate(0.0, 0.02 + i * 0.002, (i - (n - 1) / 2.0) * spacing);
            pose.mulPose(Axis.XP.rotationDegrees(90));
            pose.mulPose(Axis.ZP.rotationDegrees(-45));
            pose.scale(0.45F, 0.45F, 0.45F);
            Minecraft.getInstance().getItemRenderer().renderStatic(parts.get(i), ItemDisplayContext.FIXED, light,
                    overlay, pose, buffers, level, 0);
            pose.popPose();
        }
    }

    /**
     * The tool lying flat at {@code height}, head away from the smith, turned {@code lean} degrees to their right
     * (a Tinkers icon points up and right, so it is turned back 45 degrees in its own plane first).
     */
    private static void lay(ItemStack tool, float height, float lean, Level level, PoseStack pose,
                            MultiBufferSource buffers, int light, int overlay) {
        pose.pushPose();
        pose.translate(0.0, height, 0.0);
        pose.mulPose(Axis.YP.rotationDegrees(-lean));
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.mulPose(Axis.ZP.rotationDegrees(-45));
        pose.scale(0.8F, 0.8F, 0.8F);
        Minecraft.getInstance().getItemRenderer().renderStatic(tool, ItemDisplayContext.FIXED, light, overlay, pose,
                buffers, level, 0);
        pose.popPose();
    }

    /** A pale chalk line down the middle of the bench, away from the smith. */
    private static void chalkLine(PoseStack pose, MultiBufferSource buffers) {
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        Matrix4f m = pose.last().pose();
        float y = 0.004F;
        lines.addVertex(m, -0.45F, y, 0.0F).setColor(0.93F, 0.91F, 0.84F, 0.8F).setNormal(pose.last(), 1, 0, 0);
        lines.addVertex(m, 0.45F, y, 0.0F).setColor(0.93F, 0.91F, 0.84F, 0.8F).setNormal(pose.last(), 1, 0, 0);
    }

    /** Registers the renderer. */
    @EventBusSubscriber(modid = ExileTinkers.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Register {
        private Register() {
        }

        @SubscribeEvent
        public static void register(EntityRenderersEvent.RegisterRenderers event) {
            event.registerBlockEntityRenderer(Assembly.ASSEMBLY_ENTITY.get(), AssemblyRenderer::new);
        }
    }
}
