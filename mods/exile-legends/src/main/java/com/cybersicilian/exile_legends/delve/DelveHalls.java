package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Box;
import com.cybersicilian.exile.rules.story.delve.DelveLayout.Cell;
import com.cybersicilian.exile.rules.story.delve.Halls;
import com.cybersicilian.exile_core.defense.DefenseRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.Half;

import java.util.Optional;

/**
 * Builds a delve's halls ({@link Halls}, the Skyrim-tomb dress of the layout) after its rooms and passages: a skull in
 * every burial niche with masonry behind it, a stone plate and a loaded dispenser for every dart trap, the way back
 * from the deepest room (ladder, tunnel, iron hatch and its lever), and the puzzle gate (bars in the hoard's doorway,
 * its three dials and the answer on the threshold's wall; {@link DelveGate} watches the dials). Runs in the delve's
 * plot, in its palette.
 */
final class DelveHalls {
    /** Arrows in a trap's dispenser: it runs dry (rule 5). */
    private static final int DARTS = 6;

    private final ServerLevel level;
    private final BlockPos origin;
    private final DelvePalette palette;

    private DelveHalls(ServerLevel level, BlockPos origin, DelvePalette palette) {
        this.level = level;
        this.origin = origin;
        this.palette = palette;
    }

    static void build(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout) {
        DelveHalls h = new DelveHalls(level, origin, DelvePalette.of(planned.delve().shell(), planned.delve().style()));
        Halls.Dress dress = layout.halls();
        dress.niches().forEach(h::niche);
        dress.darts().forEach(h::dart);
        dress.shortcut().ifPresent(s -> h.wayBack(s, layout));
        dress.gate().ifPresent(h::gate);
    }

    /**
     * The puzzle gate (#3158): iron bars across the hoard's doorway in place of its door, a dial on the wall for each
     * sign of the answer, all at bearing 0, and the answer itself on the threshold's wall.
     */
    private void gate(Halls.Gate g) {
        BlockState bars = Blocks.IRON_BARS.defaultBlockState().setValue(IronBarsBlock.EAST, true)
                .setValue(IronBarsBlock.WEST, true);   // the passage runs along z into the hoard
        for (int y = g.at().y(); y <= g.at().y() + 2; y++) {
            BlockPos p = origin.offset(g.at().x(), y, g.at().z());
            BlockState there = level.getBlockState(p);
            if (there.isAir() || there.getBlock() instanceof DoorBlock) level.setBlock(p, bars, Block.UPDATE_CLIENTS);
        }
        for (Halls.Dial dial : g.dials()) hang(dial, 0, false);
        for (int i = 0; i < g.clue().size(); i++) hang(g.clue().get(i), g.answer().get(i), true);
    }

