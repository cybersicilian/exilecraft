package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import org.joml.Matrix4f;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/** Face the player on any side of the table. Show totals in place and the exact change below the crosshair. */
final class GridCounts {
    private static final int PAPER = 0xFFFFFFFF, GOLD = 0xFFFFDE81, INK = 0xED17140F;

    static boolean visible(CraftingStumpBlockEntity grid) {
        Minecraft mc = Minecraft.getInstance();
        var hit = GridDrag.top(mc);
        return !mc.options.hideGui && hit != null && hit.getBlockPos().equals(grid.getBlockPos());
    }

    static void draw(CraftingStumpBlockEntity grid, @Nullable GridDrag drag, PoseStack pose,
                     MultiBufferSource buffers, float[] centres, float y) {
        // Batch all backplates before any digits. See-through text has no depth test.
        int size = grid.size();
        for (int pass = 0; pass < 2; pass++) {
            for (int i = 0; i < size * size; i++) {
                int add = drag == null ? 0 : drag.add(i);
                int total = grid.item(i / size, i % size).getCount() + add;
                if (total > 0) badge(pose, buffers, 0.5f + centres[i * 2], y, 0.5f + centres[i * 2 + 1],
                        grid.kind().cell(), total, add > 0, pass == 0);
            }
        }
    }

    private static void badge(PoseStack pose, MultiBufferSource buffers, float x, float y, float z, float cell,
                              int total, boolean preview, boolean background) {
        Minecraft mc = Minecraft.getInstance();
        String digits = Integer.toString(total);
        int width = mc.font.width(digits);
        float scale = cell * Math.min(0.045f, 0.82f / (width + 2));
        pose.pushPose();
        pose.translate(x, y + cell * 0.10f, z);
        pose.mulPose(mc.getEntityRenderDispatcher().cameraOrientation());
        pose.translate(cell * 0.42f, cell * -0.06f, 0);
        pose.scale(scale, -scale, scale);
        // Only the aimed top draws labels. Let them read through tall item models and the spinning result.
        Matrix4f m = pose.last().pose();
        if (background) {
            VertexConsumer out = buffers.getBuffer(RenderType.textBackgroundSeeThrough());
            plate(out, m, width, -1, 9, INK);
            if (preview) plate(out, m, width, 9, 10, GOLD);
        } else {
            mc.font.drawInBatch(digits, -width, 0, preview ? GOLD : PAPER, false, m, buffers,
                    Font.DisplayMode.SEE_THROUGH, 0, LightTexture.FULL_BRIGHT);
        }
        pose.popPose();
    }

    private static void plate(VertexConsumer out, Matrix4f m, int width, int top, int bottom, int color) {
        out.addVertex(m, -width - 1, top, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, -width - 1, bottom, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, 1, bottom, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
        out.addVertex(m, 1, top, 0).setColor(color).setLight(LightTexture.FULL_BRIGHT);
    }

    static void hud(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        var hit = GridDrag.top(mc);
        if (mc.options.hideGui || hit == null || mc.level == null || mc.player == null
                || !(mc.level.getBlockEntity(hit.getBlockPos()) instanceof CraftingStumpBlockEntity grid)) return;
        int i = GridDrag.cell(grid, hit);
        if (i < 0) return;
        GridDrag drag = GridDrag.on(grid);
        ItemStack here = grid.item(i / grid.size(), i % grid.size());
        int add = drag == null ? 0 : drag.add(i);
        if (here.isEmpty() && add == 0) return;
        var g = event.getGuiGraphics();
        String count = add > 0 && !here.isEmpty() ? here.getCount() + " + " + add + " = " + (here.getCount() + add)
                : "×" + (here.getCount() + add);
        Component left = add > 0 && !mc.player.getAbilities().instabuild
                ? Component.translatable("exile_core.grid.left", drag.left()) : null;
        int w = Math.max(mc.font.width(count), left == null ? 0 : mc.font.width(left));
        // Leave the next cell visible whichever direction the player sweeps.
        int x = (g.guiWidth() - 23 - w) / 2, y = g.guiHeight() * 3 / 4;
        g.fill(x, y - 10, x + 23 + w, y + 10, INK);
        g.renderItem(here.isEmpty() ? drag.held() : here, x + 2, y - 8);
        g.drawString(mc.font, count, x + 20, y - (left == null ? 4 : 9), add > 0 ? GOLD : PAPER, false);
        if (left != null) g.drawString(mc.font, left, x + 20, y + 1, PAPER, false);
    }
}
