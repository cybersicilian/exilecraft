package com.cybersicilian.exile_wilderness.world.cavern;

import com.cybersicilian.exile_core.loot.find.FindBlock;
import com.cybersicilian.exile_core.loot.find.Finds;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.CavernStones;
import com.cybersicilian.exile_wilderness.block.cavern.CavernCouchBlock;
import com.cybersicilian.exile_wilderness.block.cavern.CavernFurniture;
import com.cybersicilian.exile_wilderness.block.cavern.CavernPedestalBlock;
import com.cybersicilian.exile_wilderness.block.cavern.CavernPedestalBlockEntity;
import com.cybersicilian.exile_wilderness.block.cavern.CavernSconceBlock;
import com.cybersicilian.exile_wilderness.block.cavern.CavernVaseBlock;
import com.mojang.serialization.Codec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.RandomizableContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.SlabType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * Signature built chambers inside the Terraria-inspired cave sub-biomes:
 * <ul>
 *   <li>{@link Kind#LARVIKITE}: stepped dark Blue Pearl granite ledges, schiller-lit pillars, a display pedestal
 *       holding a {@code larvikite_core}, lamp/sconce/chandelier fixtures, vase, and an iron-bound coffer find.</li>
 *   <li>{@link Kind#MARBLE}: ruined classical marble colonnades and symposium galleries — coffered tile floor, standing
 *       and fallen fluted Doric columns, broken chiseled entablature, kline couch and table, lit brazier, plinth,
 *       amphorae, and a sealed urn find (#3322: finds replace chests).</li>
 * </ul>
 */
public class CavernChamberFeature extends Feature<NoneFeatureConfiguration> {
    public static final ResourceKey<LootTable> LARVIKITE_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/larvikite_shrine"));
    public static final ResourceKey<LootTable> MARBLE_LOOT =
            ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("chests/marble_gallery"));

    public enum Kind {
        LARVIKITE,
        MARBLE
    }

    private final Kind kind;

    public CavernChamberFeature(Codec<NoneFeatureConfiguration> codec, Kind kind) {
        super(codec);
        this.kind = kind;
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> ctx) {
        WorldGenLevel level = ctx.level();
        RandomSource random = ctx.random();
        BlockPos floor = findCaveFloor(level, ctx.origin());
        if (floor == null) {
            return false;
        }
        return kind == Kind.LARVIKITE ? buildLarvikiteShrine(level, floor, random)
                : buildMarbleGallery(level, floor, random);
    }

    private static BlockPos findCaveFloor(WorldGenLevel level, BlockPos start) {
        BlockPos.MutableBlockPos cursor = start.mutable();
        for (int dy = 4; dy >= -10; dy--) {
            cursor.setWithOffset(start, 0, dy, 0);
            if (cursor.getY() <= level.getMinBuildHeight() + 6 || cursor.getY() >= 48) continue;
            BlockState below = level.getBlockState(cursor.below());
            if (!below.isSolid() || !below.getFluidState().isEmpty()) continue;
            boolean headroom = true;
            for (int h = 0; h < 4; h++) {
                BlockState air = level.getBlockState(cursor.above(h));
                if (!air.isAir()) {
                    headroom = false;
                    break;
                }
            }
            if (headroom) {
                return cursor.immutable();
            }
        }
        return null;
    }

    private static boolean canWrite(WorldGenLevel level, BlockPos pos) {
        BlockState cur = level.getBlockState(pos);
        return !cur.is(BlockTags.FEATURES_CANNOT_REPLACE) && !cur.is(Blocks.BEDROCK);
    }

    private static void setSafe(WorldGenLevel level, BlockPos pos, BlockState state) {
        if (canWrite(level, pos)) {
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
        }
    }

    private static void clearAir(WorldGenLevel level, BlockPos pos) {
        BlockState cur = level.getBlockState(pos);
        if (!cur.isAir() && cur.getFluidState().isEmpty() && canWrite(level, pos)) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        }
    }

    /** Builds a stepped Larvikite shrine platform with cantilevered ledges, schiller lighting, pedestal, and coffer find. */
    public static boolean buildLarvikiteShrine(WorldGenLevel level, BlockPos origin, RandomSource random) {
        BlockState bricks = CavernStones.LARVIKITE_BRICKS.get().defaultBlockState();
        BlockState cracked = CavernStones.CRACKED_LARVIKITE_BRICKS.get().defaultBlockState();
        BlockState tiles = CavernStones.LARVIKITE_TILES.get().defaultBlockState();
        BlockState polished = CavernStones.POLISHED_LARVIKITE.get().defaultBlockState();
        BlockState chiseled = CavernStones.CHISELED_LARVIKITE.get().defaultBlockState();
        BlockState pillar = CavernStones.LARVIKITE_PILLAR.get().defaultBlockState();

        // 7x7 stepped dais floor (-3..3)
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                if (Math.abs(dx) == 3 && Math.abs(dz) == 3) continue;
                BlockPos f = origin.offset(dx, -1, dz);
                BlockState floorState = (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) ? tiles
                        : (random.nextInt(4) == 0 ? cracked : bricks);
                setSafe(level, f, floorState);
                // Foundation support 1 block down if hovering over an overhang
                if (level.getBlockState(f.below()).isAir()) {
                    setSafe(level, f.below(), CavernStones.LARVIKITE.get().defaultBlockState());
                }
                for (int h = 0; h < 4; h++) {
                    clearAir(level, origin.offset(dx, h, dz));
                }
            }
        }

        // Terraria-style cantilevered shelf ledges along two sides
        Direction shelfSide = Direction.Plane.HORIZONTAL.getRandomDirection(random);
        Block slabBlock = findWildBlock("polished_larvikite_slab");
        BlockState topSlab = slabBlock != null
                ? slabBlock.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.TOP) : polished;
        for (int s = -2; s <= 2; s++) {
            BlockPos ledge1 = origin.relative(shelfSide, 3).relative(shelfSide.getClockWise(), s).above(1);
            setSafe(level, ledge1, topSlab);
            if (Math.abs(s) <= 1) {
                BlockPos ledge2 = origin.relative(shelfSide, 4).relative(shelfSide.getClockWise(), s).above(2);
                setSafe(level, ledge2, topSlab);
            }
        }

        // Twin monolithic pillars flanking the shrine axis + wall sconces
        Direction front = shelfSide.getOpposite();
        Direction left = front.getClockWise();
        for (int side : new int[] {-2, 2}) {
            BlockPos base = origin.relative(left, side).relative(shelfSide, 2);
            int height = 2 + random.nextInt(2);
            for (int y = 0; y < height; y++) {
                setSafe(level, base.above(y), pillar);
            }
            setSafe(level, base.above(height), chiseled);
            BlockPos sconcePos = base.above(1).relative(front);
            if (level.getBlockState(sconcePos).isAir()) {
                setSafe(level, sconcePos, CavernFurniture.LARVIKITE_SCONCE.get().defaultBlockState()
                        .setValue(CavernSconceBlock.FACING, front));
            }
        }

        // Central display pedestal holding a Larvikite Core
        setSafe(level, origin, CavernFurniture.LARVIKITE_PEDESTAL.get().defaultBlockState()
                .setValue(CavernPedestalBlock.FACING, front));
        if (level.getBlockEntity(origin) instanceof CavernPedestalBlockEntity pedestal && random.nextBoolean()) {
            pedestal.setItem(new ItemStack(CavernStones.LARVIKITE_CORE.get()));
        }

        // Standing lamp, vase, and an iron-bound coffer find (#3322)
        setSafe(level, origin.relative(left, 2), CavernFurniture.LARVIKITE_LAMP.get().defaultBlockState());
        setSafe(level, origin.relative(left, -2), CavernFurniture.LARVIKITE_VASE.get().defaultBlockState()
                .setValue(CavernVaseBlock.FACING, front));

        BlockPos findPos = origin.relative(shelfSide, 2);
        placeFind(level, findPos, front, FindBlock.Look.COFFER, LARVIKITE_LOOT, random);

        // Hang a chandelier if a solid roof sits 4 to 6 blocks overhead
        for (int h = 4; h <= 6; h++) {
            BlockPos roof = origin.above(h);
            if (Block.canSupportCenter(level, roof, Direction.DOWN) && level.getBlockState(roof.below()).isAir()) {
                setSafe(level, roof.below(), CavernFurniture.LARVIKITE_CHANDELIER.get().defaultBlockState());
                break;
            }
        }
        return true;
    }

    /** Builds a ruined classical Marble gallery colonnade with fluted pillars, symposium furniture, and sealed urn find. */
    public static boolean buildMarbleGallery(WorldGenLevel level, BlockPos origin, RandomSource random) {
        boolean alongX = random.nextBoolean();
        Direction axis = alongX ? Direction.EAST : Direction.SOUTH;
        Direction cross = axis.getClockWise();

        BlockState tiles = CavernStones.MARBLE_TILES.get().defaultBlockState();
        BlockState bricks = CavernStones.MARBLE_BRICKS.get().defaultBlockState();
        BlockState cracked = CavernStones.CRACKED_MARBLE_BRICKS.get().defaultBlockState();
        BlockState mossy = CavernStones.MOSSY_MARBLE_BRICKS.get().defaultBlockState();
        BlockState chiseled = CavernStones.CHISELED_MARBLE.get().defaultBlockState();
        BlockState pillarUp = CavernStones.MARBLE_PILLAR.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y);
        BlockState pillarFallen = CavernStones.MARBLE_PILLAR.get().defaultBlockState()
                .setValue(RotatedPillarBlock.AXIS, axis.getAxis());

        // 9x7 classical gallery floor (-4..4 along axis, -3..3 across)
        for (int a = -4; a <= 4; a++) {
            for (int c = -3; c <= 3; c++) {
                BlockPos f = origin.relative(axis, a).relative(cross, c).below();
                BlockState floor = (Math.abs(c) <= 1 && Math.abs(a) <= 3) ? tiles
                        : (random.nextInt(6) == 0 ? mossy : random.nextInt(4) == 0 ? cracked : bricks);
                setSafe(level, f, floor);
                if (level.getBlockState(f.below()).isAir()) {
                    setSafe(level, f.below(), CavernStones.MARBLE.get().defaultBlockState());
                }
                for (int h = 0; h < 4; h++) {
                    clearAir(level, f.above(1 + h));
                }
            }
        }

        // Stepped marble stair thresholds at both ends of the gallery
        Block stairBlock = findWildBlock("marble_brick_stairs");
        if (stairBlock != null) {
            for (int c = -2; c <= 2; c++) {
                setSafe(level, origin.relative(axis, -4).relative(cross, c).below(),
                        stairBlock.defaultBlockState().setValue(StairBlock.FACING, axis));
                setSafe(level, origin.relative(axis, 4).relative(cross, c).below(),
                        stairBlock.defaultBlockState().setValue(StairBlock.FACING, axis.getOpposite()));
            }
        }

        // Twin colonnade rows at c = -3 and c = +3, a = -3, 0, +3 (some intact with entablature, some broken)
        Block slabBlock = findWildBlock("polished_marble_slab");
        BlockState lintelSlab = slabBlock != null
                ? slabBlock.defaultBlockState().setValue(SlabBlock.TYPE, SlabType.BOTTOM) : chiseled;
        for (int c : new int[] {-3, 3}) {
            int prevIntactA = Integer.MIN_VALUE;
            for (int a : new int[] {-3, 0, 3}) {
                BlockPos colBase = origin.relative(axis, a).relative(cross, c);
                boolean broken = random.nextInt(3) == 0;
                int h = broken ? (1 + random.nextInt(2)) : 3;
                for (int y = 0; y < h; y++) {
                    setSafe(level, colBase.above(y), pillarUp);
                }
                if (!broken) {
                    setSafe(level, colBase.above(3), chiseled);
                    if (prevIntactA == a - 3) {
                        for (int span = 1; span <= 2; span++) {
                            setSafe(level, origin.relative(axis, prevIntactA + span).relative(cross, c).above(3), lintelSlab);
                        }
                    }
                    prevIntactA = a;
                } else {
                    // Fallen fluted drum beside the broken column
                    BlockPos drum = colBase.relative(c < 0 ? cross : cross.getOpposite());
                    if (level.getBlockState(drum).isAir()) {
                        setSafe(level, drum, pillarFallen);
                    }
                }
            }
        }

        // Classical symposium furnishings along the gallery aisle: connected 2-block kline, table, lit brazier, plinth, amphora
        Direction inward = cross.getOpposite();
        BlockPos klineA = origin.relative(axis, -1).relative(cross, 2);
        BlockPos klineB = origin.relative(axis, 0).relative(cross, 2);
        // Facing `inward`: compute left/right parts cleanly
        boolean aIsLeft = inward.getClockWise() == axis.getOpposite();
        setSafe(level, klineA, CavernFurniture.MARBLE_KLINE.get().defaultBlockState()
                .setValue(CavernCouchBlock.FACING, inward)
                .setValue(CavernCouchBlock.PART, aIsLeft ? CavernCouchBlock.Part.LEFT : CavernCouchBlock.Part.RIGHT));
        setSafe(level, klineB, CavernFurniture.MARBLE_KLINE.get().defaultBlockState()
                .setValue(CavernCouchBlock.FACING, inward)
                .setValue(CavernCouchBlock.PART, aIsLeft ? CavernCouchBlock.Part.RIGHT : CavernCouchBlock.Part.LEFT));

        setSafe(level, origin.relative(axis, -1).relative(cross, 0),
                CavernFurniture.MARBLE_TABLE.get().defaultBlockState());
        setSafe(level, origin.relative(axis, 2).relative(cross, 1),
                CavernFurniture.MARBLE_BRAZIER.get().defaultBlockState().setValue(BlockStateProperties.LIT, true));
        setSafe(level, origin.relative(axis, -2).relative(cross, -2),
                CavernFurniture.MARBLE_AMPHORA.get().defaultBlockState().setValue(CavernVaseBlock.FACING, cross));

        BlockPos plinthPos = origin.relative(axis, 2).relative(cross, -1);
        setSafe(level, plinthPos, CavernFurniture.MARBLE_PLINTH.get().defaultBlockState()
                .setValue(CavernPedestalBlock.FACING, cross));
        if (level.getBlockEntity(plinthPos) instanceof CavernPedestalBlockEntity plinth && random.nextInt(3) == 0) {
            plinth.setItem(new ItemStack(CavernStones.HOPLITE_SPEARHEAD.get()));
        }

        // Sealed urn find (#3322)
        placeFind(level, origin.relative(axis, 3).relative(cross, 2), inward, FindBlock.Look.URN, MARBLE_LOOT, random);

        for (int h = 4; h <= 6; h++) {
            BlockPos roof = origin.above(h);
            if (Block.canSupportCenter(level, roof, Direction.DOWN) && level.getBlockState(roof.below()).isAir()) {
                setSafe(level, roof.below(), CavernFurniture.MARBLE_CHANDELIER.get().defaultBlockState());
                break;
            }
        }
        return true;
    }

    private static void placeFind(WorldGenLevel level, BlockPos pos, Direction facing, FindBlock.Look look,
                                  ResourceKey<LootTable> loot, RandomSource random) {
        if (!canWrite(level, pos)) return;
        BlockState findState = Finds.block(look).defaultBlockState().setValue(FindBlock.FACING, facing);
        level.setBlock(pos, findState, Block.UPDATE_CLIENTS);
        RandomizableContainer.setBlockEntityLootTable(level, random, pos, loot);
    }

    private static Block findWildBlock(String id) {
        return net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(ExileWilderness.id(id)).orElse(null);
    }
}
