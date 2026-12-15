package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.world.rewrite.LootHolds;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlock;
import com.cybersicilian.exile_frontier.boss.omen.BossOmenBlockEntity;
import com.cybersicilian.exile_frontier.mixin.ChunkAccessAccessor;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_core.smelting.SmeltingRegistry;
import com.cybersicilian.exile_core.world.DropFreeBuild;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoorHingeSide;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.Half;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Builds the Sunken Foundry once, straight down from the world's center: the Wake Hall on the surface
 * ({@link WakeHall}), where every player first wakes from a cryopod (it's the world spawn); the stair down
 * ({@link FoundryStair}); the Archive ({@link FoundryArchive}, the bound Archivist among the cells); the Keeper's
 * Hall (a working foundry floor); a Keeper's Seal plugging the stair; and under it the labyrinth
 * ({@link FoundryLabyrinth}), with the Descent chamber (the bound Mechanist and the Descent gate, the north pole's
 * way down to the Undergarden, {@code docs/globe.md}) at its far end.
 *
 * <p>Everything below the Wake Hall is Foundry stone ({@link FoundryStone}): blast-proof and next to
 * unbreakable until you have a tool from beyond the Foundry, so the way down is the way it was built.
 *
 * <p>It's placed in code so it always lands at (0, 0). The look comes from {@link FoundryPalette} and
 * {@link FoundryDecor}. The top reads as a dungeon (Ian, 2026-12-01): a barrow over the pods, a catacomb stair,
 * a vaulted crypt library and a prison layer, lit in pools by candles and cold flame, with dark between. Below
 * it, the working Foundry: two-thick walls with pilasters, timber beams, glowing vents behind copper grates, and
 * copper that greens as you go down. Warm forge light there, Resonance blue-white at the Descent.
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

    /**
     * How one hall is dressed: wall mix and its stairs, floor pair, vent light, depth for copper aging, and the
     * accents that make a labyrinth layer its own place ({@link FoundryAccents}).
     */
    record Style(FoundryPalette.Mix wall, Block stairs, Block floorA, Block floorB, Block base, Block ventLight,
                 Block hangingLight, double depth, FoundryAccents.Layer layer) {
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

    /** How far under the hall's floor the Archive's floor lies (at most), the Keeper's under that, the maze's top under that. */
    static final int ARCHIVE_DEPTH = 16;
    static final int KEEPER_DEPTH = 28;
    static final int MAZE_DEPTH = 6;
    /** The labyrinth's layers, one dressing each (the build's {@code mazeStyles}). */
    static final int MAZE_LAYERS = 4;

    /**
     * The Wake Hall's floor for the land at the centre, {@code ground}: at sea level over water or land a little under
     * it, as the land is otherwise. Dry land far under sea level means the world has no sea there (a superflat world,
     * #1889): the hall sinks to the land, but never so low that the labyrinth's last layer would pass the world's floor.
     * What then stands over the land is heaped into a hill by {@link WakeGround#bury}.
     */
    static int surface(ServerLevel level, int ground) {
        boolean dry = level.getFluidState(new BlockPos(0, ground, 0)).isEmpty();
        int sea = level.getSeaLevel();
        int y = dry && sea - ground > WakeGround.REACH ? ground : Math.max(ground, sea);
        int lowest = ARCHIVE_DEPTH + KEEPER_DEPTH + MAZE_DEPTH
                + FoundryLabyrinth.lowestTop(level.getMinBuildHeight(), MAZE_LAYERS);
        return Math.max(y, lowest);
    }

    public Layout build() {
        int ground = groundAt(level, 0, 0);
        int surface = surface(level, ground);
        int upperFloor = Math.min(24, surface - ARCHIVE_DEPTH);
        int keeperFloor = upperFloor - KEEPER_DEPTH;
        int mazeTop = keeperFloor - MAZE_DEPTH;

        List<CryoData.Pod> pods = new WakeHall(this).build(surface);
        new WakeLibrary(this).build(surface); // the antechamber in front of its door, where the guides are kept
        new WakeLodge(this).build(surface); // the residential wing, where rescued people lodge until placed
        WakeGround.grade(this, surface); // banked down to the land or cut back to it, on a slope, not sheer
        spawn = new BlockPos(0, surface + 1, 5);
        Style forge = new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                FrontierRegistries.FORGE_STONE.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.45,
                FoundryAccents.Layer.POURING);
        Style[] mazeStyles = {
            new Style(FoundryPalette.CRYPT_WALL, FoundryPalette.shape("foundry_tile_stairs"),
                    FrontierRegistries.FOUNDRY_TILES.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                    FrontierRegistries.CHISELED_FOUNDRY_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.6,
                    FoundryAccents.Layer.PRISON),
            new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    FrontierRegistries.FORGE_STONE.get(), FrontierRegistries.FORGE_BRICKS.get(),
                    FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SHROOMLIGHT, Blocks.LANTERN, 0.7,
                    FoundryAccents.Layer.POURING),
            new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    FrontierRegistries.FORGE_BRICKS.get(), FrontierRegistries.FORGE_STONE.get(),
                    FrontierRegistries.CHISELED_FORGE_STONE.get(), Blocks.SHROOMLIGHT, Blocks.SOUL_LANTERN, 0.8,
                    FoundryAccents.Layer.CISTERN),
            new Style(FoundryPalette.BLACKSTONE_WALL, Blocks.POLISHED_BLACKSTONE_BRICK_STAIRS,
                    FrontierRegistries.FORGE_BRICKS.get(), FrontierRegistries.POLISHED_FOUNDRY_STONE.get(),
                    FrontierRegistries.CHISELED_FORGE_STONE.get(), FrontierRegistries.LIT_RESONANCE_CRYSTAL.get(), Blocks.SOUL_LANTERN, 0.95,
                    FoundryAccents.Layer.DEEP),
        };

        Hall upper = FoundryArchive.build(this, upperFloor);
        Hall keeper = hall(keeperFloor, 13, 12, forge);
        dressForge(keeperFloor);

        // Under the Keeper's Hall: the labyrinth, cast in Foundry stone, with the Descent at its far end.
        FoundryLabyrinth maze = new FoundryLabyrinth(this, level, seed, mazeTop, MAZE_LAYERS,
                k -> mazeStyles[Math.min(k, mazeStyles.length - 1)],
                k -> k == 0 ? FoundryLabyrinth.Theme.PRISON
                        : k >= 3 ? FoundryLabyrinth.Theme.DEEP : FoundryLabyrinth.Theme.FORGE);
        FoundryLabyrinth.Result labyrinth = maze.build();
        int entryFloor = labyrinth.entry().f;
        Hall entry = halls.get(halls.size() - 1);

        FoundryStair.spiral(this, surface - 1, entryFloor);
        FoundryStair.railings(this, surface - 1, upper, keeper, entry);

        // Below the Keeper's Hall the stair is plugged until the Keeper falls: the whole stairwell, two deep.
        int sy = keeperFloor - 4;
        for (int[] c : FoundryStair.ring()) {
            for (int y = sy; y <= sy + 1; y++) {
                BlockPos p = new BlockPos(c[0], y, c[1]);
                level.setBlock(p, FrontierRegistries.KEEPER_SEAL.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                seals.add(p);
            }
        }
        if (surface - ground > WakeGround.REACH) {
            WakeGround.bury(this, surface, mazeTop, ground); // the land lies too far under it to grade to (#1889)
        }

        ColdRoom.build(this, surface); // the Archon's workshop, its stair and the sealed hatch (#3221)

        return new Layout(new BlockPos(0, upperFloor + 1, -9), new BlockPos(0, keeperFloor + 1, -8),
                labyrinth.mechanist(), labyrinth.gate(), List.copyOf(seals), upperFloor + FoundryArchive.H,
                labyrinth.bottom(),
                pods, spawn);
    }

    void addHall(Hall hall) {
        halls.add(hall);
    }

    ServerLevel level() {
        return level;
    }

    // ---- block helpers -------------------------------------------------------------------------------------

    static final int WAKE_R = WakeHall.R; // the Wake Hall's walls stand this far out from the shaft

    /**
     * The real ground at a column, or the water over it: the heightmap counts tree trunks and plants, so walk down
     * past them.
     */
    static int groundAt(ServerLevel level, int x, int z) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        while (y > level.getMinBuildHeight()) {
            BlockState below = level.getBlockState(new BlockPos(x, y - 1, z));
            if (below.getFluidState().isEmpty() && (below.isAir() || below.is(BlockTags.LOGS) || below.is(BlockTags.LEAVES)
                    || below.canBeReplaced() || below.is(BlockTags.FLOWERS) || below.is(BlockTags.SAPLINGS))) {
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
        level.setBlock(pos, com.cybersicilian.exile_core.world.rewrite.StructureRewrites.rewriteOne(state), Block.UPDATE_CLIENTS);   // pack stations, never vanilla work blocks (#2417)
    }

    /** A work block the pack keeps, by id, or the second id when the first mod is absent (#3215). */
    static Block station(String id, String otherwise) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(net.minecraft.resources.ResourceLocation.parse(id))
                .orElseGet(() -> net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(net.minecraft.resources.ResourceLocation.parse(otherwise)));
    }

    void set(int x, int y, int z, Block block) {
        set(x, y, z, block.defaultBlockState());
    }

    /** A door in a doorway, both halves, facing {@code facing}; a doorway left as air never closes into a room (#3198). */
    void door(int x, int y, int z, Block door, Direction facing, boolean rightHinge) {
        BlockState s = door.defaultBlockState().setValue(DoorBlock.FACING, facing)
                .setValue(DoorBlock.HINGE, rightHinge ? DoorHingeSide.RIGHT : DoorHingeSide.LEFT);
        set(x, y, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.LOWER));
        set(x, y + 1, z, s.setValue(DoorBlock.HALF, DoubleBlockHalf.UPPER));
    }

    void mix(int x, int y, int z, FoundryPalette.Mix mix) {
        set(x, y, z, pick(mix, x, y, z));
    }

    /** What {@link #mix} would set at a spot, without setting it. */
    BlockState pick(FoundryPalette.Mix mix, int x, int y, int z) {
        return mix.pick(seed, x, y, z);
    }

    boolean chance(int x, int y, int z, int inN) {
        return roll(x, y, z, inN) == 0;
    }

    /** A hashed pick from 0 to n - 1 for a position: the same world always makes the same choice. */
    int roll(int x, int y, int z, int n) {
        return (int) Math.floorMod(FoundryPalette.hash(seed + 17, x, y, z), (long) n);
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
        level.setBlock(pos, LootHolds.forLoot(Blocks.CHEST.defaultBlockState()), Block.UPDATE_CLIENTS); // a find (docs/loot-finds.md)
        RandomizableContainer.setBlockEntityLootTable(level, level.random, pos, loot);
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

    /** A bell jack on the wall behind (x, y, z), facing out from it; only into open air with whole wall behind. */
    void jack(int x, int y, int z, Direction facing) {
        BlockPos at = new BlockPos(x, y, z);
        BlockPos wall = at.relative(facing.getOpposite());
        if (level.getBlockState(at).isAir() && level.getBlockState(wall).isSolidRender(level, wall)) {
            set(x, y, z, FrontierRegistries.BELL_JACK.get().defaultBlockState().setValue(FoundryWorks.BellJack.FACING, facing));
        }
    }

    /** A copper grate set into the inner wall face with a light block behind it, glowing through. */
    private void vent(int x, int y, int z, int dx, int dz, Block grate, Block light) {
        set(x, y, z, grate);
        set(x + dx, y, z + dz, light);
    }

    // ---- the Keeper's Hall -----------------------------------------------------------------------------

    /**
     * The Keeper's Hall: a working foundry floor with channels of molten bell-metal under grates, casting pits that
     * ladles pour into, the bench, and bell jacks striking the hours over the shops.
     */
    private void dressForge(int f) {
        Block grate = FoundryPalette.copperGrate(0.55);
        BlockState molten = FoundryWorks.molten();
        int c = 11; // the channel runs just inside the pilasters
        for (int t = -c; t <= c; t++) {
            for (int[] p : new int[][]{{t, -c}, {t, c}, {-c, t}, {c, t}}) {
                set(p[0], f - 2, p[1], Blocks.BLACKSTONE);
                set(p[0], f - 1, p[1], molten);
                set(p[0], f, p[1], grate);
            }
        }
        // Casting pits of molten metal along the south side, each under a ladle on its chain that pours into it now and
        // then (FoundryWorksEntity.DROP above it), and quench basins of water opposite, steaming where a fire under a
        // grate beside each keeps the water hot.
        Block steam = FoundryPalette.copperGrate(0.55);
        for (int x = -8; x <= 8; x += 4) {
            set(x, f - 1, 9, Blocks.BLACKSTONE);
            set(x, f, 9, molten);
            set(x, f + FoundryWorksEntity.DROP, 9, FrontierRegistries.CASTING_LADLE.get().defaultBlockState()
                    .setValue(FoundryWorks.CastingLadle.FACING, Direction.NORTH));
            for (int y = f + FoundryWorksEntity.DROP + 1; y < f + 12; y++) {
                set(x, y, 9, Blocks.CHAIN);
            }
            set(x, f + 1, -9, Blocks.WATER_CAULDRON);
            set(x, f - 1, -10, Blocks.CAMPFIRE);
            set(x, f, -10, steam);
        }
        // Two bell jacks over the shops on the north wall, striking the hours into the hall.
        jack(-6, f + 5, -13, Direction.SOUTH);
        jack(6, f + 5, -13, Direction.SOUTH);
        // Bell moulds cooling by the ingot stacks.
        for (int[] p : new int[][]{{-9, -7}, {9, 7}, {-9, 7}, {9, -7}}) {
            set(p[0], f + 1, p[1], FrontierRegistries.BELL_MOULD.get());
        }
        // A band of cobalt glazed tile round the walls, above the shops, and three cracked bells under the beams: the
        // order's colour and its bells in its own hall.
        for (int t = -13; t <= 13; t++) {
            for (int[] p : new int[][]{{t, -14}, {t, 14}, {-14, t}, {14, t}}) {
                BlockPos at = new BlockPos(p[0], f + 4, p[1]);
                if (level.getBlockState(at).isSolidRender(level, at)) {
                    set(p[0], f + 4, p[1], FrontierRegistries.FOUNDRY_TILES.get());
                }
            }
        }
        // The Keeper's casting bench.
        set(0, f + 1, -12, station("tconstruct:tinkers_anvil", "exile_core:bench_vise")); // vanilla anvils are cut (#3215)
        set(-1, f + 1, -12, station("exile_core:bench_vise", "exile_core:bench_vise"));
        set(1, f + 1, -12, SmeltingRegistry.BLAST_FURNACE.get()); // the pack's hearth; vanilla's is cut (#602)
        set(-2, f + 1, -12, station("exile_core:crank_stone_saw", "exile_core:bench_vise"));
        set(2, f + 1, -12, SmeltingRegistry.BLAST_FURNACE.get());
        // Ingot stacks and scrap.
        for (int[] p : new int[][]{{-9, -5}, {9, 5}, {-9, 5}, {9, -5}}) {
            set(p[0], f + 1, p[1], Blocks.WAXED_EXPOSED_COPPER);
            set(p[0], f + 2, p[1], Blocks.WAXED_EXPOSED_CUT_COPPER_SLAB);
        }
        // The smiths' benches, boilers and tools, in the bays between the pilasters, clear of the fight. The hall is
        // reached before the Keeper falls, so its stores are the Archive's.
        FoundryFurnish furnish = new FoundryFurnish(this);
        for (int[] p : new int[][]{{-9, 3}, {-5, -5}, {7, 7}}) {
            furnish.put(FoundrySuite.SMITHY.palette, "bell", p[0], f + 11, p[1], Direction.NORTH);
        }
        FoundrySuite[] shops = {FoundrySuite.SMITHY, FoundrySuite.BOILERS, FoundrySuite.PATTERNS, FoundrySuite.SCRAPHEAP};
        for (int t = -12; t <= 12; t++) {
            if (Math.floorMod(t + 13, 4) != 0) {
                FoundrySuite shop = shops[Math.floorMod(t + 13, 16) / 4];
                furnish.wallCell(shop, t, f, -13, Direction.SOUTH, Math.abs(t) > 3 ? 55 : 0, 35, false, FoundryLoot.ARCHIVE_STORE);
                furnish.wallCell(shop, t, f, 13, Direction.NORTH, 55, 35, false, FoundryLoot.ARCHIVE_STORE);
                furnish.wallCell(shop, -13, f, t, Direction.EAST, 55, 35, false, FoundryLoot.ARCHIVE_STORE);
                furnish.wallCell(shop, 13, f, t, Direction.WEST, 55, 35, false, FoundryLoot.ARCHIVE_STORE);
            }
        }
    }

    // ---- the landing below --------------------------------------------------------------------------------

    /**
     * A sealed pocket of Artificer deepslate masonry in the layer below ({@link Below}) with the Ascent gate, so the
     * Descent always lands somewhere safe: deepslate brick walls, a checkered floor of polished deepslate and tiles,
     * a cobbled roof, chiseled corners, copper grates for air and a doorway east.
     */
    public static BlockPos buildLanding(ServerLevel below, BlockPos at) {
        DropFreeBuild.run(below, () -> carveLanding(below, at)); // roots, moss and the like, broken quietly
        return at;
    }

    private static void carveLanding(ServerLevel below, BlockPos at) {
        for (int x = -4; x <= 4; x++) {
            for (int z = -4; z <= 4; z++) {
                for (int dy = -1; dy <= 5; dy++) {
                    below.setBlock(at.offset(x, dy, z), landingBlock(x, dy, z), Block.UPDATE_CLIENTS);
                }
            }
        }
        // A doorway east, out into the layer.
        for (int dy = 0; dy <= 2; dy++) {
            below.setBlock(at.offset(4, dy, 0), Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
        below.setBlock(at.offset(-3, -1, 0), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Block.UPDATE_CLIENTS);
        below.setBlock(at.offset(-2, 0, 0), FrontierRegistries.ASCENT_GATE.get().defaultBlockState(), Block.UPDATE_CLIENTS);
        for (int[] p : new int[][]{{2, 2}, {-2, -2}, {2, -2}, {-2, 2}}) {
            below.setBlock(at.offset(p[0], 4, p[1]), Blocks.CHAIN.defaultBlockState(), Block.UPDATE_CLIENTS);
            below.setBlock(at.offset(p[0], 3, p[1]), hanging(Blocks.SOUL_LANTERN), Block.UPDATE_CLIENTS);
        }
        // The Slag Regent's omen by the south wall, facing the arrival: the boss called in the Nether below, on the
        // column this landing stands over (docs/bosses/README.md § Boss omens, #2041).
        BlockPos omen = at.offset(0, 0, 2);
        below.setBlock(omen, FrontierRegistries.BOSS_OMEN.get().defaultBlockState()
                .setValue(BossOmenBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
        if (below.getBlockEntity(omen) instanceof BossOmenBlockEntity shown) {
            shown.show(FrontierRegistries.SLAG_REGENT.get(), Vec3i.ZERO);
        }
    }

    /** The pocket's block at (x, dy, z) from its centre: air inside, masonry in the shell. */
    private static BlockState landingBlock(int x, int dy, int z) {
        boolean wallX = Math.abs(x) == 4, wallZ = Math.abs(z) == 4;
        if (!wallX && !wallZ && dy > -1 && dy < 5) {
            return Blocks.AIR.defaultBlockState();
        }
        if (dy == -1) {
            return ((x + z) & 1) == 0 ? Blocks.POLISHED_DEEPSLATE.defaultBlockState()
                    : Blocks.DEEPSLATE_TILES.defaultBlockState();
        }
        if (wallX && wallZ) {
            return Blocks.CHISELED_DEEPSLATE.defaultBlockState();
        }
        if (dy == 5) {
            return Blocks.COBBLED_DEEPSLATE.defaultBlockState();
        }
        if (dy == 2 && (x == 0 || z == 0)) {
            return Blocks.WAXED_OXIDIZED_COPPER_GRATE.defaultBlockState();
        }
        return Blocks.DEEPSLATE_BRICKS.defaultBlockState();
    }

    /**
     * The Foundry's built-in light: a full block that glows with no power. Copper bulbs are cut (redstone runs on
     * electricity, and a placed one breaks into nothing), so it is a froglight, warm like a lit bulb (#602).
     */
    static final BlockState LAMP = Blocks.OCHRE_FROGLIGHT.defaultBlockState();
}
