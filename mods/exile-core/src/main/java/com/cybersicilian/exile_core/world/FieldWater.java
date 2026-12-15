package com.cybersicilian.exile_core.world;

import com.cybersicilian.exile.rules.Irrigation;
import com.cybersicilian.exile.rules.RoomClimate;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.CropGrowEvent;

/**
 * In a dry place, watering a field costs water (#475; the rule is {@link Irrigation}, numbers from the finite-world
 * table's {@code irrigation}). Only crops standing on farmland count; cactus, cane and saplings are untouched.
 * <ul>
 *   <li><b>Parched.</b> Where the outdoor band is dry and the farmland is dry (vanilla moisture 0: no water within
 *   4), a crop keeps a third of vanilla's growth, unless it is drought-hardy: in {@code #exile_core:crops/dry}, or of
 *   a dry-place climate band ({@link CropBands#droughtHardy}: desert, dryland).</li>
 *   <li><b>Watered.</b> Moist farmland grows at full speed, and each stage grown adds its draw to the chunk's
 *   ledger ({@link FieldWaterData}). Each whole bucket owed drinks the nearest still water block (a source, or a
 *   waterlogged block) within vanilla's hydration box of the crop's farmland, then within {@link #WIDE} blocks; with
 *   none in reach the debt waits for the next stage.</li>
 * </ul>
 * Frost stops crops where the air is freezing, unless they stand in a warm room ({@link #frostHolds}, #750).
 * A crop outside its climate band grows slower ({@link CropBands}, #3006); watering it reads one band wetter (#475).
 * Sky crops ({@link SkyGround}) grow only high up (the Welkin, or the overworld from y 150), and need no watering (they are {@code crops/dry}).
 * A crop's own genes can make it frost or drought hardy ({@link ExileServices#cropTraits}, Exile Genomics, #54).
 * Moisture from flowing water fed by a source out of reach still counts as watered; the source is charged once
 * one is in reach. An olla or drip line beside the crop, a ditch's stores and a cistern or well in reach pay a
 * stage's draw before any water block is drunk ({@code world/irrigation}, {@code world/capture}).
 */
