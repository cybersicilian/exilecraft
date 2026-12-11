package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile.rules.world.Shelving;
import com.cybersicilian.exile_frontier.ExileFrontier;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * The library: the Wake Hall's antechamber, in front of its south door, where the guide books are kept. Ian,
 * 2026-12-01: nobody spawns with a guide any more; the library holds four of each. 2026-12-02: the books looked too
 * ordered and the room not like a library, so it is fitted as an old reading room ({@link WakeStalls}): stalls of
 * bookcases down both sides, a nook in each, and a loft under an open timber roof, over the door.
 *
 * <p>The crypt's skull portal is its inner door, and the copper backs of the hall's two south pods stand either side
 * of it. Every book on {@link LibraryShelves} stands in Supplementaries book piles of one to four mixed titles
 * ({@link Shelving}), four copies of each near its neighbours on the list, the pack's own guides nearest the hall; a
 * written one also lies open on the lectern there. Without Supplementaries (the dev and GameTest runs) a barrel holds
 * each pile's books instead.
 *
 * <p>It is built with the hall and after it, so its gable roof runs into the hall's hipped one, and earth is banked
 * against its sides like the barrow's. Only new worlds get it.
 */
final class WakeLibrary {
    static final int HALF = 6; // the side walls stand this far out from the axis, clear of the south pods' backs
    static final int NORTH = WakeHall.R + 1; // the line of the hall's portal; the hall's south wall closes the room
    static final int SOUTH = NORTH + 10; // the south wall, with the door out to the grass
    static final int APRON = 3; // rows of worn ground before the door, as far as the Wake Grove's pad
    static final int HALLS_OWN = NORTH + 1; // up to here the portal and the pods' backs are the hall's
    static final int COPIES = 4;
    private static final int PER_PILE = 4;
    private static final int SECTION = 5; // titles in a row that readers have jumbled together
    /** What the corpse by the door carried: an atlas (#2248). */
    static final net.minecraft.resources.ResourceKey<net.minecraft.world.level.storage.loot.LootTable> DOOR_CORPSE =
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                    ExileFrontier.id("chests/wake_corpse"));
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
        gableWindow(y);
        WakeStalls stalls = new WakeStalls(b);
        stalls.build(y);
        shelve(y, stalls);
        banks(y);
    }

    /**
     * Clears the plot past the hall's own (which reaches two blocks beyond its door, under its eave), founds it and
     * lays the floor, leaving the floors under the pods' backs alone.
     */
    private void plot(int y) {
        for (int x = -HALF - 3; x <= HALF + 3; x++) {
            for (int z = NORTH; z <= SOUTH + APRON; z++) {
                if (z > HALLS_OWN) {
                    for (int dy = 1; dy <= WakeHall.CLEARED; dy++) {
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

    /**
     * The way out, three wide, south, under an arch, with a lantern on a post either side. Against the wall west of the
     * door slumps Gepetto, dug out of his grave and propped there, by his cairn: a corpse each player may search for an
     * atlas ({@link #gepetto}).
     */
    private void door(int y) {
        for (int dy = 1; dy <= 3; dy++) {
            for (int x = -1; x <= 1; x++) {
                b.set(x, y + dy, SOUTH, Blocks.AIR);
            }
        }
        b.set(-1, y + 3, SOUTH, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST, true));
        b.set(1, y + 3, SOUTH, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.WEST, true));
        // Narrowed to one door under the arch, so the library closes and reads as a Library (#3198).
        for (int x : new int[]{-1, 1}) {
            for (int dy = 1; dy <= 2; dy++) b.set(x, y + dy, SOUTH, Blocks.DEEPSLATE_BRICKS);
        }
        b.set(0, y + 3, SOUTH, Blocks.CHISELED_DEEPSLATE);
        b.door(0, y + 1, SOUTH, Blocks.DARK_OAK_DOOR, Direction.NORTH, false);
        for (int x : new int[]{-2, 2}) {
            b.set(x, y + 1, SOUTH + 1, Blocks.POLISHED_DEEPSLATE_WALL);
            b.set(x, y + 2, SOUTH + 1, Blocks.LANTERN);
        }
        gepetto(y);
    }

    /** Where Gepetto sits, for a library whose floor is at {@code y}. */
    static BlockPos gepettoAt(int y) {
        return new BlockPos(-4, y + 1, SOUTH + 1);
    }

    /**
     * Gepetto (#2248): his corpse sat against the wall west of the door, facing out, his child's rag doll in his lap,
     * over the open grave he was dug from,
     * its earth heaped beside it; and against the wall at his right hand, his cairn with candles burning on it, carved
 * "Gepetto, Loyal Father" and
     * the same in Urun under it, cut into its dressed stone ({@code cairn_gepetto} in the Grove's inscriptions,
     * tools/urun/grove.py; {@link com.cybersicilian.exile_frontier.carving.CarvedStoneBlock}).
     */
    private void gepetto(int y) {
        int z = SOUTH + 1;
        // his child's rag doll in his lap, drawn for each player until they take it from their share (Ian, 2026-12-11)
        com.cybersicilian.exile_frontier.corpse.LootedCorpseBlock.place(level, gepettoAt(y), Direction.SOUTH, DOOR_CORPSE,
                com.cybersicilian.exile_frontier.registry.FrontierRegistries.RAG_DOLL.get());
        for (int dz = 1; dz <= 2; dz++) { // the grave, a body long and a spade deep, loose earth at its bottom
            b.set(-4, y, z + dz, Blocks.AIR);
            b.set(-4, y - 1, z + dz, Blocks.COARSE_DIRT);
        }
        b.set(-5, y + 1, z + 2, Blocks.COARSE_DIRT); // what came out of it, heaped on the west side
        b.set(-6, y + 1, z + 1, Blocks.DIRT);
        b.set(-6, y + 1, z + 2, Blocks.ROOTED_DIRT);
        b.set(-6, y + 2, z + 2, Blocks.COARSE_DIRT);
        b.set(-6, y + 1, z, Blocks.COBBLESTONE); // the cairn: fieldstones piled against the wall round the cut one
        b.set(-6, y + 2, z, Blocks.MOSSY_COBBLESTONE);
        b.set(-5, y + 2, z, Blocks.COBBLESTONE_WALL);
        // candles left burning on the cairn at his right hand: they light him, so he is seen from the door
        b.set(-5, y + 3, z, Blocks.CANDLE.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CandleBlock.CANDLES, 3)
                .setValue(net.minecraft.world.level.block.CandleBlock.LIT, true));
        List<net.minecraft.network.chat.Component> words = new java.util.ArrayList<>();
        for (net.minecraft.network.chat.Component line : GroveLore.lines("cairn_gepetto")) {
            if (!line.getString().isEmpty()) {
                words.add(line);
            }
        }
        com.cybersicilian.exile_frontier.carving.CarvedStoneBlock.place(level, new BlockPos(-5, y + 1, z), Direction.SOUTH, words);
    }

    /**
     * A gable roof of deepslate tiles along the room, overhanging by one, its ridge running north into the hall's
     * hipped roof: each course reaches back until it meets the hall's at the same height. Over the room it is open
     * to the ridge, its slopes lined with dark oak, so a reader looks up into timber.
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
                    } else if (j > 0 && z > HALLS_OWN && z < SOUTH) {
                        b.set(x, ry, z, Math.abs(x) < rr - 1 ? Blocks.AIR.defaultBlockState()
                                : x == 0 ? Blocks.DARK_OAK_PLANKS.defaultBlockState()
                                : FoundryBuilder.stair(Blocks.DARK_OAK_STAIRS, x > 0 ? Direction.EAST : Direction.WEST, true));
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

    /** Amber glass in the south gable, over the loft's desk. */
    private void gableWindow(int y) {
        for (int x = -1; x <= 1; x++) {
            b.set(x, y + 7, SOUTH, Blocks.BROWN_STAINED_GLASS);
            b.set(x, y + 8, SOUTH, x == 0 ? Blocks.ORANGE_STAINED_GLASS : Blocks.BROWN_STAINED_GLASS);
        }
        b.set(0, y + 9, SOUTH, Blocks.BROWN_STAINED_GLASS);
    }

    /** Deals every shelved book onto the stalls' places and dresses the places left bare. */
    private void shelve(int y, WakeStalls stalls) {
        List<Spot> spots = WakeStalls.spots(y);
        List<ItemStack> books = LibraryShelves.INSTANCE.books(level.registryAccess());
        int room = Shelving.room(COPIES, spots.size(), PER_PILE);
        if (books.size() > room) {
            ExileFrontier.LOG.error("The Wake Hall library has room for {} books; {} are shelved, so the last {} are"
                    + " left off", room, books.size(), books.size() - room);
        }
        List<List<Integer>> piles = Shelving.deal(books.size(), COPIES, spots.size(), PER_PILE, SECTION,
                FoundryBuilder.labyrinthSeed(level.getSeed()));
        Block pile = BuiltInRegistries.BLOCK.getOptional(PILE).orElse(null);
        for (int i = 0; i < spots.size(); i++) {
            List<ItemStack> held = piles.get(i).stream().map(books::get).toList();
            stalls.seat(y, spots.get(i), !held.isEmpty());
            if (!held.isEmpty()) {
                place(spots.get(i), held, pile);
            }
        }
        books.stream().filter(book -> book.is(Items.WRITTEN_BOOK)).findFirst().ifPresent(book -> openOnLectern(y, book));
    }

    /** One pile's books: a book pile when Supplementaries is here, else a barrel. */
    private void place(Spot spot, List<ItemStack> held, Block pile) {
        BlockPos at = spot.at();
        BlockState state = pile != null ? pileState(pile, spot.facing(), held.size())
                : Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, spot.facing());
        b.set(at.getX(), at.getY(), at.getZ(), state);
        BlockEntity be = level.getBlockEntity(at);
        if (be == null) {
            ExileFrontier.LOG.error("No block entity for the library's pile at {}", at);
            return;
        }
        // Through the saved form, not setItem: a book pile pads itself out with plain books on every change.
        NonNullList<ItemStack> books = NonNullList.withSize(PER_PILE, ItemStack.EMPTY);
        for (int i = 0; i < held.size(); i++) {
            books.set(i, held.get(i).copyWithCount(1));
        }
        CompoundTag tag = new CompoundTag();
        ContainerHelper.saveAllItems(tag, books, level.registryAccess());
        be.loadWithComponents(tag, level.registryAccess());
        be.setChanged();
    }

    /** The first written guide open on a lectern by the hall's door: a copy over the four on the shelves. */
    private void openOnLectern(int y, ItemStack book) {
        BlockPos at = new BlockPos(-2, y + 1, HALLS_OWN + 1);
        b.set(at.getX(), at.getY(), at.getZ(), Blocks.LECTERN.defaultBlockState()
                .setValue(LecternBlock.FACING, Direction.EAST).setValue(LecternBlock.HAS_BOOK, true));
        if (level.getBlockEntity(at) instanceof LecternBlockEntity lectern) {
            lectern.setBook(book.copyWithCount(1));
            lectern.setChanged();
        }
    }

    /** An upright pile, its spines facing {@code facing}. Read by name: Supplementaries isn't compiled in. */
    private static BlockState pileState(Block pile, Direction facing, int held) {
        BlockState state = pile.defaultBlockState();
        for (Property<?> p : state.getProperties()) {
            if (p instanceof IntegerProperty books && p.getName().equals("books")) {
                state = state.setValue(books, held);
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
