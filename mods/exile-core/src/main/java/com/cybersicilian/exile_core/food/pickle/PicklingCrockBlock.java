package com.cybersicilian.exile_core.food.pickle;

import com.cybersicilian.exile_core.part.Stir;
import com.cybersicilian.exile_core.part.Waits;
import com.cybersicilian.exile.rules.Pickling;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.cybersicilian.exile_core.pottery.PotteryStorageBlockEntity;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A crock of brine (#980; rules: {@link Pickling}). No screen. Vinegar poured into an empty crock makes one
 * ({@link #pourIntoCrock}); more vinegar tops the brine up. Use picklable produce on it to put in as much as the brine
 * covers; the lid goes on by itself when the brine is used up or the crock is full, or with an empty hand. With the lid
 * on, an empty hand takes the batch out once it is pickled, or shows how far it is. While it works, the brine fizzes
 * at the lid's rim. Broken, it gives back the plain crock and the batch as it stands.
 */
public final class PicklingCrockBlock extends BaseEntityBlock implements Tell.Source {
    public static final MapCodec<PicklingCrockBlock> CODEC = simpleCodec(PicklingCrockBlock::new);
    /** The lid: on while a batch pickles (the model draws it). */
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 12, 13), SHUT = box(3, 0, 3, 13, 15, 13);

    public PicklingCrockBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(SEALED, false));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(SEALED); }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return state.getValue(SEALED) ? SHUT : SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PicklingCrockBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean vinegar = held.is(PickleRegistry.VINEGAR);
        if (!vinegar && !PicklingCrockBlockEntity.picklable(held)) return ItemInteractionResult.SKIP_DEFAULT_BLOCK_INTERACTION;
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof PicklingCrockBlockEntity be)) {
            return ItemInteractionResult.CONSUME;
        }
        if (vinegar) {
            if (!be.pour()) {
                Cue.no(sp, pos, Why.FULL);
                return ItemInteractionResult.CONSUME;
            }
            player.setItemInHand(hand, ItemUtils.createFilledResult(held, player, new ItemStack(Items.GLASS_BOTTLE)));
            level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8f, 0.9f);
            Stir.at(level, pos, Stir.Kind.THUMP);
            fill(sp, pos, be);
            return ItemInteractionResult.CONSUME;
        }
        if (be.add(held) <= 0) {
            // no brine: it wants vinegar; under the lid or another kind inside: it won't
            if (!be.crock().sealed() && be.crock().brine() <= 0) Cue.want(sp, pos, vinegars());
            else Cue.no(sp, pos, Why.FULL);
            return ItemInteractionResult.CONSUME;
        }
        level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.7f, 0.8f);
        Stir.at(level, pos, Stir.Kind.THUMP);
        if (be.crock().sealed()) lid(level, pos);
        else fill(sp, pos, be);
        return ItemInteractionResult.CONSUME;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(player instanceof ServerPlayer sp) || !(level.getBlockEntity(pos) instanceof PicklingCrockBlockEntity be)) {
            return InteractionResult.PASS;
        }
        Pickling.Crock c = be.crock();
        if (!c.sealed()) {
            if (be.seal()) lid(level, pos);
            else fill(sp, pos, be);   // nothing to seal: how much brine it holds
            return InteractionResult.CONSUME;
        }
        ItemStack out = be.takeOut(sp);
        if (out.isEmpty()) {
            Cue.glance(sp, pos, Cue.Gauge.TIME, c.progress(be.today()), be.food());
            return InteractionResult.CONSUME;
        }
        if (!player.getInventory().add(out)) player.drop(out, false);
        level.playSound(null, pos, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.5f, 1.4f);   // the lid lifts
        if (level instanceof ServerLevel sl) Cue.done(sl, pos);
        return InteractionResult.CONSUME;
    }

    /** The brine dial: how far the brine (and the batch in it) fills the crock, with the batch in its face. */
    private static void fill(ServerPlayer sp, BlockPos pos, PicklingCrockBlockEntity be) {
        Pickling.Crock c = be.crock();
        Cue.glance(sp, pos, Cue.Gauge.FILL, (c.pieces() + c.brine()) / (double) Pickling.CAPACITY, be.food());
    }

    private static void lid(Level level, BlockPos pos) {
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.6f, 1.3f);
    }

    /** While a sealed batch works, bubbles break at the lid's rim, fewer as the days go by; a finished one is still, and glints. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(SEALED) || !(level.getBlockEntity(pos) instanceof PicklingCrockBlockEntity be)) return;
        if (be.ready()) Waits.ready(level, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5, 0.25, random);
        if (be.ready() || random.nextDouble() > 0.6 - 0.5 * be.progress()) return;
        double a = random.nextDouble() * Math.PI * 2;
        level.addParticle(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5 + Math.cos(a) * 0.22, pos.getY() + 0.8,
                pos.getZ() + 0.5 + Math.sin(a) * 0.22, 0, 0.01, 0);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof PicklingCrockBlockEntity be) {
            ItemStack batch = be.release();
            if (!batch.isEmpty()) popResource(level, pos, batch);
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /**
     * Vinegar used on an empty plain crock (server side, before the crock's own storage takes it): the crock becomes a
     * pickling crock holding one bottle's brine, and the bottle comes back empty. A crock with anything in it is left
     * as storage, so vinegar can still be stored in one.
     */
    public static void pourIntoCrock(PlayerInteractEvent.RightClickBlock e) {
        Level level = e.getLevel();
        ItemStack held = e.getItemStack();
        if (level.isClientSide() || !held.is(PickleRegistry.VINEGAR)) return;
        BlockPos pos = e.getPos();
        if (!level.getBlockState(pos).is(PotteryRegistry.CROCK.get())) return;
        if (!(level.getBlockEntity(pos) instanceof PotteryStorageBlockEntity store) || !empty(store)) return;
        level.setBlock(pos, PickleRegistry.PICKLING_CROCK.get().defaultBlockState(), Block.UPDATE_ALL);
        if (!(level.getBlockEntity(pos) instanceof PicklingCrockBlockEntity be) || !be.pour()) {
            level.setBlock(pos, PotteryRegistry.CROCK.get().defaultBlockState(), Block.UPDATE_ALL);   // never lose the crock
            return;
        }
        Player player = e.getEntity();
        player.setItemInHand(e.getHand(), ItemUtils.createFilledResult(held, player, new ItemStack(Items.GLASS_BOTTLE)));
        level.playSound(null, pos, SoundEvents.BOTTLE_EMPTY, SoundSource.BLOCKS, 0.8f, 0.9f);
        if (player instanceof ServerPlayer sp) fill(sp, pos, be);
        e.setCancellationResult(InteractionResult.SUCCESS);
        e.setCanceled(true);
    }

    private static boolean empty(PotteryStorageBlockEntity store) {
        var h = store.handler();
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) return false;
        return true;
    }

    /** The pack's vinegars, for the ghost an empty crock shows when produce is offered with no brine. */
    private static ItemStack[] vinegars() {
        return BuiltInRegistries.ITEM.getTag(PickleRegistry.VINEGAR)
                .map(t -> t.stream().map(h -> new ItemStack(h.value())).toArray(ItemStack[]::new))
                .orElseGet(() -> new ItemStack[0]);
    }

    /** Read at rest while a player looks (cue/Tell, #2624): an open crock shows its brine and a sealed one how far the batch has cured, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof PicklingCrockBlockEntity be)) return null;
        Pickling.Crock c = be.crock();
        return Tell.Reading.of(c.sealed() ? Tell.Dial.of(Cue.Gauge.TIME, c.progress(be.today()), be.food())
                : Tell.Dial.of(Cue.Gauge.FILL, (c.pieces() + c.brine()) / (double) Pickling.CAPACITY, be.food()), next(be));
    }

    /** What to do next: vinegar, then produce while the brine covers more; under the lid, wait, then take the batch. */
    private static Step next(PicklingCrockBlockEntity be) {
        Pickling.Crock c = be.crock();
        if (be.ready()) return new Step.Take(be.food());
        if (c.sealed()) return new Step.Wait(0);
        if (c.brine() <= 0) return Step.Load.of("vinegar", s -> s.is(PickleRegistry.VINEGAR), vinegars());
        return Step.Load.of("produce", s -> be.food().isEmpty() || s.is(be.food().getItem()), be.food());
    }
}
