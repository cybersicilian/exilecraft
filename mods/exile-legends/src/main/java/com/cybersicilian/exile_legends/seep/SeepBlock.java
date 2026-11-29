package com.cybersicilian.exile_legends.seep;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * {@code exile_legends:seep}: opened wet stone. On a random tick, and only while a player is within
 * {@link SeepRules#PLAYER_RANGE} blocks, it pushes one finite water source into an open face, up to
 * {@link SeepRules#MAX_WATER}; then it dries to plain stone. Seal its open faces (#exile_legends:seals) and it goes
 * back to dormant wet stone.
 *
 * <p>Pumping: a Create mechanical pump draining the water a seep makes simply takes each source as it comes, so
 * pumping a seep empties it in eight pulls. A pump is not detected on the seep itself (no Create API is used).
 */
public class SeepBlock extends Block {
    public static final IntegerProperty WATER = IntegerProperty.create("water", 0, SeepRules.MAX_WATER);
    public static final TagKey<Block> SEALS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(com.cybersicilian.exile_legends.ExileLegends.MOD_ID, "seals"));

    public SeepBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(WATER, SeepRules.MAX_WATER));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(WATER);
    }

    @Override
    public boolean isRandomlyTicking(BlockState state) {
        return true;
    }

    @Override
    public void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!level.hasNearbyAlivePlayer(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, SeepRules.PLAYER_RANGE)) return;
        Direction[] dirs = Direction.values();
        SeepRules.Face[] faces = new SeepRules.Face[dirs.length];
        for (int i = 0; i < dirs.length; i++) faces[i] = face(level.getBlockState(pos.relative(dirs[i])));
        SeepRules.Decision d = SeepRules.decide(faces, state.getValue(WATER), random.nextInt(Integer.MAX_VALUE));
        switch (d.action()) {
            case PUSH -> {
                BlockPos to = pos.relative(dirs[d.face()]);
                level.setBlock(to, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
                level.setBlock(pos, state.setValue(WATER, state.getValue(WATER) - 1), Block.UPDATE_CLIENTS);
                level.playSound(null, pos, SoundEvents.POINTED_DRIPSTONE_DRIP_WATER, SoundSource.BLOCKS, 0.6F, 0.9F);
            }
            case SEALED -> level.setBlock(pos, SeepInit.WET_STONE.get().defaultBlockState(), Block.UPDATE_ALL);
            case DRY -> level.setBlock(pos, Blocks.STONE.defaultBlockState(), Block.UPDATE_ALL);
            case IDLE -> { }
        }
    }

    static SeepRules.Face face(BlockState s) {
        if (s.getFluidState().is(FluidTags.WATER)) return SeepRules.Face.WATER;
        if (s.isAir() || s.canBeReplaced()) return SeepRules.Face.OPEN;
        if (s.is(SEALS)) return SeepRules.Face.SEAL;
        if (s.is(BlockTags.BASE_STONE_OVERWORLD) || s.is(SeepInit.WET_STONE.get()) || s.is(SeepInit.SEEP.get())) return SeepRules.Face.STONE;
        return SeepRules.Face.OTHER;
    }
}
