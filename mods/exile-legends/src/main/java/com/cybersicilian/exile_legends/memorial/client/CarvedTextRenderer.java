package com.cybersicilian.exile_legends.memorial.client;

import com.cybersicilian.exile_legends.dead.HeadstoneBlockEntity;
import com.cybersicilian.exile_legends.memorial.MemorialBlock;
import com.cybersicilian.exile_legends.memorial.MemorialBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.Vec3;

/**
 * Words cut into stone, drawn on the stone's face like a sign's: a memorial's chronicle line with its carver
 * beneath, a headstone's name. Reading one is looking at it (one-mod rule: no expository on-screen text), so the
 * old right-click "It reads: ..." action-bar line is gone. A line the chisel is only showing is scratched faintly
 * until it is carved. Text fades out past {@link #READ_DISTANCE} blocks, as cut letters do.
 */
public final class CarvedTextRenderer<T extends BlockEntity> implements BlockEntityRenderer<T> {
    static final int CUT = 0xFF14110E, SCRATCH = 0x80302A24, SIGNED = 0xFF2C2620;
    static final double READ_DISTANCE = 10;
    /** Face sizes in pixels (of 16): width of the writing area, its top and bottom, and the face's depth from the block centre. */
    record Face(float width, float top, float bottom, float depth) {}

    static final Face STONE = new Face(9f, 13f, 2f, 2f / 16f);        // memorial stone: x 3..13, face at z 6
    static final Face PLAQUE = new Face(11f, 12.5f, 3.5f, -7f / 16f); // plaque: x 2..14, face at z 15
    static final Face HEADSTONE = new Face(11f, 12.5f, 4f, 2f / 16f); // headstone: x 2..14, face at z 6

    private final Font font;

    public CarvedTextRenderer(BlockEntityRendererProvider.Context ctx) { this.font = ctx.getFont(); }

    @Override
    public void render(T be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        if (cam.distanceToSqr(Vec3.atCenterOf(be.getBlockPos())) > READ_DISTANCE * READ_DISTANCE) return;

        String main, under = "";
        int colour = CUT;
        Face face;
        if (be instanceof MemorialBlockEntity m) {
            face = state.getBlock() instanceof MemorialBlock mb && mb.plaque() ? PLAQUE : STONE;
            if (m.carved()) {
                main = m.text();
                under = m.carver().isEmpty() ? "" : "— " + m.carver();
            } else {
                main = m.preview();
                colour = SCRATCH;
            }
        } else if (be instanceof HeadstoneBlockEntity h) {
            face = HEADSTONE;
            main = h.name();
        } else {
            return;
        }
        if (main == null || main.isEmpty()) return;

        Direction facing = state.getValue(BlockStateProperties.HORIZONTAL_FACING);
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-facing.toYRot()));   // local +z looks out of the carved face
        pose.translate(0, 0, face.depth() + 0.003);

        int widthPx = 96;   // text pixels across the face
        float scale = face.width() / 16f / widthPx;
        List<FormattedCharSequence> lines = font.split(Component.literal(main), widthPx);
        int maxLines = Math.max(1, (int) ((face.top() - face.bottom()) / 16f / scale / (font.lineHeight + 1)) - (under.isEmpty() ? 0 : 1));
        if (lines.size() > maxLines) lines = lines.subList(0, maxLines);
        int total = lines.size() + (under.isEmpty() ? 0 : 1);
        float blockH = total * (font.lineHeight + 1) * scale;
        float mid = (face.top() + face.bottom()) / 2f / 16f;

        pose.translate(0, mid + blockH / 2f, 0);
        pose.scale(scale, -scale, scale);
        int y = 0;
        for (FormattedCharSequence line : lines) {
            font.drawInBatch(line, -font.width(line) / 2f, y, colour, false, pose.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, light);
            y += font.lineHeight + 1;
        }
        if (!under.isEmpty()) {
            font.drawInBatch(under, -font.width(under) / 2f, y, SIGNED, false, pose.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, light);
        }
        pose.popPose();
    }

    @Override
    public boolean shouldRenderOffScreen(T be) { return false; }
}
