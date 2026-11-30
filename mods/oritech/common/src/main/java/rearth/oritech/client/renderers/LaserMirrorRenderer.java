package rearth.oritech.client.renderers;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;
import rearth.oritech.block.entity.laser.LaserMirrorBlockEntity;
import rearth.oritech.client.renderers.util.BeamRenderer;

/**
 * Draws a lit Laser Mirror's outgoing beam (pack change 13, #1104), in the laser arm's colours, from the mirror's
 * centre to the block it reaches, or 16 blocks out of its face when it reaches nothing. Its render bounds are
 * infinite through the NeoForge mixin {@code ExtendMachineRenderBounds}.
 */
public class LaserMirrorRenderer implements BlockEntityRenderer<LaserMirrorBlockEntity> {

    private static final Vec3 CENTRE = new Vec3(0.5, 0.5, 0.5);
    private static final int OPEN_AIR = 16;

    @Override
    public void render(LaserMirrorBlockEntity mirror, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        var level = mirror.getLevel();
        if (level == null || !mirror.isLit(level.getGameTime())) return;

        var to = mirror.beamTo();
        Vec3 delta;
        if (to != null) {
            delta = Vec3.atLowerCornerOf(to.subtract(mirror.getBlockPos()));
        } else {
            var facing = mirror.getBlockState().getValue(BlockStateProperties.FACING);
            delta = Vec3.atLowerCornerOf(facing.getNormal()).scale(OPEN_AIR);
        }

        var consumer = buffers.getBuffer(RenderType.eyes(LaserArmRenderer.BEAM_TEXTURE));
        float thickness = (float) (0.03f + Math.sin((level.getGameTime() + partialTick) * 0.3) * 0.015f);
        BeamRenderer.renderStraightBeam(poseStack, consumer, CENTRE, delta, thickness * 0.2f, LightTexture.FULL_BRIGHT,
          LaserArmRenderer.CORE_COLOR_START, LaserArmRenderer.CORE_COLOR_END);
        BeamRenderer.renderStraightBeam(poseStack, consumer, CENTRE, delta, thickness, LightTexture.FULL_BRIGHT,
          LaserArmRenderer.GLOW_COLOR_START, LaserArmRenderer.GLOW_COLOR_END);
    }

    @Override
    public boolean shouldRenderOffScreen(LaserMirrorBlockEntity mirror) {
        return true;
    }

    @Override
    public int getViewDistance() {
        return 256;
    }
}