    /**
     * A sign: an arrow in a frame on the wall, pointing along bearing {@code bearing}. A dial turns in the hand and
     * cannot be knocked out of its frame; a carved sign ({@code carved}) neither turns nor comes away.
     */
    private void hang(Halls.Dial d, int bearing, boolean carved) {
        BlockPos at = pos(d.at());
        Direction face = dir(d.dx(), d.dz());
        BlockPos wall = at.relative(face.getOpposite());
        if (!level.getBlockState(wall).isFaceSturdy(level, wall, face)) {
            level.setBlock(wall, palette.wall().defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        if (!level.getBlockState(at).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        ItemFrame frame = new ItemFrame(level, at, face);
        // CutGear empties vanilla arrows on join. These pointers must never supply Act 5 ammunition.
        frame.setInvulnerable(true);
        pointer(frame, bearing, carved);
        level.addFreshEntity(frame);
    }

    /** Use the frame's load path so a repair during entity join never updates comparators or loads neighbours. */
    static void pointer(ItemFrame frame, int bearing, boolean carved) {
        CompoundTag tag = new CompoundTag();
        frame.addAdditionalSaveData(tag);
        tag.put("Item", new ItemStack(DefenseRegistry.PITCH_ARROW.get()).save(frame.registryAccess()));
        tag.putByte("ItemRotation", (byte) bearing);
        tag.putFloat("ItemDropChance", 0.0F);
        tag.putBoolean("Fixed", carved);
        frame.readAdditionalSaveData(tag);
    }

    /** A niche: masonry at its back, a skull lying in it, looking out into the passage. */
    private void niche(Halls.Niche n) {
        Cell back = new Cell(n.at().x() + n.dx(), n.at().y(), n.at().z() + n.dz());
        set(back, palette.wall().defaultBlockState());
        Direction out = dir(-n.dx(), -n.dz());
        set(n.at(), Blocks.SKELETON_WALL_SKULL.defaultBlockState().setValue(WallSkullBlock.FACING, out));
    }

    /** A dart trap: a stone plate on the passage floor and a dispenser of arrows in the wall beside it, facing it. */
    private void dart(Halls.Dart t) {
        set(t.plate(), Blocks.STONE_PRESSURE_PLATE.defaultBlockState());
        set(t.dispenser(), Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, dir(t.dx(), t.dz())));
        if (level.getBlockEntity(pos(t.dispenser())) instanceof Container box) {
            box.setItem(0, new ItemStack(Items.ARROW, DARTS));
            box.setChanged();
        }
    }

    /**
     * The way back: a ladder up from the deepest room's corner through its ceiling, a tunnel over the delve, a shaft
     * down to an iron hatch in the threshold's ceiling with a lever beside it, and a ladder under the hatch to the floor.
     */
    private void wayBack(Halls.Shortcut s, DelveLayout layout) {
        int top = s.top();
        Optional<Box> foot = layout.roomAt(s.foot());
        Optional<Box> threshold = layout.roomAt(new Cell(s.hatch().x(), s.hatch().y() - 1, s.hatch().z()));
        if (foot.isEmpty() || threshold.isEmpty()) return;
        // masonry first, round the shafts above the rooms and round the tunnel; then the air inside
        int ceiling = foot.get().max().y() + 1;
        for (int y = ceiling; y <= top + 2; y++) wall(s.foot().x(), y, s.foot().z());
        for (int y = s.hatch().y() + 1; y <= top + 2; y++) wall(s.hatch().x(), y, s.hatch().z());
        for (Cell c : s.run()) {
            for (int y = top - 1; y <= top + 2; y++) wall(c.x(), y, c.z());
        }
        for (int y = ceiling; y <= top + 1; y++) air(s.foot().x(), y, s.foot().z());
        for (int y = s.hatch().y() + 1; y <= top + 1; y++) air(s.hatch().x(), y, s.hatch().z());
        for (Cell c : s.run()) {
            air(c.x(), top, c.z());
            air(c.x(), top + 1, c.z());
        }
        // up from the deepest room
        BlockState upLadder = ladder(s.footSide());
        for (int y = s.foot().y(); y <= top; y++) set(new Cell(s.foot().x(), y, s.foot().z()), upLadder);
        // down to the hatch: ladder to two over it, the lever just over it, the hatch, a ladder under it
        BlockState downLadder = ladder(s.hatchSide());
        for (int y = top; y >= s.hatch().y() + 2; y--) set(new Cell(s.hatch().x(), y, s.hatch().z()), downLadder);
        Cell lever = new Cell(s.hatch().x(), s.hatch().y() + 1, s.hatch().z());
        set(lever, Blocks.LEVER.defaultBlockState().setValue(LeverBlock.FACE, AttachFace.WALL)
                .setValue(LeverBlock.FACING, dir(s.hatchSide(), 0)));
        set(s.hatch(), Blocks.IRON_TRAPDOOR.defaultBlockState().setValue(TrapDoorBlock.HALF, Half.TOP)
                .setValue(TrapDoorBlock.FACING, Direction.NORTH));
        for (int y = threshold.get().max().y(); y >= threshold.get().min().y(); y--) {
            set(new Cell(s.hatch().x(), y, s.hatch().z()), downLadder);
        }
    }

    /** A ladder on the wall at {@code side} (+1 east, -1 west) of its cell. */
    private static BlockState ladder(int side) {
        return Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, side > 0 ? Direction.WEST : Direction.EAST);
    }

    /** Masonry in and round a shaft or tunnel cell, wherever there is nothing yet (never into a room or passage). */
    private void wall(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockPos p = origin.offset(x + dx, y, z + dz);
                if (level.isEmptyBlock(p)) level.setBlock(p, palette.wall().defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
    }

    private void air(int x, int y, int z) {
        level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    private void set(Cell c, BlockState state) {
        level.setBlock(pos(c), state, Block.UPDATE_CLIENTS);
    }

    private BlockPos pos(Cell c) {
        return origin.offset(c.x(), c.y(), c.z());
    }

    /** The horizontal direction of a unit step. */
    static Direction dir(int dx, int dz) {
        if (dx > 0) return Direction.EAST;
        if (dx < 0) return Direction.WEST;
        return dz > 0 ? Direction.SOUTH : Direction.NORTH;
    }
}
