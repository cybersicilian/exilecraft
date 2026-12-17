package com.cybersicilian.exile_core.pottery;

import com.cybersicilian.exile_core.part.Stir;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile.rules.Spoilage;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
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
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A crock or a storage jar: fired clay that holds loose goods, never placeable blocks (Design tab: Storage).
 * No screen: use it with a stack to put the stack in, with an empty hand to take the last stack out; either shows its
 * fill dial with what it holds. Sneaking with both hands empty is Carry On's, which lifts it full (#1871). Food inside
 * ages slower (a crock more than a jar). Wax ({@code #c:wax}) on a storage jar holding food seals it: nothing inside
 * ages while it stays shut, and an empty hand breaks the seal and takes the last stack in the same use (#169).
 */
public class PotteryStorageBlock extends BaseEntityBlock implements Tell.Source {
    /** What seals a storage jar: beeswax, honeycomb, tallow (the pack's one wax tag). */
    public static final TagKey<Item> WAX = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "wax"));
    /** Shut under a wax cap (#2911): set only by the block entity's setSealed, so the model shows what the data holds. */
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    private static final VoxelShape SHAPE = box(3, 0, 3, 13, 13, 13);
    private final Spoilage.Container container;
    private final int slots;
    public static final MapCodec<PotteryStorageBlock> CODEC =
            simpleCodec(p -> new PotteryStorageBlock(p, Spoilage.Container.STORAGE_JAR, 6));

    public PotteryStorageBlock(Properties props, Spoilage.Container container, int slots) {
        super(props);
        this.container = container;
        this.slots = slots;
        registerDefaultState(stateDefinition.any().setValue(SEALED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(SEALED);
    }

    public Spoilage.Container container() { return container; }

    public int slots() { return slots; }

    /** Items only: a block item goes in only when it is tagged loose (seeds, string, redstone). */
    public static boolean accepts(ItemStack stack) {
        // One items-only rule for every container (baskets, crates, chests, pots): StorageRules.
        return !stack.isEmpty() && (stack.is(PotteryRegistry.LOOSE_ITEMS)
                || !com.cybersicilian.exile_core.storage.StorageRules.refusedInItemStorage(stack));
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new PotteryStorageBlockEntity(pos, state); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!accepts(stack)) {
            if (stack.getItem() instanceof BlockItem && !level.isClientSide()) {
                if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.WRONG_TOOL);   // blocks go on stockpiles
            }
            return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        }
        if (level.isClientSide()) return ItemInteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof PotteryStorageBlockEntity be)) return ItemInteractionResult.FAIL;
        if (be.sealed()) {
            if (player instanceof ServerPlayer sp) Cue.no(sp, pos, Why.DONE);   // sealed: open it with an empty hand
            return ItemInteractionResult.SUCCESS;
        }
        if (stack.is(WAX) && be.sealable() && be.holdsFood()) {
            be.setSealed(true);
            stack.consume(1, player);
            Cue.burst((ServerLevel) level, Vec3.atCenterOf(pos).add(0, 0.4, 0), SoundEvents.HONEYCOMB_WAX_ON, 1f, 1f, ParticleTypes.WAX_ON, 8);
            return ItemInteractionResult.SUCCESS;
        }
        ItemStack rest = stack.copy();
        for (int i = 0; i < be.handler().getSlots() && !rest.isEmpty(); i++) rest = be.handler().insertItem(i, rest, false);
        int moved = stack.getCount() - rest.getCount();
        if (moved > 0) {
            player.setItemInHand(hand, rest);
            level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.7f, 1f);
            Stir.at(level, pos, Stir.Kind.THUMP);
        }
        if (player instanceof ServerPlayer sp) peek(sp, pos, be);   // full or not, what it holds now
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        if (!(level.getBlockEntity(pos) instanceof PotteryStorageBlockEntity be) || !(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
        if (be.sealed()) {   // break the seal and take the last stack in the same use
            be.setSealed(false);
            Cue.burst((ServerLevel) level, Vec3.atCenterOf(pos).add(0, 0.4, 0), SoundEvents.AXE_WAX_OFF, 1f, 1f, ParticleTypes.WAX_OFF, 8);
        }
        var h = be.handler();
        for (int i = h.getSlots() - 1; i >= 0; i--) {
            if (h.getStackInSlot(i).isEmpty()) continue;
            ItemStack out = h.extractItem(i, h.getStackInSlot(i).getCount(), false);
            if (!sp.getInventory().add(out)) sp.drop(out, false);
            level.playSound(null, pos, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.5f, 0.8f);
            Stir.at(level, pos, Stir.Kind.THUMP);
            peek(sp, pos, be);   // what's left
            return InteractionResult.CONSUME;
        }
        Cue.no(sp, pos, Why.EMPTY);   // empty: the lid knocks hollow
        return InteractionResult.CONSUME;
    }

    /** The fill dial over the jar, with what it holds turning in its face. */
    private static void peek(ServerPlayer sp, BlockPos pos, PotteryStorageBlockEntity be) {
        var h = be.handler();
        int used = 0;
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) used++;
        Cue.glance(sp, pos, Cue.Gauge.FILL, used / (double) Math.max(1, h.getSlots()), contents(be));
    }

    private static ItemStack[] contents(PotteryStorageBlockEntity be) {
        java.util.List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < be.handler().getSlots(); i++) if (!be.handler().getStackInSlot(i).isEmpty()) out.add(be.handler().getStackInSlot(i));
        return out.toArray(ItemStack[]::new);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState newState, boolean moved) {
        if (!state.is(newState.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof PotteryStorageBlockEntity be) {
            be.setSealed(false);   // a broken jar's seal breaks with it; the food comes out as kept
            var h = be.handler();
            for (int i = 0; i < h.getSlots(); i++) {
                if (h.getStackInSlot(i).isEmpty()) continue;
                popResource(level, pos, h.extractItem(i, h.getStackInSlot(i).getCount(), false));
            }
        }
        super.onRemove(state, level, pos, newState, moved);
    }

    /** Read at rest while a player looks (cue/Tell, #2624): the pot shows how many of its slots are used, and with what, as a click shows. */
    @Override
    public Tell tellAt(net.minecraft.server.level.ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof PotteryStorageBlockEntity be)) return null;
        var h = be.handler();
        int used = 0;
        for (int i = 0; i < h.getSlots(); i++) if (!h.getStackInSlot(i).isEmpty()) used++;
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.FILL, used / (double) Math.max(1, h.getSlots()), contents(be)));
    }
}
