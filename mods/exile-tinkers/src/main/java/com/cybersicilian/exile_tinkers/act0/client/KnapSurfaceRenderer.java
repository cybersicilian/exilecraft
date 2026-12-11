package com.cybersicilian.exile_tinkers.act0.client;

import com.cybersicilian.exile.rules.knapping.KnapGrid;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapSurfaceBlockEntity;
import com.cybersicilian.exile_tinkers.forge.client.PixelCells;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Draws a knapping surface: a thin bed of the stone, the chips still on it as little blocks of that stone, and,
 * once a head is chosen, its outline as a line around the chips the head keeps (charcoal on pale stone or bone, chalk on
 * the rest: {@link PixelCells#inkFor}), and the finished head itself
 * turning above the stone ({@link TargetGhost}), so it is plain what is being knapped.
 *
 * <p>A struck chip flies (Ian, 2026-11-29: skeuomorphic actions are animated): the renderer remembers the chips it
 * last drew, and a chip that vanishes in a sync is drawn for {@link #FLY_TICKS} more ticks spinning up and out away
 * from the stone's centre and shrinking. The server sends the dust and the crack; this is only the flying flake.
 */
public class KnapSurfaceRenderer implements BlockEntityRenderer<KnapSurfaceBlockEntity> {
    private static final float CELL = 1.0F / KnapGrid.SIZE;
    /** The bed under the chips and the chips' own height. */
    private static final float BED = 0.5F / 16.0F;
    private static final float CHIP = 1.5F / 16.0F;
    /** How long a struck chip is drawn flying off, in ticks. */
    private static final float FLY_TICKS = 8.0F;

    private record Flying(int x, int y, long start, float spin) {
    }

    private static final class Memory {
        long chips;
        long seen;
        final List<Flying> flying = new ArrayList<>();
    }

    private final Map<KnapSurfaceBlockEntity, Memory> memory = new WeakHashMap<>();

    public KnapSurfaceRenderer(BlockEntityRendererProvider.Context context) {
    }

    @Override
    public void render(KnapSurfaceBlockEntity surface, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState look = surface.display().defaultBlockState();
        BlockRenderDispatcher blocks = Minecraft.getInstance().getBlockRenderer();
        long chips = surface.chips();

        // The bed, a little inset so the chips read against it.
        pose.pushPose();
        pose.translate(CELL * 0.25F, 0.0F, CELL * 0.25F);
        pose.scale(1.0F - CELL * 0.5F, BED, 1.0F - CELL * 0.5F);
        blocks.renderSingleBlock(look, pose, buffers, light, overlay);
        pose.popPose();

        for (int y = 0; y < KnapGrid.SIZE; y++) {
            for (int x = 0; x < KnapGrid.SIZE; x++) {
                if (!KnapGrid.has(chips, x, y)) {
                    continue;
                }
                pose.pushPose();
                pose.translate(x * CELL + CELL * 0.05F, BED, y * CELL + CELL * 0.05F);
                pose.scale(CELL * 0.9F, CHIP, CELL * 0.9F);
                blocks.renderSingleBlock(look, pose, buffers, light, overlay);
                pose.popPose();
            }
        }

        if (surface.getLevel() != null) {
            float now = surface.getLevel().getGameTime() + partialTick;
            Memory mem = remember(surface, chips, (long) now);
            for (Flying f : mem.flying) {
                fly(f, (now - f.start()) / FLY_TICKS, look, pose, buffers, light, overlay, blocks);
            }
        }

        long mask = surface.patternMask();
        if (mask != 0) {
            int ink = PixelCells.inkFor(surface.display());
            VertexConsumer lines = buffers.getBuffer(RenderType.lines());
            outline(pose, lines, mask, BED + CHIP + 0.004F, ink);
            if (KnapGrid.cracked(chips, mask)) {
                crack(pose, lines, mask, BED + CHIP + 0.006F, ink);
            }
        }
        if (surface.getLevel() != null) {
            TargetGhost.render(surface.target(), surface.headName(), surface.getBlockPos(), BED + CHIP, partialTick,
                    surface.getLevel(), pose, buffers, light, overlay);
        }
    }

    /** Diffs the chips against last frame's; one or two chips gone (a strike, not a reset) start flying. */
    private Memory remember(KnapSurfaceBlockEntity surface, long chips, long now) {
        Memory mem = memory.get(surface);
        if (mem == null) {
            mem = new Memory();
            mem.chips = chips;
            mem.seen = now;
            memory.put(surface, mem);
            return mem;
        }
        mem.flying.removeIf(f -> now - f.start() > FLY_TICKS);
        long gone = mem.chips & ~chips;
        if (gone != 0 && now - mem.seen <= 3 && Long.bitCount(gone) <= 2) {
            for (int y = 0; y < KnapGrid.SIZE; y++) {
                for (int x = 0; x < KnapGrid.SIZE; x++) {
                    if (KnapGrid.has(gone, x, y)) {
                        mem.flying.add(new Flying(x, y, now, (x * 31 + y * 17) % 2 == 0 ? 1.0F : -1.0F));
                    }
                }
            }
        }
        mem.chips = chips;
        mem.seen = now;
        return mem;
    }

    /** A flake on its way off the stone (t from 0 to 1): up in a short arc, outward, tumbling, shrinking. */
    private static void fly(Flying f, float t, BlockState look, PoseStack pose, MultiBufferSource buffers, int light,
                            int overlay, BlockRenderDispatcher blocks) {
        if (t < 0.0F || t >= 1.0F) {
            return;
        }
        float cx = (f.x() + 0.5F) * CELL;
        float cz = (f.y() + 0.5F) * CELL;
        float dx = cx - 0.5F;
        float dz = cz - 0.5F;
        float len = (float) Math.sqrt(dx * dx + dz * dz);
        if (len < 1.0E-3F) {
            dx = f.spin();
            dz = 0.0F;
            len = 1.0F;
        }
        float out = 0.35F * t;
        float up = 0.28F * (float) Math.sin(t * Math.PI) + BED + CHIP * 0.5F;
        float size = CELL * 0.8F * (1.0F - 0.6F * t);
        pose.pushPose();
        pose.translate(cx + dx / len * out, up, cz + dz / len * out);
        pose.mulPose(Axis.YP.rotationDegrees(f.spin() * 220.0F * t));
        pose.mulPose(Axis.XP.rotationDegrees(f.spin() * 540.0F * t));
        pose.scale(size, CHIP * (1.0F - 0.5F * t), size);
        pose.translate(-0.5F, -0.5F, -0.5F);
        blocks.renderSingleBlock(look, pose, buffers, light, overlay);
        pose.popPose();
    }

    /**
     * The crack a stone shows one nick before it breaks ({@link KnapGrid#cracked}, #2677): a jagged line across the
     * stone from edge to edge, the same for the same head so it does not crawl from frame to frame.
     */
    private static void crack(PoseStack pose, VertexConsumer lines, long mask, float h, int ink) {
        PoseStack.Pose last = pose.last();
        long seed = mask * 0x9E3779B97F4A7C15L;
        int steps = 6;
        float x = 0.15F + ((seed >>> 8) & 0xFF) / 255.0F * 0.2F;
        float z = 0.0F;
        for (int i = 1; i <= steps; i++) {
            float nz = (float) i / steps;
            float jag = (((seed >>> (i * 7)) & 0x7F) / 127.0F - 0.5F) * 0.22F;
            float nx = Math.max(0.05F, Math.min(0.95F, 0.25F + 0.5F * nz + jag));
            PixelCells.line(lines, last, ink, x, h, z, nx, h, nz);
            x = nx;
            z = nz;
        }
    }

    /** Lines along every edge between a kept cell and a struck one (or the grid's border). */
    private static void outline(PoseStack pose, VertexConsumer lines, long mask, float h, int ink) {
        PoseStack.Pose last = pose.last();
        for (int y = 0; y < KnapGrid.SIZE; y++) {
            for (int x = 0; x < KnapGrid.SIZE; x++) {
                if (!KnapGrid.has(mask, x, y)) {
                    continue;
                }
                float x0 = x * CELL;
                float x1 = x0 + CELL;
                float z0 = y * CELL;
                float z1 = z0 + CELL;
                if (!KnapGrid.has(mask, x, y - 1)) {
                    PixelCells.line(lines, last, ink, x0, h, z0, x1, h, z0);
                }
                if (!KnapGrid.has(mask, x, y + 1)) {
                    PixelCells.line(lines, last, ink, x0, h, z1, x1, h, z1);
                }
                if (!KnapGrid.has(mask, x - 1, y)) {
                    PixelCells.line(lines, last, ink, x0, h, z0, x0, h, z1);
                }
                if (!KnapGrid.has(mask, x + 1, y)) {
                    PixelCells.line(lines, last, ink, x1, h, z0, x1, h, z1);
                }
            }
        }
    }
}
