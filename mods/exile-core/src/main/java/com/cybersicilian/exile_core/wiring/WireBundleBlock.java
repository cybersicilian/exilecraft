package com.cybersicilian.exile_core.wiring;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.BlockPos;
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
 * The one wire block: a tile of up to four energy wire colours ({@link WireBundleBlockEntity}). Shaped like its
 * strands, or a full cube behind a facade (except for whoever holds a wrench or wears goggles, who aims at the
 * strands). A hardened facade makes it blast-proof and as hard to break as obsidian.
 */
public final class WireBundleBlock extends BaseEntityBlock {
    public static final MapCodec<WireBundleBlock> CODEC = simpleCodec(WireBundleBlock::new);

    public WireBundleBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new WireBundleBlockEntity(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Wiring.BUNDLE_BE.get(), WireBundleBlockEntity::serverTick);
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

    @Override
    protected void neighborChanged(BlockState state, Level level, BlockPos pos, Block from, BlockPos fromPos, boolean moving) {
        super.neighborChanged(state, level, pos, from, fromPos, moving);
        if (!level.isClientSide && level.getBlockEntity(pos) instanceof WireBundleBlockEntity be) be.relink();
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, net.minecraft.world.entity.LivingEntity by, ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (!level.isClientSide && stack.getItem() instanceof WireItem w && level.getBlockEntity(pos) instanceof WireBundleBlockEntity be) {
            be.add(w.colour);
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
            for (WireColour c : WireColour.values()) if (be.has(c)) return new ItemStack(Wiring.wire(c));
        }
        return new ItemStack(Wiring.wire(WireColour.RED));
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
