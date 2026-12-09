package com.cybersicilian.exile_core.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.CartLoad;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * A cart's load drawn as a pile that grows with it (Ian, 2026-12-04: "have it be visual"): the bed is a grid of cells,
 * filled layer by layer from the middle out, as many as the share of the weight carried ({@link CartLoad}), so a
 * full cart heaps above its boards and a light one shows a few goods on the floor. The goods are Astikor's cargo, the
 * four things it holds most of, each given cells in proportion. Blocks sit as small blocks, other things lie flat.
 *
 * <p>Drawn in the model body's space (pixels, y down), where the renderers stand before drawing the contents.
 */
public final class LoadPile {
    /**
     * A cart's bed: its inner floor from {@code x0..x1} by {@code z0..z1} at height {@code floor}, cut in cells of
     * {@code cell} pixels, {@code layers} high (the top one heaps over the boards).
     */
    public record Bed(float x0, float x1, float z0, float z1, float floor, float cell, int layers) {
        List<float[]> cells() {
            int nx = Math.max(1, (int) ((x1 - x0) / cell)), nz = Math.max(1, (int) ((z1 - z0) / cell));
            float ox = (x0 + x1 - nx * cell) / 2.0F + cell / 2.0F, oz = (z0 + z1 - nz * cell) / 2.0F + cell / 2.0F;
            float mx = (x0 + x1) / 2.0F, mz = (z0 + z1) / 2.0F;
            List<float[]> out = new ArrayList<>();
            for (int y = 0; y < layers; y++) {
                for (int i = 0; i < nx; i++) {
                    for (int k = 0; k < nz; k++) out.add(new float[] {ox + i * cell, y, oz + k * cell});
                }
            }
            out.sort(Comparator.<float[]>comparingDouble(c -> c[1])
                    .thenComparingDouble(c -> Math.hypot(c[0] - mx, (c[2] - mz) * 0.8)));
            return out;
        }
    }

    public static final Bed SUPPLY_CART = new Bed(-10.0F, 10.0F, -14.5F, 13.5F, -2.0F, 6.5F, 3);
    public static final Bed HAND_CART = new Bed(-9.0F, 9.0F, -10.0F, 9.0F, -2.0F, 6.0F, 2);
    public static final Bed WHEELBARROW = new Bed(-6.0F, 6.0F, 5.0F, 19.0F, -2.0F, 5.5F, 2);

    private LoadPile() {}

    /** Draws the pile for this cart's load and cargo. */
    public static void draw(Entity cart, Bed bed, List<ItemStack> cargo, PoseStack pose, MultiBufferSource buffers, int light) {
        if (!(cart instanceof CartLoad load)) return;
        List<ItemStack> goods = cargo.stream().filter(s -> !s.isEmpty()).toList();
        float share = load.exile$load();
        if (goods.isEmpty() || share <= 0.0F) return;
        List<float[]> cells = bed.cells();
        int filled = Math.min(cells.size(), Math.max(1, Math.round(share * cells.size())));
        int[] shares = shares(goods, filled);
        ItemRenderer items = Minecraft.getInstance().getItemRenderer();
        RandomSource rng = RandomSource.create(cart.getId());
        int at = 0;
        for (int g = 0; g < goods.size(); g++) {
            ItemStack stack = goods.get(g);
            BakedModel model = items.getModel(stack, cart.level(), null, cart.getId());
            for (int n = 0; n < shares[g]; n++, at++) {
                float[] c = cells.get(at);
                pose.pushPose();
                pose.translate(c[0] / 16.0F, (bed.floor() - c[1] * bed.cell()) / 16.0F, c[2] / 16.0F);
                pose.scale(-1.0F, -1.0F, 1.0F); // y up for the item renderer
                pose.mulPose(Axis.YP.rotationDegrees(model.isGui3d() ? 90.0F * rng.nextInt(4) : rng.nextFloat() * 360.0F));
                float s = bed.cell() / 16.0F;
                if (model.isGui3d()) {
                    pose.translate(0.0F, s / 2.0F, 0.0F);
                    pose.scale(s, s, s);
                    items.render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
                } else {
                    pose.translate(0.0F, 0.02F, 0.0F);
                    pose.mulPose(Axis.XP.rotationDegrees(90.0F));
                    pose.scale(s * 1.6F, s * 1.6F, s * 1.6F);
                    items.render(stack, ItemDisplayContext.FIXED, false, pose, buffers, light, OverlayTexture.NO_OVERLAY, model);
                }
                pose.popPose();
            }
        }
    }

    /** Cells per good, in proportion to how much of each the cart holds (Astikor's cargo counts its slots). */
    private static int[] shares(List<ItemStack> goods, int cells) {
        int total = 0;
        for (ItemStack s : goods) total += Math.max(1, s.getCount());
        int[] out = new int[goods.size()];
        int given = 0;
        for (int g = 0; g < goods.size(); g++) {
            int upTo = Math.round((float) cells * (given(goods, g) + Math.max(1, goods.get(g).getCount())) / total);
            out[g] = Math.max(0, upTo - given);
            given += out[g];
        }
        return out;
    }

    private static int given(List<ItemStack> goods, int before) {
        int sum = 0;
        for (int g = 0; g < before; g++) sum += Math.max(1, goods.get(g).getCount());
        return sum;
    }
}
