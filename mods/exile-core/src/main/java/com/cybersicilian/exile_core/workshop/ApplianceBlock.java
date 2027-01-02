package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
import net.minecraft.util.RandomSource;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.serialization.MapCodec;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A workshop appliance Core makes (docs/workshops-in-the-world.md): the table reads it by its tags, and it holds the
 * batch it works (#1156). Use it with a batch in to work a stroke (#1158: bare hands, or the workshop's tool for a
 * harder one); use it when it is done to take the products. Its {@link Look} is how it shows that it is working and
 * that it is done (#1161). It faces whoever placed it (#1189: the tub's tap, the hearth's ash-pit mouth, the cupel
 * hearth's tuyere and the retort's beak are drawn on its front); its shape is the same whichever way it faces.
 */
public final class ApplianceBlock extends BaseEntityBlock {
    /**
     * How an appliance shows its work: {@code working} rises from it while a batch runs, {@code done} bursts from it
     * once when the batch is done (the cupel's flash, the tub's crystals), with {@code doneSound}; {@code strokeSound}
     * answers each stroke.
     */
    public record Look(ParticleOptions working, ParticleOptions done, SoundEvent doneSound, SoundEvent strokeSound) {
        public static final Look PLAIN = new Look(ParticleTypes.SMOKE, ParticleTypes.HAPPY_VILLAGER,
                SoundEvents.BREWING_STAND_BREW, SoundEvents.WOOD_HIT);
    }

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final MapCodec<ApplianceBlock> CODEC = simpleCodec(p -> new ApplianceBlock(box(0, 0, 0, 16, 16, 16), Look.PLAIN, p));

    private final VoxelShape shape;
    private final Look look;
    private final boolean electric;

    public ApplianceBlock(VoxelShape shape, Look look, Properties props) {
        this(shape, look, false, props);
    }

    /** {@code electric}: it takes FE from a wire and works only while that covers its draw (the electrolysis cell, #2294). */
    public ApplianceBlock(VoxelShape shape, Look look, boolean electric, Properties props) {
        super(props);
        this.shape = shape;
        this.look = look;
        this.electric = electric;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** Whether it runs on the FE wire ({@link com.cybersicilian.exile.rules.units.Electrolysis}). */
    public boolean electric() { return electric; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rot) { return state.setValue(FACING, rot.rotate(state.getValue(FACING))); }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) { return state.rotate(mirror.getRotation(state.getValue(FACING))); }

    public Look look() { return look; }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return shape; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new ApplianceBlockEntity(pos, state); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide ? null : createTickerHelper(type, Workshops.APPLIANCE_BE.get(), ApplianceBlockEntity::serverTick);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (hand==InteractionHand.MAIN_HAND && com.cybersicilian.exile_core.matter.SpecimenMachines.sample(stack)
                && com.cybersicilian.exile_core.matter.SpecimenMachines.station(state).isPresent()
                && level.getBlockEntity(pos) instanceof ApplianceBlockEntity appliance && !appliance.busy()) {
            if (player instanceof ServerPlayer sp && !sp.isSpectator() && sp.mayBuild() && level.mayInteract(sp,pos)) {
                var water=sp.getOffhandItem();
                boolean solvent=water.is(net.minecraft.world.item.Items.WATER_BUCKET) && water.getComponentsPatch().isEmpty();
                if (!appliance.process(stack,solvent,false))
                    sp.sendSystemMessage(net.minecraft.network.chat.Component.literal(
                            "Check the phase, heat or power. The leaching tub needs water in your other hand or its tank."));
                else {
                    stack.shrink(1);
                    boolean pour = state.is(Workshops.LEACHING_TUB.get()) && solvent;
                    if (pour) {
                        water.shrink(1);
                        var empty=new ItemStack(net.minecraft.world.item.Items.BUCKET);
                        if (!sp.addItem(empty)) sp.drop(empty,false);
                    }
                    appliance.use(Worker.of(sp),ItemStack.EMPTY);
                    if (pour) Beats.beat(sp, WorkBeat.TIP_IN, "lab");
                }
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide);
        }
        if (!(level.getBlockEntity(pos) instanceof ApplianceBlockEntity be) || !be.busy()) {
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (!level.isClientSide && player instanceof ServerPlayer sp) be.use(Worker.of(sp), stack);
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof ApplianceBlockEntity be) || !be.busy()) return InteractionResult.PASS;
        if (!level.isClientSide && player instanceof ServerPlayer sp) be.use(Worker.of(sp), ItemStack.EMPTY);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    /** What it made glints until it is taken. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (level.getBlockEntity(pos) instanceof ApplianceBlockEntity be && !be.shownDone().isEmpty()) {
            Waits.ready(level, pos.getX() + 0.5, pos.getY() + shape.max(Direction.Axis.Y), pos.getZ() + 0.5, 0.25, random);
        }
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && level.getBlockEntity(pos) instanceof ApplianceBlockEntity be) {
            for (ItemStack s : be.drain()) Block.popResource(level, pos, s);   // finished products are never lost
        }
        super.onRemove(state, level, pos, newState, moved);
    }
}
