package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * A raw rift (#2377; docs/progression/eldritch-end.md § The rift): a tear in the air that leads to one Reach, the one
 * whose tag {@code #exile_frontier:rifts/<reach>} holds the block. It has no body (nothing collides with it) and cannot
 * be broken. While open, each random tick it <b>spills</b> its matter onto the natural ground round it
 * ({@link #spill}), sounds the Draw (in the End; the overworld's is {@link BrokenWorldGravity}'s); the ground's drift round it is {@link BrokenWorldGravity}'s (#2379). It closes
 * when <b>sealed</b> (a deliberate field answer or an item in {@code #exile_frontier:rift_seals}) or on
 * its own; either way its matter round it turns to inert <b>scar</b> ({@link #close}).
 *
 * <p>An Act 10 rift ({@link #BRIEF} false) closes on its own {@link #CLOSE_CHANCE} a random tick (about an hour),
 * unless a crying-obsidian anchor within {@link #ANCHOR_REACH} blocks (a rift stabilizer's) holds it open. A brief rift
 * (Act 8 in the End, Act 9 at night) closes far sooner ({@link #BRIEF_CLOSE_CHANCE}) and nothing holds it. The
 * see-through window and its edge are #1572's; the block's look is a stand-in until then.
 */
public class RiftBlock extends Block {
    /** A small rift of Acts 8 and 9: closes within minutes and can't be anchored. */
    public static final BooleanProperty BRIEF = BooleanProperty.create("brief");
    /** One random tick in this many closes an unanchored Act 10 rift. */
    static final int CLOSE_CHANCE = 50;
    /** One random tick in this many closes a brief rift (some minutes). */
    static final int BRIEF_CLOSE_CHANCE = 6;
    /** How near a crying-obsidian anchor must stand to hold the rift open (the stabilizer's window is 3 wide). */
    static final int ANCHOR_REACH = 3;
    /** How far the matter spills, each way; also how far the scar reaches when it closes. */
    static final int SPILL = 5;
    /** Spill attempts a random tick. */
    static final int SPILL_TRIES = 4;
    /** How far below the rift the spill looks for ground. */
    static final int SPILL_DEPTH = 8;
    /** What the matter spills onto: natural ground only, so a base's built blocks stay whole. */
    public static final TagKey<Block> SPILLABLE = TagKey.create(Registries.BLOCK, ExileFrontier.id("rift_spillable"));
    /** Portable alternative to the local field answer. */
    public static final TagKey<Item> SEALS = TagKey.create(Registries.ITEM, ExileFrontier.id("rift_seals"));
    private static final VoxelShape SHAPE = Block.box(5, 0, 5, 11, 16, 11);

    public RiftBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(BRIEF, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(BRIEF);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return Shapes.empty();
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        boolean brief = state.getValue(BRIEF);
        if (!rimLoaded(level, pos)) return;
        if (random.nextInt(brief ? BRIEF_CLOSE_CHANCE : CLOSE_CHANCE) == 0 && (brief || !anchored(level, pos))) {
            close(level, pos);
            return;
        }
        spill(level, pos, random);
        if (level.dimension() != Level.OVERWORLD) {   // the overworld's Draw is BrokenWorldGravity's
            level.playSound(null, pos, SoundEvents.BELL_RESONATE, SoundSource.AMBIENT, 0.8f, 0.5f);   // the Draw, until music.md's
        }
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(SEALS)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel server) {
            if (player.isSpectator() || !player.mayBuild() || !state.equals(server.getBlockState(pos))) {
                return ItemInteractionResult.CONSUME;
            }
            if (hand != InteractionHand.MAIN_HAND) {
                if (player instanceof ServerPlayer sp) read(sp, RiftAnswer.inspect(server, pos, state, sp), true);
                return ItemInteractionResult.CONSUME;
            }
            var way = RiftAnswer.way(server, pos, state);
            if (way == RiftAnswer.Way.WAIT || way == RiftAnswer.Way.HELD) {
                if (player instanceof ServerPlayer sp) Cue.read(sp, List.of(new RiftAnswer.Reading(way, false).direction()));
                return ItemInteractionResult.CONSUME;
            }
            if (tryClose(server, pos, state)) stack.consume(1, player);
            else if (player instanceof ServerPlayer sp) changed(sp);
        }
        return ItemInteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player,
            BlockHitResult hit) {
        boolean carried = player.getOffhandItem().is(SEALS);
        if (!player.getMainHandItem().isEmpty() || (!carried && !player.getOffhandItem().isEmpty()) || player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            if (!state.equals(server.getBlockState(pos))) return InteractionResult.CONSUME;
            RiftAnswer.Reading answer = RiftAnswer.inspect(server, pos, state, sp);
            if (!carried && answer.ready() && player.isShiftKeyDown() && player.mayBuild()) {
                if (tryClose(server, pos, state)) Cue.done(server, pos);
                else changed(sp);
            } else {
                read(sp, answer, carried);
            }
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    private static void read(ServerPlayer player, RiftAnswer.Reading answer, boolean carried) {
        if (answer.focus() != null) Cue.mark(player, answer.focus());
        if (carried && answer.way() != RiftAnswer.Way.HELD && answer.way() != RiftAnswer.Way.WAIT) {
            Cue.read(player, List.of(answer.direction(), Component.translatable("exile_frontier.rift.hand")));
        } else {
            Cue.read(player, List.of(answer.direction()));
        }
    }

    private static void changed(ServerPlayer player) {
        Cue.read(player, List.of(Component.translatable("exile_frontier.rift.changed")));
    }

    /**
     * Spills the rift's matter: {@link #SPILL_TRIES} times, a column within {@link #SPILL} blocks is followed down from
     * just above the rift to the first solid block; natural ground with open air over it becomes matter.
     */
    public static void spill(ServerLevel level, BlockPos rift, RandomSource random) {
        BlockState matter = RiftRegistry.RIFT_MATTER.get().defaultBlockState();
        for (int i = 0; i < SPILL_TRIES; i++) {
            int dx = random.nextInt(SPILL * 2 + 1) - SPILL, dz = random.nextInt(SPILL * 2 + 1) - SPILL;
            BlockPos.MutableBlockPos p = rift.mutable().move(dx, 2, dz);
            for (int d = 0; d < SPILL_DEPTH + 2; d++, p.move(0, -1, 0)) {
                if (!LoadedBlockGrid.ready(level, p)) break;
                BlockState s = level.getBlockState(p);
                if (s.isAir()) continue;
                if (s.is(SPILLABLE) && level.getBlockState(p.above()).isAir()) level.setBlockAndUpdate(p, matter);
                break;
            }
        }
    }

    /** Closes the rift at {@code pos}: the rift goes, its matter within {@link #SPILL} blocks turns to scar. */
    public static void close(ServerLevel level, BlockPos pos) {
        if (LoadedBlockGrid.ready(level, pos)) tryClose(level, pos, level.getBlockState(pos));
    }

    static boolean tryClose(ServerLevel level, BlockPos pos, BlockState expected) {
        if (!(expected.getBlock() instanceof RiftBlock) || !rimLoaded(level, pos)
                || !expected.equals(level.getBlockState(pos))
                || (!expected.getValue(BRIEF) && anchored(level, pos))
                || !level.setBlockAndUpdate(pos, Blocks.AIR.defaultBlockState())
                || !level.getBlockState(pos).isAir()) return false;
        RiftFinds.closed(level, pos);
        BlockState scar = RiftRegistry.RIFT_SCAR.get().defaultBlockState();
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SPILL, -SPILL_DEPTH, -SPILL), pos.offset(SPILL, 2, SPILL))) {
            if (LoadedBlockGrid.ready(level, p) && level.getBlockState(p).is(RiftRegistry.RIFT_MATTER.get())) {
                level.setBlockAndUpdate(p, scar);
            }
        }
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_DEPLETE.value(), SoundSource.BLOCKS, 1.0f, 0.6f);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 32, 0.3, 0.6, 0.3, 0.05);
        return true;
    }

    /** A complete loaded footprint before closing. Never load a neighbour just to look for an anchor or spill. */
    static boolean rimLoaded(Level level, BlockPos pos) {
        return LoadedBlockGrid.readyAround(level, pos, Math.max(ANCHOR_REACH, SPILL));
    }

    /** A formed anchor still holds its rift. Forming replaced its block, but retained the original material. */
    static boolean anchored(Level level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-ANCHOR_REACH, -ANCHOR_REACH, -ANCHOR_REACH), pos.offset(ANCHOR_REACH, ANCHOR_REACH, ANCHOR_REACH))) {
            if (!LoadedBlockGrid.ready(level, p)) continue;
            BlockState state = level.getBlockState(p);
            if (state.is(Blocks.CRYING_OBSIDIAN)
                    || FormedParts.isFormed(state) && FormedParts.originalState(level, p).is(Blocks.CRYING_OBSIDIAN)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        level.addParticle(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.3 + random.nextDouble() * 0.4,
                pos.getY() + random.nextDouble(), pos.getZ() + 0.3 + random.nextDouble() * 0.4, 0, 0.05, 0);
    }
}
