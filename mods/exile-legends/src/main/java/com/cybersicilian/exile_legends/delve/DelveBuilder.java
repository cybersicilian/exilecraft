package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.Delve.Content;
import com.cybersicilian.exile.rules.story.delve.Delve.Room;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Cell;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Corridor;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Thing;
import com.cybersicilian.exile_legends.dead.CoffinBlockEntity;
import com.cybersicilian.exile_legends.dead.DeadInit;
import com.cybersicilian.exile_legends.dead.GraveBlock;
import com.cybersicilian.exile_legends.dead.HeadstoneBlockEntity;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/**
 * Lays one delve's interior into its empty plot (docs/emergent-dungeons.md § Calls 2, #1677, #2344): every room's box and
 * every corridor gets a shell in the palette of its shell and people ({@link DelvePalette}), weathered by its decay;
 * the room that holds a scar shows how the place fell; each content stands at its cell (headstones with the names of the
 * dead and their goods buried before them, the telling on a lectern, the lost heirloom's chest, the lair). Walls go
 * down first and air after, so no shell closes another room. Deterministic: every choice is a hash of the site and
 * the cell, never a shared random.
 *
 * <p>Blocks are set without neighbour or shape updates ({@link #FLAGS}) and only inside the plot, so building never
 * touches a chunk outside it. Nothing placed falls or flows out: water lies in a dent with clay under it, and gravel
 * only ever rests on a floor.
 */
public final class DelveBuilder {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final String TITLE = "What happened here";
    private static final String AUTHOR = "Unknown";
    /** About what one written-book page shows. */
    private static final int PAGE_CHARS = 240;
    private static final int MAX_PAGES = 100;
    private static final int SHELL = 1, DRESS = 2, SCAR = 3, NEST = 4, LIGHT = 5, PLOT = 6;

    /** How a decay shows: chances per cell of earth breaking in, moss, cracks, rubble, moss carpet, cobweb, roots. */
    private record Weathering(double earth, double moss, double crack, double rubble, double carpet, double web,
                              double roots, int fewerLights, int candles) {
        static Weathering of(Delve.Decay d) {
            return switch (d) {
                case FRESH -> new Weathering(0, 0, 0.02, 0, 0, 0, 0, 0, 2);
                case WORN -> new Weathering(0, 0.05, 0.10, 0.01, 0.01, 0.01, 0, 0, 2);
                case OLD -> new Weathering(0.02, 0.12, 0.18, 0.03, 0.03, 0.04, 0, 1, 1);
                case ANCIENT -> new Weathering(0.08, 0.22, 0.25, 0.06, 0.08, 0.06, 0.04, 2, 0);
            };
        }
    }

    private enum Part { FLOOR, WALL, UPPER, CEILING }

    private final ServerLevel level;
    private final BlockPos origin;
    private final DelvePlanned planned;
    private final DelveLayout layout;
    private final DelvePalette palette;
    private final Weathering weathering;
    private final long seed;
    /** Floor cells kept clear: the entrance, every content's cell, and the doorways. */
    private final Set<Cell> reserved = new HashSet<>();
    /** While a plot grows (#2328): the rooms and corridor floor cells that stood before, and whether they are spared. */
    private final List<Box> stood = new ArrayList<>();
    private final Set<Cell> walked = new HashSet<>();
    private boolean sparing;

    private DelveBuilder(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout) {
        this.level = level;
        this.origin = origin;
        this.planned = planned;
        this.layout = layout;
        Delve d = planned.delve();
        this.palette = DelvePalette.of(d.shell(), d.style());
        this.weathering = Weathering.of(d.decay());
        this.seed = planned.site();
    }

    /** Lays the delve {@code planned} into the plot whose (0, 0, 0) is {@code origin}, cells as {@code layout} gives. */
    public static void build(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout) {
        new DelveBuilder(level, origin, planned, layout).run();
    }

    /**
     * Brings a built plot up to a plan that grew (#2328, {@code DelveChange.Kind.GREW}): lays only the rooms in
     * {@code rooms} (ids in the new plan) with the corridors that reach them, and stands only {@code added} at their
     * cells. Nothing is set inside a room or corridor that was already there, so what players took stays taken and
     * what they left stays where it lies.
     */
    public static void grow(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout,
                            Set<Integer> rooms, List<Thing> added) {
        new DelveBuilder(level, origin, planned, layout).runGrown(rooms, added);
    }

