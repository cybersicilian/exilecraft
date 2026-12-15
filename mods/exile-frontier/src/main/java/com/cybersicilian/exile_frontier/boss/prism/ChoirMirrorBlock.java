package com.cybersicilian.exile_frontier.boss.prism;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * A Choir mirror (docs/bosses/19-prism-choir.md, "Choir mirrors"): a pedestal holding a pane that faces one of
 * sixteen bearings, 22.5° apart ({@link #BEARING}; the inner mirrors' homes are even, the rim mirrors' odd). Use turns
 * it 45° clockwise, sneak-use counter-clockwise, with an empty hand or any non-block item; a turn takes
 * {@link ChoirMirrorBlockEntity#TURN_TICKS} and up to three clicks queue. Its notch shows white when the pane faces
 * home ({@link #AT_HOME}). A pane locks while a beam is on it ({@link #LOCKED}). Fight blocks: placed by the Belfry
 * ({@link PrismBelfry}), unbreakable, no drop; mobs cannot turn them.
 */
public class ChoirMirrorBlock extends BaseEntityBlock {
    public static final MapCodec<ChoirMirrorBlock> CODEC = simpleCodec(ChoirMirrorBlock::new);
    /** Sixteenths of a turn, clockwise from south (+z), as Minecraft's own sixteen-way rotation reads. */
    public static final IntegerProperty BEARING = IntegerProperty.create("bearing", 0, 15);
    public static final BooleanProperty AT_HOME = BooleanProperty.create("at_home");
    public static final BooleanProperty LOCKED = BooleanProperty.create("locked");
    /** An echo bell clings to it ({@link EchoBellEntity}): a fogged pane absorbs beams and returns nothing (#3199). */
    public static final BooleanProperty FOGGED = BooleanProperty.create("fogged");
    /** One click: 45°, two sixteenths. */
    static final int CLICK = 2;
    private static final VoxelShape SHAPE = Block.box(1.0, 0.0, 1.0, 15.0, 16.0, 15.0);

    public ChoirMirrorBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BEARING, 0).setValue(AT_HOME, true).setValue(LOCKED, false)
                .setValue(FOGGED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BEARING, AT_HOME, LOCKED, FOGGED);
    }

    /** The way a pane at {@code bearing} faces, flat: {@link #BEARING}'s sixteenths clockwise from south. */
    public static Vec3 facing(int bearing) {
        double a = bearing * Math.PI / 8.0;
        return new Vec3(-Math.sin(a), 0.0, Math.cos(a));
    }

    /** The bearing nearest the flat direction {@code dir}. */
    public static int bearingOf(Vec3 dir) {
        double a = Math.atan2(-dir.x, dir.z);
        return Mth.positiveModulo((int) Math.round(a * 8.0 / Math.PI), 16);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        return click(state, level, pos, player) ? InteractionResult.sidedSuccess(level.isClientSide)
                : InteractionResult.PASS;
    }

    /** Any item that isn't a block turns it too; a block item places as usual. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.getItem() instanceof BlockItem) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return click(state, level, pos, player) ? ItemInteractionResult.sidedSuccess(level.isClientSide)
                : ItemInteractionResult.FAIL;
    }

    private static boolean click(BlockState state, Level level, BlockPos pos, Player player) {
        if (player.isSpectator()) return false;
        if (level.isClientSide) return true;
        if (!(level.getBlockEntity(pos) instanceof ChoirMirrorBlockEntity mirror)) return false;
        if (state.getValue(LOCKED) || !mirror.queue(player.isShiftKeyDown() ? -1 : 1)) {
            level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 0.6F, 0.6F);
            return true; // locked under a beam, or three clicks already queued: a dull tap
        }
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_STEP, SoundSource.BLOCKS, 0.8F, 1.4F);
        return true;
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
        return new ChoirMirrorBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(Level level, BlockState state,
            BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, PrismRegistry.CHOIR_MIRROR_ENTITY.get(),
                (l, pos, s, mirror) -> mirror.serverTick((ServerLevel) l, s));
    }
}
