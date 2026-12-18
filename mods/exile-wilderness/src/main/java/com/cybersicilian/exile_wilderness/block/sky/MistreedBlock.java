package com.cybersicilian.exile_wilderness.block.sky;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Mistreed (docs/sky-life.md): the Sky Fen's own reed. In the Welkin it combs water out of the cloud and holds it in
 * beads along its stalks; a glass bottle held to a beaded reed fills, and the reed beads again in time. Verb: tap.
 * It is water where there is no pool: a stand on a bare island or a sky platform is a slow well. Below the Welkin it
 * stands dry.
 */
public class MistreedBlock extends IslePlantBlock {
    public static final MapCodec<MistreedBlock> CODEC = simpleCodec(MistreedBlock::new);
    public static final BooleanProperty BEADED = BooleanProperty.create("beaded");

    public MistreedBlock(Properties properties) {
        super(properties, 16.0);
        registerDefaultState(stateDefinition.any().setValue(BEADED, false));
    }

    @Override
    protected MapCodec<? extends Block> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BEADED);
    }

    @Override
    protected boolean rootsIn(BlockState under) {
        return under.is(BlockTags.SAND);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return !state.getValue(BEADED);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(BEADED) && random.nextInt(4) == 0 && aloft(level, pos)) {
            level.setBlock(pos, state.setValue(BEADED, true), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!state.getValue(BEADED) || !stack.is(Items.GLASS_BOTTLE)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            player.setItemInHand(hand, ItemUtils.createFilledResult(stack, player, PotionContents.createItemStack(Items.POTION, Potions.WATER)));
            level.setBlock(pos, state.setValue(BEADED, false), Block.UPDATE_CLIENTS);
            level.playSound(null, pos, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.8f, 1.2f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(BEADED) && random.nextInt(20) == 0) {
            level.addParticle(ParticleTypes.DRIPPING_WATER, pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 0.5,
                    pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0, 0);
        }
    }
}
