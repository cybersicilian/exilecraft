package com.cybersicilian.exile_wilderness.world.capital;

import com.cybersicilian.exile_wilderness.city.CityGrid;
import com.cybersicilian.exile_wilderness.city.CityPlan;
import com.cybersicilian.exile_wilderness.city.CityPlan.Tower;
import com.cybersicilian.exile_wilderness.city.CityStyle;
import com.cybersicilian.exile_wilderness.city.Rect;
import com.cybersicilian.exile_wilderness.city.Side;
import java.util.Map;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The capital's wall: solid to its height with merlons on the outer face and the crown's banners on the inner,
 * gates cut through where the avenues leave (five high under a beam), and towers astride it, each hollow with floors,
 * a ladder, arrow slits, a door on the city side and a pointed roof.
 */
final class CityWalls {
    /** Gate openings are this high, under the beam. */
    static final int GATE_HIGH = 5;
    /** Tower storeys are this high. */
    static final int STOREY = 5;

    private CityWalls() {
    }

    static void raise(CityCanvas c, CityPlan plan) {
        CityStyle s = plan.style();
        CityGrid g = plan.grid();
        Map<String, String> gr = s.ground();
        int h = s.walls().height();
        BlockState top = CityCanvas.first(gr.get("wall_top"), Blocks.STONE_BRICK_WALL.defaultBlockState());
        BlockState beam = CityCanvas.first(gr.get("gate_beam"), Blocks.SPRUCE_LOG.defaultBlockState());
        BlockState banner = CityCanvas.first(gr.get("banner"), null);
        int[] cols = c.columns();
        for (int x = cols[0]; x <= cols[2]; x++) {
            for (int z = cols[1]; z <= cols[3]; z++) {
                byte v = g.get(x, z);
                if (v != CityGrid.WALL && v != CityGrid.GATE) {
                    continue;
                }
                boolean outer = false;
                Side inward = null;
                for (Side sd : Side.values()) {
                    byte n = g.get(x + sd.dx, z + sd.dz);
                    outer |= n == CityGrid.OUTSIDE;
                    if (n != CityGrid.OUTSIDE && n != CityGrid.WALL && n != CityGrid.TOWER && n != CityGrid.GATE && n != CityGrid.BUILDING) {
                        inward = sd;
                    }
                }
                for (int y = 0; y < h; y++) {
                    boolean gap = v == CityGrid.GATE && y < GATE_HIGH;
                    c.set(x, y, z, gap ? CityCanvas.AIR : v == CityGrid.GATE && y == GATE_HIGH ? beam : CityCanvas.vary(gr.get("wall"), x, z * 31 + y, top));
                }
                if (outer && (c.section == null ? ((x + z) & 1) == 0 : Math.floorMod(x+z, c.section.spacing) < 2)) {
                    c.set(x, h, z, top);
                }
                if (banner != null && inward != null && v == CityGrid.WALL && Math.floorMod(CityCanvas.hash(x, z), 13) == 0) {
                    c.set(x + inward.dx, h - 3, z + inward.dz, CityCanvas.facing(banner, inward));
                }
            }
        }
        for (Tower t : plan.towers()) {
            if (c.touches(t.rect().grow(1))) {
                tower(c, s, t);
            }
        }
    }

    private static void tower(CityCanvas c, CityStyle s, Tower t) {
        Map<String, String> gr = s.ground();
        BlockState stone = CityCanvas.first(gr.get("tower"), Blocks.STONE_BRICKS.defaultBlockState());
        BlockState roof = CityCanvas.first(gr.get("tower_roof"), null);
        Rect r = t.rect();
        int th = t.height();
        int half = t.size() / 2;
        Side in = Side.toward(-t.x(), -t.z());
        int doorX = t.x() + in.dx * half;
        int doorZ = t.z() + in.dz * half;
        int ladderX = t.x() - in.dx * (half - 1);
        int ladderZ = t.z() - in.dz * (half - 1);
        BlockState ladder = CityCanvas.facing(Blocks.LADDER.defaultBlockState(), in);
        for (int x = r.x0(); x <= r.x1(); x++) {
            for (int z = r.z0(); z <= r.z1(); z++) {
                boolean wall = r.edge(x, z);
                boolean mid = x == t.x() || z == t.z();
                for (int y = -1; y < th; y++) {
                    BlockState b;
                    if (wall) {
                        boolean door = x == doorX && z == doorZ && (y == 0 || y == 1);
                        boolean slit = mid && !door && y > 2 && y % STOREY == 2;
                        b = door ? CityCanvas.with(CityCanvas.facing(Blocks.SPRUCE_DOOR.defaultBlockState(),
                                in.opposite()), "half", y == 0 ? "lower" : "upper") : slit ? CityCanvas.AIR : stone;
                    } else if (x == ladderX && z == ladderZ && y >= 0) {
                        b = ladder;
                    } else {
                        b = y == -1 || y % STOREY == STOREY - 1 || y == th - 1 ? stone : CityCanvas.AIR;
                    }
                    c.set(x, y, z, b);
                }
            }
        }
        if (roof != null && c.section != null) {
            CityRoofs.cover(c, r.grow(1), th - 1, in, c.section, CityCanvas.first(gr.get("wall"), stone), stone);
        } else if (roof != null) {
            c.pyramid(r.grow(1), th - 1, roof, stone);
        } else {
            for (int x = r.x0(); x <= r.x1(); x++) {
                for (int z = r.z0(); z <= r.z1(); z++) {
                    if (r.edge(x, z) && ((x + z) & 1) == 0) {
                        c.set(x, th, z, stone);
                    }
                }
            }
        }
    }
}
