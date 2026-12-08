package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile.rules.pottery.Chamber;
import com.cybersicilian.exile_core.pottery.CrucibleBlock;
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
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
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
        Boxes.box(buffers.getBuffer(Sheets.translucentCullBlockSheet()), pose.last(), Boxes.sprite(Boxes.LAVA),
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

    /**
     * The crucible, drawn whole here so it can sit down onto the fire under it ({@code CrucibleBlock.seat}): a fired
     * clay pot, 8 px across and 8 tall with 1 px walls, open at the top, so you look into it. Inside, the melt rises
     * with its fill, glowing while there is fire under it and dull when cold; the pieces still melting lie in it, the
     * one melting now shrinking away into the melt.
     */
    static final class Crucible implements BlockEntityRenderer<CrucibleBlockEntity> {
        private static final ResourceLocation CLAY = ResourceLocation.fromNamespaceAndPath("exile_core", "block/fired_clay");
        private static final float P = 1 / 16f;
        /** Where the pieces lie, block units, and how many are drawn at most. */
        private static final float[][] PIECES = {{0.46f, 0.47f}, {0.55f, 0.55f}, {0.52f, 0.42f}};

        @Override
        public void render(CrucibleBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            net.minecraft.world.level.Level level = be.getLevel();
            pose.pushPose();
            if (level != null) pose.translate(0, -CrucibleBlock.seat(level, be.getBlockPos()) * P, 0);
            pot(pose, buffers, light);
            boolean hot = level != null && CrucibleBlock.heated(level, be.getBlockPos());
            float surface = P;   // the inside floor's top
            if (be.amount() > 0 && be.fluid() != null) {
                float fill = Math.min(1f, be.amount() / (float) CrucibleBlockEntity.CAPACITY);
                surface = (1 + 6.5f * fill) * P;
                int c = Molten.colour(be.fluid());
                if (hot) molten(pose, buffers, c, 5 * P, 5 * P, 11 * P, 11 * P, surface);
                else Boxes.box(buffers.getBuffer(RenderType.cutout()), pose.last(), Boxes.sprite(Boxes.LAVA), 5 * P,
                        surface - 0.01f, 5 * P, 11 * P, surface, 11 * P, 0xFF000000 | dim(c), light, OverlayTexture.NO_OVERLAY,
                        1 << net.minecraft.core.Direction.UP.ordinal());
            }
            ItemStack charge = be.charge();
            if (!charge.isEmpty()) {
                int shown = Math.min(PIECES.length, charge.getCount());
                for (int i = 0; i < shown; i++) {
                    float scale = i == 0 ? 0.24f * (1f - 0.7f * be.meltShare()) : 0.24f;
                    flatItem(charge, pose, buffers, hot ? Boxes.FULL_BRIGHT : light, PIECES[i][0], surface + 0.012f + i * 0.02f,
                            PIECES[i][1], scale, i, level);
                }
            }
            pose.popPose();
        }

        /** The pot: four 1 px walls drawn whole (so their inner faces show) and the floor's top. */
        private static void pot(PoseStack pose, MultiBufferSource buffers, int light) {
            com.mojang.blaze3d.vertex.VertexConsumer vc = buffers.getBuffer(RenderType.cutout());
            net.minecraft.client.renderer.texture.TextureAtlasSprite s = Boxes.sprite(CLAY);
            PoseStack.Pose p = pose.last();
            int o = OverlayTexture.NO_OVERLAY, white = 0xFFFFFFFF;
            Boxes.box(vc, p, s, 4 * P, 0, 4 * P, 12 * P, 8 * P, 5 * P, white, light, o, Boxes.ALL);      // north wall
            Boxes.box(vc, p, s, 4 * P, 0, 11 * P, 12 * P, 8 * P, 12 * P, white, light, o, Boxes.ALL);    // south wall
            Boxes.box(vc, p, s, 4 * P, 0, 5 * P, 5 * P, 8 * P, 11 * P, white, light, o, Boxes.ALL);      // west wall
            Boxes.box(vc, p, s, 11 * P, 0, 5 * P, 12 * P, 8 * P, 11 * P, white, light, o, Boxes.ALL);    // east wall
            Boxes.box(vc, p, s, 5 * P, 0, 5 * P, 11 * P, P, 11 * P, white, light, o,
                    1 << net.minecraft.core.Direction.UP.ordinal() | 1 << net.minecraft.core.Direction.DOWN.ordinal());
        }

        /** A cold melt: the metal's colour, darkened, opaque. */
        private static int dim(int argb) {
            int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
            return (r * 6 / 10) << 16 | (g * 6 / 10) << 8 | (b * 6 / 10);
        }

        /** Seated, the pot reaches down into the block under it. */
        @Override
        public AABB getRenderBoundingBox(CrucibleBlockEntity be) {
            return new AABB(be.getBlockPos()).expandTowards(0, -1, 0);
        }
    }

    /**
     * The metal in an open mould: a surface over the slab's inside, under the rim's top (4), so the rim hides it and it
     * shows only in the cavity, in the cavity's own shape (models from tools/textures/works_pottery.py). While the metal
     * runs in it rises from the cavity's floor to its level, the deep parts pooling first, under a thin falling stream
     * (like a Tinkers cast filling). A cold casting is the metal's colour on a plain cast face; while hot its glow lies
     * over that, fading as it cools.
     */
    static final class Mould implements BlockEntityRenderer<MouldBlockEntity> {
        private static final ResourceLocation CAST = ResourceLocation.withDefaultNamespace("block/iron_block");
        private static final float LO = 2 / 16f, HI = 14 / 16f, LEVEL = 3.6f / 16f, FLOOR = 1.05f / 16f;
        /** The stream: 1 px wide, from the top of the block down into the cavity (kept inside the block so its UVs stay on the sprite). */
        private static final float STREAM_LO = 7.5f / 16f, STREAM_HI = 8.5f / 16f, STREAM_TOP = 0.98f;

        @Override
        public void render(MouldBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (be.empty() || be.fluid() == null) return;
            int c = Molten.colour(be.fluid()) & 0xFFFFFF;
            float fill = be.fill(partialTick);
            float level = FLOOR + (LEVEL - FLOOR) * fill;
            Boxes.box(buffers.getBuffer(Sheets.translucentCullBlockSheet()), pose.last(), Boxes.sprite(CAST),
                    LO, level - 0.02f, LO, HI, level - 0.01f, HI, 0xFF000000 | c, light, OverlayTexture.NO_OVERLAY,
                    1 << net.minecraft.core.Direction.UP.ordinal());
            if (be.hot()) molten(pose, buffers, ((int) (0xF0 * be.heat()) << 24) | c, LO, LO, HI, HI, level);
            if (fill < 1f) {
                int sides = Boxes.ALL & ~(1 << net.minecraft.core.Direction.UP.ordinal() | 1 << net.minecraft.core.Direction.DOWN.ordinal());
                Boxes.box(buffers.getBuffer(Sheets.translucentCullBlockSheet()), pose.last(), Boxes.sprite(Boxes.LAVA),
                        STREAM_LO, level, STREAM_LO, STREAM_HI, STREAM_TOP, STREAM_HI, 0xF0000000 | c, Boxes.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, sides);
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