    private void runGrown(Set<Integer> rooms, List<Thing> added) {
        List<Box> boxes = layout.rooms().stream().filter(b -> rooms.contains(b.room())).toList();
        List<Corridor> ways = layout.corridors().stream()
                .filter(c -> rooms.contains(c.from()) || rooms.contains(c.to())).toList();
        List<Thing> things = new ArrayList<>(added);
        for (Thing t : layout.things()) if (rooms.contains(t.room()) && !things.contains(t)) things.add(t);
        for (Box b : layout.rooms()) if (!rooms.contains(b.room())) stood.add(b);
        for (Corridor c : layout.corridors()) if (!ways.contains(c)) walked.addAll(c.path());
        reserve();
        sparing = true;
        for (Box b : boxes) roomShell(b);
        for (Corridor c : ways) corridorShell(c);
        for (Box b : boxes) carve(b);
        for (Corridor c : ways) carve(c);
        for (Corridor c : ways) stairs(c);
        for (Corridor c : ways) doors(c);
        for (Box b : boxes) dress(b);
        for (Thing t : things) if (rooms.contains(t.room())) scar(t);
        for (Box b : boxes) light(b);
        sparing = false;
        for (Thing t : things) place(t);
    }

    /** True for a cell of a room or corridor that stood before this growth: left as it is while {@link #sparing}. */
    private boolean spared(int x, int y, int z) {
        if (!sparing) return false;
        Cell c = new Cell(x, y, z);
        for (Box b : stood) if (b.contains(c)) return true;
        return walked.contains(c) || walked.contains(new Cell(x, y - 1, z));
    }

    private void run() {
        reserve();
        for (Box b : layout.rooms()) roomShell(b);
        for (Corridor c : layout.corridors()) corridorShell(c);
        for (Box b : layout.rooms()) carve(b);
        for (Corridor c : layout.corridors()) carve(c);
        for (Corridor c : layout.corridors()) stairs(c);
        for (Corridor c : layout.corridors()) doors(c);
        for (com.cybersicilian.exile.rules.story.delve.SetPiece.Placement p : layout.pieces()) setPiece(p);
        for (Box b : layout.rooms()) dress(b);
        for (Thing t : layout.things()) scar(t);
        for (Box b : layout.rooms()) light(b);
        for (Thing t : layout.things()) place(t);
        DelveHalls.build(level, origin, planned, layout);       // niches, traps, the way back (Halls)
        DelveRising.strongbox(level, origin, planned, layout);   // the trial chambers' vault, folded in
    }

    /**
     * Lays one hand-drawn set piece (#3241) into its room using {@link DelvePalette}. Reserved doorway, entrance and
     * plan-content cells are never blocked, and content role glyphs ({@code g h l b t ? @}) stay clear floor cells so
     * the plan's own history owns every grave, hoard, telling and beast (lore rule 4).
     */
    private void setPiece(com.cybersicilian.exile.rules.story.delve.SetPiece.Placement p) {
        List<List<String>> layers = p.layers();
        for (int dy = 0; dy < layers.size(); dy++) {
            List<String> rows = layers.get(dy);
            int y = p.y0() + dy;
            for (int dz = 0; dz < rows.size(); dz++) {
                String row = rows.get(dz);
                int z = p.z0() + dz;
                for (int dx = 0; dx < row.length(); dx++) {
                    char g = row.charAt(dx);
                    if (g == ' ') continue;
                    int x = p.x0() + dx;
                    Cell cell = new Cell(x, y, z);
                    Cell floorCell = new Cell(x, p.y0(), z);
                    if (reserved.contains(cell) || reserved.contains(floorCell)) continue;
                    switch (g) {
                        case '.', 'g', 'h', 'l', 'b', 't', '?', '@' -> air(x, y, z);
                        case 'x', '#' -> set(x, y, z, (dy == 0 ? palette.wall() : palette.upper()).defaultBlockState());
                        case 'p' -> set(x, y, z, palette.pillar().defaultBlockState());
                        case 'r' -> {
                            if (dy == 0) set(x, y, z, palette.rubble().defaultBlockState());
                        }
                        case 'c' -> set(x, y, z, DelvePalette.cracked(palette.wall()).defaultBlockState());
                        case 'm' -> set(x, y, z, DelvePalette.mossy(palette.wall()).defaultBlockState());
                        case 'w' -> {
                            if (dy == 0) {
                                set(x, y - 1, z, palette.floor().defaultBlockState());
                                set(x, y, z, Blocks.WATER.defaultBlockState());
                            } else {
                                air(x, y, z);
                            }
                        }
                        case '^' -> set(x, y, z, palette.stairs().defaultBlockState());
                        case '+' -> {
                            if (dy >= 2) set(x, y, z, palette.pillar().defaultBlockState());
                            else air(x, y, z);
                        }
                        case '_' -> {
                            if (dy == 0) set(x, y - 1, z, DelvePalette.cracked(palette.floor()).defaultBlockState());
                            air(x, y, z);
                        }
                        default -> { }
                    }
                }
            }
        }
    }

    private void reserve() {
        reserved.add(layout.entrance());
        for (Thing t : layout.things()) reserved.add(t.at());
        for (Corridor c : layout.corridors()) {
            if (c.path().isEmpty()) continue;
            doorway(c.path().get(0));
            doorway(c.path().get(c.path().size() - 1));
        }
    }

