package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Kind;
import com.cybersicilian.exile_frontier.foundry.FoundryLabyrinth.Room;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jetbrains.annotations.Nullable;

/**
 * What makes each labyrinth layer its own place once a room is furnished (DESIGN-CALLS § The Foundry, vibrant at every
 * level): light in its walls, what grows on its floor and what runs through it. The prison keeps its pools of candle
 * light and its dark; the pouring floor glows from vents and molten runnels, a bell mould cooling in each room; the
 * cistern runs with water from bronze spouts, and moss; the deep has one Resonance vent a room and the deep's growth
 * creeping up. Nothing it places can close a way: it only
 * fills air that furnishing left clear, and the walls behind it.
 */
final class FoundryAccents {
    /** One layer's accents. */
    enum Layer {
        /** The Keeper's prison: a tallow candle pool in a corner of each room the warders kept no lamp in. */
        PRISON(0, 0, null, null, false, 0),
        /** The pouring floor: ember vents along every wall, molten runnels under grates, a bell mould in each room. */
        POURING(4, 0, null, null, true, 0),
        /**
         * The cistern: water pouring from bronze spouts into drains (the Keeper's sluices' feed), a Create water wheel
         * turning beside a fall in some rooms ({@link FoundryWheel}), moss, sparser vents.
         */
        CISTERN(8, 14, FoundrySuite.Palette.FORGE, "damp", false, 2),
        /** The deep: one Resonance vent a room, where it was let in, and the deep's growth on the floor. */
        DEEP(-1, 10, FoundrySuite.Palette.DEEP, "growth", false, 0);

        /** A vent every so many wall cells; -1 for one a room, 0 for none. */
        final int ventEvery;
        /** Of a hundred open floor cells, how many grow something. */
        final int growth;
        @Nullable
        final String growthPalette;
        @Nullable
        final String growthRole;
        /** Whether the layer's corridors run with molten metal under grates. */
        final boolean runnels;
        /** How many tries at water spilling from a wall, a room. */
        final int falls;

        Layer(int ventEvery, int growth, @Nullable String growthPalette, @Nullable String growthRole, boolean runnels,
              int falls) {
            this.ventEvery = ventEvery;
            this.growth = growth;
            this.growthPalette = growthPalette;
            this.growthRole = growthRole;
            this.runnels = runnels;
            this.falls = falls;
        }
    }

    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    private final FoundryBuilder b;
    private final ServerLevel level;
    private final FoundryFurnish furnish;

    FoundryAccents(FoundryBuilder b) {
        this.b = b;
        this.level = b.level();
        this.furnish = new FoundryFurnish(b);
    }

    /** A furnished room's accents; {@code clear} holds the columns that must stay open (ways in, stairs, shafts). */
    void room(Room r, FoundryBuilder.Style style, boolean lamp, Set<Long> clear) {
        if (r.kind == Kind.ENTRY || r.kind == Kind.DESCENT) {
            return;
        }
        Layer layer = style.layer();
        if (layer.ventEvery != 0) {
            vents(r, style, layer);
        }
        boolean wheel = layer == Layer.CISTERN && b.chance(r.cx, r.f + 66, r.cz, FoundryWheel.ONE_IN);
        for (int i = 0; i < layer.falls; i++) {
            BlockPos spout = fall(r, i, clear);
            if (wheel && spout != null && FoundryWheel.place(b, this, spout, fallSide(r, i), clear)) {
                wheel = false; // one wheel a room, under its first fall that takes one (#1894)
            }
        }
        if (layer.growth > 0) {
            grow(r, layer, clear);
        }
        if (r.kind == Kind.PLAIN || r.kind == Kind.LOOT) {
            BlockPos corner = corner(r, clear);
            if (corner != null && layer == Layer.PRISON && !lamp) {
                FoundryDecor.candleCluster(b, corner.getX(), corner.getY(), corner.getZ()); // a tallow pool
            } else if (corner != null && layer == Layer.POURING) {
                b.set(corner.getX(), corner.getY(), corner.getZ(), FrontierRegistries.BELL_MOULD.get());
            }
        }
    }

    // ---- light in the walls -------------------------------------------------------------------------------

    /** Copper grates in the wall faces with the layer's light behind them, every few cells or once a room. */
    private void vents(Room r, FoundryBuilder.Style style, Layer layer) {
        Block grate = FoundryPalette.copperGrate(style.depth());
        int y = r.f + (r.h >= 5 ? 3 : 2);
        int first = b.roll(r.cx, r.f + 61, r.cz, 4);
        for (int s = 0; s < 4; s++) {
            Direction out = SIDES[(first + s) % 4];
            int half = along(r, out);
            for (int t = -half + 1; t <= half - 1; t++) {
                boolean here = layer.ventEvery < 0 ? t == 0 : Math.floorMod(t + half, layer.ventEvery) == layer.ventEvery / 2;
                if (here && vent(r, out, t, y, grate, style.ventLight()) && layer.ventEvery < 0) {
                    return;
                }
            }
        }
    }

    /** One vent in the wall on side {@code out}, t along it from the middle; false where the wall won't take one. */
    private boolean vent(Room r, Direction out, int t, int y, Block grate, Block light) {
        BlockPos face = face(r, out, t, y);
        BlockPos behind = face.relative(out);
        if (!air(face.relative(out.getOpposite())) || !solid(face) || !solid(behind)) {
            return false;
        }
        b.set(face.getX(), y, face.getZ(), grate);
        b.set(behind.getX(), y, behind.getZ(), light);
        return true;
    }