public final class FieldWater {
    /** Crops that need no watering beyond the dry climate bands ({@link CropBands#droughtHardy}): the sky crops. */
    public static final TagKey<Block> DRY_CROPS =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crops/dry"));
    /** Crops frost doesn't stop (#750): Serene Seasons' winter crops and any the pack adds. */
    public static final TagKey<Block> FROST_HARDY =
            TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "crops/frost_hardy"));
    /** Vanilla's hydration reach: 4 blocks out, the farmland's level and one above. */
    static final int REACH = 4;
    /** How far to look for a water block when none is within {@link #REACH}. */
    static final int WIDE = 8;

    private FieldWater() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(FieldWater::onPre);
        NeoForge.EVENT_BUS.addListener(FieldWater::onPost);
        NeoForge.EVENT_BUS.addListener(FieldWater::onHarvest);
        GrowRooms.init();
        SkyGround.init();
        CropBands.init();   // crops grow slower outside their climate band (#3006)
    }

    /** A ripe crop taken by hand from a field kept watered in a dry place trains Hydrology (#2145). */
    private static void onHarvest(net.neoforged.neoforge.event.level.BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = e.getState();
        if (!(state.getBlock() instanceof net.minecraft.world.level.block.CropBlock crop) || !crop.isMaxAge(state)) return;
        if (fieldAt(level, e.getPos(), state) == Irrigation.Field.WATERED)
            com.cybersicilian.exile_core.event.HandActs.fieldHarvested(e.getPlayer());
    }

    /** What the rule makes of the crop at {@code crop}, or null when it is not standing on farmland. */
    @Nullable
    public static Irrigation.Field fieldAt(ServerLevel level, BlockPos crop, BlockState state) {
        BlockState soil = level.getBlockState(crop.below());
        if (!(soil.getBlock() instanceof FarmBlock)) return null;
        boolean watered = soil.hasProperty(FarmBlock.MOISTURE) && soil.getValue(FarmBlock.MOISTURE) > 0;
        boolean dry = state.is(DRY_CROPS) || CropBands.droughtHardy(state) || ExileServices.cropTraits().droughtHardy(level, crop, state);
        return Irrigation.field(RoomClimates.outdoor(level, crop), dry, watered);
    }

    private static void onPre(CropGrowEvent.Pre e) {
        if (!(e.getLevel() instanceof ServerLevel level) || e.getResult() == CropGrowEvent.Pre.Result.DO_NOT_GROW) return;
        // Sky crops grow only high up (docs/sky-life.md), on farmland or not.
        if (SkyGround.holds(level, e.getPos(), e.getState())) {
            e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
            return;
        }
        // One roll for the world's pace (every crop) times irrigation's share (crops on farmland), docs/pacing.md.
        Irrigation.Field field = fieldAt(level, e.getPos(), e.getState());
        if (field != null && (GrowRooms.holds(level, e.getPos(), e.getState()) || frostHolds(level, e.getPos(), e.getState()))) {
            e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
            return;
        }
        double irrigated = field == null ? 1.0 : Irrigation.growth(field, FiniteWorldTable.INSTANCE.irrigation());
        if (PaceTable.current().holdsBack(irrigated, level.random.nextDouble()))
            e.setResult(CropGrowEvent.Pre.Result.DO_NOT_GROW);
    }

    /**
     * Frost (#750): a crop doesn't grow where the air reads freezing. Outdoors that is the cold biomes, high ground and,
     * with Serene Seasons, its winters (its winter crops are {@link #FROST_HARDY}, so seasons and frost never both say
     * no). A crop inside a room reads the room's climate instead, so a warm glass room is a greenhouse. The room is
     * scanned only where the open air is freezing.
     */
    public static boolean frostHolds(ServerLevel level, BlockPos crop, BlockState state) {
        if (state.is(FROST_HARDY) || ExileServices.cropTraits().frostHardy(level, crop, state)) return false;
        if (com.cybersicilian.exile_core.heat.Heat.kindled(level, crop)) return false;   // a kindle drinker beside it (#1029)
        if (RoomClimate.read(RoomClimate.Effects.NONE, RoomClimates.outdoor(level, crop), RoomClimates.sunNow(level, crop)).cropsGrow()) return false;
        var held = com.cybersicilian.exile_core.greenhouse.Greenhouses.climate(level, crop);   // a formed greenhouse (#2381)
        if (held.isPresent()) return !held.get().cropsGrow();
        return !RoomClimates.nearby(level, crop, false).cropsGrow();
    }

    private static void onPost(CropGrowEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        if (fieldAt(level, e.getPos(), e.getOriginalState()) != Irrigation.Field.WATERED) return;
        drawStage(level, e.getPos());
    }

    /** One stage grown at {@code crop}: its draw goes on the chunk's ledger, and whole buckets drink water blocks. */
    public static void drawStage(ServerLevel level, BlockPos crop) {
        Irrigation.Tuning t = FiniteWorldTable.INSTANCE.irrigation();
        RoomClimate.Outdoor outdoor = RoomClimates.outdoor(level, crop);
        FieldWaterData data = FieldWaterData.get(level);
        ChunkPos chunk = new ChunkPos(crop);
        int draw = Irrigation.stageDraw(outdoor, t);
        // An olla or drip line beside the crop pays first, then a ditch's stores, then a cistern or well in reach (#475 steps 3, 4).
        draw = com.cybersicilian.exile_core.world.irrigation.Irrigators.payBeside(level, crop, draw);
        if (draw > 0) draw -= com.cybersicilian.exile_core.world.irrigation.Ditches.draw(level, crop.below(), draw);
        if (draw > 0) draw -= drawFromStores(level, crop.below(), draw);
        Irrigation.Drink drink = Irrigation.drink(data.owed(chunk), draw, t);
        int unpaid = 0;
        for (int i = 0; i < drink.sourcesDrunk(); i++) if (!drinkNearest(level, crop.below())) unpaid++;
        data.setOwed(chunk, drink.owedMb() + unpaid * t.sourceMb());
    }

    /** Takes up to {@code mb} from the capture blocks (cistern, well) within {@link #WIDE} of the farmland; returns what was taken. */
    static int drawFromStores(ServerLevel level, BlockPos farmland, int mb) {
        int got = 0;
        for (BlockPos p : BlockPos.betweenClosed(farmland.offset(-WIDE, -1, -WIDE), farmland.offset(WIDE, 1, WIDE))) {
            if (got >= mb) break;
            if (level.getBlockEntity(p) instanceof com.cybersicilian.exile_core.world.capture.CaptureBlockEntity be) got += be.take(mb - got);
        }
        return got;
    }

    /** Drinks the still water block nearest the farmland; false when none is in reach. */
    static boolean drinkNearest(ServerLevel level, BlockPos farmland) {
        BlockPos water = nearestWater(level, farmland, REACH);
        if (water == null) water = nearestWater(level, farmland, WIDE);
        if (water == null) return false;
        BlockState s = level.getBlockState(water);
        if (s.hasProperty(BlockStateProperties.WATERLOGGED)) level.setBlock(water, s.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
        else level.setBlock(water, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.playSound(null, water, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.4f, 1.4f);
        return true;
    }

    /** The nearest drinkable water block in the box {@code r} out, from the farmland's level to one above. */
    @Nullable
    static BlockPos nearestWater(ServerLevel level, BlockPos farmland, int r) {
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(farmland.offset(-r, 0, -r), farmland.offset(r, 1, r))) {
            if (!drinkable(level, p)) continue;
            double d = p.distSqr(farmland);
            if (d < bestD) { bestD = d; best = p.immutable(); }
        }
        return best;
    }

    /** A water source the field can drink: a still water block or a waterlogged block. */
    static boolean drinkable(ServerLevel level, BlockPos p) {
        FluidState f = level.getFluidState(p);
        if (!f.isSource() || !f.is(FluidTags.WATER)) return false;
        BlockState s = level.getBlockState(p);
        return s.getBlock() instanceof LiquidBlock
                || (s.hasProperty(BlockStateProperties.WATERLOGGED) && s.getValue(BlockStateProperties.WATERLOGGED));
    }
}
