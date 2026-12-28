package com.cybersicilian.exile_core.world.rewrite;

import com.cybersicilian.exile_core.world.structure.PieceView;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * A multiblock a station rule puts in place of a cut station (Ian, 2026-12-05: structures build the pack's stations
 * as multiblocks, and where one doesn't fit, the building is reworked around it; docs/plans/multiblock-upgrades.md).
 * Written with the station's front to the south, its cell {@code [0, 0, 0]} being where the station stood:
 * <pre>{ "name": "bloomery", "support": true,
 *   "cells": [ { "at": [0, 0, 0], "block": "exile_core:blast_furnace[facing=south]" },
 *              { "at": [0, 1, 0], "block": "air" },
 *              { "at": [-1, 1, 0], "block": "minecraft:{material}" } ] }</pre>
 * Blocks take the rule's placeholders ({@code {wood}}, {@code {material}}) and state properties. The stamp turns to
 * each of the four sides, the station's own facing first, and takes the turn that disturbs the building least: open
 * air costs nothing, a void cell (terrain) little, a solid block more. A turn is refused where a cell leaves the
 * piece's box or would take a guarded block (a container, a spawner, a door, another station). {@code support} fills
 * the floor under ground-level cells that stand on air with the block under the station. When no turn fits, the rule
 * falls back to its next stamp, then to its single blocks.
 *
 * <p>Only a work place takes a stamp ({@link #workPlace}). The template census (#2418, docs/structure-rewrites.md)
 * found 45% of vanilla stations in structures are decor: runs of the same block used as building material, blocks hung
 * from walls and ceilings or set on posts, blocks with no open face. Those get the rule's single block. A turn that
 * would carve more than {@code max_cost} (default 8: two solid blocks) is refused, so a stamp reworks a room, never
 * tears through a building.
 *
 * <p>Tuned from the census (#2418): a full block laid over a full block (bricks into a wall, a bookshelf into the
 * wall behind) is masonry and costs 1, since the wall stays a wall; carving a solid block to air or putting a part
 * over a non-full block still costs 4. {@code absorbs} names the stations of the same room a stamp may build over
 * (a kitchen's run of furnaces and smokers becomes one counter): such a cell costs nothing, and the station it takes
 * is claimed, so no later rule rewrites it.
 */
record Stamp(String name, List<Cell> cells, boolean support, int maxCost, BlockMatch absorbs, int aisleHeight) {
    record Cell(int dx, int dy, int dz, String block) {}

    private static final int COST_VOID = 1, COST_MASONRY = 1, COST_SOLID = 4, DEFAULT_MAX_COST = 8;
    private static final Direction[] SIDES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    static Stamp parse(JsonObject json) {
        List<Cell> cells = new ArrayList<>();
        boolean origin = false;
        for (JsonElement e : GsonHelper.getAsJsonArray(json, "cells")) {
            JsonObject c = e.getAsJsonObject();
            var at = GsonHelper.getAsJsonArray(c, "at");
            Cell cell = new Cell(at.get(0).getAsInt(), at.get(1).getAsInt(), at.get(2).getAsInt(), GsonHelper.getAsString(c, "block"));
            origin |= cell.dx() == 0 && cell.dy() == 0 && cell.dz() == 0;
            cells.add(cell);
        }
        if (!origin) throw new IllegalArgumentException("stamp needs a cell at [0, 0, 0], where the station stood");
        return new Stamp(GsonHelper.getAsString(json, "name", "stamp"), List.copyOf(cells), GsonHelper.getAsBoolean(json, "support", true),
                GsonHelper.getAsInt(json, "max_cost", DEFAULT_MAX_COST),
                json.has("absorbs") ? BlockMatch.parse(json.get("absorbs")) : BlockMatch.NONE,
                Math.clamp(GsonHelper.getAsInt(json, "aisle_height", 0), 0, 4));
    }

    /**
     * Places the stamp for the station at index {@code i}; false (and nothing changed) when a block it names is not
     * registered or no turn fits. {@code guarded} names blocks a stamp never takes.
     */
    boolean place(PieceView piece, int i, Rule.Fills fills, Predicate<BlockState> guarded) {
        Map<Cell, BlockState> states = new LinkedHashMap<>();
        for (Cell c : cells) {
            Optional<BlockState> s = state(c.block(), fills);
            if (s.isEmpty()) return false;
            states.put(c, s.get());
        }
        BlockPos origin = piece.pos(i);
        if (!workPlace(piece, origin, piece.world(i))) return false;
        int first = turnsOf(piece.world(i));
        int best = -1, bestCost = Integer.MAX_VALUE, bestAccess = -1;
        for (int k = 0; k < 4; k++) {
            int turns = (first + k) % 4;
            int cost = cost(piece, origin, turns, guarded, states);
            if (cost < 0 || cost > maxCost) continue;
            int access = access(piece, origin, turns);
            if (access > bestAccess || access == bestAccess && cost < bestCost) {
                best = turns;
                bestCost = cost;
                bestAccess = access;
            }
        }
        if (best < 0) return false;
        Rotation rot = rotation(best);
        BlockState floor = support ? piece.worldAt(origin.below()) : null;
        for (Map.Entry<Cell, BlockState> e : states.entrySet()) {
            BlockPos p = at(origin, e.getKey(), best);
            piece.fill(p, e.getValue().rotate(rot));
            if (floor != null && !floor.isAir() && e.getKey().dy() == 0 && !p.equals(origin)) {
                BlockPos under = p.below();
                BlockState u = piece.worldAt(under);
                if (piece.inside(under) && (u == null || u.isAir()) && !isCell(under, origin, best)) piece.fill(under, floor);
            }
        }
        return true;
    }

    /**
     * Whether the station stands where someone would work at it, by the census's tests: it stands on a floor (not air,
     * stairs, a wall or a fence), has an open side, and is not one of a run of the same block (building material).
     * A station at the bottom of its piece stands on terrain and passes.
     */
    static boolean workPlace(PieceView piece, BlockPos origin, BlockState station) {
        BlockState under = piece.worldAt(origin.below());
        if (under != null && (under.isAir() || under.is(BlockTags.STAIRS) || under.is(BlockTags.WALLS)
                || under.is(BlockTags.FENCES) || under.is(BlockTags.SLABS))) return false;
        boolean open = false;
        int same = 0;
        for (Direction d : SIDES) {
            BlockState n = piece.worldAt(origin.relative(d));
            if (n == null) continue;
            if (n.isAir()) open = true;
            else if (n.is(station.getBlock())) same++;
        }
        return open && same < 2;
    }

    /** Prefer a visible, walkable working side. Never carve another cell to get it. */
    private int access(PieceView piece, BlockPos origin, int turns) {
        if (aisleHeight == 0) return 0;
        int score = 0;
        for (Cell c : cells) {
            if (c.dy() != 0 || c.dz() != 0) continue;
            BlockPos front = at(origin, new Cell(c.dx(), 0, 1, ""), turns);
            BlockState floor = piece.worldAt(front.below());
            if (floor != null && (floor.isAir() || !floor.getFluidState().isEmpty())) continue;
            boolean free = true;
            for (int i = 0; i < aisleHeight; i++) {
                BlockPos here = front.above(i);
                BlockState s = piece.worldAt(here);
                if (s == null || !s.isAir() || isCell(here, origin, turns)) { free = false; break; }
            }
            if (free) score += c.dx() == 0 ? cells.size() : 1;
        }
        return score;
    }

    /** What a turn would disturb, or -1 when it may not be used. */
    private int cost(PieceView piece, BlockPos origin, int turns, Predicate<BlockState> guarded, Map<Cell, BlockState> states) {
        int cost = 0;
        for (Map.Entry<Cell, BlockState> e : states.entrySet()) {
            Cell c = e.getKey();
            if (c.dx() == 0 && c.dy() == 0 && c.dz() == 0) continue;
            BlockPos p = at(origin, c, turns);
            if (!piece.inside(p)) return -1;
            int j = piece.index(p);
            if (j >= 0 && piece.done(j)) return -1;
            BlockState s = piece.worldAt(p);
            if (s == null) { cost += COST_VOID; continue; }
            if (s.isAir()) continue;
            if (j >= 0 && c.dy() == 0 && absorbs.test(s)) continue;
            if (guarded.test(s)) return -1;
            cost += s.canOcclude() && e.getValue().canOcclude() ? COST_MASONRY : COST_SOLID;
        }
        return cost;
    }

    private boolean isCell(BlockPos pos, BlockPos origin, int turns) {
        for (Cell c : cells) if (at(origin, c, turns).equals(pos)) return true;
        return false;
    }

    /** A cell's world position with the stamp turned {@code turns} quarter turns clockwise (as multiblock patterns turn). */
    static BlockPos at(BlockPos origin, Cell c, int turns) {
        int dx = c.dx(), dz = c.dz();
        for (int t = 0; t < turns; t++) { int x = dx; dx = -dz; dz = x; }
        return origin.offset(dx, c.dy(), dz);
    }

    /** Quarter turns from south to the way the station faces (south 0, west 1, north 2, east 3). */
    static int turnsOf(BlockState station) {
        Direction d = station.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
                ? station.getValue(BlockStateProperties.HORIZONTAL_FACING) : Direction.SOUTH;
        return switch (d) {
            case WEST -> 1;
            case NORTH -> 2;
            case EAST -> 3;
            default -> 0;
        };
    }

    private static Rotation rotation(int turns) {
        return switch (turns) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** {@code ns:block[key=value,...]} with placeholders filled; {@code air} is air. Empty when the block is unknown. */
    static Optional<BlockState> state(String text, Rule.Fills fills) {
        String id = text, props = "";
        int open = text.indexOf('[');
        if (open >= 0 && text.endsWith("]")) {
            id = text.substring(0, open);
            props = text.substring(open + 1, text.length() - 1);
        }
        if (id.equals("air") || id.equals("minecraft:air")) return Optional.of(Blocks.AIR.defaultBlockState());
        Optional<Block> block = fills.block(id);
        if (block.isEmpty()) return Optional.empty();
        BlockState s = block.get().defaultBlockState();
        if (!props.isEmpty()) {
            for (String kv : props.split(",")) {
                String[] parts = kv.split("=", 2);
                if (parts.length != 2) continue;
                Property<?> p = s.getBlock().getStateDefinition().getProperty(parts[0].trim());
                if (p != null) s = PieceView.set(s, p, parts[1].trim());
            }
        }
        return Optional.of(s);
    }
}
