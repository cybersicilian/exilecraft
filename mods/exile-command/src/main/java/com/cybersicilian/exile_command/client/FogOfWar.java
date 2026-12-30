package com.cybersicilian.exile_command.client;

import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.logic.SightGrid;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.order.Sight;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import javax.annotation.Nullable;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import org.joml.Matrix4f;

/**
 * Covers what the post can't see while the view is open. The ground round the post is a {@link SightGrid} of
 * {@link #CELL}-block cells; each tick {@link #BUDGET} of them are tested with the same ray the server orders by
 * ({@link Lookout#clear}), from the commander's eye at the post to just above the cell's ground. Hidden cells are
 * covered by one dark sheet draped over their ground, with skirts down to seen land below, so cliffs and the far sides
 * of hills are covered too; mobs standing in them aren't drawn ({@code mixin/EntityRenderDispatcherMixin}). The sheet
 * is one vertex buffer, rebuilt at most twice a second while cells change.
 */
@EventBusSubscriber(modid = ExileCommand.MODID, value = Dist.CLIENT)
public final class FogOfWar {
    static final int CELL = 2, BUDGET = 600, REBUILD_TICKS = 10, LOAD_TICKS = 40;
    /** Cells this close to the post count as seen: the post itself. */
    static final int NEAR = 2;
    /**
     * Within this many blocks, a column rising above the commander's eye is the post's own building (the tower, the
     * room's roof): unseen from inside, but hiding nothing, so it isn't covered.
     */
    static final int OWN = 8;
    /** The cover's colour: dark slate, opaque enough to hide, light enough that the lie of the land shows (#523). */
    static final int COLOR = 0xCC14181E;
    private static final float LIP = 0.02F;
    /** How far a skirt hangs at the grid's edge, where there's no neighbour to meet. */
    private static final int EDGE_DROP = 12;
    /** Skirts shorter than this many blocks aren't hung: the sheet's slope covers a small step (#523). */
    private static final int SKIRT = 2;
    /** Log blocks a column's ground is followed down a trunk, at most (old-growth trunks). */
    private static final int TRUNK = 40;

    @Nullable private static SightGrid grid;
    @Nullable private static VertexBuffer mesh;
    private static BlockPos post = BlockPos.ZERO;
    private static boolean dirty;
    private static int sinceBuild;
    /** Ticks since the cover last looked for land that has loaded since. */
    private static int sinceLoad;

    private FogOfWar() {
    }

    static void begin(BlockPos at, int range) {
        end();
        post = at;
        grid = new SightGrid(at.getX(), at.getZ(), range, CELL);
        Level level = Minecraft.getInstance().level;
        if (level != null) for (int i = 0; i < grid.size * grid.size; i++) grid.setTop(i, top(level, grid, i));
        dirty = true;
        sinceBuild = REBUILD_TICKS;
    }

    static void end() {
        grid = null;
        if (mesh != null) {
            mesh.close();
            mesh = null;
        }
    }

    /** Whether an entity stands where the post can't see; the local player is always drawn. */
    public static boolean hides(Entity e) {
        SightGrid g = grid;
        if (g == null || e == Minecraft.getInstance().player) return false;
        return !g.seenAt(e.getBlockX(), e.getBlockZ());
    }

    static boolean sees(BlockPos at) {
        return grid != null && grid.seenAt(at.getX(), at.getZ());
    }

    /** Tests the next cells from {@code eye} and rebuilds the cover when enough has changed. */
    static void tick(Level level, Lookout look) {
        SightGrid g = grid;
        if (g == null) return;
        for (int i : g.next(BUDGET)) {
            int top = top(level, g, i);
            if (top != g.top(i)) {
                g.setTop(i, top);
                dirty = true;
            }
            dirty |= g.set(i, seen(level, g, i, look) ? SightGrid.SEEN : SightGrid.HIDDEN);
        }
        if (++sinceLoad >= LOAD_TICKS) {
            sinceLoad = 0;
            dirty = true;
        }
        if (dirty && ++sinceBuild >= REBUILD_TICKS) {
            rebuild(level, g);
            dirty = false;
            sinceBuild = 0;
        }
    }

    private static boolean seen(Level level, SightGrid g, int i, Lookout look) {
        double dx = g.centreX(i) - (post.getX() + 0.5), dz = g.centreZ(i) - (post.getZ() + 0.5);
        double d2 = dx * dx + dz * dz;
        if (d2 <= NEAR * NEAR || d2 <= OWN * OWN && g.top(i) > look.eye().y - 1) return true;
        return look.clear(level, new Vec3(g.centreX(i), g.top(i) + 0.5, g.centreZ(i)));
    }