    private void doorway(Cell end) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) reserved.add(new Cell(end.x() + dx, end.y(), end.z() + dz));
        }
    }

    /** A room's floor, ceiling and four walls, one block outside its box. */
    private void roomShell(Box b) {
        int x0 = b.min().x() - 1, x1 = b.max().x() + 1, z0 = b.min().z() - 1, z1 = b.max().z() + 1;
        int floor = b.min().y() - 1, ceiling = b.max().y() + 1;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                set(x, floor, z, shell(Part.FLOOR, x, floor, z));
                set(x, ceiling, z, shell(Part.CEILING, x, ceiling, z));
                if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                boolean rib = palette.ribbed() && rib(b, x, z);
                for (int y = b.min().y(); y <= b.max().y(); y++) {
                    set(x, y, z, rib ? palette.pillar().defaultBlockState()
                            : shell(y == b.min().y() ? Part.WALL : Part.UPPER, x, y, z));
                }
            }
        }
    }

    /** Whether a wall column is a rib: the corners, and every fourth block along each wall. */
    private static boolean rib(Box b, int x, int z) {
        boolean xWall = x < b.min().x() || x > b.max().x(), zWall = z < b.min().z() || z > b.max().z();
        if (xWall && zWall) return true;
        int along = xWall ? z - b.min().z() : x - b.min().x();
        return along > 0 && along % 4 == 0;
    }

    /** A corridor's floor, walls and ceiling round each cell walked, high enough over a stair to climb it. */
    private void corridorShell(Corridor c) {
        List<Cell> path = c.path();
        for (int i = 0; i < path.size(); i++) {
            Cell p = path.get(i);
            int top = top(path, i);
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int x = p.x() + dx, z = p.z() + dz;
                    for (int y = p.y() - 1; y <= top; y++) {
                        Part part = y == p.y() - 1 ? Part.FLOOR : y == top ? Part.CEILING : Part.WALL;
                        set(x, y, z, shell(part, x, y, z));
                    }
                }
            }
        }
    }

    /** The ceiling over a corridor cell: two blocks of air over the highest of it and its neighbours. */
    private static int top(List<Cell> path, int i) {
        int y = path.get(i).y();
        if (i > 0) y = Math.max(y, path.get(i - 1).y());
        if (i < path.size() - 1) y = Math.max(y, path.get(i + 1).y());
        return y + 2;
    }

    private void carve(Box b) {
        for (int x = b.min().x(); x <= b.max().x(); x++) {
            for (int y = b.min().y(); y <= b.max().y(); y++) {
                for (int z = b.min().z(); z <= b.max().z(); z++) air(x, y, z);
            }
        }
    }

    private void carve(Corridor c) {
        List<Cell> path = c.path();
        for (int i = 0; i < path.size(); i++) {
            Cell p = path.get(i);
            int top = top(path, i);
            for (int y = p.y(); y < top; y++) air(p.x(), y, p.z());
        }
    }

    /**
     * A door where a corridor passes through a room's wall, so the room closes and reads as its kind (#3212): with every
     * corridor open, a delve flooded as one space and no room in it read as anything. Only a corridor's two ends are
     * looked at, so one that runs along a wall gets no row of doors.
     */
    private void doors(Corridor c) {
        List<Cell> path = c.path();
        for (int i = 0; i < path.size(); i++) {
            if (i > 1 && i < path.size() - 2) continue;
            Cell p = path.get(i);
            for (Box b : layout.rooms()) {
                Direction side = wallSide(b, p);
                if (side == null) continue;
                if (!level.getBlockState(pos(p.x(), p.y(), p.z())).isAir() || !level.getBlockState(pos(p.x(), p.y() + 1, p.z())).isAir()
                        || level.getBlockState(pos(p.x(), p.y() - 1, p.z())).isAir()) break;
                BlockState door = Blocks.SPRUCE_DOOR.defaultBlockState().setValue(DoorBlock.FACING, side);
                set(p.x(), p.y(), p.z(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
                set(p.x(), p.y() + 1, p.z(), door.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
                break;
            }
        }
    }

    /** The side of {@code b} whose wall {@code p} stands in (one block outside the box, beside it), or null. */
    private static Direction wallSide(Box b, Cell p) {
        if (p.y() < b.min().y() || p.y() + 1 > b.max().y()) return null;
        boolean inX = p.x() >= b.min().x() && p.x() <= b.max().x(), inZ = p.z() >= b.min().z() && p.z() <= b.max().z();
        if (inZ && p.x() == b.min().x() - 1) return Direction.WEST;
        if (inZ && p.x() == b.max().x() + 1) return Direction.EAST;
        if (inX && p.z() == b.min().z() - 1) return Direction.NORTH;
        if (inX && p.z() == b.max().z() + 1) return Direction.SOUTH;
        return null;
    }

    /** Where a corridor steps up or down, a stair in the higher cell's floor, facing the climb. */
    private void stairs(Corridor c) {
        List<Cell> path = c.path();
        for (int i = 1; i < path.size(); i++) {
            Cell a = path.get(i - 1), b = path.get(i);
            if (a.y() == b.y()) continue;
            Cell lo = a.y() < b.y() ? a : b, hi = a.y() < b.y() ? b : a;
            Optional<Direction> up = toward(lo, hi);
            if (up.isEmpty()) continue;
            BlockState stair = palette.stairs().defaultBlockState();
            if (stair.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
                stair = stair.setValue(BlockStateProperties.HORIZONTAL_FACING, up.get());
            }
            set(hi.x(), lo.y(), hi.z(), stair);
        }
    }

    private static Optional<Direction> toward(Cell from, Cell to) {
        int dx = to.x() - from.x(), dz = to.z() - from.z();
        if (dx == 0 && dz == 0) return Optional.empty();
        if (Math.abs(dx) >= Math.abs(dz)) return Optional.of(dx > 0 ? Direction.EAST : Direction.WEST);
        return Optional.of(dz > 0 ? Direction.SOUTH : Direction.NORTH);
    }

    /** A shell block, weathered by the delve's decay. */
    private BlockState shell(Part part, int x, int y, int z) {
        Block base = switch (part) {
            case FLOOR -> palette.floor();
            case WALL -> palette.wall();
            case UPPER -> palette.upper();
            case CEILING -> palette.ceiling();
        };
        Weathering w = weathering;
        double r = roll(x, y, z, SHELL);
        if (r < w.earth()) return (part == Part.FLOOR ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT).defaultBlockState();
        r -= w.earth();
        if (r < w.moss()) return DelvePalette.mossy(base).defaultBlockState();
        r -= w.moss();
        if (r < w.crack()) return DelvePalette.cracked(base).defaultBlockState();
        return base.defaultBlockState();
    }

    /** The years on a room: rubble and moss on its floor, cobwebs and roots under its ceiling. */
    private void dress(Box b) {
        Weathering w = weathering;
        int y = b.min().y(), top = b.max().y();
        for (int x = b.min().x(); x <= b.max().x(); x++) {
            for (int z = b.min().z(); z <= b.max().z(); z++) {
                if (!reserved.contains(new Cell(x, y, z))) {
                    double r = roll(x, y, z, DRESS);
                    if (r < w.rubble()) set(x, y, z, palette.rubble().defaultBlockState());
                    else if (r < w.rubble() + w.carpet()) set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
                }
                if (top < y + 2) continue;   // never at head height
                double r = roll(x, top, z, DRESS);
                if (r < w.web()) set(x, top, z, Blocks.COBWEB.defaultBlockState());
                else if (r < w.web() + w.roots()) set(x, top, z, Blocks.HANGING_ROOTS.defaultBlockState());
            }
        }
    }

    /** How the place fell, shown in the room that holds the scar, and a mark at the scar's own cell. */
    private void scar(Thing t) {
        if (!(content(t).orElse(null) instanceof Content.Scar s)) return;
        Optional<Box> box = layout.box(t.room());
        if (box.isEmpty()) return;
        Box b = box.get();
        Cell at = t.at();
        switch (s.wound()) {
            case BURNT -> {
                floorPatches(b, 21, 0.18, Blocks.BLACKSTONE, 0.05, Blocks.COAL_BLOCK);
                wallPatches(b, 0.18, Blocks.BLACKSTONE, Blocks.SMOOTH_BASALT);
                set(at.x(), at.y(), at.z(), Blocks.CAMPFIRE.defaultBlockState()
                        .setValue(BlockStateProperties.LIT, false));
            }
            case RAVAGED -> {
                Block cracked = DelvePalette.cracked(palette.wall());
                wallPatches(b, 0.25, cracked, cracked);
                litter(b, 0.15, palette.rubble(), Blocks.GRAVEL);
                set(at.x(), at.y(), at.z(), palette.rubble().defaultBlockState());
            }
            case FLOOD -> {
                floorPatches(b, 22, 0.14, Blocks.CLAY, 0.10, Blocks.MUD);
                dents(b, 0.10, Blocks.WATER, Blocks.CLAY);
                dent(at.x(), at.y(), at.z(), Blocks.WATER, Blocks.CLAY);
            }
            case PLAGUE -> {
                floorPatches(b, 23, 0.12, Blocks.BONE_BLOCK, 0, Blocks.BONE_BLOCK);
                dents(b, 0.04, Blocks.AIR, Blocks.BONE_BLOCK);
                set(at.x(), at.y(), at.z(), skull(at, NEST));
            }
            case STARFALL -> {
                floorPatches(b, 24, 0.10, Blocks.OBSIDIAN, 0.03, Blocks.CRYING_OBSIDIAN);
                floorPatches(b, 25, 0.04, Blocks.MAGMA_BLOCK, 0, Blocks.MAGMA_BLOCK);
                wallPatches(b, 0.08, Blocks.OBSIDIAN, Blocks.OBSIDIAN);
                set(at.x(), at.y() - 1, at.z(), Blocks.CRYING_OBSIDIAN.defaultBlockState());
            }
            case ABANDONED -> {
                webs(b, 0.06);
                set(at.x(), at.y(), at.z(), Blocks.COBWEB.defaultBlockState());
            }
            case CLEARED -> { }   // cleared out: nothing left to show but the empty room
        }
    }

    /** Floor blocks swapped, a chance {@code p} of {@code a} and {@code q} of {@code b}; never under a kept cell. */
    private void floorPatches(Box box, int salt, double p, Block a, double q, Block b) {
        int y = box.min().y() - 1;
        for (int x = box.min().x(); x <= box.max().x(); x++) {
            for (int z = box.min().z(); z <= box.max().z(); z++) {
                if (reserved.contains(new Cell(x, y + 1, z))) continue;
                double r = roll(x, y, z, SCAR + salt);
                if (r < p) set(x, y, z, a.defaultBlockState());
                else if (r < p + q) set(x, y, z, b.defaultBlockState());
            }
        }
    }

    /** Things lying on the floor, half {@code a} and half {@code b}. */
    private void litter(Box box, double p, Block a, Block b) {
        int y = box.min().y();
        for (int x = box.min().x(); x <= box.max().x(); x++) {
            for (int z = box.min().z(); z <= box.max().z(); z++) {
                if (reserved.contains(new Cell(x, y, z))) continue;
                double r = roll(x, y, z, SCAR);
                if (r < p) set(x, y, z, (r < p / 2 ? a : b).defaultBlockState());
            }
        }
    }

    /** Dents in the floor: the floor block becomes {@code fill} (water, or air for a pit) over a block of {@code bed}. */
    private void dents(Box box, double p, Block fill, Block bed) {
        int y = box.min().y();
        for (int x = box.min().x(); x <= box.max().x(); x++) {
            for (int z = box.min().z(); z <= box.max().z(); z++) {
                if (reserved.contains(new Cell(x, y, z))) continue;
                if (roll(x, y - 1, z, SCAR + 7) < p) dent(x, y, z, fill, bed);
            }
        }
    }

    /** One dent under the floor cell (x, y, z): its floor sunk a block, held by {@code bed} so nothing runs out. */
    private void dent(int x, int y, int z, Block fill, Block bed) {
        air(x, y, z);
        set(x, y - 2, z, bed.defaultBlockState());
        set(x, y - 1, z, fill.defaultBlockState());
    }

    /** The lowest two courses of a room's walls patched, half {@code a} and half {@code b}; doorways stay open. */
    private void wallPatches(Box box, double p, Block a, Block b) {
        int x0 = box.min().x() - 1, x1 = box.max().x() + 1, z0 = box.min().z() - 1, z1 = box.max().z() + 1;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                if (x != x0 && x != x1 && z != z0 && z != z1) continue;
                for (int y = box.min().y(); y <= Math.min(box.max().y(), box.min().y() + 1); y++) {
                    double r = roll(x, y, z, SCAR + 11);
                    if (r < p) solid(x, y, z, (r < p / 2 ? a : b).defaultBlockState());
                }
            }
        }
    }

    private void webs(Box b, double p) {
        int top = b.max().y();
        if (top < b.min().y() + 2) return;
        for (int x = b.min().x(); x <= b.max().x(); x++) {
            for (int z = b.min().z(); z <= b.max().z(); z++) {
                if (roll(x, top, z, SCAR + 13) < p) set(x, top, z, Blocks.COBWEB.defaultBlockState());
            }
        }
    }

    /** Soul lanterns hung down the room's middle, fewer the older it is; candles in the corners of the holy and dead. */
    private void light(Box b) {
        Optional<Room> room = planned.delve().room(b.room());
        int base = room.map(r -> r.size().ordinal() + 1).orElse(1);
        int n = Math.max(1, base - weathering.fewerLights());
        int len = b.max().z() - b.min().z() + 1, cx = (b.min().x() + b.max().x()) / 2;
        BlockState lantern = Blocks.SOUL_LANTERN.defaultBlockState().setValue(BlockStateProperties.HANGING, true);
        for (int i = 0; i < n; i++) {
            int z = b.min().z() + (i + 1) * len / (n + 1);
            int x = Math.max(b.min().x(), Math.min(b.max().x(), cx + (int) (roll(cx, b.max().y(), z, LIGHT) * 3) - 1));
            set(x, b.max().y(), z, lantern);
        }
        if (!candled(planned.delve().shell())) return;
        int[][] corners = {{b.min().x(), b.min().z()}, {b.max().x(), b.max().z()}, {b.max().x(), b.min().z()},
                {b.min().x(), b.max().z()}};
        int y = b.min().y();
        for (int i = 0; i < Math.min(weathering.candles(), corners.length); i++) {
            int x = corners[i][0], z = corners[i][1];
            BlockPos under = pos(x, y - 1, z);
            boolean held = level.getBlockState(under).isFaceSturdy(level, under, Direction.UP);
            if (!held || reserved.contains(new Cell(x, y, z))) continue;
            int count = 1 + (int) (roll(x, y, z, LIGHT) * 4);
            set(x, y, z, Blocks.CANDLE.defaultBlockState().setValue(BlockStateProperties.CANDLES, Math.min(4, count))
                    .setValue(BlockStateProperties.LIT, true));
        }
    }

    private static boolean candled(Delve.Shell shell) {
        return switch (shell) {
            case CRYPT, SHRINE, BARROW, VAULT, CLOISTER -> true;
            default -> false;
        };
    }

    private Optional<Content> content(Thing t) {
        return planned.delve().room(t.room())
                .filter(r -> t.index() >= 0 && t.index() < r.contents().size())
                .map(r -> r.contents().get(t.index()));
    }

    private void place(Thing t) {
        Optional<Content> content = content(t);
        Optional<Box> box = layout.box(t.room());
        if (content.isEmpty() || box.isEmpty()) return;
        Box b = box.get();
        switch (content.get()) {
            case Content.Grave grave -> grave(t.at(), b, grave);
            case Content.Telling telling -> telling(t.at(), b, telling);
            case Content.Lost lost -> lost(t.at(), b, lost);
            case Content.Lair lair -> lair(t.at(), b, lair);
            case Content.Scar scar -> { }   // dressed with its room (scar)
        }
    }

    /** A headstone carved with the dead's name, facing into the room, the turned earth of the grave before it. */
    private void grave(Cell at, Box b, Content.Grave grave) {
        Direction face = facing(at, b);
        BlockState stone = DeadInit.HEADSTONE.get().defaultBlockState().setValue(GraveBlock.FACING, face);
        if (!set(at.x(), at.y(), at.z(), stone)) return;
        Cell front = new Cell(at.x() + face.getStepX(), at.y(), at.z() + face.getStepZ());
        boolean coffin = false;
        if (b.contains(front)) {
            boolean den = planned.delve().room(b.room()).map(r -> r.kind() == Room.Kind.DEN).orElse(false);
            double r = roll(front.x(), front.y() - 1, front.z(), NEST);
            Block earth = den ? Blocks.BONE_BLOCK : r < 0.5 ? Blocks.COARSE_DIRT : Blocks.ROOTED_DIRT;
            set(front.x(), front.y() - 1, front.z(), earth.defaultBlockState());
            // The dead lie in a coffin on the grave, so the room reads as a Grave, not as nothing (#3212).
            coffin = !den && level.getBlockState(pos(front.x(), front.y(), front.z())).isAir()
                    && set(front.x(), front.y(), front.z(), DeadInit.COFFIN.get().defaultBlockState().setValue(GraveBlock.FACING, face));
        }
        bury(b.contains(front) ? front : at, grave);
        int person = grave.dead().v();
        String name = planned.names().get(Long.valueOf(person));
        if (name == null || name.isBlank()) return;
        if (level.getBlockEntity(pos(at.x(), at.y(), at.z())) instanceof HeadstoneBlockEntity carved) {
            carved.set(departed(person), name.strip());
        }
        if (coffin && level.getBlockEntity(pos(front.x(), front.y(), front.z())) instanceof CoffinBlockEntity laid) {
            laid.set(departed(person), name.strip());
        }
    }

    /**
     * The grave goods (#2329), in a chest under the grave's earth (or under the stone, with no earth in the room):
     * dig the grave to find them. No chest when the history gives the dead nothing.
     */
    private void bury(Cell grave, Content.Grave dead) {
        BlockPos at = pos(grave.x(), grave.y() - 2, grave.z());
        List<ItemStack> goods = DelveGoods.of(level, at, planned, dead);
        if (goods.isEmpty() || !set(grave.x(), grave.y() - 2, grave.z(), com.cybersicilian.exile_core.world.rewrite.LootHolds.find(
                Blocks.CHEST.defaultBlockState(), com.cybersicilian.exile_core.loot.find.FindBlock.Look.COFFER))) return; // a find (docs/loot-finds.md)
        DelveGoods.fill(level, at, goods);
    }

    /**
     * The id a delve's dead carry on their headstones: one per ledger person, never a player's or a townsman's, so the
     * stone reads as carved and the restless dead (#2346) can find whose it is.
     */
    public static UUID departed(int person) {
        return UUID.nameUUIDFromBytes(("exile_legends:delve_dead/" + person).getBytes(StandardCharsets.UTF_8));
    }

    /** The telling: a lectern holding a book of the lines its events say; battlefields and tombs also raise a carved memorial stone (#3278). */
    private void telling(Cell at, Box b, Content.Telling telling) {
        Direction face = facing(at, b);
        List<String> lines = new ArrayList<>();
        for (Long event : telling.events()) {
            String line = planned.lines().get(event);
            if (line != null && !line.isBlank()) lines.add(line.strip());
        }
        if (!lines.isEmpty()) {
            BlockState lectern = Blocks.LECTERN.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, face)
                    .setValue(BlockStateProperties.HAS_BOOK, true);
            if (set(at.x(), at.y(), at.z(), lectern)
                    && level.getBlockEntity(pos(at.x(), at.y(), at.z())) instanceof LecternBlockEntity be) {
                be.setBook(book(lines));
            }
        }
        Optional<com.cybersicilian.exile.rules.story.facts.SiteAccount> account =
                com.cybersicilian.exile_legends.realm.RealmData.siteAccount(level.getServer(), planned.site());
        Optional<String> inscription = account.flatMap(com.cybersicilian.exile.rules.story.facts.SiteTexts::memorialStone);
        if (inscription.isEmpty()) return;
        Cell spot = lines.isEmpty() ? at : beside(at, b);
        if (spot == null) return;
        BlockState stone = com.cybersicilian.exile_legends.memorial.MemorialInit.MEMORIAL_STONE.get().defaultBlockState()
                .setValue(com.cybersicilian.exile_legends.memorial.MemorialBlock.FACING, face)
                .setValue(com.cybersicilian.exile_legends.memorial.MemorialBlock.CARVED, true);
        if (set(spot.x(), spot.y(), spot.z(), stone)
                && level.getBlockEntity(pos(spot.x(), spot.y(), spot.z())) instanceof com.cybersicilian.exile_legends.memorial.MemorialBlockEntity be) {
            be.carve(-(long) planned.site() - 1L, inscription.get(), account.get().house().orElse("the chroniclers"));
        }
    }

    /** An unreserved, air cell next to {@code at} inside {@code b}, for a memorial stone beside a lectern. */
    private Cell beside(Cell at, Box b) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            Cell c = new Cell(at.x() + d.getStepX(), at.y(), at.z() + d.getStepZ());
            if (b.contains(c) && !reserved.contains(c) && level.getBlockState(pos(c.x(), c.y(), c.z())).isAir()) {
                return c;
            }
        }
        return null;
    }

    static ItemStack book(List<String> lines) {
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String page : pages(lines)) pages.add(Filterable.passThrough(Component.literal(page)));
        ItemStack stack = new ItemStack(Items.WRITTEN_BOOK);
        stack.set(DataComponents.WRITTEN_BOOK_CONTENT,
                new WrittenBookContent(Filterable.passThrough(TITLE), AUTHOR, 0, pages, true));
        return stack;
    }

    /** The lines set on pages: each line a paragraph, a page as full as it reads, a long line split between words. */
    static List<String> pages(List<String> lines) {
        List<String> pages = new ArrayList<>();
        StringBuilder page = new StringBuilder();
        for (String line : lines) {
            if (page.length() > 0 && page.length() + 2 + line.length() > PAGE_CHARS) {
                pages.add(page.toString());
                page.setLength(0);
            }
            if (page.length() > 0) page.append("\n\n");
            for (String word : line.split("\\s+")) {
                if (page.length() > 0 && page.length() + 1 + word.length() > PAGE_CHARS) {
                    pages.add(page.toString());
                    page.setLength(0);
                }
                if (page.length() > 0 && !page.toString().endsWith("\n")) page.append(' ');
                page.append(word);
            }
        }
        if (page.length() > 0) pages.add(page.toString());
        return pages.size() > MAX_PAGES ? List.copyOf(pages.subList(0, MAX_PAGES)) : pages;
    }

    /** The lost heirloom's chest, facing into the room; what is in it is the history's (#2329). */
    private void lost(Cell at, Box b, Content.Lost lost) {
        // a find, as the graves' goods are (docs/loot-finds.md): the vanilla chest is retired (#3437)
        BlockState chest = com.cybersicilian.exile_core.world.rewrite.LootHolds.find(Blocks.CHEST.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, facing(at, b)), com.cybersicilian.exile_core.loot.find.FindBlock.Look.COFFER);
        if (!set(at.x(), at.y(), at.z(), chest)) return;
        stock(level, pos(at.x(), at.y(), at.z()), planned, lost);
    }

    /** Fills a lost heirloom's chest with the heirloom the history lost here (#2329), never a random table. */
    static void stock(ServerLevel level, BlockPos chest, DelvePlanned planned, Content.Lost lost) {
        DelveGoods.fill(level, chest, DelveGoods.of(level, chest, planned, lost));
    }

    /**
     * The lair (#1694). A living beast's nest is laid round its cell and the named beast itself spawns there carrying
     * its history; a cleared lair holds its bones and the remains of any hunters who fell in the den.
     */
    private void lair(Cell at, Box b, Content.Lair lair) {
        DelveData.LairBeast info = DelveData.get(level.getServer()).beast(lair.beast().id().v()).orElse(null);
        if (!lair.alive()) {
            set(at.x(), at.y(), at.z(), Blocks.BONE_BLOCK.defaultBlockState());
            if (at.y() + 1 <= b.max().y()) set(at.x(), at.y() + 1, at.z(), skull(at, NEST + 1));
            if (info != null && info.heroes() > 0) {
                for (int[] d : new int[][]{{2, 0}, {-2, 0}, {0, 2}, {0, -2}}) {
                    Cell k = new Cell(at.x() + d[0], at.y(), at.z() + d[1]);
                    if (b.contains(k) && !reserved.contains(k)) {
                        set(k.x(), k.y(), k.z(), skull(k, NEST + 2));
                    }
                }
            }
            return;
        }
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                Cell f = new Cell(at.x() + dx, at.y(), at.z() + dz);
                if (!b.contains(f)) continue;
                double r = roll(f.x(), f.y() - 1, f.z(), NEST);
                Block nest = r < 0.45 ? Blocks.COARSE_DIRT : r < 0.75 ? Blocks.PODZOL : r < 0.9 ? Blocks.ROOTED_DIRT
                        : Blocks.BONE_BLOCK;
                set(f.x(), f.y() - 1, f.z(), nest.defaultBlockState());
            }
        }
        for (int[] d : new int[][]{{2, 2}, {-2, 2}, {2, -2}, {-2, -2}}) {
            Cell k = new Cell(at.x() + d[0], at.y(), at.z() + d[1]);
            if (b.contains(k) && !reserved.contains(k) && roll(k.x(), k.y(), k.z(), NEST) < 0.6) {
                set(k.x(), k.y(), k.z(), skull(k, NEST));
            }
        }
        DelveBeasts.spawn(level, pos(at.x(), at.y(), at.z()), planned.site(), lair.beast().id().v(), info);
    }

    private BlockState skull(Cell at, int salt) {
        int turn = (int) (roll(at.x(), at.y(), at.z(), salt) * 16) & 15;
        return Blocks.SKELETON_SKULL.defaultBlockState().setValue(BlockStateProperties.ROTATION_16, turn);
    }

    /** Away from the nearest wall of its room; in the open, back toward the way in. */
    private static Direction facing(Cell c, Box b) {
        int west = c.x() - b.min().x(), east = b.max().x() - c.x();
        int north = c.z() - b.min().z(), south = b.max().z() - c.z();
        int near = Math.min(Math.min(west, east), Math.min(north, south));
        if (near == west && west < east) return Direction.EAST;
        if (near == east && east < west) return Direction.WEST;
        if (near == south && south < north) return Direction.NORTH;
        if (near == north && north < south) return Direction.SOUTH;
        return Direction.NORTH;
    }

    private BlockPos pos(int x, int y, int z) {
        return origin.offset(x, y, z);
    }

    /** Whether a local cell lies in the plot (with a block's slack under the floor and over the top). */
    private static boolean inPlot(int x, int y, int z) {
        return x >= 0 && x < DelveLayout.PLOT && z >= 0 && z < DelveLayout.PLOT && y >= -2
                && y <= DelveLayout.HEIGHT + 2;
    }

    private boolean set(int x, int y, int z, BlockState state) {
        if (!inPlot(x, y, z) || spared(x, y, z)) return false;
        return level.setBlock(pos(x, y, z), state, FLAGS) || level.getBlockState(pos(x, y, z)) == state;
    }

    private void air(int x, int y, int z) {
        if (!inPlot(x, y, z) || spared(x, y, z)) return;
        BlockPos p = pos(x, y, z);
        if (!level.getBlockState(p).isAir()) level.setBlock(p, Blocks.AIR.defaultBlockState(), FLAGS);
    }

    /** Sets a block only where one stands already: patches never close a doorway. */
    private void solid(int x, int y, int z, BlockState state) {
        if (!inPlot(x, y, z) || level.getBlockState(pos(x, y, z)).isAir()) return;
        set(x, y, z, state);
    }

    /** A roll in [0, 1) for one cell, from the site and the cell alone. */
    private double roll(int x, int y, int z, int salt) {
        long h = seed * 0x9E3779B97F4A7C15L + PLOT;
        h = (h ^ x) * 0xBF58476D1CE4E5B9L;
        h = (h ^ y) * 0x94D049BB133111EBL;
        h = (h ^ z) * 0xBF58476D1CE4E5B9L;
        h = (h ^ salt) * 0x94D049BB133111EBL;
        return new SplittableRandom(h ^ (h >>> 31)).nextDouble();
    }
}
