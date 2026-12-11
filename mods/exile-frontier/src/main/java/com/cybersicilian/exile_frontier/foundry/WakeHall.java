package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.boss.ResonancePanelBlock;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.network.Filterable;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

/**
 * The Wake Hall over the shaft, where everyone starts: an old barrow, half sunk in a mound of earth, under a hipped
 * roof of deepslate tiles. Inside it reads as a crypt. Eleven cryopods sleep in the walls like the dead in their
 * bays, each under its own flame and worn its own way ({@link WakeBays}); ribs cross a low ceiling, and roots and
 * cobwebs hang from it. In the middle of the worn floor the Foundry's stair drops into the dark, under a lamp on a
 * chain. The pods start sealed. Beside the door, the Resonance panel sets the world's mode.
 *
 * <p>It is vanilla stone, unlike the Foundry under it, so it can be worked. Every floor block stays lit (the pods
 * glow), so nothing spawns at the world spawn.
 */
final class WakeHall {
    static final int R = 8; // the walls stand this far out from the shaft
    static final int CLEARED = 24; // the plot is cleared this high over the floor; WakeGround opens what stands over it
    private static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH};

    private final FoundryBuilder b;
    private final ServerLevel level;

    WakeHall(FoundryBuilder b) {
        this.b = b;
        this.level = b.level();
    }

    List<CryoData.Pod> build(int y) {
        plot(y);
        walls(y);
        List<CryoData.Pod> pods = new ArrayList<>();
        for (Direction side : SIDES) {
            for (int t : side == Direction.SOUTH ? new int[]{-4, 4} : new int[]{-4, 0, 4}) {
                pods.add(pod(y, side, t));
            }
        }
        door(y);
        roof(y);
        floor(y);
        bays(y);
        ceiling(y);
        furnish(y, pods);
        mound(y);
        return pods;
    }

    /** Clear the plot and fill a foundation down to the ground, so it never stands on stilts. */
    private void plot(int y) {
        for (int x = -R - 3; x <= R + 3; x++) {
            for (int z = -R - 3; z <= R + 3; z++) {
                for (int dy = 1; dy <= CLEARED; dy++) {
                    b.set(x, y + dy, z, Blocks.AIR);
                }
                for (int fy = y - 1; fy > level.getMinBuildHeight()
                        && level.getBlockState(new BlockPos(x, fy, z)).canBeReplaced(); fy--) {
                    b.mix(x, fy, z, FoundryPalette.RUBBLE);
                }
                int edge = Math.max(Math.abs(x), Math.abs(z));
                if (edge > R) {
                    b.mix(x, y, z, FoundryPalette.APRON);
                } else if (edge == R) {
                    b.set(x, y, z, Blocks.DEEPSLATE_BRICKS);
                } else {
                    b.mix(x, y, z, FoundryPalette.BARROW_FLOOR);
                }
            }
        }
    }

    private void walls(int y) {
        for (int x = -R; x <= R; x++) {
            for (int z = -R; z <= R; z++) {
                boolean wall = Math.abs(x) == R || Math.abs(z) == R;
                boolean corner = Math.abs(x) == R && Math.abs(z) == R;
                for (int dy = 1; dy <= 6; dy++) {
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
                b.set(x, y + 7, z, Blocks.DEEPSLATE_TILES);
            }
        }
    }

    /** One cryopod in the wall on the given side, t blocks along it. Returns where its sleeper stands. */
    private CryoData.Pod pod(int y, Direction side, int t) {
        Direction along = side.getClockWise();
        BlockPos wall = new BlockPos(side.getStepX() * R + along.getStepX() * t, y,
                side.getStepZ() * R + along.getStepZ() * t);
        BlockPos inside = wall.relative(side);
        BlockPos back = inside.relative(side);
        for (int s = -1; s <= 1; s += 2) {
            for (int dy = 1; dy <= 3; dy++) {
                for (BlockPos p : new BlockPos[]{wall, inside, back}) {
                    put(p.relative(along, s).above(dy), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
                }
            }
        }
        for (int s = -1; s <= 1; s++) {
            for (BlockPos p : new BlockPos[]{inside, back}) {
                put(p.relative(along, s).above(4), Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
                put(p.relative(along, s), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            }
        }
        double age = WakeBays.age(b, inside.above());
        put(inside, FoundryPalette.copperTrim(Math.min(1.0, age + 0.3)).defaultBlockState());
        BlockState podState = FrontierRegistries.CRYOPOD.get().defaultBlockState()
                .setValue(CryopodBlock.FACING, side.getOpposite());
        put(inside.above(), podState.setValue(CryopodBlock.HALF, DoubleBlockHalf.LOWER));
        put(inside.above(2), podState.setValue(CryopodBlock.HALF, DoubleBlockHalf.UPPER));
        put(inside.above(3), FoundryBuilder.hanging(Blocks.SOUL_LANTERN)); // a cold flame over each sleeper
        put(back.above(), Blocks.WAXED_EXPOSED_COPPER.defaultBlockState());
        put(back.above(2), FoundryBuilder.LAMP);
        put(back.above(3), Blocks.POLISHED_DEEPSLATE.defaultBlockState());
        put(wall.above(), Blocks.AIR.defaultBlockState());
        put(wall.above(2), Blocks.AIR.defaultBlockState());
        put(wall.above(3), FoundryPalette.copperTrim(age).defaultBlockState());
        return new CryoData.Pod(inside.above(), side.getOpposite());
    }

    private void put(BlockPos p, BlockState state) {
        level.setBlock(p, state, Block.UPDATE_CLIENTS);
    }

    /** The arched doorway south into the library, a door under a portal with a skull on its keystone. */
    private void door(int y) {
        for (int dy = 1; dy <= 3; dy++) {
            for (int x = -1; x <= 1; x++) {
                b.set(x, y + dy, R, Blocks.AIR);
            }
        }
        b.set(-1, y + 3, R, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.EAST, true));
        b.set(1, y + 3, R, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, Direction.WEST, true));
        b.set(0, y + 3, R, Blocks.IRON_BARS); // the foot of a raised portcullis
        // One door under the arch, hung like the library's own, so the library closes into a room of its own: left
        // open, its room ran on into the hall and down the shaft, and never read as a Library (Ian, 2026-12-11).
        for (int x : new int[]{-1, 1}) {
            for (int dy = 1; dy <= 2; dy++) b.set(x, y + dy, R, Blocks.DEEPSLATE_BRICKS);
        }
        b.door(0, y + 1, R, Blocks.DARK_OAK_DOOR, Direction.NORTH, false);
        for (int x : new int[]{-2, 2}) {
            for (int dy = 1; dy <= 3; dy++) {
                b.set(x, y + dy, R + 1, Blocks.CHISELED_STONE_BRICKS);
            }
            b.set(x, y + 4, R + 1, FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS,
                    x < 0 ? Direction.EAST : Direction.WEST, true));
        }
        for (int x = -1; x <= 1; x++) {
            b.set(x, y + 4, R + 1, x == 0 ? Blocks.CHISELED_DEEPSLATE : Blocks.DEEPSLATE_BRICKS);
        }
        b.set(0, y + 5, R + 1, Blocks.SKELETON_SKULL.defaultBlockState()); // looking out, south
        b.set(0, y + 3, R + 1, FoundryBuilder.hanging(Blocks.LANTERN));
    }

    /** A hipped roof of deepslate tiles, overhanging by one, with a Resonance spire at the peak. */
    private void roof(int y) {
        int peak = R + 1;
        for (int k = 0; k <= peak; k++) {
            int rr = peak - k;
            int ry = y + 7 + k;
            for (int x = -rr; x <= rr; x++) {
                for (int z = -rr; z <= rr; z++) {
                    if (Math.abs(x) == rr || Math.abs(z) == rr) {
                        Direction out = Math.abs(x) == rr && Math.abs(x) >= Math.abs(z)
                                ? (x > 0 ? Direction.WEST : Direction.EAST)
                                : (z > 0 ? Direction.NORTH : Direction.SOUTH);
                        b.set(x, ry, z, rr == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                : FoundryBuilder.stair(Blocks.DEEPSLATE_TILE_STAIRS, out, false));
                    } else if (k > 0) {
                        b.set(x, ry, z, Blocks.DEEPSLATE_TILES);
                    }
                }
            }
        }
        b.set(0, y + 8 + peak, 0, FoundryPalette.brass());
        b.set(0, y + 9 + peak, 0, Blocks.LIGHTNING_ROD);
        b.set(0, y + 10 + peak, 0, Blocks.END_ROD);
    }

    /** Worn flags, with a dressed walk from the door to the stair and a frame round the pit. */
    private void floor(int y) {
        for (int x = -R + 1; x <= R - 1; x++) {
            for (int z = -R + 1; z <= R - 1; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                if (edge == 4 && Math.abs(x) == Math.abs(z)) {
                    b.set(x, y, z, Blocks.CHISELED_DEEPSLATE);
                } else if (edge == 3 || edge == 4 || Math.abs(x) <= 1 && z >= 4) {
                    b.set(x, y, z, Blocks.POLISHED_DEEPSLATE);
                }
            }
        }
    }

    /**
     * Piers between the pods, so each sleeper lies in its own bay. On the north, east and west walls an arch
     * closes each bay; the south wall keeps its door, panel and devices clear.
     */
    private void bays(int y) {
        for (Direction side : SIDES) {
            Direction along = side.getClockWise();
            int[] piers = side == Direction.SOUTH ? new int[]{-6, 6} : new int[]{-6, -2, 2, 6};
            for (int t : piers) {
                WakeBays.pier(b, side.getStepX() * (R - 1) + along.getStepX() * t, y,
                        side.getStepZ() * (R - 1) + along.getStepZ() * t);
            }
            if (side == Direction.SOUTH) {
                continue;
            }
            for (int t : new int[]{-6, -2, 2}) {
                FoundryDecor.arch(b, side.getStepX() * (R - 1) + along.getStepX() * t, side.getStepZ() * (R - 1)
                        + along.getStepZ() * t, along, y + 4, Blocks.DEEPSLATE_BRICK_STAIRS, Blocks.DEEPSLATE_BRICKS);
            }
        }
        WakeBays.pier(b, -R + 1, y, -R + 1); // the north corners close in solid
        WakeBays.pier(b, R - 1, y, -R + 1);
    }

    /** A cornice round the walls, ribs across the ceiling, and a lamp on a chain over the stair. */
    private void ceiling(int y) {
        for (Direction side : SIDES) {
            Direction along = side.getClockWise();
            for (int t = -R + 1; t <= R - 1; t++) {
                b.set(side.getStepX() * (R - 1) + along.getStepX() * t, y + 6,
                        side.getStepZ() * (R - 1) + along.getStepZ() * t,
                        FoundryBuilder.stair(Blocks.DEEPSLATE_BRICK_STAIRS, side, true));
            }
        }
        for (int a = -R + 2; a <= R - 2; a++) {
            for (int rib : new int[]{-4, 4}) {
                b.set(rib, y + 6, a, Blocks.POLISHED_DEEPSLATE);
                b.set(a, y + 6, rib, Blocks.POLISHED_DEEPSLATE);
            }
        }
        for (int x = -R + 2; x <= R - 2; x++) {
            for (int z = -R + 2; z <= R - 2; z++) {
                if (Math.abs(x) != 4 && Math.abs(z) != 4 && (Math.abs(x) > 1 || Math.abs(z) > 1)
                        && b.chance(x, y + 6, z, 13)) {
                    // Roots, and here and there a spore blossom shedding its green dust over the pods.
                    b.set(x, y + 6, z, b.chance(x, y + 7, z, 3) ? Blocks.SPORE_BLOSSOM : Blocks.HANGING_ROOTS);
                }
            }
        }
        FoundryDecor.chainDown(b, -4, y + 6, -4, 1, Blocks.SOUL_LANTERN);
        FoundryDecor.chainDown(b, 4, y + 6, -4, 1, Blocks.SOUL_LANTERN);
        FoundryDecor.chainDown(b, 0, y + 7, 0, 4, Blocks.SOUL_LANTERN);
    }

    /** Supply barrels and the wake log by the door, the devices, the bays and corners, and the crypt's dust. */
    private void furnish(int y, List<CryoData.Pod> pods) {
        for (BlockPos at : supplies(y)) {
            b.set(at.getX(), at.getY(), at.getZ(), com.cybersicilian.exile_core.world.rewrite.LootHolds.forLoot(
                    Blocks.BARREL.defaultBlockState().setValue(BarrelBlock.FACING, Direction.UP))); // a find (docs/loot-finds.md)
            RandomizableContainer.setBlockEntityLootTable(level, level.random, at, FoundryBuilder.WAKE_SUPPLIES);
        }
        wakeLog(new BlockPos(-2, y + 1, R - 2));
        b.jack(0, y + 4, R - 1, Direction.NORTH); // over the door, inside: the hall's clock strikes the hours
        // The Resonance panel beside the door, facing in: the group sets the world's mode here (#183).
        b.set(-2, y + 2, R, FrontierRegistries.RESONANCE_PANEL.get().defaultBlockState()
                .setValue(ResonancePanelBlock.FACING, Direction.NORTH));
        // Across the door from those two, their pair: the Specimen Glass and the Reckoning Board.
        WakeDevices.place(level, y);
        new WakeBays(b).dress(y, pods);
        for (int cx : new int[]{-R + 2, R - 2}) { // cobwebs over the barrels
            if (b.chance(cx, y + 5, R - 2, 2)) {
                b.set(cx, y + 5, R - 2, Blocks.COBWEB);
            }
        }
        for (int x = -R + 1; x <= R - 1; x++) {
            for (int z = -R + 1; z <= R - 1; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                if (edge >= 5 && Math.abs(x) > 1 && b.chance(x, y + 1, z, 11)
                        && level.getBlockState(new BlockPos(x, y + 1, z)).isAir()) {
                    b.set(x, y + 1, z, Blocks.MOSS_CARPET);
                }
            }
        }
    }

    /** The two supply barrels, in the south corners in front of the piers (which wall in the corner cells). */
    static List<BlockPos> supplies(int y) {
        return List.of(new BlockPos(-R + 2, y + 1, R - 2), new BlockPos(R - 2, y + 1, R - 2));
    }

    /**
     * The wake log: a lectern just inside the door, facing the path from the pods to the door, holding the one
     * short text that says who the sleepers are and what to do in the first hour. Its pages are data
     * ({@link WakeLogText}, {@code exile/wake_log/wake_hall.json}), their words in the lang file.
     */
    private void wakeLog(BlockPos at) {
        WakeLogText.Book text = WakeLogText.INSTANCE.get(WakeLogText.WAKE_HALL);
        List<Filterable<Component>> pages = new ArrayList<>();
        for (String key : text.pages()) {
            pages.add(Filterable.passThrough(Component.translatable(key)));
        }
        ItemStack book = new ItemStack(Items.WRITTEN_BOOK);
        book.set(DataComponents.WRITTEN_BOOK_CONTENT, new WrittenBookContent(
                Filterable.passThrough("Wake Log"), text.author(), 0, pages, true));
        book.set(DataComponents.CUSTOM_NAME, Component.translatable(text.title()));
        b.set(at.getX(), at.getY(), at.getZ(), Blocks.LECTERN.defaultBlockState()
                .setValue(LecternBlock.FACING, Direction.EAST).setValue(LecternBlock.HAS_BOOK, true));
        if (level.getBlockEntity(at) instanceof LecternBlockEntity lectern) {
            lectern.setBook(book);
            lectern.setChanged();
        }
    }

    /**
     * Earth banked against the north, east and west walls, three high at the wall and falling away, so the hall
     * reads as a barrow dug into the ground. The south face stays clear: the door opens into the library
     * ({@link WakeLibrary}), and that onto the grass.
     */
    private void mound(int y) {
        for (int x = -R - 3; x <= R + 3; x++) {
            for (int z = -R - 3; z <= R + 3; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                if (edge <= R || z > R && Math.abs(x) <= R) {
                    continue;
                }
                int height = 4 - (edge - R) - Math.max(0, z - R);
                for (int dy = 1; dy <= height; dy++) {
                    if (level.getBlockState(new BlockPos(x, y + dy, z)).canBeReplaced()) {
                        b.set(x, y + dy, z, dy == height ? Blocks.GRASS_BLOCK : Blocks.DIRT);
                    }
                }
            }
        }
    }
}
