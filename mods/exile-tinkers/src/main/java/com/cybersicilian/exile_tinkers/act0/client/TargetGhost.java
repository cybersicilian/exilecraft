package com.cybersicilian.exile_tinkers.act0.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;

/**
 * What a piece of work on the ground is becoming, shown in the world rather than told (Ian, 2026-11-30: knapping
 * showed only an outline): the finished part, in the work's own material, small and turning slowly above the work like
 * a reference piece held up beside it. Shared by every work surface that makes a Tinkers part (knapping, carving, the
 * forge's anvil); the caller hands it the part and the height of the work's top.
 *
 * <p>While you look at the work its name hangs over the part (Ian, 2026-12-04: "several previews are the same, and I
 * have no idea what they are"): the pattern's own name when it has one ("Knife Blade"), and under it, greyed, the part
 * it makes ("Flint Small Blade"). Words on hover only; the turning part is the icon.
 */
public final class TargetGhost {
    /** Height above the work's top, the part's size, and how fast it turns (degrees a tick). */
    private static final float LIFT = 0.42F;
    private static final float SIZE = 0.28F;
    private static final float TURN = 1.5F;
    /** The label: its gap above the part, text scale (a name tag's half), and line height in font pixels. */
    private static final float LABEL_GAP = 0.06F;
    private static final float TEXT = 0.0125F;
    private static final int LINE = 10;

    private TargetGhost() {
    }

    public static void render(ItemStack part, float top, float partialTick, Level level, PoseStack pose,
                              MultiBufferSource buffers, int light, int overlay) {
        render(part, Component.empty(), null, top, partialTick, level, pose, buffers, light, overlay);
    }

    /**
     * The part turning over the work at {@code pos}, named while the player looks at that block: {@code name} (the
     * pattern's, may be empty) over the part's own name.
     */
    public static void render(ItemStack part, Component name, @Nullable BlockPos pos, float top, float partialTick,
                              Level level, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        if (part.isEmpty()) {
            return;
        }
        float time = level.getGameTime() + partialTick;
        float bob = 0.025F * Mth.sin(time / 14.0F);
        pose.pushPose();
        pose.translate(0.5F, top + LIFT + bob, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees((time * TURN) % 360.0F));
        pose.scale(SIZE, SIZE, SIZE);
        Minecraft.getInstance().getItemRenderer().renderStatic(part, ItemDisplayContext.FIXED, light, overlay, pose,
                buffers, level, 0);
        pose.popPose();
        if (pos != null && lookedAt(pos)) {
            label(name, part, top + LIFT + bob + SIZE * 0.5F + LABEL_GAP, pose, buffers);
        }
    }

    private static boolean lookedAt(BlockPos pos) {
        return Minecraft.getInstance().hitResult instanceof BlockHitResult hit && hit.getBlockPos().equals(pos);
    }

    /** One or two lines facing the camera, bottom line at {@code y}: the name, then the part's own name in grey. */
    private static void label(Component name, ItemStack part, float y, PoseStack pose, MultiBufferSource buffers) {
        Minecraft mc = Minecraft.getInstance();
        Font font = mc.font;
        boolean named = !name.getString().isEmpty();
        Component partName = part.getHoverName().copy().withStyle(named ? ChatFormatting.GRAY : ChatFormatting.WHITE);
        int back = (int) (mc.options.getBackgroundOpacity(0.25F) * 255.0F) << 24;
        pose.pushPose();
        pose.translate(0.5F, y, 0.5F);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.scale(TEXT, -TEXT, TEXT);
        Matrix4f m = pose.last().pose();
        int row = -LINE;
        if (named) {
            line(font, name, row - LINE, m, buffers, back);
        }
        line(font, partName, row, m, buffers, back);
        pose.popPose();
    }

    private static void line(Font font, Component text, int y, Matrix4f m, MultiBufferSource buffers, int back) {
        font.drawInBatch(text, -font.width(text) / 2.0F, y, 0xFFFFFFFF, false, m, buffers, Font.DisplayMode.NORMAL,
                back, LightTexture.FULL_BRIGHT);
    }
}
