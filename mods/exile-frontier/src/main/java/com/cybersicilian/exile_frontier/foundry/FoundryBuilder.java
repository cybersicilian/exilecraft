package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.mixin.ChunkAccessAccessor;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_core.world.DropFreeBuild;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.network.Filterable;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.WrittenBookContent;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.LecternBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Builds the Sunken Foundry once, straight down from the world's center: the Wake Hall on the surface, where
 * every player first wakes from a cryopod (it's the world spawn); a spiral stair of steps around a solid core;
 * the Archive (the bound Archivist); the Keeper's Hall (a working foundry floor); a Keeper's Seal plugging the
 * stair; and under it the labyrinth ({@link FoundryLabyrinth}), with the Descent chamber (the bound Mechanist
 * and the Descent gate, the only way into the Nether) at its far end.
 *
 * <p>Everything below the Wake Hall is Foundry stone ({@link FoundryStone}): blast-proof and next to
 * unbreakable until you have a tool from beyond the Foundry, so the way down is the way it was built.
 *
 * <p>It's placed in code so it always lands at (0, 0). The look comes from {@link FoundryPalette}: weathered
 * block mixes, two-thick walls with pilasters, a stair-step cornice, timber beams with hanging lanterns,
 * glowing vents behind copper grates, and copper that greens as you go down. Warm forge light above, Resonance
 * blue-white at the Descent.
 */
public final class FoundryBuilder {
    static final int SHAFT = 2;   // the stair walks the ring 2 blocks out from the center
    static final ResourceKey<LootTable> UPPER_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("chests/foundry_upper"));
    static final ResourceKey<LootTable> LOWER_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("chests/foundry_lower"));
    /** The Wake Hall's barrels: a newcomer's first few days of food, light and bandages. */
    static final ResourceKey<LootTable> WAKE_SUPPLIES =
            ResourceKey.create(Registries.LOOT_TABLE, ExileFrontier.id("chests/wake_supplies"));

    /** An open box inside the dungeon: interior from min to max, inclusive. */
    record Hall(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
        boolean containsInterior(int x, int y, int z) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }
    }

    /** How one hall is dressed: wall mix and its stairs, floor pair, vent light, depth for copper aging. */
    record Style(FoundryPalette.Mix wall, Block stairs, Block floorA, Block floorB, Block base, Block ventLight,
                 Block hangingLight, double depth) {
    }

    /** What the builder made, for FoundryData, the wake and placing the captives. */
    public record Layout(BlockPos archivist, BlockPos keeper, BlockPos mechanist, BlockPos descent,
                         List<BlockPos> seals, int top, int bottom, List<CryoData.Pod> pods, BlockPos spawn) {
    }

    private final ServerLevel level;
    private final long seed;
    private final List<Hall> halls = new ArrayList<>();
    private final List<BlockPos> seals = new ArrayList<>();
    private BlockPos spawn;

    public FoundryBuilder(ServerLevel level) {
        this.level = level;
        this.seed = labyrinthSeed(level.getSeed());
    }

    /** The Foundry's own seed (its dressing and its labyrinth) for a world seed. */
    static long labyrinthSeed(long worldSeed) {
        return worldSeed ^ 0x5EED_F0DEL;
    }

    public Layout build() {
        int surface = Math.max(groundAt(0, 0), level.getSeaLevel());
        int upperFloor = Math.min(24, surface - 16);
        int keeperFloor = upperFloor - 28;

        List<CryoData.Pod> pods = wakeHall(surface);
        Style archive = new Style(FoundryPalette.DEEPSLATE_WALL, Blocks.DEEPSLATE_BRICK_STAIRS,
                FrontierRegistries.POLISHED_FOUNDRY_STONE.get(), FrontierRegistries.FOUNDRY_TILES.get(),
                FrontierRegistries.CHISELED_FOUNDRY_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.2);
        Style forge = new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                FrontierRegistries.FORGE_STONE.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.45);
        Style[] mazeStyles = {
            new Style(FoundryPalette.DEEPSLATE_WALL, Blocks.DEEPSLATE_TILE_STAIRS,
                    FrontierRegistries.FOUNDRY_TILES.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                    FrontierRegistries.CHISELED_FOUNDRY_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.6),
            new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    FrontierRegistries.FORGE_STONE.get(), FrontierRegistries.FORGE_BRICKS.get(),
                    FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.7),
            new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    FrontierRegistries.FORGE_BRICKS.get(), FrontierRegistries.FORGE_STONE.get(),
                    FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SHROOMLIGHT, Blocks.SOUL_LANTERN, 0.8),
            new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    FrontierRegistries.FORGE_BRICKS.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                    FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SEA_LANTERN, Blocks.SOUL_LANTERN, 0.95),
        };

        Hall upper = hall(upperFloor, 11, 8, archive);
        Hall keeper = hall(keeperFloor, 13, 12, forge);
        dressArchive(upperFloor);
        dressForge(keeperFloor);

        // Under the Keeper's Hall: the labyrinth, cast in Foundry stone, with the Descent at its far end.
        FoundryLabyrinth maze = new FoundryLabyrinth(this, level, seed, keeperFloor - 6, mazeStyles.length,
                k -> mazeStyles[Math.min(k, mazeStyles.length - 1)],
                k -> k == 0 ? FoundryLabyrinth.Theme.WORKS
                        : k >= 3 ? FoundryLabyrinth.Theme.DEEP : FoundryLabyrinth.Theme.FORGE,
                LOWER_LOOT);
        FoundryLabyrinth.Result labyrinth = maze.build();
        int entryFloor = labyrinth.entry().f;
        Hall entry = halls.get(halls.size() - 1);

        spiral(surface - 1, entryFloor);
        railings(surface - 1, upper, keeper, entry);

        // Below the Keeper's Hall the stair is plugged until the Keeper falls: the whole stairwell, two deep.
        int sy = keeperFloor - 4;
        for (int[] c : ring()) {
            for (int y = sy; y <= sy + 1; y++) {
                BlockPos p = new BlockPos(c[0], y, c[1]);
                level.setBlock(p, FrontierRegistries.KEEPER_SEAL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                seals.add(p);
            }
        }

        return new Layout(new BlockPos(0, upperFloor + 1, -9), new BlockPos(0, keeperFloor + 1, -8),
                labyrinth.mechanist(), labyrinth.gate(), List.copyOf(seals), upperFloor + 8, labyrinth.bottom(),
                pods, spawn);
    }

    void addHall(Hall hall) {
        halls.add(hall);
    }

    // ---- block helpers -------------------------------------------------------------------------------------

    /** The real ground at a column: the heightmap counts tree trunks and plants, so walk down past them. */
    private int groundAt(int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        while (y > level.getMinBuildHeight()) {
            BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
            if (below.isAir() || below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES) || below.canBeReplaced()
                    || below.is(BlockTags.FLOWERS) || below.is(BlockTags.SAPLINGS)) {
                y--;
            } else {
                break;
            }
        }
        return y - 1;
    }

    void set(int x, int y, int z, BlockState state) {
        BlockPos pos = new BlockPos(x, y, z);
        // A generated chunk keeps block entity tags (often world gen's "DUMMY" placeholders) pending until
        // something asks for them, and setBlock never clears them. Drop the one here, or it outlives the block
        // and the chunk logs a failed block entity load when it saves (#93). A live block entity is removed by
        // setBlock as usual.
        ((ChunkAccessAccessor) level.getChunkAt(pos)).exileFrontier$pendingBlockEntities().remove(pos);
        level.setBlock(pos, state, Block.UPDATE_CLIENTS);
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    void mix(int x, int y, int z, FoundryPalette.Mix mix) {
        set(x, y, z, mix.pick(seed, x, y, z));
    }

    boolean chance(int x, int y, int z, int inN) {
        return Math.floorMod(FoundryPalette.hash(seed + 17, x, y, z), inN) == 0;
    }

    static BlockState stair(Block stairs, Direction facing, boolean upsideDown) {
        return stairs.defaultBlockState().setValue(StairBlock.FACING, facing)
                .setValue(StairBlock.HALF, upsideDown ? Half.TOP : Half.BOTTOM);
    }

    static BlockState hanging(Block lantern) {
        return lantern.defaultBlockState().setValue(LanternBlock.HANGING, true);
    }

    static BlockState candles(int count) {
        return Blocks.CANDLE.defaultBlockState().setValue(CandleBlock.CANDLES, count).setValue(CandleBlock.LIT, true);
    }

    /** Whether a position is inside a hall or its two-thick walls, floor and ceiling. */
    boolean inHallShell(int x, int y, int z) {
        for (Hall h : halls) {
            if (x >= h.minX() - 2 && x <= h.maxX() + 2 && z >= h.minZ() - 2 && z <= h.maxZ() + 2
                    && y >= h.minY() - 2 && y <= h.maxY() + 2) {
                return true;
            }
        }
        return false;
    }

    boolean inAnyHall(int x, int y, int z) {
        for (Hall h : halls) {
            if (h.containsInterior(x, y, z)) {
                return true;
            }
        }
        return false;
    }

    void chest(int x, int y, int z, ResourceKey<LootTable> loot) {
        BlockPos pos = new BlockPos(x, y, z);
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), Block.UPDATE_CLIENTS);
        RandomizableContainer.setBlockEntityLootTable(level, level.random, pos, loot);
    }

    // ---- the Wake Hall -------------------------------------------------------------------------------------

    static final int WAKE_R = 8; // the hall's walls stand this far out from the shaft

    /**
     * The Wake Hall over the shaft, where everyone starts: a stone hall with a hipped roof, eleven cryopods set
     * into its walls, and the Foundry's stair opening in the middle of the floor. Each pod stands in an alcove,
     * lit cold from above, its machinery bulging out of the wall behind. They start sealed. Beside the door, the
     * Resonance panel sets the world's mode.
     */
    private List<CryoData.Pod> wakeHall(int y) {
        int r = WAKE_R;
        // Clear the plot and fill a foundation down to the ground, so it never stands on stilts.
        for (int x = -r - 3; x <= r + 3; x++) {
            for (int z = -r - 3; z <= r + 3; z++) {
                for (int dy = 1; dy <= 24; dy++) {
                    set(x, y + dy, z, Blocks.AIR);
                }
                for (int fy = y - 1; fy > level.getMinBuildHeight()
                        && level.getBlockState(new BlockPos(x, fy, z)).canBeReplaced(); fy--) {
                    mix(x, fy, z, FoundryPalette.RUBBLE);
                }
                int edge = Math.max(Math.abs(x), Math.abs(z));
                set(x, y, z, edge >= r ? Blocks.POLISHED_TUFF
                        : edge == 5 ? FoundryPalette.copperTrim(0.0)
                        : ((x + z) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE : Blocks.TUFF_BRICKS);
            }
        }
        Block trim = FoundryPalette.copperTrim(0.0);
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                boolean wall = Math.abs(x) == r || Math.abs(z) == r;
                boolean corner = Math.abs(x) == r && Math.abs(z) == r;
                for (int dy = 1; dy <= 6; dy++) {
                    if (!wall) {
                        set(x, y + dy, z, Blocks.AIR);
                    } else if (corner) {
                        set(x, y + dy, z, Blocks.POLISHED_DEEPSLATE);
                    } else if (dy == 1) {
                        set(x, y + dy, z, Blocks.POLISHED_TUFF);
                    } else if (dy == 5) {
                        set(x, y + dy, z, trim);
                    } else {
                        mix(x, y + dy, z, FoundryPalette.GATEHOUSE_WALL);
                    }
                }
                set(x, y + 7, z, Blocks.POLISHED_DEEPSLATE);
            }
        }
        // The pods: three on each wall, two on the south either side of the door.
        List<CryoData.Pod> pods = new ArrayList<>();
        for (Direction side : new Direction[]{Direction.NORTH, Direction.EAST, Direction.WEST, Direction.SOUTH}) {
            for (int t : side == Direction.SOUTH ? new int[]{-4, 4} : new int[]{-4, 0, 4}) {
                pods.add(pod(y, side, t));
            }
        }
        // The arched doorway, three wide, south.
        for (int dy = 1; dy <= 3; dy++) {
            for (int x = -1; x <= 1; x++) {
                set(x, y + dy, r, Blocks.AIR);
            }
        }
        set(-1, y + 3, r, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.EAST, true));
        set(1, y + 3, r, stair(Blocks.POLISHED_DEEPSLATE_STAIRS, Direction.WEST, true));
        set(-2, y + 2, r + 1, Blocks.LANTERN.defaultBlockState());
        set(2, y + 2, r + 1, Blocks.LANTERN.defaultBlockState());
        set(-2, y + 1, r + 1, Blocks.POLISHED_DEEPSLATE_WALL);
        set(2, y + 1, r + 1, Blocks.POLISHED_DEEPSLATE_WALL);
        // A hipped roof of deepslate tiles, overhanging by one, with a Resonance spire at the peak.
        int peak = r + 1;
        for (int k = 0; k <= peak; k++) {
            int rr = peak - k;
            int ry = y + 7 + k;
            for (int x = -rr; x <= rr; x++) {
                for (int z = -rr; z <= rr; z++) {
                    if (Math.abs(x) == rr || Math.abs(z) == rr) {
                        Direction out = Math.abs(x) == rr && Math.abs(x) >= Math.abs(z)
                                ? (x > 0 ? Direction.WEST : Direction.EAST)
                                : (z > 0 ? Direction.NORTH : Direction.SOUTH);
                        set(x, ry, z, rr == 0 ? Blocks.DEEPSLATE_TILES.defaultBlockState()
                                : stair(Blocks.DEEPSLATE_TILE_STAIRS, out, false));
                    } else if (k > 0) {
                        set(x, ry, z, Blocks.DEEPSLATE_TILES);
                    }
                }
            }
        }
        set(0, y + 8 + peak, 0, FoundryPalette.brass());
        set(0, y + 9 + peak, 0, Blocks.LIGHTNING_ROD);
        set(0, y + 10 + peak, 0, Blocks.END_ROD);
        // Inside: lanterns on chains, supply barrels by the door, frost on the floor in front of the pods.
        for (int[] p : new int[][]{{-4, -4}, {4, -4}, {-4, 4}, {4, 4}}) {
            set(p[0], y + 6, p[1], Blocks.CHAIN);
            set(p[0], y + 5, p[1], hanging(Blocks.LANTERN));
        }
        for (int bx : new int[]{-r + 1, r - 1}) {
            set(bx, y + 1, r - 1, Blocks.BARREL);
            RandomizableContainer.setBlockEntityLootTable(level, level.random, new BlockPos(bx, y + 1, r - 1),
                    WAKE_SUPPLIES);
        }
        wakeLog(new BlockPos(-2, y + 1, r - 2));
        // The Resonance panel beside the door, facing in: the group sets the world's mode here (#183).
        set(-2, y + 2, r, FrontierRegistries.RESONANCE_PANEL.get().defaultBlockState()
                .setValue(com.cybersicilian.exile_frontier.boss.ResonancePanelBlock.FACING, Direction.NORTH));
        // Across the door from those two, their pair: the Specimen Glass and the Reckoning Board.
        WakeDevices.place(level, y);
        set(r - 1, y + 2, r - 1, candles(3));
        for (CryoData.Pod pod : pods) {
            BlockPos front = pod.at().relative(pod.out(), 2);
            if (chance(front.getX(), y, front.getZ(), 2)) {
                level.setBlock(front, Blocks.SNOW.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
        }
        spawn = new BlockPos(0, y + 1, 5);
        return pods;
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
        set(at.getX(), at.getY(), at.getZ(), Blocks.LECTERN.defaultBlockState()
                .setValue(LecternBlock.FACING, Direction.EAST).setValue(LecternBlock.HAS_BOOK, true));
        if (level.getBlockEntity(at) instanceof LecternBlockEntity lectern) {
            lectern.setBook(book);
            lectern.setChanged();
        }
    }

    /** One cryopod in the wall on the given side, t blocks along it. Returns where its sleeper stands. */
    private CryoData.Pod pod(int y, Direction side, int t) {
        int r = WAKE_R;
        Direction along = side.getClockWise();
        BlockPos wall = new BlockPos(side.getStepX() * r + along.getStepX() * t, y,
                side.getStepZ() * r + along.getStepZ() * t);
        BlockPos inside = wall.relative(side);
        BlockPos back = inside.relative(side);
        for (int s = -1; s <= 1; s += 2) {
            for (int dy = 1; dy <= 3; dy++) {
                for (BlockPos p : new BlockPos[]{wall, inside, back}) {
                    level.setBlock(p.relative(along, s).above(dy), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                            Block.UPDATE_CLIENTS);
                }
            }
        }
        for (int s = -1; s <= 1; s++) {
            for (BlockPos p : new BlockPos[]{inside, back}) {
                level.setBlock(p.relative(along, s).above(4), Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
                level.setBlock(p.relative(along, s), Blocks.POLISHED_DEEPSLATE.defaultBlockState(),
                        Block.UPDATE_CLIENTS);
            }
        }
        level.setBlock(inside, Blocks.WAXED_OXIDIZED_CUT_COPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        BlockState podState = FrontierRegistries.CRYOPOD.get().defaultBlockState()
                .setValue(CryopodBlock.FACING, side.getOpposite());
        level.setBlock(inside.above(), podState.setValue(CryopodBlock.HALF, DoubleBlockHalf.LOWER), Block.UPDATE_CLIENTS);
        level.setBlock(inside.above(2), podState.setValue(CryopodBlock.HALF, DoubleBlockHalf.UPPER), Block.UPDATE_CLIENTS);
        level.setBlock(inside.above(3), Blocks.SEA_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(back.above(), Blocks.WAXED_EXPOSED_COPPER.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(back.above(2), Blocks.WAXED_COPPER_BULB.defaultBlockState()
                .setValue(net.minecraft.world.level.block.CopperBulbBlock.LIT, true), Block.UPDATE_CLIENTS);
        level.setBlock(back.above(3), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wall.above(), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wall.above(2), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.setBlock(wall.above(3), FoundryPalette.copperTrim(0.0).defaultBlockState(), Block.UPDATE_CLIENTS);
        return new CryoData.Pod(inside.above(), side.getOpposite());
    }

    // ---- halls ---------------------------------------------------------------------------------------------

    /** A hall centered on the shaft: half-width r, interior height h, floor at floorY. Walls are two thick. */
    private Hall hall(int floorY, int r, int h, Style style) {
        Block trim = FoundryPalette.copperTrim(style.depth());
        Block grate = FoundryPalette.copperGrate(style.depth());
        int top = floorY + h;
        for (int x = -r - 2; x <= r + 2; x++) {
            for (int z = -r - 2; z <= r + 2; z++) {
                int edge = Math.max(Math.abs(x), Math.abs(z));
                mix(x, floorY - 1, z, FoundryPalette.RUBBLE);
                if (edge > r) {
                    mix(x, floorY, z, style.wall());
                } else if (edge == r) {
                    set(x, floorY, z, style.base());
                } else {
                    int ring = (int) Math.round(Math.sqrt(x * x + z * z));
                    if (ring == r - 3 || ring == 5) {
                        set(x, floorY, z, trim);
                    } else {
                        set(x, floorY, z, ((x + z) & 1) == 0 ? style.floorA() : style.floorB());
                    }
                }
                for (int y = floorY + 1; y <= top; y++) {
                    if (edge > r) {
                        mix(x, y, z, style.wall());
                    } else {
                        set(x, y, z, Blocks.AIR);
                    }
                }
                mix(x, top + 1, z, style.wall());
                mix(x, top + 2, z, style.wall());
            }
        }
        // Pilasters every four blocks along each wall, with a chiseled base and a copper capital.
        for (int t = -r; t <= r; t += 4) {
            for (int[] p : new int[][]{{t, -r}, {t, r}, {-r, t}, {r, t}}) {
                set(p[0], floorY + 1, p[1], style.base());
                for (int y = floorY + 2; y < top; y++) {
                    set(p[0], y, p[1], FrontierRegistries.POLISHED_FOUNDRY_STONE.get());
                }
                set(p[0], top, p[1], trim);
            }
        }
        // Between pilasters: a stair-step cornice under the ceiling and a glowing vent mid-wall.
        for (int t = -r; t <= r; t++) {
            boolean pilaster = Math.floorMod(t + r, 4) == 0;
            if (pilaster) {
                continue;
            }
            cornice(t, -r, top, Direction.NORTH, style);
            cornice(t, r, top, Direction.SOUTH, style);
            cornice(-r, t, top, Direction.WEST, style);
            cornice(r, t, top, Direction.EAST, style);
            if (Math.floorMod(t + r, 4) == 2) {
                int vy = floorY + Math.max(3, h / 2);
                vent(t, vy, -r - 1, 0, -1, grate, style.ventLight());
                vent(t, vy, r + 1, 0, 1, grate, style.ventLight());
                vent(-r - 1, vy, t, -1, 0, grate, style.ventLight());
                vent(r + 1, vy, t, 1, 0, grate, style.ventLight());
            }
        }
        // Timber beams north to south every four blocks, with lanterns on chains.
        for (int x = -r + 4; x <= r - 4; x += 4) {
            if (Math.abs(x) <= SHAFT + 1) {
                continue;
            }
            for (int z = -r; z <= r; z++) {
                set(x, top, z, Blocks.STRIPPED_DARK_OAK_LOG.defaultBlockState()
                        .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Z));
                if (Math.floorMod(z + r, 4) == 2 && h >= 7) {
                    set(x, top - 1, z, Blocks.CHAIN);
                    set(x, top - 2, z, hanging(style.hangingLight()));
                }
            }
        }
        // Cobwebs in a few corners up top.
        for (int[] c : new int[][]{{-r + 1, -r + 1}, {r - 1, -r + 1}, {-r + 1, r - 1}, {r - 1, r - 1}}) {
            if (chance(c[0], top, c[1], 2)) {
                set(c[0], top - 1, c[1], Blocks.COBWEB);
            }
        }
        Hall hall = new Hall(-r, floorY + 1, -r, r, top, r);
        halls.add(hall);
        return hall;
    }

    private void cornice(int x, int z, int top, Direction wallSide, Style style) {
        // An upside-down stair whose full side faces the wall: a beveled edge where wall meets ceiling.
        set(x, top, z, stair(style.stairs(), wallSide.getOpposite(), true));
    }

    /** A copper grate set into the inner wall face with a light block behind it, glowing through. */
    private void vent(int x, int y, int z, int dx, int dz, Block grate, Block light) {
        set(x, y, z, grate);
        set(x + dx, y, z + dz, light);
    }

    // ---- dressing ------------------------------------------------------------------------------------------

    /** The Archive: shelves along the walls, reading tables, candles, and the Archivist's barred alcove. */
    private void dressArchive(int f) {
        for (int z = -9; z <= 9; z++) {
            if (Math.floorMod(z + 11, 4) == 0 || Math.abs(z) <= 1) {
                continue; // leave pilasters and a gap in the middle of each wall
            }
            for (int x : new int[]{-10, 10}) {
                for (int dy = 1; dy <= 3; dy++) {
                    set(x, f + dy, z, chance(x, f + dy, z, 3) ? Blocks.CHISELED_BOOKSHELF : Blocks.BOOKSHELF);
                }
                if (chance(x, f + 4, z, 3)) {
                    set(x, f + 4, z, candles(1 + Math.floorMod(z, 3)));
                }
            }
        }
        // Two long reading tables.
        for (int x : new int[]{-6, 6}) {
            for (int z = 2; z <= 6; z++) {
                set(x, f + 1, z, Blocks.DARK_OAK_FENCE);
                set(x, f + 2, z, Blocks.DARK_OAK_SLAB.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM));
            }
            set(x, f + 3, 3, candles(2));
            set(x, f + 3, 5, Blocks.LECTERN);
        }
        // The Archivist's alcove: a lectern, candles, and iron bars he can't leave.
        set(0, f + 1, -10, Blocks.LECTERN);
        set(-1, f + 1, -10, Blocks.CHISELED_BOOKSHELF);
        set(1, f + 1, -10, Blocks.CHISELED_BOOKSHELF);
        set(-1, f + 2, -10, candles(3));
        set(1, f + 2, -10, candles(2));
        for (int x = -2; x <= 2; x++) {
            set(x, f + 1, -7, Blocks.IRON_BARS);
            set(x, f + 2, -7, Blocks.IRON_BARS);
            set(x, f + 3, -7, Blocks.IRON_BARS);
        }
        set(0, f + 1, -7, Blocks.AIR);
        set(0, f + 2, -7, Blocks.AIR);
        set(0, f + 3, -7, Blocks.CHAIN);
        chest(-9, f + 1, -6, UPPER_LOOT);
        chest(9, f + 1, -6, UPPER_LOOT);
        // Moss creeping in from the surface.
        for (int x = -10; x <= 10; x++) {
            for (int z = -10; z <= 10; z++) {
                if (chance(x, f, z, 23) && level.getBlockState(new BlockPos(x, f + 1, z)).isAir()) {
                    set(x, f + 1, z, Blocks.MOSS_CARPET);
                }
            }
        }
    }

    /** The Keeper's Hall: a working foundry floor with lava channels under grates, casting basins, the bench. */
    private void dressForge(int f) {
        Block grate = FoundryPalette.copperGrate(0.55);
        int c = 11; // the channel runs just inside the pilasters
        for (int t = -c; t <= c; t++) {
            for (int[] p : new int[][]{{t, -c}, {t, c}, {-c, t}, {c, t}}) {
                set(p[0], f - 2, p[1], Blocks.BLACKSTONE);
                set(p[0], f - 1, p[1], Blocks.LAVA);
                set(p[0], f, p[1], grate);
            }
        }
        // Casting basins along the south side, under chains, and quench basins of water opposite.
        for (int x = -8; x <= 8; x += 4) {
            set(x, f + 1, 9, Blocks.LAVA_CAULDRON);
            for (int y = f + 2; y < f + 12; y++) {
                set(x, y, 9, Blocks.CHAIN);
            }
            set(x, f + 1, -9, Blocks.WATER_CAULDRON);
        }
        // The Keeper's casting bench.
        set(0, f + 1, -12, Blocks.ANVIL);
        set(-1, f + 1, -12, Blocks.SMITHING_TABLE);
        set(1, f + 1, -12, Blocks.BLAST_FURNACE);
        set(-2, f + 1, -12, Blocks.GRINDSTONE);
        set(2, f + 1, -12, Blocks.BLAST_FURNACE);
        // Ingot stacks and scrap.
        for (int[] p : new int[][]{{-9, -5}, {9, 5}, {-9, 5}, {9, -5}}) {
            set(p[0], f + 1, p[1], Blocks.WAXED_EXPOSED_COPPER);
            set(p[0], f + 2, p[1], Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB);
        }
    }

    // ---- the stair -----------------------------------------------------------------------------------------

    /**
     * The stair: a step per block down, walking the ring around a solid 3x3 core. Each step is a stair block
     * with a slab under it; outside the halls the shaft has walls, with a lantern niche every six blocks.
     */
    private void spiral(int topY, int bottomY) {
        int[][] ring = ring();
        for (int y = topY + 1; y >= bottomY; y--) {
            for (int x = -SHAFT; x <= SHAFT; x++) {
                for (int z = -SHAFT; z <= SHAFT; z++) {
                    boolean core = Math.abs(x) <= 1 && Math.abs(z) <= 1;
                    if (y == topY + 1 && !core) {
                        continue; // keep the Wake Hall floor's opening as the shaft's mouth
                    }
                    if (core) {
                        set(x, y, z, x == 0 && z == 0 ? FrontierRegistries.POLISHED_FOUNDRY_STONE.get()
                                : FrontierRegistries.FOUNDRY_BRICKS.get());
                    } else {
                        set(x, y, z, Blocks.AIR);
                    }
                }
            }
            boolean walled = !inAnyHall(0, y, -SHAFT - 1) && !inAnyHall(0, y + 1, -SHAFT - 1)
                    && !inAnyHall(0, y - 1, -SHAFT - 1);
            if (walled && y <= topY) {
                for (int x = -SHAFT - 1; x <= SHAFT + 1; x++) {
                    for (int z = -SHAFT - 1; z <= SHAFT + 1; z++) {
                        if (Math.abs(x) == SHAFT + 1 || Math.abs(z) == SHAFT + 1) {
                            if ((topY - y) % 12 == 0) {
                                set(x, y, z, FoundryPalette.copperTrim((topY - y) / 120.0));
                            } else {
                                mix(x, y, z, FoundryPalette.DEEPSLATE_WALL);
                            }
                        }
                    }
                }
                if ((topY - y) % 6 == 3) {
                    int[] p = ring[Math.floorMod(topY - y + 8, ring.length)];
                    int wx = p[0] == SHAFT ? SHAFT + 1 : p[0] == -SHAFT ? -SHAFT - 1 : p[0];
                    int wz = p[1] == SHAFT ? SHAFT + 1 : p[1] == -SHAFT ? -SHAFT - 1 : p[1];
                    set(wx, y, wz, Blocks.LANTERN.defaultBlockState());
                }
            }
        }
        // Clear the opening in the Wake Hall floor, and rail it, open by the first step.
        for (int x = -SHAFT; x <= SHAFT; x++) {
            for (int z = -SHAFT; z <= SHAFT; z++) {
                if (Math.abs(x) > 1 || Math.abs(z) > 1) {
                    set(x, topY + 1, z, Blocks.AIR);
                }
            }
        }
        set(0, topY + 2, 0, Blocks.LANTERN.defaultBlockState());
        for (int x = -SHAFT - 1; x <= SHAFT + 1; x++) {
            for (int z = -SHAFT - 1; z <= SHAFT + 1; z++) {
                boolean edge = Math.abs(x) == SHAFT + 1 || Math.abs(z) == SHAFT + 1;
                if (edge && Math.max(Math.abs(x - ring[0][0]), Math.abs(z - ring[0][1])) > 1) {
                    set(x, topY + 2, z, Blocks.POLISHED_DEEPSLATE_WALL);
                }
            }
        }
        for (int i = 0, y = topY; y >= bottomY; i++, y--) {
            int[] p = ring[i % ring.length];
            int[] prev = ring[Math.floorMod(i - 1, ring.length)];
            Direction up = Direction.fromDelta(prev[0] - p[0], 0, prev[1] - p[1]);
            set(p[0], y, p[1], up == null ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                    : stair(Blocks.POLISHED_DEEPSLATE_STAIRS, up, false));
            if (y - 1 >= bottomY) {
                set(p[0], y - 1, p[1], Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState()
                        .setValue(SlabBlock.TYPE, SlabType.TOP));
            }
        }
    }

    /** In each hall the shaft stands free, so ring it with a low wall, open where the stair meets the floor. */
    private void railings(int topY, Hall... hs) {
        int[][] ring = ring();
        int r = SHAFT + 1;
        for (Hall h : hs) {
            int floor = h.minY() - 1;
            int[] landing = ring[(topY - floor) % ring.length];
            for (int x = -r; x <= r; x++) {
                for (int z = -r; z <= r; z++) {
                    if (Math.abs(x) != r && Math.abs(z) != r) {
                        continue;
                    }
                    if (Math.max(Math.abs(x - landing[0]), Math.abs(z - landing[1])) <= 1) {
                        continue;
                    }
                    set(x, floor + 1, z, Blocks.POLISHED_DEEPSLATE_WALL);
                }
            }
        }
    }

    /** The 16 cells of the 5x5 ring around the core, in walking order. */
    static int[][] ring() {
        List<int[]> cells = new ArrayList<>();
        for (int x = -SHAFT; x < SHAFT; x++) cells.add(new int[]{x, -SHAFT});
        for (int z = -SHAFT; z < SHAFT; z++) cells.add(new int[]{SHAFT, z});
        for (int x = SHAFT; x > -SHAFT; x--) cells.add(new int[]{x, SHAFT});
        for (int z = SHAFT; z > -SHAFT; z--) cells.add(new int[]{-SHAFT, z});
        return cells.toArray(new int[0][]);
    }

    // ---- the Nether landing --------------------------------------------------------------------------------

    /** A sealed blackstone pocket in the Nether with the Ascent gate, so the Descent always lands somewhere safe. */
    public static BlockPos buildNetherLanding(ServerLevel nether, BlockPos at) {
        DropFreeBuild.run(nether, () -> carveNetherLanding(nether, at)); // crimson roots and the like, broken quietly
        return at;
    }

    private static void carveNetherLanding(ServerLevel nether, BlockPos at) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int dy = -1; dy <= 5; dy++) {
                    boolean shell = Math.abs(x) == 4 || Math.abs(z) == 4 || dy == -1 || dy == 5;
                    BlockState state;
                    if (!shell) {
                        state = Blocks.AIR.defaultBlockState();
                    } else if (dy == -1) {
                        state = ((x + z) & 1) == 0 ? Blocks.POLISHED_BLACKSTONE.defaultBlockState()
                                : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                    } else if (Math.abs(x) == 4 && Math.abs(z) == 4) {
                        state = Blocks.GILDED_BLACKSTONE.defaultBlockState();
                    } else if (dy == 2 && (Math.abs(x) == 4 ^ Math.abs(z) == 4) && (x == 0 || z == 0)) {
                        state = Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState();
                    } else {
                        state = Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
                    }
                    nether.setBlock(at.offset(x, dy, z), state, Block.UPDATE_CLIENTS);
                }
            }
        }
        // A doorway east, out into the Nether.
        for (int dy = 0; dy <= 2; dy++) {
            nether.setBlock(at.offset(4, dy, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        nether.setBlock(at.offset(-3, -1, 0), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        nether.setBlock(at.offset(-2, 0, 0), FrontierRegistries.ASCENT_GATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int[] p : new int[][]{{2, 2}, {-2, -2}, {2, -2}, {-2, 2}}) {
            nether.setBlock(at.offset(p[0], 4, p[1]), Blocks.CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
            nether.setBlock(at.offset(p[0], 3, p[1]), hanging(Blocks.SOUL_LANTERN), Block.UPDATE_CLIENTS);
        }
    }
}
