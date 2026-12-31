package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile_core.part.Stir;
import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.EntityCollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The wire block: a tile of up to four wire colours ({@link WireBundleBlockEntity}), energy wires in
 * {@link Wiring#BUNDLE} and signal wires in {@link Wiring#SIGNAL_BUNDLE} (#3382). Shaped like its strands, or a full
 * cube behind a facade (except for whoever holds a wrench or wears goggles, who aims at the strands). A hardened facade
 * makes it blast-proof and as hard to break as obsidian. A signal tile is a redstone source: each face gives the
 * strongest level of its output colours ({@link WireSignals}).
 */
public final class WireBundleBlock extends BaseEntityBlock {
    public static final MapCodec<WireBundleBlock> CODEC = simpleCodec(WireBundleBlock::new);
    public static final MapCodec<WireBundleBlock> SIGNAL_CODEC = simpleCodec(p -> new WireBundleBlock(p, true));

    /** Whether this is the signal wires' tile rather than the energy wires'. */
    public final boolean signal;

    public WireBundleBlock(Properties props) {
        this(props, false);
    }

    public WireBundleBlock(Properties props, boolean signal) {
        super(props);
        this.signal = signal;
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return signal ? SIGNAL_CODEC : CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return signal ? WireBundleBlockEntity.signalTile(pos, state) : new WireBundleBlockEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide) return null;
        return createTickerHelper(type, signal ? Wiring.SIGNAL_BUNDLE_BE.get() : Wiring.BUNDLE_BE.get(), WireBundleBlockEntity::serverTick);
    }

    @Override
    protected boolean isSignalSource(BlockState state) { return signal; }

    /** {@code towardEmitter} points from the block asking to this tile, so the side it asks of is its opposite. */
    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction towardEmitter) {
        return signal && level.getBlockEntity(pos) instanceof WireBundleBlockEntity be ? be.signalOut(towardEmitter.getOpposite()) : 0;
    }

    private static WireLook look(BlockGetter level, BlockPos pos) {
        return level.getBlockEntity(pos) instanceof WireBundleBlockEntity be ? be.look() : WireLook.EMPTY;
    }

    private static boolean reveals(CollisionContext ctx) {
        return ctx instanceof EntityCollisionContext e && e.getEntity() instanceof Player p && WireReveal.reveals(p);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        WireLook look = look(level, pos);
        return look.hasFacade() && !reveals(ctx) ? Shapes.block() : WireGeometry.shape(look);
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        WireLook look = look(level, pos);
        return look.hasFacade() ? Shapes.block() : WireGeometry.shape(look);
    }

    /** Machine block entities report dial changes through the comparator notification path. */
    @Override
    public void onNeighborChange(BlockState state, LevelReader reader, BlockPos pos, BlockPos neighbor) {
        if (signal && reader instanceof Level level && !level.isClientSide && level.isLoaded(neighbor)
                && level.getBlockState(neighbor).hasAnalogOutputSignal()
                && level.getBlockEntity(pos) instanceof WireBundleBlockEntity be && be.watched != 0)
            WireSignals.update(level, pos);
    }

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, from, fromPos, moving);
        if (level.isClientSide || !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be)) return;
        if (!signal && fromPos.equals(pos.below())) Substations.invalidate(be);
        be.relink();
        // a trigger beside the tile changed; another wire tile's change settles its own networks (WireSignals.around)
        if (signal && !(level.getBlockEntity(fromPos) instanceof WireBundleBlockEntity)) WireSignals.update(level, pos);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide && stack.getItem() instanceof WireItem w && w.signal == signal
                && level.getBlockEntity(pos) instanceof WireBundleBlockEntity be) {
            be.add(w.colour);
            be.pluck();
        }
    }

    /** Using a painted facade on the tile covers it. */
    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(stack.getItem() instanceof FacadeItem f) || !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be)) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        Block paint = stack.get(Wiring.FACADE_PAINT.get());
        if (paint == null) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.MISSING);   // the facade's tooltip says it wants paint
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (be.look().hasFacade()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!level.isClientSide) {
            be.setFacade(paint.defaultBlockState(), f.kind);
            Stir.at(level, pos, Stir.Kind.THUMP);
            if (!player.getAbilities().instabuild) stack.shrink(1);
            level.playSound(null, pos, paint.defaultBlockState().getSoundType().getPlaceSound(), SoundSource.BLOCKS, 1f, 1f);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        return params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof WireBundleBlockEntity be ? be.drops() : List.of();
    }

    @Override
    public ItemStack getCloneItemStack(LevelReader level, BlockPos pos, BlockState state) {
        if (level.getBlockEntity(pos) instanceof WireBundleBlockEntity be) {
            for (WireColour c : WireColour.values()) if (be.has(c)) return new ItemStack(Wiring.wire(c, signal));
        }
        return new ItemStack(Wiring.wire(WireColour.RED, signal));
    }

    private static boolean hardened(BlockGetter level, BlockPos pos) {
        WireLook look = look(level, pos);
        return look.hasFacade() && look.kind().hardened;
    }

    @Override
    public float getExplosionResistance(BlockState state, BlockGetter level, BlockPos pos, Explosion explosion) {
        return hardened(level, pos) ? Blocks.OBSIDIAN.getExplosionResistance() : super.getExplosionResistance(state, level, pos, explosion);
    }

    @Override
    protected float getDestroyProgress(BlockState state, Player player, BlockGetter level, BlockPos pos) {
        return hardened(level, pos) ? Blocks.OBSIDIAN.defaultBlockState().getDestroyProgress(player, level, pos)
                : super.getDestroyProgress(state, player, level, pos);
    }

    /** Wrench sounds, shared with {@link WireWrench}. */
    static void click(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.COPPER_HIT, SoundSource.BLOCKS, 0.6f, 1.4f);
    }
}
