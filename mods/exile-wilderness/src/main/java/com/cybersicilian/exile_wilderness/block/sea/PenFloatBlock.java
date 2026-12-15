package com.cybersicilian.exile_wilderness.block.sea;

import com.mojang.serialization.MapCodec;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The float of a fish pen (calls dashboard csea-3, 2026-12-14). A pen is sea water closed in on every side and below
 * by anything a fish cannot pass (the stakes of a weir do), with this float riding on it. Scatter feed on the float:
 * if the pen is closed the fish in it are yours (they no longer wander off) and, a while later, where two or more of
 * a kind swim with room to spare, one more of that kind does. If the pen leaks, the feed washes out through the gap
 * and nothing is spent.
 */
public final class PenFloatBlock extends Block {
    public static final MapCodec<PenFloatBlock> CODEC = simpleCodec(PenFloatBlock::new);
    public static final BooleanProperty FED = BooleanProperty.create("fed");
    public static final TagKey<Item> FEED = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "fish_feed"));
    /** A pen reaches no further than this from its float, and holds no more water than {@link #MOST}. */
    static final int REACH = 6, MOST = 600;
    /** Blocks of water each fish wants before the pen is full. */
    static final int ROOM = 10;
    private static final VoxelShape SHAPE = box(2, 0, 2, 14, 8, 14);

    public PenFloatBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPE;
    }

    @Override
    protected boolean canSurvive(BlockState state, LevelReader level, BlockPos pos) {
        return level.getFluidState(pos.below()).is(FluidTags.WATER);
    }

    @Override
    protected BlockState updateShape(BlockState state, Direction side, BlockState other, LevelAccessor level, BlockPos pos,
            BlockPos otherPos) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState()
                : super.updateShape(state, side, other, level, pos, otherPos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(FEED) || state.getValue(FED)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level instanceof ServerLevel server) {
            Set<BlockPos> pen = pen(server, pos);
            if (pen == null) { // open to the sea: the feed drifts off, and the splash says so
                server.sendParticles(ParticleTypes.FISHING, pos.getX() + 0.5, pos.getY() - 0.2, pos.getZ() + 0.5, 12, 1.5, 0, 1.5, 0.05);
                level.playSound(null, pos, SoundEvents.FISHING_BOBBER_SPLASH, SoundSource.BLOCKS, 0.4F, 0.6F);
                return ItemInteractionResult.SUCCESS;
            }
            stack.consume(1, player);
            for (AbstractFish fish : fish(server, pen)) {
                fish.setFromBucket(true); // penned and fed: they stay
            }
            level.setBlock(pos, state.setValue(FED, true), Block.UPDATE_CLIENTS);
            level.scheduleTick(pos, this, 1200 + level.random.nextInt(1200));
            level.playSound(null, pos, SoundEvents.FISH_SWIM, SoundSource.BLOCKS, 1, 1);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        level.setBlock(pos, state.setValue(FED, false), Block.UPDATE_CLIENTS);
        Set<BlockPos> pen = pen(level, pos);
        if (pen == null) {
            return;
        }
        List<AbstractFish> fish = fish(level, pen);
        if (fish.size() < 2 || fish.size() * ROOM >= pen.size()) {
            return;
        }
        AbstractFish parent = fish.get(random.nextInt(fish.size()));
        if (fish.stream().filter(f -> f.getType() == parent.getType()).count() < 2) {
            return;
        }
        if (parent.getType().create(level) instanceof AbstractFish young) {
            young.moveTo(parent.getX(), parent.getY(), parent.getZ(), random.nextFloat() * 360, 0);
            young.finalizeSpawn(level, level.getCurrentDifficultyAt(parent.blockPosition()), MobSpawnType.BREEDING, null);
            young.setFromBucket(true);
            level.addFreshEntity(young);
            level.sendParticles(ParticleTypes.BUBBLE, parent.getX(), parent.getY(), parent.getZ(), 8, 0.3, 0.3, 0.3, 0);
        }
    }

    /**
     * The water the float rides on, as far as a fish could swim from under it; null when that water runs on past
     * {@link #REACH} or {@link #MOST}, which is the open sea.
     */
    static Set<BlockPos> pen(ServerLevel level, BlockPos floatPos) {
        BlockPos start = floatPos.below();
        if (!swims(level, start)) {
            return null;
        }
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> open = new ArrayDeque<>();
        seen.add(start);
        open.add(start);
        while (!open.isEmpty()) {
            BlockPos at = open.poll();
            for (Direction side : Direction.values()) {
                BlockPos next = at.relative(side);
                if (seen.contains(next) || !swims(level, next)) {
                    continue;
                }
                if (Math.abs(next.getX() - floatPos.getX()) > REACH || Math.abs(next.getZ() - floatPos.getZ()) > REACH
                        || seen.size() >= MOST) {
                    return null;
                }
                seen.add(next);
                open.add(next);
            }
        }
        return seen;
    }

    /** Water a fish passes through: a waterlogged post or net is a wall, weed is not. */
    private static boolean swims(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().is(FluidTags.WATER) && state.getCollisionShape(level, pos).isEmpty();
    }

    private static List<AbstractFish> fish(ServerLevel level, Set<BlockPos> pen) {
        AABB box = null;
        for (BlockPos p : pen) {
            box = box == null ? new AABB(p) : box.minmax(new AABB(p));
        }
        return level.getEntitiesOfClass(AbstractFish.class, box, f -> f.isAlive() && pen.contains(f.blockPosition()));
    }
}
