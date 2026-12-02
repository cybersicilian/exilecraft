package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.SlabType;

/**
 * The library: the Wake Hall's antechamber, in front of its south door, where the guide books are kept. Ian,
 * 2026-12-01: nobody spawns with a guide any more; the library holds four of each. The crypt's skull portal is its
 * inner door, and the copper backs of the hall's two south pods stand either side of it. Bookcases line the east,
 * west and south walls, two shelves high, and every book on
 * {@link LibraryShelves} stands on them as a Supplementaries book pile of four copies, the pack's own guides first,
 * nearest the hall. Shelf space left over is for the players' own books. Without Supplementaries (the dev and
 * GameTest runs) a barrel on the shelf holds each book's four copies instead.
 *
 * <p>It is built with the hall and after it, so its gable roof runs into the hall's hipped one, and earth is banked
 * against its sides like the barrow's. Only new worlds get it.
 */
final class WakeLibrary {
    static final int HALF = 6; // the side walls stand this far out from the axis, clear of the south pods' backs
    static final int NORTH = WakeHall.R + 1; // the line of the hall's portal; the hall's south wall closes the room
    static final int SOUTH = NORTH + 10; // the south wall, with the door out to the grass
    static final int APRON = 3; // rows of worn ground before the door, as far as the Wake Grove's pad
    private static final int HALLS_OWN = NORTH + 1; // up to here the portal and the pods' backs are the hall's
    static final int COPIES = 4;
    private static final int[] SHELVES = {2, 4}; // the piles' heights over the floor
    private static final ResourceLocation PILE =
            ResourceLocation.fromNamespaceAndPath("supplementaries", "book_pile_horizontal");

    /** Where one pile stands, and the way its spines face (into the room). */
    record Spot(BlockPos at, Direction facing) {
    }

    private final FoundryBuilder b;
    private final ServerLevel level;

    WakeLibrary(FoundryBuilder b) {
        this.b = b;
        this.level = b.level();
    }

    void build(int y) {
        plot(y);
        walls(y);
        door(y);
        roof(y);
        shelve(y);
        FoundryDecor.chainDown(b, 0, y + 6, NORTH + 3, 0, Blocks.LANTERN);
        FoundryDecor.chainDown(b, 0, y + 6, SOUTH - 3, 0, Blocks.LANTERN);
        for (int x : new int[]{-HALF + 1, HALF - 1}) {
            for (int z : new int[]{HALLS_OWN + 1, SOUTH - 1}) {
                if (b.chance(x, y + 5, z, 2)) {
                    b.set(x, y + 5, z, Blocks.COBWEB);
                }
            }
        }
        banks(y);
    }

    /**
     * The pile spots in shelf order: the lower shelf round the room from the hall's door (west wall, south wall,
     * east wall), then the upper shelf the same way.
     */
    static List<Spot> spots(int y) {
        List<Spot> out = new ArrayList<>();
        for (int shelf : SHELVES) {
            for (int z = HALLS_OWN + 1; z <= SOUTH - 1; z++) {
                out.add(new Spot(new BlockPos(-HALF + 1, y + shelf, z), Direction.EAST));
            }
            for (int x : new int[]{-4, -3, -2, 2, 3, 4}) {
                out.add(new Spot(new BlockPos(x, y + shelf, SOUTH - 1), Direction.NORTH));
            }
            for (int z = SOUTH - 1; z >= HALLS_OWN + 1; z--) {
                out.add(new Spot(new BlockPos(HALF - 1, y + shelf, z), Direction.WEST));
            }
        }
        return out;
    }

    /**
     * Clears the plot past the hall's own (which reaches two blocks beyond its door, under its eave), founds it and
     * lays the floor, leaving the floors under the pods' backs alone.
     */
    private void plot(int y) {
        for (int x = -HALF - 3; x <= HALF + 3; x++) {
            for (int z = NORTH; z <= SOUTH + APRON; z++) {
                if (z > HALLS_OWN) {
                    for (int dy = 1; dy <= 24; dy++) {
                        b.set(x, y + dy, z, Blocks.AIR);
                    }
                }
                for (int fy = y - 1; fy > level.getMinBuildHeight()
                        && level.getBlockState(new BlockPos(x, fy, z)).canBeReplaced(); fy--) {
                    b.mix(x, fy, z, FoundryPalette.RUBBLE);
                }
                boolean podFloor = z <= HALLS_OWN && Math.abs(x) >= 3 && Math.abs(x) < HALF;
                boolean inside = Math.abs(x) < HALF && z < SOUTH;
                if (podFloor) {
                    continue;
                } else if (inside && Math.abs(x) <= 1) {
                    b.set(x, y, z, Blocks.POLISHED_DEEPSLATE); // the walk on from the crypt's door
                } else if (inside) {
                    b.mix(x, y, z, FoundryPalette.BARROW_FLOOR);
                } else if (Math.abs(x) <= HALF && z <= SOUTH) {
                    b.set(x, y, z, Blocks.DEEPSLATE_BRICKS);
                } else {
                    b.mix(x, y, z, FoundryPalette.APRON);
                }
            }
        }
    }

