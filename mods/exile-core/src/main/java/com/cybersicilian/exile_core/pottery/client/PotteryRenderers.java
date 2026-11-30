package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile_core.pottery.CrucibleBlockEntity;
import com.cybersicilian.exile_core.pottery.KilnHatchBlockEntity;
import com.cybersicilian.exile_core.pottery.Molten;
import com.cybersicilian.exile_core.pottery.MouldBlockEntity;
import com.cybersicilian.exile_core.pottery.PitKilnBlock;
import com.cybersicilian.exile_core.pottery.PitKilnBlockEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

/** The small renderers: pieces laid in a pit kiln, metal in a crucible, metal or a casting in a mould. */
final class PotteryRenderers {
    private PotteryRenderers() {}

    /** An item lying flat at (x, y, z) in the block, a little smaller than full size. */
    static void flatItem(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light, float x, float y, float z,
                         float scale, int seed, net.minecraft.world.level.Level level) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(90));
        pose.scale(scale, scale, scale);
        Minecraft.getInstance().getItemRenderer().renderStatic(stack, ItemDisplayContext.FIXED, light,
                OverlayTexture.NO_OVERLAY, pose, buffers, level, seed);
        pose.popPose();
    }

    /** A flat molten surface over the given square (block units), glowing. */
    static void molten(PoseStack pose, MultiBufferSource buffers, int argb, float x0, float z0, float x1, float z1, float y) {
        Boxes.box(buffers.getBuffer(RenderType.translucent()), pose.last(), Boxes.sprite(Boxes.LAVA),
                x0, y - 0.01f, z0, x1, y, z1, argb, Boxes.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 1 << net.minecraft.core.Direction.UP.ordinal());
    }

    static final class Kiln implements BlockEntityRenderer<PitKilnBlockEntity> {
        private static final float[][] SPOTS = {{0.28f, 0.28f}, {0.72f, 0.28f}, {0.28f, 0.72f}, {0.72f, 0.72f}};
        /** Filling and lighting effects (drop-in tween, particles): see {@link KilnEffects}. */
        private final KilnEffects effects = new KilnEffects();

        static float[] spot(int i) { return SPOTS[i % SPOTS.length]; }

        @Override
        public void render(PitKilnBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            int stage = be.getBlockState().getValue(PitKilnBlock.STAGE);
            float now = be.getLevel() == null ? 0f : be.getLevel().getGameTime() + partialTick;
            effects.update(be, now);
            if (stage == PitKilnBlock.BURNING || stage == PitKilnBlock.FUELLED) return; // under the fuel
            for (int i = 0; i < PitKilnBlockEntity.SLOTS; i++) {
                ItemStack s = be.pieces().get(i);
                if (s.isEmpty()) continue;
                float y = (stage == PitKilnBlock.FIRED ? 0.2f : 0.08f) + effects.drop(be, i, now);
                flatItem(s, pose, buffers, light, SPOTS[i][0], y, SPOTS[i][1], 0.45f, i, be.getLevel());
            }
        }
    }

    static final class Crucible implements BlockEntityRenderer<CrucibleBlockEntity> {
        @Override
        public void render(CrucibleBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (be.amount() <= 0 || be.fluid() == null) return;
            float fill = Math.min(1f, be.amount() / (float) CrucibleBlockEntity.CAPACITY);
            molten(pose, buffers, Molten.colour(be.fluid()), 5 / 16f, 5 / 16f, 11 / 16f, 11 / 16f, (2 + 5.5f * fill) / 16f);
        }
    }

    static final class Mould implements BlockEntityRenderer<MouldBlockEntity> {
        @Override
        public void render(MouldBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (be.empty()) return;
            if (be.hot()) {
                int c = Molten.colour(be.fluid());
                int alpha = (int) (0x60 + 0x90 * be.heat());
                molten(pose, buffers, (alpha << 24) | (c & 0xFFFFFF), 3 / 16f, 3 / 16f, 13 / 16f, 13 / 16f, 3.6f / 16f);
            } else {
                flatItem(be.cast(), pose, buffers, light, 0.5f, 4.2f / 16f, 0.5f, 0.6f, 0, be.getLevel());
            }
        }
    }

    /**
     * A built kiln's pieces, set out on its chamber floor (four to a block, in layers up the chamber when it is full),
     * so you see what is in through the hatch. Lit, they glow.
     */
    static final class Hatch implements BlockEntityRenderer<KilnHatchBlockEntity> {
        /** Most pieces drawn for one stack, so a full 5x5x5 kiln stays cheap. */
        private static final int PER_STACK = 16;

        @Override
        public void render(KilnHatchBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            Chamber.Box box = be.box();
            if (box == null || be.pieces().isEmpty() || be.getLevel() == null) return;
            BlockPos at = be.getBlockPos();
            int cols = box.sizeX() * 2, rows = box.sizeZ() * 2, perLayer = cols * rows, layers = box.sizeY() * 4;
            boolean glow = be.lit();
            int unit = 0;
            for (ItemStack s : be.pieces()) {
                int shown = Math.min(PER_STACK, s.getCount());
                for (int i = 0; i < shown && unit < perLayer * layers; i++, unit++) {
                    int layer = unit / perLayer, cell = unit % perLayer;
                    float x = box.minX() + (cell % cols) * 0.5f + 0.25f - at.getX();
                    float z = box.minZ() + (cell / cols) * 0.5f + 0.25f - at.getZ();
                    float y = box.minY() + 0.05f + layer * 0.25f - at.getY();
                    int lit = glow ? 0xF000F0 : LevelRenderer.getLightColor(be.getLevel(),
                            BlockPos.containing(at.getX() + x, at.getY() + y, at.getZ() + z));
                    flatItem(s, pose, buffers, lit, x, y, z, 0.42f, unit, be.getLevel());
                }
            }
        }

        @Override
        public AABB getRenderBoundingBox(KilnHatchBlockEntity be) {
            return be.renderBox();
        }
    }
}