    /**
     * The highest ground among the cell's columns: the cover sits on it. Ground is under the leaves and down the trunks
     * (#523), so a forest's cover lies on the forest floor, where its townspeople stand, not on the canopy.
     */
    private static int top(Level level, SightGrid g, int i) {
        int y = level.getMinBuildHeight();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int x = 0; x < g.cell; x++) {
            for (int z = 0; z < g.cell; z++) {
                int wx = g.minX(i) + x, wz = g.minZ(i) + z;
                int h = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, wx, wz);
                for (int k = 0; k < TRUNK && h > y && level.getBlockState(at.set(wx, h - 1, wz)).is(BlockTags.LOGS); k++) {
                    h--;
                }
                y = Math.max(y, h);
            }
        }
        return y;
    }

    /**
     * Rebuilds the cover: one sheet draped over the hidden cells, each corner at the highest hidden top it touches
     * ({@link SightGrid#cornerTop}), so slopes read as shaded ground rather than steps (#523). Skirts hang only where
     * the cover meets seen land or the grid's edge, and only when the drop is at least {@link #SKIRT} blocks. A cell
     * whose land hasn't loaded has no top yet (the world's floor): it gets one once its chunk loads, and until then it
     * isn't covered and nothing hangs down to it, so no slab drops into the void.
     */
    private static void rebuild(Level level, SightGrid g) {
        BufferBuilder b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        int floor = level.getMinBuildHeight();
        for (int i = 0; i < g.size * g.size; i++) {
            if (g.top(i) <= floor && level.hasChunk(g.minX(i) >> 4, g.minZ(i) >> 4)) g.setTop(i, top(level, g, i));
        }
        for (int i = 0; i < g.size * g.size; i++) {
            if (g.state(i) == SightGrid.SEEN || g.top(i) <= floor) continue;
            int gx = g.gx(i), gz = g.gz(i);
            float x0 = g.minX(i) - g.originX, z0 = g.minZ(i) - g.originZ, x1 = x0 + g.cell, z1 = z0 + g.cell;
            float a = g.cornerTop(gx, gz, floor) + LIP, bx = g.cornerTop(gx + 1, gz, floor) + LIP;
            float c = g.cornerTop(gx + 1, gz + 1, floor) + LIP, d = g.cornerTop(gx, gz + 1, floor) + LIP;
            quad(b, x0, a, z0, x1, bx, z0, x1, c, z1, x0, d, z1);
            skirt(b, g, g.neighbour(i, 1, 0), floor, x1, bx, z0, x1, c, z1);
            skirt(b, g, g.neighbour(i, -1, 0), floor, x0, a, z0, x0, d, z1);
            skirt(b, g, g.neighbour(i, 0, 1), floor, x0, d, z1, x1, c, z1);
            skirt(b, g, g.neighbour(i, 0, -1), floor, x0, a, z0, x1, bx, z0);
        }
        MeshData data = b.build();
        if (data == null) {
            if (mesh != null) {
                mesh.close();
                mesh = null;
            }
            return;
        }
        if (mesh == null) mesh = new VertexBuffer(VertexBuffer.Usage.DYNAMIC);
        mesh.bind();
        mesh.upload(data);
        VertexBuffer.unbind();
    }

    /**
     * A skirt down one edge (p to q, at the cover's heights there) toward neighbour n: none toward another covered cell
     * (the sheet already joins it) or a drop under {@link #SKIRT} blocks; {@link #EDGE_DROP} at the grid's edge or over
     * land not yet loaded.
     */
    private static void skirt(BufferBuilder b, SightGrid g, int n, int floor, float px, float py, float pz,
                              float qx, float qy, float qz) {
        if (n >= 0 && g.state(n) != SightGrid.SEEN && g.top(n) > floor) return;
        float high = Math.min(py, qy);
        float low = n < 0 || g.top(n) <= floor ? high - EDGE_DROP : g.top(n) + LIP;
        if (high - low < SKIRT) return;
        quad(b, px, low, pz, px, py, pz, qx, qy, qz, qx, low, qz);
    }

    private static void quad(BufferBuilder b, float ax, float ay, float az, float bx, float by, float bz,
                             float cx, float cy, float cz, float dx, float dy, float dz) {
        int a = COLOR >>> 24, r = COLOR >> 16 & 0xFF, gr = COLOR >> 8 & 0xFF, bl = COLOR & 0xFF;
        b.addVertex(ax, ay, az).setColor(r, gr, bl, a);
        b.addVertex(bx, by, bz).setColor(r, gr, bl, a);
        b.addVertex(cx, cy, cz).setColor(r, gr, bl, a);
        b.addVertex(dx, dy, dz).setColor(r, gr, bl, a);
    }

    @SubscribeEvent
    public static void onStage(RenderLevelStageEvent e) {
        SightGrid g = grid;
        if (g == null || mesh == null || e.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        Vec3 cam = e.getCamera().getPosition();
        Matrix4f view = new Matrix4f(e.getModelViewMatrix())
                .translate((float) (g.originX - cam.x), (float) -cam.y, (float) (g.originZ - cam.z));
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        mesh.bind();
        mesh.drawWithShader(view, e.getProjectionMatrix(), GameRenderer.getPositionColorShader());
        VertexBuffer.unbind();
        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
    }
}
