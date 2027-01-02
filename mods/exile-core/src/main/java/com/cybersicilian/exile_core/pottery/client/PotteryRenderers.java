package com.cybersicilian.exile_core.pottery.client;

import com.cybersicilian.exile_core.part.client.Eases;
import com.cybersicilian.exile_core.part.client.Arrivals;
import com.cybersicilian.exile_core.part.Waits;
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
            if (stage == PitKilnBlock.BURNING) embers(be, now, pose, buffers);
            if (stage == PitKilnBlock.BURNING || stage == PitKilnBlock.FUELLED) return; // under the fuel
            Arrivals.Seats seats = Arrivals.seats(be, PitKilnBlockEntity.SLOTS, now);
            for (int i = 0; i < PitKilnBlockEntity.SLOTS; i++) {
                ItemStack s = be.pieces().get(i);
                Arrivals.Seat seat = seats.at(i, s);
                if (seat.empty()) continue;
                // one set in falls by KilnEffects; one taken lifts away by its seat
                float y = (stage == PitKilnBlock.FIRED ? 0.2f : 0.08f) + (s.isEmpty() ? seat.above() : effects.drop(be, i, now));
                flatItem(seat.stack(), pose, buffers, light, SPOTS[i][0], y, SPOTS[i][1], 0.45f * (s.isEmpty() ? seat.size() : 1), i, be.getLevel());
            }
        }

        /** The logs on top, from front to back: where each begins and ends and how high it lies (texels). */
        private static final float[][] LOGS = {{0.5f, 5, 13}, {5.75f, 10.25f, 14}, {11, 15.5f, 13}};
        private static final ResourceLocation EMBERS = ResourceLocation.fromNamespaceAndPath("exile_core", "block/works/embers");

        /** How far along the firing is: the embers creep out from the middle of the logs to their ends, breathing. */
        private static void embers(PitKilnBlockEntity be, float now, PoseStack pose, MultiBufferSource buffers) {
            float half = (1 + 7 * Waits.share(be, be.progress(), be.burnLeft(), true, now)) / 16f;
            for (int i = 0; i < LOGS.length; i++) {
                float y = LOGS[i][2] / 16f + 0.004f;
                int alpha = (int) (190 + 50 * Math.sin(now / 11f + i * 2.1f));
                Boxes.box(buffers.getBuffer(Sheets.translucentCullBlockSheet()), pose.last(), Boxes.sprite(EMBERS),
                        0.5f - half, y - 0.01f, LOGS[i][0] / 16f, 0.5f + half, y, LOGS[i][1] / 16f, alpha << 24 | 0xFFFFFF, Boxes.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, 1 << net.minecraft.core.Direction.UP.ordinal());
            }
        }
    }

    /**
     * The crucible stands on fired clay feet above the flames. A fired
     * clay pot, 8 px across and 8 tall with 1 px walls, open at the top, so you look into it. Inside, the melt rises
     * with its fill, glowing while there is fire under it and dull when cold; the pieces still melting lie in it, the
     * one melting now shrinking away into the melt.
     */
    static final class Crucible implements BlockEntityRenderer<CrucibleBlockEntity> {
        private static final ResourceLocation CLAY = ResourceLocation.fromNamespaceAndPath("exile_core", "block/fired_clay");
        private static final float P = 1 / 16f;
        private static final ResourceLocation INGOT = ResourceLocation.withDefaultNamespace("block/iron_block");
        /** Where the pieces lie, block units, and how many are drawn at most. */
        private static final float[][] PIECES = {{0.46f, 0.47f}, {0.55f, 0.55f}, {0.52f, 0.42f}};

        @Override
        public void render(CrucibleBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            net.minecraft.world.level.Level level = be.getLevel();
            pose.pushPose();
            pot(pose, buffers, light, level == null ? 0 : CrucibleBlock.legHeight(level, be.getBlockPos()));
            boolean hot = level != null && CrucibleBlock.heated(level, be.getBlockPos());
            double now = level == null ? 0 : level.getGameTime() + (double) partialTick;
            float surface = P;   // the inside floor's top
            float fill = Eases.to(be, 0, Math.min(1f, be.amount() / (float) CrucibleBlockEntity.CAPACITY), 60, now);
            if (be.amount() > 0 && be.fluid() != null) {
                surface = (1 + 6.5f * fill) * P;
                int c = Molten.colour(be.fluid());
                // The static metal skin closes over the glowing pool from all four edges.
                float inset = 3 * P * (1 - be.liquidShare());
                if (inset > 0) {
                    Boxes.box(buffers.getBuffer(RenderType.cutout()), pose.last(), Boxes.sprite(INGOT), 5 * P,
                            surface - 0.01f, 5 * P, 11 * P, surface, 11 * P, 0xFF000000 | dim(c), light,
                            OverlayTexture.NO_OVERLAY, 1 << net.minecraft.core.Direction.UP.ordinal());
                }
                if (be.liquidShare() > 0) molten(pose, buffers, c, 5 * P + inset, 5 * P + inset,
                        11 * P - inset, 11 * P - inset, surface + P / 32);
                if (be.dross() && be.liquidShare() > 0) {
                    int face = 1 << net.minecraft.core.Direction.UP.ordinal();
                    var crust = buffers.getBuffer(RenderType.cutout());
                    var sprite = Boxes.sprite(Boxes.LAVA);
                    Boxes.box(crust, pose.last(), sprite, 5 * P, surface, 5 * P, 9 * P, surface + P / 8, 7 * P,
                            0xFF534936, light, OverlayTexture.NO_OVERLAY, face);
                    Boxes.box(crust, pose.last(), sprite, 8 * P, surface, 8 * P, 11 * P, surface + P / 8, 11 * P,
                            0xFF625340, light, OverlayTexture.NO_OVERLAY, face);
                }
            }
            ItemStack charge = be.charge();
            int shown = Math.min(PIECES.length, charge.getCount());
            float melted = charge.isEmpty() ? 0 : Waits.share(be, be.meltShare(), be.meltLeft(), hot && be.liquidShare() >= 1, now);
            Arrivals.Seats seats = Arrivals.seats(be, PIECES.length, now);
            for (int i = 0; i < PIECES.length; i++) {
                Arrivals.Seat seat = seats.at(i, i < shown ? charge : ItemStack.EMPTY);
                if (i >= shown) continue;   // gone into the melt, not out of the pot
                // the last one melts, so the rest lie still; the next of a heap comes up in its place
                float left = Eases.to(be, 1 + i, i == shown - 1 ? 1 - 0.85f * melted : 1, 10, now);
                flatItem(charge, pose, buffers, hot ? Boxes.FULL_BRIGHT : light, PIECES[i][0], surface + 0.012f + i * 0.02f + seat.above(),
                        PIECES[i][1], 0.24f * left * seat.size(), i, level);
            }
            pose.popPose();
        }

        /** The pot: four 1 px walls drawn whole (so their inner faces show) and the floor's top. */
        private static void pot(PoseStack pose, MultiBufferSource buffers, int light, int legs) {
            com.mojang.blaze3d.vertex.VertexConsumer vc = buffers.getBuffer(RenderType.cutout());
            net.minecraft.client.renderer.texture.TextureAtlasSprite s = Boxes.sprite(CLAY);
            PoseStack.Pose p = pose.last();
            int o = OverlayTexture.NO_OVERLAY, white = 0xFFFFFFFF;
            if (legs > 0) {
                for (int x = 4; x <= 10; x += 6) {
                    for (int z = 4; z <= 10; z += 6) {
                        Boxes.box(vc, p, s, x * P, -legs * P, z * P, (x + 2) * P, 0, (z + 2) * P,
                                0xFF995840, light, o, Boxes.ALL & ~(1 << net.minecraft.core.Direction.UP.ordinal()));
                    }
                }
            }
            // Raised grips match the two pickable ears on CrucibleBlock.
            for (int x = 2; x <= 12; x += 10) {
                Boxes.box(vc, p, s, x * P, 6 * P, 6 * P, (x + 2) * P, 11 * P, 10 * P, white, light, o, Boxes.ALL);
                Boxes.box(vc, p, s, (x - 0.02f) * P, 9 * P, 5.98f * P, (x + 2.02f) * P, 10 * P, 10.02f * P,
                        0xFF995840, light, o, Boxes.ALL);
            }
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
        private static final float LIP = 0.62f;

        @Override
        public AABB getRenderBoundingBox(MouldBlockEntity be) {
            return new AABB(be.getBlockPos()).inflate(0.1, 0.25, 0);
        }

        @Override
        public void render(MouldBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            if (be.empty() || be.fluid() == null) return;
            int c = Molten.colour(be.fluid()) & 0xFFFFFF;
            float fill = be.fill(partialTick);
            float level = FLOOR + (LEVEL - FLOOR) * fill;
            Boxes.box(buffers.getBuffer(Sheets.translucentCullBlockSheet()), pose.last(), Boxes.sprite(CAST),
                    LO, level - 0.02f, LO, HI, level - 0.01f, HI, 0xFF000000 | c, light, OverlayTexture.NO_OVERLAY,
                    1 << net.minecraft.core.Direction.UP.ordinal());
            if (be.hot() && be.getLevel() != null) {
                float heat = 1 - Waits.share(be, 1 - be.heat(), be.coolLeft(), fill >= 1, be.getLevel().getGameTime() + (double) partialTick);
                molten(pose, buffers, ((int) (0xF0 * heat) << 24) | c, LO, LO, HI, HI, level);
            }
            if (fill < 1f) {
                // Keep the low rim over the sprue as the vessel tips. Taper the last thread of metal.
                float flow = Math.min(1f, Math.min(fill * 8, (1 - fill) * 5));
                float radius = (0.12f + 0.48f * flow) / 16f;
                pose.pushPose();
                pose.translate(0.5, LIP, 0.5);
                pose.mulPose(Axis.ZP.rotationDegrees(-55f - 28f * fill));
                pose.scale(0.78f, 0.78f, 0.78f);
                pose.translate(-0.25, -0.5, 0);
                pose.mulPose(Axis.YP.rotationDegrees(90));
                pose.translate(-0.5, 0, -0.5);
                Crucible.pot(pose, buffers, light, 0); // Lifted off the fire for pouring.
                // The last bright sliver narrows to the pouring edge.
                molten(pose, buffers, 0xF0000000 | c, 5 / 16f, (5 + 5 * fill) / 16f, 11 / 16f, 11 / 16f, 7.95f / 16f);
                pose.popPose();
                int sides = Boxes.ALL & ~(1 << net.minecraft.core.Direction.UP.ordinal() | 1 << net.minecraft.core.Direction.DOWN.ordinal());
                Boxes.box(buffers.getBuffer(Sheets.translucentCullBlockSheet()), pose.last(), Boxes.sprite(Boxes.LAVA),
                        0.5f - radius, level, 0.5f - radius, 0.5f + radius, LIP, 0.5f + radius, 0xF0000000 | c, Boxes.FULL_BRIGHT,
                        OverlayTexture.NO_OVERLAY, sides);
            }
        }
    }

    /**
     * A built kiln's pieces, set out on its chamber floor (four to a block, in layers up the chamber when it is full),
     * so you see what is in through the hatch. Lit, they come up to a glow, brighter as the firing goes on, and cool after.
     */
    static final class Hatch implements BlockEntityRenderer<KilnHatchBlockEntity> {
        /** Most pieces drawn for one stack, so a full 5x5x5 kiln stays cheap. */
        private static final int PER_STACK = 16;
        /** Places that see a piece set in and taken out, and the ticks the chamber takes to heat or cool. */
        private static final int SEATS = 64;
        private static final float HEATS = 120;

        @Override
        public void render(KilnHatchBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            Chamber.Box box = be.box();
            if (box == null || be.getLevel() == null) return;
            int cols = box.sizeX() * 2, rows = box.sizeZ() * 2, perLayer = cols * rows, layers = box.sizeY() * 4;
            int room = perLayer * layers;
            double now = be.getLevel().getGameTime() + (double) partialTick;
            boolean fire = be.lit() && !be.damped();
            float heat = be.lit() ? 0.6f + 0.4f * Waits.share(be, (float) be.progress(), be.burnLeft(), fire, now) : 0;
            float glow = Eases.to(be, 0, heat, HEATS, now);
            Arrivals.Seats seats = Arrivals.seats(be, SEATS, now);
            int unit = 0;
            for (ItemStack s : be.pieces()) {
                int shown = Math.min(PER_STACK, s.getCount());
                for (int i = 0; i < shown && unit < room; i++, unit++) {
                    piece(be, box, unit, cols, perLayer, unit < SEATS ? seats.at(unit, s) : new Arrivals.Seat(s, 0, 1), glow, pose, buffers);
                }
            }
            for (; unit < Math.min(SEATS, room); unit++) {
                Arrivals.Seat gone = seats.at(unit, ItemStack.EMPTY);
                if (!gone.empty()) piece(be, box, unit, cols, perLayer, gone, glow, pose, buffers);
            }
        }

        private static void piece(KilnHatchBlockEntity be, Chamber.Box box, int unit, int cols, int perLayer, Arrivals.Seat seat, float glow,
                                  PoseStack pose, MultiBufferSource buffers) {
            BlockPos at = be.getBlockPos();
            int layer = unit / perLayer, cell = unit % perLayer;
            float x = box.minX() + (cell % cols) * 0.5f + 0.25f - at.getX();
            float z = box.minZ() + (cell / cols) * 0.5f + 0.25f - at.getZ();
            float y = box.minY() + 0.05f + layer * 0.25f - at.getY();
            int light = LevelRenderer.getLightColor(be.getLevel(), BlockPos.containing(at.getX() + x, at.getY() + y, at.getZ() + z));
            flatItem(seat.stack(), pose, buffers, Eases.lit(light, glow), x, y + seat.above(), z, 0.42f * seat.size(), unit, be.getLevel());
        }

        @Override
        public AABB getRenderBoundingBox(KilnHatchBlockEntity be) {
            return be.renderBox();
        }
    }
}
