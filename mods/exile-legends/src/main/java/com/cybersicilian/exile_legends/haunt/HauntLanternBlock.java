package com.cybersicilian.exile_legends.haunt;

import com.cybersicilian.exile.rules.story.delve.HauntRules;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * The Haunt Lantern ({@code exile_legends:haunt_lantern}, #3240): a silver-framed lantern set at a cleared delve's
 * threshold. Use with a carved {@link OmenItem} to set up to three omens into its frame (shown by {@link #OMENS});
 * sneak-use empty-handed to pull the last omen back out; use empty-handed to rekindle the cleared delve and enter its
 * next Haunt run. Breaking it keeps its depth and omens on the item ({@link HauntLanternBlockEntity}).
 */
public class HauntLanternBlock extends BaseEntityBlock {
    public static final MapCodec<HauntLanternBlock> CODEC = simpleCodec(HauntLanternBlock::new);
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final IntegerProperty OMENS = IntegerProperty.create("omens", 0, HauntRules.MAX_OMENS);
    private static final VoxelShape SHAPE = Block.box(4.0, 0.0, 4.0, 12.0, 12.0, 12.0);

    public HauntLanternBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LIT, false).setValue(OMENS, 0));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIT, OMENS);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HauntLanternBlockEntity(pos, state);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof HauntLanternBlockEntity be) {
            be.syncState();
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                              Player player, InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof OmenItem)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)
                || !(level.getBlockEntity(pos) instanceof HauntLanternBlockEntity be)) {
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        Optional<ResourceLocation> omenId = OmenItem.omenId(stack);
        if (omenId.isEmpty()) {
            Cue.no(sp, pos, Why.WRONG_TOOL);
            return ItemInteractionResult.CONSUME;
        }
        if (be.socketOmen(omenId.get().toString())) {
            if (!sp.getAbilities().instabuild) stack.shrink(1);
            Cue.done(serverLevel, pos);
            return ItemInteractionResult.CONSUME;
        }
        Cue.no(sp, pos, be.omens().size() >= HauntRules.MAX_OMENS ? Why.FULL : Why.DONE);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !(level.getBlockEntity(pos) instanceof HauntLanternBlockEntity be)) {
            return InteractionResult.PASS;
        }
        if (!(level instanceof ServerLevel serverLevel) || !(player instanceof ServerPlayer sp)) {
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (sp.isSecondaryUseActive()) {
            Optional<String> popped = be.popOmen();
            if (popped.isPresent()) {
                ResourceLocation id = ResourceLocation.tryParse(popped.get());
                if (id != null) {
                    ItemStack omen = OmenItem.ofId(id);
                    if (!sp.getInventory().add(omen)) {
                        serverLevel.addFreshEntity(new ItemEntity(serverLevel,
                                pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5, omen));
                    }
                }
                serverLevel.playSound(null, pos, SoundEvents.STONE_BUTTON_CLICK_OFF, SoundSource.BLOCKS, 0.7F, 0.9F);
                return InteractionResult.CONSUME;
            }
            Cue.no(sp, pos, Why.EMPTY);
            return InteractionResult.CONSUME;
        }
        Haunts.rekindleAndEnter(sp, be);
        return InteractionResult.CONSUME;
    }
}