    // ---- water ----------------------------------------------------------------------------------------------

    /**
     * Water pouring from a bronze spout high in a wall into a drain in the floor below it, where the wall is whole round
     * it; the spout, or null where none was set. The spout is in the wall on side {@link #fallSide}.
     */
    @Nullable
    private BlockPos fall(Room r, int i, Set<Long> clear) {
        Direction out = fallSide(r, i);
        int half = along(r, out);
        if (half < 2) {
            return null;
        }
        int t = b.roll(r.cx, r.f + 63 + i, r.cz, 2 * half - 1) - half + 1;
        int y = r.f + 3;
        BlockPos spout = face(r, out, t, y);
        BlockPos drain = spout.relative(out.getOpposite()).atY(r.f);
        if (clear.contains(BlockPos.asLong(drain.getX(), 0, drain.getZ())) || !solid(spout) || !solid(drain)
                || !solid(drain.below())) {
            return null;
        }
        for (int dy = 1; dy <= 3; dy++) {
            if (!air(drain.above(dy))) {
                return null;
            }
        }
        for (Direction d : Direction.values()) {
            if (d != Direction.UP && !solid(drain.relative(d))) {
                return null; // the drain holds its water
            }
            if (d != out.getOpposite() && !solid(spout.relative(d))) {
                return null; // the slot spills only into the room
            }
        }
        b.set(drain.getX(), drain.getY(), drain.getZ(), Blocks.WATER);
        b.set(spout.getX(), spout.getY(), spout.getZ(), FrontierRegistries.BELL_SPOUT.get().defaultBlockState()
                .setValue(FoundryWorks.BellSpout.FACING, out.getOpposite()).setValue(FoundryWorks.BellSpout.WATERLOGGED, true));
        return spout;
    }

    /** The wall the room's i-th fall tries. */
    private Direction fallSide(Room r, int i) {
        return SIDES[b.roll(r.cx + i, r.f + 62, r.cz, 4)];
    }

    // ---- growth and tallow ----------------------------------------------------------------------------------

    /** The layer's growth on a share of the open floor, thickest along the walls. */
    private void grow(Room r, Layer layer, Set<Long> clear) {
        ResourceLocation palette = ExileFrontier.id(layer.growthPalette);
        for (int x = r.cx - r.hx; x <= r.cx + r.hx; x++) {
            for (int z = r.cz - r.hz; z <= r.cz + r.hz; z++) {
                boolean edge = Math.abs(x - r.cx) == r.hx || Math.abs(z - r.cz) == r.hz;
                int share = edge ? layer.growth * 2 : layer.growth / 2;
                if (!clear.contains(BlockPos.asLong(x, 0, z)) && b.roll(x, r.f + 64, z, 100) < share
                        && solid(new BlockPos(x, r.f, z))) {
                    furnish.put(palette, layer.growthRole, x, r.f + 1, z, null);
                }
            }
        }
    }

    /** A free cell on the floor in one of the room's inner corners, by the pillar, or null if that one is taken. */
    @Nullable
    private BlockPos corner(Room r, Set<Long> clear) {
        int c = b.roll(r.cx, r.f + 65, r.cz, 4);
        int x = r.cx + (c % 2 == 0 ? -1 : 1) * (r.hx - 1);
        int z = r.cz + (c / 2 == 0 ? -1 : 1) * (r.hz - 1);
        BlockPos at = new BlockPos(x, r.f + 1, z);
        return r.hx >= 2 && r.hz >= 2 && !clear.contains(BlockPos.asLong(x, 0, z)) && air(at) && solid(at.below())
                ? at : null;
    }

    // ---- corridors -----------------------------------------------------------------------------------------

    /**
     * A runnel of molten bell-metal under a grate in a corridor's floor at (x, y, z), laid once the whole maze is cut: only where the
     * corridor is still there (its copper trim with air over it) and the stone round the lava is whole on every side and
     * below, so no later cut can let it out. False where it isn't, and the trim stays.
     */
    boolean runnel(int x, int y, int z, FoundryBuilder.Style style) {
        BlockPos floor = new BlockPos(x, y, z);
        BlockPos lava = floor.below();
        if (!style.layer().runnels || !level.getBlockState(floor).is(FoundryPalette.copperTrim(style.depth()))
                || !air(floor.above()) || !solid(lava)) {
            return false;
        }
        for (Direction d : Direction.values()) {
            if (d != Direction.UP && !solid(lava.relative(d))) {
                return false;
            }
        }
        b.set(x, y - 1, z, FoundryWorks.molten());
        b.set(x, y, z, FoundryPalette.copperGrate(style.depth()));
        return true;
    }

    // ---- helpers -------------------------------------------------------------------------------------------

    /** Half the room's length along its wall on side {@code out}. */
    private static int along(Room r, Direction out) {
        return out.getAxis() == Direction.Axis.Z ? r.hx : r.hz;
    }

    /** The wall block on side {@code out}, t along the wall from its middle. */
    private static BlockPos face(Room r, Direction out, int t, int y) {
        return out.getAxis() == Direction.Axis.Z
                ? new BlockPos(r.cx + t, y, r.cz + out.getStepZ() * (r.hz + 1))
                : new BlockPos(r.cx + out.getStepX() * (r.hx + 1), y, r.cz + t);
    }

    boolean air(BlockPos pos) {
        return level.getBlockState(pos).isAir();
    }

    /** Whole stone: a full, opaque block with no fluid in it. */
    boolean solid(BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        return !s.isAir() && s.getFluidState().isEmpty() && s.isSolidRender(level, pos);
    }
}
