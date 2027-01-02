package com.cybersicilian.exile_core.crafting.client;

import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlockEntity;
import com.cybersicilian.exile_core.crafting.StarAura;
import com.cybersicilian.exile_core.crafting.StationKind;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.world.phys.AABB;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import com.cybersicilian.exile_core.spellcraft.deck.VesselHolder;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.Sheets;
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
import java.util.List;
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
        /** Cell centres for this bench's kind, facing and size, {x, z} by row then column; rebuilt when one changes. */
        float[] cells;
        StationKind cellsKind;
        Direction cellsFront;
        int cellsSize;

        float[] cells(StationKind kind, Direction front, int size) {
            if (cells == null || cellsKind != kind || cellsFront != front || cellsSize != size) {
                cells = new float[size * size * 2];
                for (int r = 0; r < size; r++) {
                    for (int c = 0; c < size; c++) {
                        float[] o = CraftingStumpBlock.cellCentre(kind, front, r, c);
                        cells[(r * size + c) * 2] = o[0];
                        cells[(r * size + c) * 2 + 1] = o[1];
                    }
                }
                cellsKind = kind;
                cellsFront = front;
                cellsSize = size;
            }
            return cells;
        }
    }

    /** The cell art, resolved once per block-atlas stitch ({@link #forgetSprites}); null while it isn't in the pack. */
    private static TextureAtlasSprite owned, bare;
    private static boolean spritesResolved;

    private final Map<CraftingStumpBlockEntity, Memory> memory = new WeakHashMap<>();

    public StumpRenderer(BlockEntityRendererProvider.Context ctx) { this.items = ctx.getItemRenderer(); }

    private static boolean skyBeam(CraftingStumpBlockEntity be) {
        var level = be.getLevel();
        return be.kind() == StationKind.HEARTBLOOD_ALTAR && level != null
                && level.canSeeSky(be.getBlockPos().above()) && StarAura.active(level,be.getBlockPos());
    }

    @Override
    public boolean shouldRender(CraftingStumpBlockEntity be, net.minecraft.world.phys.Vec3 camera) {
        if (BlockEntityRenderer.super.shouldRender(be, camera)) return true;
        var pos = be.getBlockPos();
        return skyBeam(be) && pos.closerToCenterThan(new net.minecraft.world.phys.Vec3(camera.x,pos.getY(),camera.z),256);
    }

    @Override
    public AABB getRenderBoundingBox(CraftingStumpBlockEntity be) {
        var box = BlockEntityRenderer.super.getRenderBoundingBox(be);
        // Keep the fork in view when the camera follows its tip above the basin.
        if (be.kind()==StationKind.HEARTBLOOD_ALTAR) box = box.inflate(4,0,2).expandTowards(0,7,0);
        return skyBeam(be) ? box.expandTowards(0, BeaconRenderer.MAX_RENDER_Y, 0) : box;
    }

    @Override
    public void render(CraftingStumpBlockEntity be, float partialTick, PoseStack pose, MultiBufferSource buffers,
                       int light, int overlay) {
        BlockState state = be.getBlockState();
        if (!state.hasProperty(CraftingStumpBlock.FACING)) return;
        Direction front = state.getValue(CraftingStumpBlock.FACING);
        // the shelf and the items laid on the grid are drawn within PartRenderer.DETAIL (a workshop of benches drew
        // hundreds of them a frame, FPS pass 2 Dec); what is made, turning above the grid, shows to the full range
        boolean near = PartRenderer.near(be);
        if (near) PartRenderer.shows(be, pose, buffers, light);
        StationKind kind = be.kind();
        if (kind==StationKind.HEARTBLOOD_ALTAR) CairnLights.draw(be,partialTick,pose,buffers);
        int size = be.size();
        float y = kind.top() + 0.002f, half = kind.cell() / 2 - INSET * kind.cell() * 4;
        float itemScale = 0.22f * kind.cell() * 4;
        Memory mem = memory(be);
        float[] o = mem.cells(kind, front, size);

        // The altar model supplies its own copper wells and basin. Items and rack ghosts still use the shared centres.
        if (kind != StationKind.HEARTBLOOD_ALTAR) {
            resolveSprites();
            Matrix4f m = pose.last().pose();
            if (owned != null && bare != null) {
                VertexConsumer vc = buffers.getBuffer(Sheets.translucentCullBlockSheet());
                for (int r = 0; r < size; r++) {
                    for (int c = 0; c < size; c++) {
                        int i = (r * size + c) * 2;
                        texturedQuad(vc, pose.last(), 0.5f + o[i], 0.5f + o[i + 1], half, y, be.owns(r, c) ? owned : bare, light);
                    }
                }
            } else {
                VertexConsumer vc = buffers.getBuffer(RenderType.debugQuads());
                for (int r = 0; r < size; r++) {
                    for (int c = 0; c < size; c++) {
                        int i = (r * size + c) * 2;
                        quad(vc, m, 0.5f + o[i], 0.5f + o[i + 1], half, y, be.owns(r, c) ? OWNED : BARE);
                    }
                }
            }
        }

        boolean counts = near && GridCounts.visible(be);
        GridDrag drag = counts ? GridDrag.on(be) : null;
        for (int r = 0; near && r < size; r++) {
            for (int c = 0; c < size; c++) {
                ItemStack stack = be.item(r, c);
                int add = drag == null ? 0 : drag.add(r * size + c);
                boolean ghost = stack.isEmpty();
                if (ghost) stack = add > 0 ? drag.held() : StumpGhost.at(be.getBlockPos(), r, c);   // the hovered rack card (#170)
                if (stack.isEmpty()) continue;
                int i = (r * size + c) * 2;
                pose.pushPose();
                pose.translate(0.5f + o[i], y + (ghost ? 0.06f : 0.01f), 0.5f + o[i + 1]);
                pose.mulPose(Axis.YP.rotationDegrees(180f - front.toYRot()));
                pose.mulPose(Axis.XP.rotationDegrees(90f));
                float scale = ghost ? itemScale * 0.73f : itemScale;
                pose.scale(scale, scale, scale);
                // a ghost is drawn small, raised and in shade, so it never reads as a laid ingredient
                items.renderStatic(stack, ItemDisplayContext.FIXED, ghost ? LightTexture.pack(2, 2) : light, overlay, pose,
                        buffers, be.getLevel(), (int) be.getBlockPos().asLong() + r * size + c);
                if (!ghost) cardsAlong(be, stack, pose, buffers, light, overlay, r * size + c);
                pose.popPose();
            }
        }

        ItemStack result = be.result();
        boolean tweening = false;
        if (be.getLevel() != null) {
            float now = be.getLevel().getGameTime() + partialTick;
            remember(be, (long) now);
            // A formed table can supply an exact paid cell list. Its moving
            // carrier takes over the craft tween, never the live grid or counts.
            if ((mem.start>=0 || !result.isEmpty()) &&
                    com.cybersicilian.exile_core.ui.client.machine.ProductionMotion.paidTable(be)) {
                mem.start=-1;
                tweening=true;
            }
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
        if (counts) GridCounts.draw(be, drag, pose, buffers, o, y);
    }

    /**
     * A vessel lying on an Arcana bench's cell (#1518, {@link com.cybersicilian.exile_core.spellcraft.deck.DeckWorktop}):
     * its deck drawn small along it, in order from the first card to the last, just above it. Drawn in the cell item's
     * own flat pose (item units, -0.5 to 0.5).
     */
    private void cardsAlong(CraftingStumpBlockEntity be, ItemStack vessel, PoseStack pose, MultiBufferSource buffers,
                            int light, int overlay, int cell) {
        if (be.kind() != StationKind.ARCANA_BENCH || VesselHolder.of(vessel) == null) return;
        List<ItemStack> cards = DeckRuntime.cards(vessel);
        int n = cards.size();
        if (n == 0) return;
        float step = Math.min(0.3f, 0.9f / n), scale = Math.min(0.35f, step * 1.25f);
        for (int k = 0; k < n; k++) {
            pose.pushPose();
            // along the item's width, toward one edge, and lifted off it (lying flat, the item's -z is up)
            pose.translate(-step * (n - 1) / 2f + step * k, -0.3f, -0.05f - 0.01f * k);
            pose.scale(scale, scale, scale);
            items.renderStatic(cards.get(k), ItemDisplayContext.FIXED, light, overlay, pose, buffers, be.getLevel(),
                    (int) be.getBlockPos().asLong() + cell * 31 + k);
            pose.popPose();
        }
    }

    /** Keeps last frame's grid and result; a new craft count starts the tween from them. */
    private Memory memory(CraftingStumpBlockEntity be) {
        Memory mem = memory.get(be);
        if (mem == null) {
            mem = new Memory();
            mem.crafts = be.crafts();
            mem.seen = Long.MIN_VALUE / 2;
            memory.put(be, mem);
        }
        return mem;
    }

    private Memory remember(CraftingStumpBlockEntity be, long now) {
        Memory mem = memory(be);
        boolean fresh = now - mem.seen <= 3;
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
        float[] o = mem.cells(kind, front, size);
        float tx = 0.5f, ty = kind.top() + 0.4f, tz = 0.5f;
        if (t < MERGE && mem.flying != null) {
            float k = t / MERGE;
            float e = k * k * (3f - 2f * k);   // smoothstep
            for (int r = 0; r < size; r++) {
                for (int c = 0; c < size; c++) {
                    ItemStack stack = mem.flying[r * size + c];
                    if (stack == null || stack.isEmpty()) continue;
                    int i = (r * size + c) * 2;
                    float sx = 0.5f + o[i], sz = 0.5f + o[i + 1], sy = y + 0.01f;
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

    /** Called when the block atlas is stitched again (resource reload): the cell art is looked up afresh. */
    static void forgetSprites() {
        spritesResolved = false;
        owned = bare = null;
    }

    private static void resolveSprites() {
        if (spritesResolved) return;
        owned = sprite(CELL_OWNED);
        bare = sprite(CELL_BARE);
        spritesResolved = true;
    }

    /** The atlas sprite, or null while the art isn't in the resource pack yet. */
    private static TextureAtlasSprite sprite(ResourceLocation id) {
        TextureAtlasSprite s = Minecraft.getInstance().getTextureAtlas(InventoryMenu.BLOCK_ATLAS).apply(id);
        return s.contents().name().equals(MissingTextureAtlasSprite.getLocation()) ? null : s;
    }

    private static void texturedQuad(VertexConsumer vc, PoseStack.Pose pose, float cx, float cz, float half, float y,
                                     TextureAtlasSprite s, int light) {
        float u0 = s.getU0(), u1 = s.getU1(), v0 = s.getV0(), v1 = s.getV1();
        texturedVertex(vc, pose, cx - half, y, cz - half, u0, v0, light);
        texturedVertex(vc, pose, cx - half, y, cz + half, u0, v1, light);
        texturedVertex(vc, pose, cx + half, y, cz + half, u1, v1, light);
        texturedVertex(vc, pose, cx + half, y, cz - half, u1, v0, light);
    }

    private static void texturedVertex(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v, int light) {
        vc.addVertex(pose.pose(), x, y, z).setColor(255, 255, 255, 255).setUv(u, v)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, 0, 1, 0);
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
