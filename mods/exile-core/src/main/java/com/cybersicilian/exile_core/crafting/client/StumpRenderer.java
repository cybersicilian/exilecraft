package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StationKind;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.MissingTextureAtlasSprite;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import org.joml.Matrix4f;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The stump's work surface: the 3x3 grid inlaid on its top (owned cells pale and lit, bare cells dark), the items
 * laid on it lying flat on their cells, and what the layout makes turning slowly above the grid; under a bench's top,
 * what stands on its shelf ({@link PartRenderer#shows}).
 *
 * <p>Finishing a craft is animated (Ian, 2026-11-29): when the synced craft count changes, the items the renderer
 * last drew on the grid lift off their cells and draw together into the result's spot, and the made thing pops there
 * and is gone, over {@link #CRAFT_TICKS} ticks. The server sends the tap and the burst of particles.
 */
public class StumpRenderer implements BlockEntityRenderer<CraftingStumpBlockEntity> {
    private static final int OWNED = 0x58F2DCA6, BARE = 0x8C2A160A;
    private static final float INSET = 0.5f / 16f;
    /** Art hooks: when these block textures exist they are drawn on the cells; until then the cells are tinted quads. */
    static final ResourceLocation CELL_OWNED = ResourceLocation.fromNamespaceAndPath("exile_core", "block/stump_cell_owned");
    static final ResourceLocation CELL_BARE = ResourceLocation.fromNamespaceAndPath("exile_core", "block/stump_cell_bare");
    private final ItemRenderer items;
    /**
     * Blocks within which the shelf and the items laid on the grid are drawn. Past it they are three pixels or less, and
     * a workshop of benches drew hundreds of them a frame (Exilecraft FPS pass, 2 Dec); what is made, turning above the
     * grid, shows to the block entity's full range.
     */
    private static final double DETAIL = 24;
    /** Length of the lift-and-merge tween, in ticks; the merge takes the first {@link #MERGE} of it, the pop the rest. */
    private static final float CRAFT_TICKS = 12f, MERGE = 0.6f;

    private static final class Memory {
        int crafts;
        long seen;
        ItemStack[] grid = new ItemStack[36];
        ItemStack result = ItemStack.EMPTY;
        /** The tween in flight: what was on the grid and what it made, and when it started (-1 when none). */
        ItemStack[] flying;
        ItemStack made = ItemStack.EMPTY;
        long start = -1;
    }

    private final Map<CraftingStumpBlockEntity, Memory> memory = new WeakHashMap<>();

    public StumpRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    @Override
    public void render(CraftingStumpBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CraftingStumpBlock.FACING)) return;
        Direction front = state.getValue(CraftingStumpBlock.FACING);
        boolean near = Minecraft.getInstance().gameRenderer.getMainCamera().getPosition()
                .closerThan(be.getBlockPos().getCenter(), DETAIL);
        if (near) PartRenderer.shows(be, pose, buffers, light);
        StationKind kind = be.kind();
        int size = be.size();
        float y = kind.top() + 0.002f, half = kind.cell() / 2 - INSET * kind.cell() * 4;
        float itemScale = 0.22f * kind.cell() * 4;

        TextureAtlasSprite owned = sprite(CELL_OWNED), bare = sprite(CELL_BARE);
        Matrix4f m = pose.last().pose();
        if (owned != null && bare != null) {
            VertexConsumer vc = buffers.getBuffer(RenderType.translucent());
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    float[] o = CraftingStumpBlock.cellCentre(kind, front, r, c);
                    texturedQuad(vc, pose.last(), 0.5f + o[0], 0.5f + o[1], half, y, be.owns(r, c) ? owned : bare, light);
                }
            }
        } else {
            VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    float[] o = CraftingStumpBlock.cellCentre(kind, front, r, c);
                    quad(vc, m, 0.5f + o[0], 0.5f + o[1], half, y, be.owns(r, c) ? OWNED : BARE);
                }
            }
        }

        for (int r = 0; near && r < size; r++) {
            for (int c = 0; c < size; c++) {
                ItemStack stack = be.item(r, c);
                boolean ghost = stack.isEmpty();
                if (ghost) stack = StumpGhost.at(be.getBlockPos(), r, c);   // the hovered rack card (#170)
                if (stack.isEmpty()) continue;
                float[] o = CraftingStumpBlock.cellCentre(kind, front, r, c);
                pose.pushPose();
                pose.translate(0.5f + o[0], y + (ghost ? 0.06f : 0.01f), 0.5f + o[1]);
                pose.mulPose(Axis.YP.rotationDegrees(180f - front.toYRot()));
                pose.mulPose(Axis.XP.rotationDegrees(90f));
                float scale = ghost ? itemScale * 0.73f : itemScale;
                pose.scale(scale, scale, scale);
                // a ghost is drawn small, raised and in shade, so it never reads as a laid ingredient
                items.renderStatic(stack, ItemDisplayContext.FIXED, ghost ? LightTexture.pack(2, 2) : light, overlay, pose,
                        buffers, be.getLevel(), (int) be.getBlockPos().asLong() + r * size + c);
                pose.popPose();
            }
        }

        ItemStack result = be.result();
        boolean tweening = false;
        if (be.getLevel() != null) {
            float now = be.getLevel().getGameTime() + partialTick;
            Memory mem = remember(be, (long) now);
            if (mem.start >= 0) {
                float t = (now - mem.start) / CRAFT_TICKS;
                if (t >= 1f) mem.start = -1;
                else {
                    tweening = true;
                    merge(be, mem, t, front, y, pose, buffers, light, overlay);
                }
            }
        }
        if (!result.isEmpty() && be.getLevel() != null && !tweening) {
            float t = be.getLevel().getGameTime() + partialTick;
            pose.pushPose();
            pose.translate(0.5f, be.kind().top() + 0.4f + 0.03f * (float) Math.sin(t / 10f), 0.5f);
            pose.mulPose(Axis.YP.rotationDegrees(t * 2f));
            pose.scale(0.4f, 0.4f, 0.4f);
            items.renderStatic(result, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), (int) be.getBlockPos().asLong());
            pose.popPose();
        }
    }

    /** Keeps last frame's grid and result; a new craft count starts the tween from them. */
    private Memory remember(CraftingStumpBlockEntity be, long now) {
        Memory mem = memory.get(be);
        boolean fresh = mem != null && now - mem.seen <= 3;
        if (mem == null) {
            mem = new Memory();
            mem.crafts = be.crafts();
            memory.put(be, mem);
        }
        if (be.crafts() != mem.crafts) {
            if (fresh) {
                mem.flying = mem.grid.clone();
                mem.made = mem.result;
                mem.start = now;
            }
            mem.crafts = be.crafts();
        }
        // stacks synced to the client are replaced, not changed in place, so holding them is safe
        int size = be.size();
        for (int r = 0; r < size; r++) {
            for (int c = 0; c < size; c++) mem.grid[r * size + c] = be.item(r, c);
        }
        mem.result = be.result();
        mem.seen = now;
        return mem;
    }

    /** The tween at t (0..1): grid items rise and gather to the centre, then the made thing pops and vanishes. */
    private void merge(CraftingStumpBlockEntity be, Memory mem, float t, Direction front, float y, PoseStack pose,
                       MultiBufferSource buffers, int light, int overlay) {
        StationKind kind = be.kind();
        int size = be.size();
        float tx = 0.5f, ty = kind.top() + 0.4f, tz = 0.5f;
        if (t < MERGE && mem.flying != null) {
            float k = t / MERGE;
            float e = k * k * (3f - 2f * k);   // smoothstep
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    ItemStack stack = mem.flying[r * size + c];
                    if (stack == null || stack.isEmpty()) continue;
                    float[] o = CraftingStumpBlock.cellCentre(kind, front, r, c);
                    float sx = 0.5f + o[0], sz = 0.5f + o[1], sy = y + 0.01f;
                    pose.pushPose();
                    pose.translate(sx + (tx - sx) * e, sy + (ty - sy) * e + 0.12f * (float) Math.sin(k * Math.PI), sz + (tz - sz) * e);
                    pose.mulPose(Axis.YP.rotationDegrees(180f - front.toYRot() + 90f * e));
                    pose.mulPose(Axis.XP.rotationDegrees(90f * (1f - e)));   // lying flat, standing up as it rises
                    float sc = 0.22f * kind.cell() * 4 * (1f - 0.7f * e);
                    pose.scale(sc, sc, sc);
                    items.renderStatic(stack, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(),
                            (int) be.getBlockPos().asLong() + r * size + c);
                    pose.popPose();
                }
            }
        } else if (!mem.made.isEmpty()) {
            float k = (t - MERGE) / (1f - MERGE);
            float sc = 0.4f * (1f + 0.5f * (float) Math.sin(Math.min(1f, k * 2f) * Math.PI)) * (1f - k * k);
            pose.pushPose();
            pose.translate(tx, ty + 0.1f * k, tz);
            pose.mulPose(Axis.YP.rotationDegrees(360f * k));
            pose.scale(sc, sc, sc);
            items.renderStatic(mem.made, ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(), (int) be.getBlockPos().asLong());
            pose.popPose();
        }
    }

    /** The atlas sprite, or null while the art isn't in the resource pack yet. */
    private static TextureAtlasSprite sprite(ResourceLocation id) {
        TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
        return s.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : s;
    }

    private static void texturedQuad(VertexConsumer vc, PoseStack.Pose pose, float cx, float cz, float half, float y,
                                     TextureAtlasSprite s, int light) {
        Matrix4f m = pose.pose();
        float[][] p = {{cx - half, cz - half, 0, 0}, {cx - half, cz + half, 0, 1}, {cx + half, cz + half, 1, 1}, {cx + half, cz - half, 1, 0}};
        for (float[] v : p) {
            vc.addVertex(m, v[0], y, v[1]).setColor(255, 255, 255, 255)
                    .setUv(s.getU0() + (s.getU1() - s.getU0()) * v[2], s.getV0() + (s.getV1() - s.getV0()) * v[3])
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
        }
    }

    private static void quad(VertexConsumer vc, Matrix4f m, float cx, float cz, float half, float y, int argb) {
        vertex(vc, m, cx - half, y, cz - half, argb);
        vertex(vc, m, cx - half, y, cz + half, argb);
        vertex(vc, m, cx + half, y, cz + half, argb);
        vertex(vc, m, cx + half, y, cz - half, argb);
    }

    private static void vertex(VertexConsumer vc, Matrix4f m, float x, float y, float z, int argb) {
        vc.addVertex(m, x, y, z).setColor((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF);
    }
}
