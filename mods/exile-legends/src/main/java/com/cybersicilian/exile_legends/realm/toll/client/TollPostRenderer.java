package com.cybersicilian.exile_legends.realm.toll.client;

import com.cybersicilian.exile.rules.realm.calc.Arms;
import com.cybersicilian.exile_commons.economy.Coins;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_legends.realm.toll.TollPostBlock;
import com.cybersicilian.exile_legends.realm.toll.TollPostEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Paints a toll post's board (#1914): on each face the arms of the realm you enter going that way, and under them a
 * coin and the toll's share of what your goods sell for there ("12%"). A shut road's board has its share struck
 * through; a free one shows the arms alone. Drawn on the board of the post's model (works box x 7.5..8.5, z 3..13,
 * y 15..25 when it faces north), the face toward the road behind showing the realm ahead.
 */
public class TollPostRenderer implements BlockEntityRenderer<TollPostEntity> {
    private static final ResourceLocation CLOTH = ResourceLocation.fromNamespaceAndPath("exile_core", "block/works/linen");
    private static final float T = 1 / 16F;
    /** The board's middle in the north-facing model, in texels, and the arms' and plaque's rectangles about it. */
    private static final float MID_Y = 20;
    /** Texels per pixel of the font on the plaque: its figures about two texels tall. */
    private static final float INK = 0.3F;
    private static final float ARMS_W = 9, ARMS_TOP = 4.5F, ARMS_BOTTOM = -1;
    private static final float PLAQUE_MID = -3;
    private static final ItemStack COIN = new ItemStack(CommonsRegistries.coin(Coins.Kind.GARNET));
    private final Font font;

    public TollPostRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
    }

    @Override
    public void render(TollPostEntity post, float partialTick, PoseStack pose, MultiBufferSource buffers, int light,
                       int overlay) {
        BlockState state = post.getBlockState();
        if (!state.hasProperty(TollPostBlock.FACING)) return;
        Direction facing = state.getValue(TollPostBlock.FACING);
        TollPostBlock.Law law = state.getValue(TollPostBlock.LAW);
        TextureAtlasSprite cloth = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(CLOTH);
        VertexConsumer vc = buffers.getBuffer(RenderType.entityCutout(InventoryMenu.BLOCK_ATLAS));
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(-(facing.toYRot() + 180)));
        for (int way = 0; way < 2; way++) {
            pose.pushPose();
            // way 0 (going ahead, to the west of a north-facing post) is read from the east face, way 1 from the west
            pose.mulPose(Axis.YP.rotationDegrees(way == 0 ? 90 : -90));
            pose.translate(0, MID_Y * T, 0.5 * T + 0.002);
            face(post.arms(way), law, post.share(way), cloth, vc, pose, buffers, light);
            pose.popPose();
        }
        pose.popPose();
    }

    /** One face of the board, drawn in its own plane: x to the reader's right, y up, z toward them (texels). */
    private void face(Optional<Arms> arms, TollPostBlock.Law law, int share, TextureAtlasSprite cloth, VertexConsumer vc,
                      PoseStack pose, MultiBufferSource buffers, int light) {
        float left = -ARMS_W / 2;
        arms.ifPresent(a -> {
            float h = ARMS_TOP - ARMS_BOTTOM;
            rect(vc, pose, cloth, left, ARMS_BOTTOM, left + ARMS_W, ARMS_TOP, 0, dye(a.field()), light);
            for (double[] r : a.charges(ARMS_W, h)) {
                rect(vc, pose, cloth, left + (float) r[0], ARMS_TOP - (float) r[3], left + (float) r[2],
                        ARMS_TOP - (float) r[1], 0.0005F, dye(a.charge()), light);
            }
        });
        if (law == TollPostBlock.Law.FREE || share <= 0 && law != TollPostBlock.Law.SHUT) return;
        String words = law == TollPostBlock.Law.SHUT ? "" : percent(share);
        float textW = font.width(words) * INK;
        float start = -(2.6F + 0.6F + textW) / 2;
        pose.pushPose();
        pose.translate((start + 1.3F) * T, PLAQUE_MID * T, 0.006);
        pose.scale(0.16F, 0.16F, 0.16F);
        Minecraft.getInstance().getItemRenderer().renderStatic(COIN, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, null, 0);
        pose.popPose();
        if (law == TollPostBlock.Law.SHUT) {
            strike(vc, pose, cloth, light);
            return;
        }
        pose.pushPose();
        pose.translate((start + 3.2F) * T, (PLAQUE_MID + 3.5F * INK) * T, 0.001);
        pose.scale(INK * T, -INK * T, INK * T);
        font.drawInBatch(words, 0, 0, 0x2A1A0E, false, pose.last().pose(), buffers, Font.DisplayMode.POLYGON_OFFSET, 0,
                light);
        pose.popPose();
    }

    /** "12%", or "2.5%" for a share under a tenth. */
    static String percent(int permille) {
        return permille % 10 == 0 || permille >= 100 ? Math.round(permille / 10F) + "%" : permille / 10F + "%";
    }

    /** Two red strokes across the coin: no goods pass. */
    private static void strike(VertexConsumer vc, PoseStack pose, TextureAtlasSprite cloth, int light) {
        for (int k = -1; k <= 1; k += 2) {
            pose.pushPose();
            pose.translate(0, PLAQUE_MID * T, 0.004);
            pose.mulPose(Axis.ZP.rotationDegrees(45 * k));
            rect(vc, pose, cloth, -2.2F, -0.3F, 2.2F, 0.3F, 0, 0xA0261C, light);
            pose.popPose();
        }
    }

    private static int dye(int id) {
        return DyeColor.byId(id).getTextureDiffuseColor() & 0xFFFFFF;
    }

    /** A flat rectangle in the face's plane, from (x0, y0) to (x1, y1) texels, a hair out from it, tinted. */
    private static void rect(VertexConsumer vc, PoseStack pose, TextureAtlasSprite s, float x0, float y0, float x1,
                             float y1, float out, int rgb, int light) {
        PoseStack.Pose p = pose.last();
        int r = rgb >> 16 & 255, g = rgb >> 8 & 255, b = rgb & 255;
        float u0 = s.getU(x0 / 16 + 0.5F), u1 = s.getU(x1 / 16 + 0.5F), v0 = s.getV(0.5F - y1 / 16),
                v1 = s.getV(0.5F - y0 / 16);
        vertex(vc, p, x0 * T, y0 * T, out, u0, v1, r, g, b, light);
        vertex(vc, p, x1 * T, y0 * T, out, u1, v1, r, g, b, light);
        vertex(vc, p, x1 * T, y1 * T, out, u1, v0, r, g, b, light);
        vertex(vc, p, x0 * T, y1 * T, out, u0, v0, r, g, b, light);
    }

    private static void vertex(VertexConsumer vc, PoseStack.Pose p, float x, float y, float z, float u, float v, int r,
                               int g, int b, int light) {
        vc.addVertex(p, x, y, z).setColor(r, g, b, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(p, 0, 0, 1);
    }

    @Override
    public boolean shouldRenderOffScreen(TollPostEntity post) {
        return true;
    }
}
