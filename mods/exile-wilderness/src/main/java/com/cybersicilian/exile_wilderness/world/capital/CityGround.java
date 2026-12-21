package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.city.CityGrid;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityPlan.Building;
import com.cybersicilian.exile_wilderness.city.CityStyle;
import com.cybersicilian.exile_wilderness.city.Rect;
import com.cybersicilian.exile_wilderness.city.Side;
import com.cybersicilian.exile_wilderness.city.Terraces;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The capital's ground: inside the wall the land is levelled to the city's ground (cut down, or filled up on its own
 * footing) and paved by what each cell is (avenue, lane, plaza, yard); past the wall it eases back into the land over
 * a skirt. Then the street lamps, and the seat's plaza features (a well, a brazier, a sundial).
 *
 * <p>In a terraced city (#2264) each cell is levelled to its own terrace's height ({@link CityGrid#height}): a terrace
 * is filled up on its own footing, its edge is a retaining wall of the city's wall stone with a parapet on top
 * ({@link CityGrid#LEDGE}), and where a street climbs from one terrace to the next it is paved with stairs, a block a
 * cell, facing up the climb (ground key {@code stair}, stone brick stairs by default).
 */
final class CityGround {
    /** How deep the fill under the levelled city may reach before it stops (a ravine stays a ravine below). */
    private static final int FILL = 20;

    private CityGround() {
    }

    static void lay(CityCanvas c, CityPlan plan) {
        lay(c, plan, true);
    }

    /**
     * {@code skirt}: whether the levelled ground eases back into the land past the wall. A city laid on ground made
     * for it (a sea-stack's top, a cavern's floor; {@link Capitals#lay}) has none: the land there is not its to move.
     */
    static void lay(CityCanvas c, CityPlan plan, boolean skirt) {
        CityStyle s = plan.style();
        CityGrid g = plan.grid();
        Map<String, String> gr = s.ground();
        BlockState dirt = Blocks.DIRT.defaultBlockState();
        BlockState stone = Blocks.STONE.defaultBlockState();
        int[] cols = c.columns();
        int w = cols[2] - cols[0] + 1;
        int d = cols[3] - cols[1] + 1;
        // Read the land before changing any of it: these heightmaps follow every block set in this chunk.
        int[] top = new int[w * d];
        int[] surf = new int[w * d];
        BlockState[] cover = new BlockState[w * d];
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < d; j++) {
                BlockPos p = c.world(cols[0] + i, 0, cols[1] + j);
                int floor = c.level.getHeight(Heightmap.Types.OCEAN_FLOOR, p.getX(), p.getZ());
                top[i * d + j] = floor - 1 - c.origin.getY();
                surf[i * d + j] = c.level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) - c.origin.getY();
                cover[i * d + j] = c.level.getBlockState(p.atY(floor - 1));
            }
        }
        int reach = s.radius() + CapitalStructure.SKIRT;
        for (int i = 0; i < w; i++) {
            for (int j = 0; j < d; j++) {
                int x = cols[0] + i;
                int z = cols[1] + j;
                int k = i * d + j;
                byte v = g.get(x, z);
                double out = s.dist(x, z) - s.wallRadius();
                if (v == CityGrid.OUTSIDE) {
                    if (skirt && landing(c, g, gr, x, z, top[k], surf[k], dirt, stone)) {
                        continue;
                    }
                    if (skirt && out <= CapitalStructure.SKIRT + (s.radius() - s.wallRadius()) && Math.max(Math.abs(x), Math.abs(z)) <= reach) {
                        skirt(c, x, z, top[k], surf[k], cover[k], Math.min(1.0, out / (CapitalStructure.SKIRT + 2.0)), dirt);
                    }
                    continue;
                }
                // Level: cut the land and any water above the cell's ground (its terrace's), fill below it; a
                // terrace's retaining wall is laid in the wall's stone all the way down.
                int h = g.height(x, z);
                for (int y = h; y < Math.max(surf[k], h + 1); y++) {
                    c.set(x, y, z, CityCanvas.AIR);
                }
                BlockState ledge = v == CityGrid.LEDGE ? CityCanvas.vary(gr.get("wall"), x, z, Blocks.STONE_BRICKS.defaultBlockState()) : null;
                for (int y = h - 2; y >= Math.max(top[k] + 1, -FILL); y--) {
                    c.set(x, y, z, ledge != null ? ledge : y < h - 4 ? stone : dirt);
                }
                Side up = CityGrid.street(v) ? Terraces.ascent(g, x, z) : null;
                // A course of contrasting pavers echoes the interval between merlons.
                if (c.section != null && v == CityGrid.AVENUE && up == null && ledge == null
                        && Math.floorMod(x + z, 2*c.section.spacing) == 0) v = CityGrid.PLAZA;
                c.set(x, h - 1, z, ledge != null ? ledge : up != null ? CityCanvas.facing(stair(gr), up) : paving(s, gr, v, x, z, out > 0));
                if (ledge != null) {
                    c.set(x, h, z, CityCanvas.first(gr.get("wall_top"), Blocks.COBBLESTONE_WALL.defaultBlockState()));
                } else if (v == CityGrid.OPEN && Blocks.GRASS_BLOCK.defaultBlockState().equals(c.get(x, h - 1, z))) {
                    scatter(c, x, h, z);
                }
            }
        }
        lamps(c, plan);
        features(c, plan);
    }

    /** What a cell is paved with; a wall, tower or building stands on its own foundation, laid by its mason. */
    private static BlockState paving(CityStyle s, Map<String, String> gr, byte v, int x, int z, boolean outside) {
        String key = switch (v) {
            case CityGrid.LANE -> "lane";
            case CityGrid.AVENUE, CityGrid.GATE -> outside ? "approach" : "avenue";
            case CityGrid.PLAZA -> "plaza";
            case CityGrid.WALL, CityGrid.TOWER -> "wall";
            default -> "yard";
        };
        return CityCanvas.vary(gr.get(key), x, z, Blocks.DIRT_PATH.defaultBlockState());
    }

    /** The stair a street climbs a terrace's edge by. */
    private static BlockState stair(Map<String, String> gr) {
        return CityCanvas.first(gr.get("stair"), Blocks.STONE_BRICK_STAIRS.defaultBlockState());
    }

    /** Past the wall: the levelled ground eases into the land, t from 0 at the wall's foot to 1 where the land is left. */
    private static void skirt(CityCanvas c, int x, int z, int top, int surf, BlockState cover, double t, BlockState dirt) {
        if (surf > top + 1) {
            return; // water: left as it is
        }
        int want = (int) Math.round(-1 + (top + 1) * t);
        BlockState skin = cover.isAir() || !cover.getFluidState().isEmpty() ? Blocks.GRASS_BLOCK.defaultBlockState() : cover;
        if (want > top) {
            for (int y = top + 1; y < want; y++) {
                c.set(x, y, z, dirt);
            }
            c.set(x, want, z, skin);
        } else if (want < top) {
            for (int y = want + 1; y <= top + 8 && y < surf + 8; y++) {
                c.set(x, y, z, CityCanvas.AIR);
            }
            c.set(x, want, z, skin);
        }
    }

    /** Extend an avenue over adjacent water, descending one block per column to the water line. */
    private static boolean landing(CityCanvas c, CityGrid g, Map<String, String> ground, int x, int z,
                                   int top, int surf, BlockState dirt, BlockState stone) {
        int r = g.r;
        int distance = Math.max(Math.abs(x), Math.abs(z)) - r;
        if (distance < 1 || distance > CapitalStructure.SKIRT || surf > 0 || surf - 1 < -1 - CapitalStructure.SKIRT) {
            return false;
        }
        int edgeX = Math.clamp(x, -r, r);
        int edgeZ = Math.clamp(z, -r, r);
        if (g.get(edgeX, edgeZ) != CityGrid.AVENUE || g.height(edgeX, edgeZ) != 0
                || !c.get(x, surf - 1, z).getFluidState().is(FluidTags.WATER)) {
            return false;
        }
        int height = Math.max(surf - 1, -1 - distance);
        for (int y = height + 1; y < surf; y++) c.set(x, y, z, CityCanvas.AIR);
        for (int y = height - 1; y > top && y >= -FILL; y--) {
            c.set(x, y, z, y < height - 3 ? stone : dirt);
        }
        c.set(x, height, z, CityCanvas.vary(ground.get("approach"), x, z, Blocks.DIRT_PATH.defaultBlockState()));
        return true;
    }

    /** A little grass and the odd flower on open ground; the same tufts whichever chunk draws them. */
    private static void scatter(CityCanvas c, int x, int y, int z) {
        int h = Math.floorMod(CityCanvas.hash(x * 7 + 3, z * 13 + 1), 64);
        BlockState s = h < 10 ? Blocks.SHORT_GRASS.defaultBlockState()
                : h == 10 ? Blocks.DANDELION.defaultBlockState()
                : h == 11 ? Blocks.POPPY.defaultBlockState()
                : h == 12 ? Blocks.CORNFLOWER.defaultBlockState() : null;
        c.set(x, y, z, s);
    }

    /** Street lamps: the palette's lamp post, or a lantern on a pole of the city's wood. */
    private static void lamps(CityCanvas c, CityPlan plan) {
        ResourceLocation palette = ResourceLocation.parse(plan.style().palette());
        BlockState pole = CityCanvas.first(plan.style().ground().get("lamp_pole"), Blocks.SPRUCE_FENCE.defaultBlockState());
        for (int[] l : plan.lamps()) {
            int y = plan.grid().height(l[0], l[1]);
            if (!c.inside(l[0], y, l[1])) {
                continue;
            }
            BlockState lamp = c.decor(palette, "lamp_post", null, c.rnd(l[0], 0, l[1]));
            if (lamp == null) {
                continue;
            }
            if (lamp.getBlock() instanceof LanternBlock) {
                c.set(l[0], y, l[1], pole);
                c.set(l[0], y + 1, l[1], pole);
                c.set(l[0], y + 2, l[1], CityCanvas.with(lamp, "hanging", "false"));
            } else {
                c.set(l[0], y, l[1], lamp);
            }
        }
    }

    /** The style's feature, twice, in the plaza before the seat's door. */
    private static void features(CityCanvas c, CityPlan plan) {
        Building seat = plan.buildings().get(0);
        Rect r = seat.rect();
        int z = r.z1() + 1 + Math.max(2, plan.style().layout().plaza() / 2);
        String kind = plan.style().ground().getOrDefault("feature", "well");
        for (int x : new int[] {r.x0() + 2, r.x1() - 2}) {
            if (plan.grid().get(x, z) == CityGrid.PLAZA && c.touches(new Rect(x - 2, z - 2, x + 2, z + 2))) {
                feature(c.lift(plan.grid().height(x, z)), plan.style(), kind, x, z);
            }
        }
    }

    private static void feature(CityCanvas c, CityStyle s, String kind, int x, int z) {
        BlockState rim = CityCanvas.first(s.ground().get("wall_top"), Blocks.COBBLESTONE_WALL.defaultBlockState());
        switch (kind) {
            case "brazier" -> {
                c.set(x, 0, z, Blocks.POLISHED_BLACKSTONE.defaultBlockState());
                c.set(x, 1, z, Blocks.SOUL_CAMPFIRE.defaultBlockState());
                for (int[] o : new int[][] {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}}) {
                    c.set(x + o[0], 0, z + o[1], Blocks.CHAIN.defaultBlockState());
                }
            }
            case "sundial" -> {
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        c.set(x + dx, 0, z + dz, Blocks.SMOOTH_STONE_SLAB.defaultBlockState());
                    }
                }
                c.set(x, 0, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
                c.set(x, 1, z, Blocks.LIGHTNING_ROD.defaultBlockState());
            }
            default -> { // a well
                BlockState post = CityCanvas.first(s.ground().get("lamp_pole"), Blocks.SPRUCE_FENCE.defaultBlockState());
                BlockState cap = CityCanvas.first(s.ground().get("tower"), Blocks.STONE_BRICKS.defaultBlockState());
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        boolean mid = dx == 0 && dz == 0;
                        c.set(x + dx, -1, z + dz, mid ? Blocks.WATER.defaultBlockState() : cap);
                        c.set(x + dx, -2, z + dz, mid ? Blocks.WATER.defaultBlockState() : cap);
                        c.set(x + dx, 0, z + dz, mid ? CityCanvas.AIR : rim);
                        c.set(x + dx, 3, z + dz, cap);
                    }
                }
                for (int dx : new int[] {-1, 1}) {
                    c.set(x + dx, 1, z, post);
                    c.set(x + dx, 2, z, post);
                }
                c.set(x, -3, z, cap);
            }
        }
    }
}