    /** Barrow brick to the ceiling on a deepslate course, with piers where it meets the hall. */
    private void walls(int y) {
        for (int x = -HALF; x <= HALF; x++) {
            for (int z = NORTH; z <= SOUTH; z++) {
                boolean wall = Math.abs(x) == HALF || z == SOUTH;
                boolean corner = Math.abs(x) == HALF && (z == NORTH || z == SOUTH);
                if (z <= HALLS_OWN && !wall) {
                    continue; // the portal and the pods' backs
                }
                for (int dy = 1; dy <= 5; dy++) {
                    if (!wall) {
                        b.set(x, y + dy, z, Blocks.AIR);
                    } else if (corner) {
                        b.set(x, y + dy, z, Blocks.POLISHED_DEEPSLATE);
                    } else if (dy == 1) {
                        b.set(x, y + dy, z, Blocks.DEEPSLATE_BRICKS);
                    } else {
                        b.mix(x, y + dy, z, FoundryPalette.BARROW_WALL);
                    }
                }
            }
        }
    }

    /** The way out, three wide, south, under an arch, with a lantern on a post either side. */
    private void door(int y) {
        for (int dy = 1; dy <= 3; dy++) {
            for (int x = -1; x <= 1; x++) {
                b.set(x, y + dy, SOUTH, Blocks.AIR);
            }
        }
        b.set(-1, y + 3, SOUTH, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST, true));
        b.set(1, y + 3, SOUTH, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.WEST, true));
        for (int x : new int[]{-2, 2}) {
            b.set(x, y + 1, SOUTH + 1, Blocks.POLISHED_DEEPSLATE_WALL);
            b.set(x, y + 2, SOUTH + 1, Blocks.LANTERN);
        }
    }

    /**
     * A gable roof of deepslate tiles along the room, overhanging by one, its ridge running north into the hall's
     * hipped roof: each course reaches back until it meets the hall's at the same height.
     */
    private void roof(int y) {
        int eave = HALF + 1;
        for (int j = 0; j <= eave; j++) {
            int rr = eave - j;
            int ry = y + 5 + j;
            int from = Math.min(NORTH, WakeHall.R + 3 - j); // the hall's course at ry stands at z = R + 1 - (ry - y - 7)
            for (int z = from; z <= SOUTH + 1; z++) {
                for (int x = -rr; x <= rr; x++) {
                    if (Math.abs(x) == rr) {
                        b.set(x, ry, z, rr == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                : FoundryBuilder.stair(Blocks.DEEPSLATE_TILE_STAIRS, x > 0 ? Direction.WEST : Direction.EAST, false));
                    } else if (j > 0 && z <= SOUTH) {
                        if (z == SOUTH && j > 1) {
                            b.mix(x, ry, z, FoundryPalette.BARROW_WALL); // the gable end
                        } else {
                            b.set(x, ry, z, Blocks.DEEPSLATE_TILES);
                        }
                    }
                }
            }
        }
    }

    /** The bookcases, and a pile of four copies of each shelved book on them, in shelf order. */
    private void shelve(int y) {
        BlockState shelfBoard = Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP);
        List<Spot> spots = spots(y);
        for (Spot spot : spots) {
            BlockPos under = spot.at().below();
            b.set(under.getX(), under.getY(), under.getZ(),
                    under.getY() == y + 1 ? Blocks.BOOKSHELF.defaultBlockState() : shelfBoard);
        }
        List<ItemStack> books = LibraryShelves.INSTANCE.books(level.registryAccess());
        if (books.size() > spots.size()) {
            ExileFrontier.LOG.error("The Wake Hall library has room for {} books; {} are shelved, so the last {} are"
                    + " left off", spots.size(), books.size(), books.size() - spots.size());
        }
        Block pile = BuiltInRegistries.BLOCK.getOptional(PILE).orElse(null);
        for (int i = 0; i < Math.min(books.size(), spots.size()); i++) {
            place(spots.get(i), books.get(i), pile);
        }
    }

    /** One book's four copies: a book pile when Supplementaries is here, else a barrel. */
    private void place(Spot spot, ItemStack book, Block pile) {
        BlockPos at = spot.at();
        BlockState state = pile != null ? pileState(pile, spot.facing())
                : Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, spot.facing());
        b.set(at.getX(), at.getY(), at.getZ(), state);
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) {
            ExileFrontier.LOG.error("No block entity for the library's {} at {}", book.getHoverName().getString(), at);
            return;
        }
        // Through the saved form, not setItem: a book pile pads itself out with plain books on every change.
        NonNullList<ItemStack> copies = NonNullList.withSize(COPIES, ItemStack.EMPTY);
        for (int i = 0; i < COPIES; i++) {
            copies.set(i, book.copyWithCount(1));
        }
        CompoundTag tag = new CompoundTag();
        ContainerHelper.saveAllItems(tag, copies, level.registryAccess());
        be.loadWithComponents(tag, level.registryAccess());
        be.setChanged();
    }

    /** An upright pile of four, its spines facing {@code facing}. Read by name: Supplementaries isn't compiled in. */
    private static BlockState pileState(Block pile, Direction facing) {
        BlockState state = pile.defaultBlockState();
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty books && p.getName().equals("books")) {
                state = state.setValue(books, COPIES);
            } else if (p instanceof DirectionProperty face && p.getName().equals("facing")) {
                state = state.setValue(face, facing);
            }
        }
        return state;
    }

    /** Earth banked against the side walls, three high and falling away, as the barrow's is. */
    private void banks(int y) {
        for (int x = HALF + 1; x <= HALF + 3; x++) {
            for (int side : new int[]{-1, 1}) {
                for (int z = NORTH; z <= SOUTH; z++) {
                    int height = 4 - (x - HALF);
                    for (int dy = 1; dy <= height; dy++) {
                        if (level.getBlockState(new BlockPos(side * x, y + dy, z)).canBeReplaced()) {
                            b.set(side * x, y + dy, z, dy == height ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                        }
                    }
                }
            }
        }
    }
}
