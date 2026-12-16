package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

/**
 * The ore ladder's hand rung for washing (docs/progression/processing-ladders.md, ore; #2336): a rocker box, a wooden
 * cradle on rockers, set at a stream. Use a crushed ore on it to tip it into the hopper; rock it with an empty hand, a
 * stroke a use, while water stands beside it (any side, or under it). After {@link Dressing#ROCKER_BOX}'s strokes the
 * light rock has washed out over the riffles and the heavy fraction stays: what Create's fan washing guarantees for that
 * ore ({@link OreDressing#washed}, nuggets). No tool wears; the work trains Mining. No block entity: the ore is a
 * {@link Worktop} item. A townsperson rocks it through {@link #WORK}.
 */
public class RockerBoxBlock extends HorizontalDirectionalBlock implements Tell.Source {
    public static final MapCodec<RockerBoxBlock> CODEC = simpleCodec(RockerBoxBlock::new);
    static final String ORE = "ore";
    static final double CALORIES = 2;
    static final double XP = 1;
    /** The ore sits in the hopper at the head of the box. */
    private static final Vector3f IN_HOPPER = new Vector3f(0, -0.2f, -0.2f);
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(2, 0, 1, 14, 3, 15),      // rockers
            Block.box(3, 3, 1, 13, 9, 15),      // the box and its riffles
            Block.box(2, 9, 1, 14, 13, 7)));    // the hopper at the head

    public RockerBoxBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection().getOpposite());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!OreDressing.isCrushed(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        if (!Worktop.get(sl, pos, ORE).isEmpty()) Cue.no(sp, pos, Why.FULL);
        else if (!tip(sl, pos, held, Worker.of(sp))) Cue.no(sp, pos, Why.WRONG_TOOL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (Worktop.get(sl, pos, ORE).isEmpty()) {
            Cue.want(sp, pos, OreDressing.crushedSample());
        } else if (!watered(sl, pos)) {
            Cue.want(sp, pos, new ItemStack(Items.WATER_BUCKET));
        } else {
            rock(sl, pos, Worker.of(sp));
        }
        return InteractionResult.SUCCESS;
    }

    /** Water beside the box (any side) or under it: a stream, a pond's edge, a channel dug to it. */
    public static boolean watered(Level level, BlockPos pos) {
        if (level.getFluidState(pos.below()).is(FluidTags.WATER)) return true;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (level.getFluidState(pos.relative(d)).is(FluidTags.WATER)) return true;
        }
        return false;
    }

    /** Tips one crushed ore from {@code held} into the hopper; false when one is there already or it doesn't wash. */
    static boolean tip(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.get(level, pos, ORE).isEmpty() || !OreDressing.washes(level, held)) return false;
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, ORE, one, IN_HOPPER);
        level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        return true;
    }

    /** One rock of the cradle; false when the hopper is empty or no water stands beside the box. */
    static boolean rock(ServerLevel level, BlockPos pos, Worker who) {
        ItemStack ore = Worktop.get(level, pos, ORE);
        if (ore.isEmpty() || !watered(level, pos)) return false;
        int done = Math.min(Dressing.ROCKER_BOX.strokes(), Worktop.work(level, pos, ORE,
                Swing.stroke(who, pos, WORK.strokeTicks(), Skill.MINING, WorkBeat.ROCK, "dressing")));
        Optional<ServerPlayer> player = who.asPlayer();
        ItemStack heavy = OreDressing.washed(level, ore, Dressing.ROCKER_BOX);
        level.playSound(null, pos, SoundEvents.BOAT_PADDLE_WATER, SoundSource.BLOCKS, 0.7f, 0.8f + 0.3f * done / Dressing.ROCKER_BOX.strokes());
        level.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5, 8, 0.25, 0.05, 0.25, 0.05);
        if (done < Dressing.ROCKER_BOX.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, Dressing.ROCKER_BOX.progress(done), heavy));
            return true;
        }
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            Cue.spent(player.get());
            return true;   // the last rock waits for a meal
        }
        Worktop.take(level, pos, ORE);
        Cue.made(level, pos, List.of(heavy));
        Cue.done(level, pos);
        if (player.isPresent()) {
            Block.popResource(level, pos.above(), heavy);
            ExileXp.award(player.get(), Skill.MINING, XP);
        } else {
            who.receive(heavy);
        }
        return true;
    }

    /** The box's verbs for a worker: a crushed ore in, bare-handed rocks; the heavy fraction goes to the worker. */
    public static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            if (Worktop.get(level, pos, ORE).isEmpty()) return Step.Load.batchOf("crushed ore", OreDressing::isCrushed, Step.Load.ARMLOAD, OreDressing.crushedSample());
            return Step.Stroke.bareHanded();
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            return tip(level, pos, held, who);
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return rock(level, pos, who);
        }

        @Override
        public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
            return ItemStack.EMPTY;
        }

        @Override
        public Optional<Skill> skill() {
            return Optional.of(Skill.MINING);
        }

        @Override
        public int strokeTicks() {
            return 12;
        }
    };

    /** Read at rest while a player looks: with ore in the hopper, the rocking dial and what stays behind. */
    @Override
    public Tell tellAt(ServerLevel level, BlockPos pos) {
        ItemStack ore = Worktop.get(level, pos, ORE);
        if (ore.isEmpty()) return null;
        int done = Worktop.worked(level, pos, ORE);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Dressing.ROCKER_BOX.progress(done), OreDressing.washed(level, ore, Dressing.ROCKER_BOX)));
    }
}
