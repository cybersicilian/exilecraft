package com.hbm.ntm.nuke;

import com.hbm.ntm.Signal;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;

/**
 * A fission device (#3400; plan § 2.2, "Warning, so no one dies unseen"). Arming takes two steps: load the core (use
 * the HEU slug on a gun-type bomb, the plutonium pit on an implosion bomb), then turn the arming key. A lit device counts
 * down 30 seconds with a siren heard within three crater radii and its outline glowing through walls
 * ({@link NukeDevice}); then the crater engine takes it ({@link Craters#detonate}). Sneak-using the key during the
 * countdown turns it back; sneak-using an empty hand on an unarmed device takes the core out. Ground the pack's guard
 * forbids (spawn, a Wake Hall) refuses the key.
 */
public final class NukeBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty ARMED = BooleanProperty.create("armed");
    public static final BooleanProperty LOADED = BooleanProperty.create("loaded");

    public final NukeKind kind;
    private final MapCodec<NukeBlock> codec;

    public NukeBlock(Properties props, NukeKind kind) {
        super(props);
        this.kind = kind;
        this.codec = simpleCodec(p -> new NukeBlock(p, kind));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ARMED, false).setValue(LOADED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return codec; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, ARMED, LOADED); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new NukeDevice(pos, state); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, NukeRegistry.DEVICE_BE.get(), NukeDevice::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof NukeDevice device)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide) return ItemInteractionResult.SUCCESS;
        ServerLevel sl = (ServerLevel) level;
        if (stack.is(NukeRegistry.ARMING_KEY.get())) {
            if (device.armed()) {
                if (player.isShiftKeyDown()) {
                    device.disarm(sl); // the key clicks back and the glow goes out: that is the answer
                }
                return ItemInteractionResult.CONSUME;
            }
            // No core, or ground the guard forbids (near the world spawn or a Wake Hall): the key won't turn. Armed, the
            // device itself answers: the key clicks, it glows, and the horn and ticks count it down.
            if (!device.loaded() || !device.arm(sl, player.getUUID())) Signal.no(sl, pos);
            return ItemInteractionResult.CONSUME;
        }
        if (stack.getItem() == NukeRegistry.core(kind)) {
            if (device.loaded() || device.armed()) return ItemInteractionResult.CONSUME;
            device.load(sl);
            if (!player.getAbilities().instabuild) stack.shrink(1); // the breech shuts on it (NukeDevice.load)
            return ItemInteractionResult.CONSUME;
        }
        if (stack.is(NukeRegistry.HEU_SLUG.get()) || stack.is(NukeRegistry.PLUTONIUM_PIT.get())
                || stack.is(NukeRegistry.THERMONUCLEAR_CORE.get())) {
            Signal.no(sl, pos); // the other device's core: it does not seat
            return ItemInteractionResult.CONSUME;
        }
        if (stack.isEmpty() && player.isShiftKeyDown() && device.loaded() && !device.armed()) {
            device.unload(sl);
            player.getInventory().placeItemBackInInventory(new ItemStack(NukeRegistry.core(kind)));
            return ItemInteractionResult.CONSUME;
        }
        return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
    }

    /** A loaded device broken by hand gives its core back too. */
    @Override
    protected List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> out = new ArrayList<>(super.getDrops(state, params));
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof NukeDevice d && d.loaded()) {
            out.add(new ItemStack(NukeRegistry.core(kind)));
        }
        return out;
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moving) {
        if (!next.is(this) && level instanceof ServerLevel sl && level.getBlockEntity(pos) instanceof NukeDevice d) d.unglow(sl);
        super.onRemove(state, level, pos, next, moving);
    }

    static BlockState lit(BlockState state, boolean armed, boolean loaded) {
        return state.setValue(ARMED, armed).setValue(LOADED, loaded);
    }

}
