package com.cybersicilian.exile_core.food.campfire;

import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.world.RoomClimates;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile.rules.CampRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.measure.Measure;
import com.cybersicilian.exile_core.measure.Measures;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The salt pan (food tab: Kitchens by act, Act 0 camp; Materials tab: salt by evaporating seawater, the evaporation
 * tower's hand tier). A shallow fired-clay tray. Fill it with a water bucket, or set it beside standing water and it
 * draws one source block itself (the world's water is finite, so the source is used up). Sun and wind evaporate it
 * over about a day, a fire beneath boils it in minutes, and rain on an open pan stops it. Seawater (a pan in a
 * salt-water biome) leaves salt; fresh water leaves only a trace. Right-click to scrape the salt out. No block
 * entity: the pan's water, salt and source live in its block state, and it works on random ticks.
 */
public final class SaltPanBlock extends Block implements Tell.Source {
    public static final MapCodec<SaltPanBlock> CODEC = simpleCodec(SaltPanBlock::new);
    public static final IntegerProperty WATER = IntegerProperty.create("water", 0, CampRules.PAN_WATER);
    public static final IntegerProperty SALT = IntegerProperty.create("salt", 0, CampRules.PAN_SALT_MAX);
    public static final BooleanProperty SEAWATER = BooleanProperty.create("seawater");
    public static final BooleanProperty BITTERN = BooleanProperty.create("bittern");
    /** Biomes whose water is seawater. */
    public static final TagKey<Biome> SALT_WATER =
            TagKey.create(Registries.BIOME, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "salt_water"));
    /** The pack's one salt (ChemLib sodium chloride dust, Almost Unified's pick); Core's sea salt if ChemLib is absent. */
    static final ResourceLocation SALT_ITEM = ResourceLocation.fromNamespaceAndPath("chemlib", "sodium_chloride_dust");
    static final ResourceLocation FALLBACK_SALT = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sea_salt");
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 4, 16);

    public SaltPanBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(WATER, 0).setValue(SALT, 0).setValue(SEAWATER, false).setValue(BITTERN, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATER, SALT, SEAWATER, BITTERN);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    protected boolean isRandomlyTicking(BlockState state) { return true; }

    public static Item saltItem() {
        return BuiltInRegistries.ITEM.getOptional(SALT_ITEM)
                .orElseGet(() -> BuiltInRegistries.ITEM.get(FALLBACK_SALT));
    }

    static boolean seawater(Level level, BlockPos pos) { return level.getBiome(pos).is(SALT_WATER); }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        int water = state.getValue(WATER);
        if (water == 0) {
            if (state.getValue(SALT) < CampRules.PAN_SALT_MAX) drawWater(state, level, pos);
            return;
        }
        double chance = CampRules.evaporationChance(CampWeather.at(level, pos, 1));
        if (random.nextDouble() >= chance) return;
        water--;
        BlockState next = state.setValue(WATER, water);
        if (water == 0) {
            int salt = CampRules.saltPerPan(state.getValue(SEAWATER), random.nextDouble());
            next = next.setValue(SALT, CampRules.addSalt(state.getValue(SALT), salt))
                    .setValue(BITTERN, state.getValue(BITTERN) || state.getValue(SEAWATER)).setValue(SEAWATER, false);
        }
        setPan(level, pos, next, Block.UPDATE_ALL);
    }

    private static void setPan(Level level, BlockPos pos, BlockState next, int flags) {
        if (level.setBlock(pos, next, flags)) RoomClimates.panChanged(level, pos);
    }

    @Override
    protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState old, boolean moved) {
        super.onPlace(state, level, pos, old, moved);
        if (!old.is(this)) RoomClimates.panChanged(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos source, boolean moved) {
        super.neighborChanged(state, level, pos, from, source, moved);
        if (source.equals(pos.below())) RoomClimates.panChanged(level, pos);
    }

    /** Takes one water source from beside the pan, if there is one, and fills the pan with it. */
    private static void drawWater(BlockState state, ServerLevel level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            BlockPos at = pos.relative(d);
            if (!level.getFluidState(at).isSource() || !level.getFluidState(at).is(FluidTags.WATER)) continue;
            BlockState there = level.getBlockState(at);
            if (there.getBlock() instanceof LiquidBlock) {
                level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            } else if (there.hasProperty(BlockStateProperties.WATERLOGGED)) {
                level.setBlock(at, there.setValue(BlockStateProperties.WATERLOGGED, false), Block.UPDATE_ALL);
            } else {
                continue;
            }
            setPan(level, pos, state.setValue(WATER, CampRules.PAN_WATER).setValue(SEAWATER, seawater(level, at)), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BUCKET_FILL, SoundSource.BLOCKS, 0.5f, 1.2f);
            return;
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        // Only the pan's own salt can go back in: scraping it out cannot convert other salts.
        if (stack.is(saltItem())) {
            int salt = state.getValue(SALT);
            if (state.getValue(WATER) > 0 || salt >= CampRules.PAN_SALT_MAX) return ItemInteractionResult.FAIL;
            if (!level.isClientSide()) {
                setPan(level, pos, state.setValue(SALT, salt + 1), Block.UPDATE_ALL);
                stack.consume(1, player);
                level.playSound(null, pos, SoundEvents.SAND_PLACE, SoundSource.BLOCKS, 0.6f, 1.4f);
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        // a pan takes a whole bucket of water, of any bucket kind; a part-full one is refused (Measure)
        if (!Measure.holds(stack, Fluids.WATER) || Measure.part(stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (state.getValue(WATER) > 0) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide()) {
            if (!Measures.pourBucket(player, hand, Fluids.WATER)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
            // A bucket filled nearby: seawater when the pan stands in a salt-water biome.
            setPan(level, pos, state.setValue(WATER, CampRules.PAN_WATER).setValue(SEAWATER, seawater(level, pos)), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 1f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        int salt = state.getValue(SALT);
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (salt > 0 && state.getValue(WATER) == 0) {
            if (state.getValue(BITTERN)) {
                ItemStack bittern = new ItemStack(AlchemyRegistry.BITTERN_RESIDUE.get());
                if (!player.getInventory().add(bittern)) Block.popResource(level, pos.above(), bittern);
            }
            ItemStack out = new ItemStack(saltItem(), salt);
            if (!player.getInventory().add(out)) Block.popResource(level, pos.above(), out);
            setPan(level, pos, state.setValue(SALT, 0).setValue(BITTERN, false), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.SAND_BREAK, SoundSource.BLOCKS, 0.6f, 1.4f);
        } else {
            // the water in the pan is drawn at its level; a dry pan asks for a bucket
            int water = state.getValue(WATER);
            if (player instanceof ServerPlayer sp) {
                if (water == 0) Cue.want(sp, pos, new ItemStack(Items.WATER_BUCKET));
                else Cue.glance(sp, pos, Cue.Gauge.WATER, water / (double) CampRules.PAN_WATER);
            }
        }
        return InteractionResult.CONSUME;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && state.getValue(SALT) > 0 && !level.isClientSide()) {
            Block.popResource(level, pos, new ItemStack(saltItem(), state.getValue(SALT)));
            if (state.getValue(BITTERN)) Block.popResource(level, pos, new ItemStack(AlchemyRegistry.BITTERN_RESIDUE.get()));
        }
        if (!state.is(newState.getBlock())) RoomClimates.panChanged(level, pos);
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the pan shows its water, or asks for a bucket when dry, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        int water = level.getBlockState(pos).getValue(WATER), salt = level.getBlockState(pos).getValue(SALT);
        Tell.Figure air = CampWeather.airFigure(CampWeather.at(level, pos, 1));
        if (water > 0) return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.WATER, water / (double) CampRules.PAN_WATER),
                new Step.Wait(0)).with(air);
        if (salt > 0) return Tell.Reading.of(null, new Step.Take(new ItemStack(saltItem(), salt)))
                .with(Tell.Figure.of(Tell.Figure.COUNT, saltItem(), salt + "/" + CampRules.PAN_SALT_MAX), air);
        return Tell.Reading.of(null, Step.Load.of("water", s -> s.is(Items.WATER_BUCKET) || s.is(saltItem()),
                new ItemStack(Items.WATER_BUCKET), new ItemStack(saltItem()))).with(air);
    }
}
