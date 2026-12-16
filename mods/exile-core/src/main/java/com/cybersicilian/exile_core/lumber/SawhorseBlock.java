package com.cybersicilian.exile_core.lumber;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Lumber;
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
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * The wood ladder's hand rung (docs/progression/processing-ladders.md): a sawhorse. Use a log on it to lay the log
 * across the beam; use a saw on it ({@link Sawing#SAWS}) to saw, a stroke a use. After {@link Lumber#SAWHORSE}'s
 * strokes the log falls apart into its planks at the horse's yield (six where the grid gives four), the saw wears by
 * one and the work trains Logging. An empty hand lifts the log back off. No block entity: the log is a
 * {@link Worktop} item and its stroke count is the worktop's work counter. A townsperson saws through {@link #WORK}.
 */
public class SawhorseBlock extends HorizontalDirectionalBlock implements Tell.Source {
    public static final MapCodec<SawhorseBlock> CODEC = simpleCodec(SawhorseBlock::new);
    static final String LOG = "log";
    /** Calories a sawn log costs a player: real work, a little more than a crank (the mill's). */
    static final double CALORIES = 3;
    static final double XP = 2;
    /** The log lies across the beam, half size, its grain running front to back. */
    private static final Vector3f ON_BEAM = new Vector3f(0, 0.25f, 0);
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(0, 13, 6, 16, 16, 10),     // beam
            Block.box(2, 0, 3, 4, 13, 13),       // the west legs and their brace
            Block.box(12, 0, 3, 14, 13, 13)));   // the east legs

    public SawhorseBlock(Properties props) {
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
        boolean saw = held.is(Sawing.SAWS);
        if (!saw && !Sawing.isLog(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        Worker who = Worker.of(sp);
        if (saw) {
            if (!saw(sl, pos, held, who)) Cue.want(sp, pos, new ItemStack(Blocks.OAK_LOG));
        } else if (!lay(sl, pos, held, who)) {
            Cue.no(sp, pos, Why.FULL);
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ItemStack log = Worktop.take(sl, pos, LOG);
        if (log.isEmpty()) return InteractionResult.PASS;
        if (!player.getInventory().add(log)) player.drop(log, false);
        Cue.took(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** Lays one log from {@code held} across the beam; false when one is there already or it doesn't saw. */
    static boolean lay(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.get(level, pos, LOG).isEmpty() || !Sawing.saws(level, held)) return false;
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, LOG, one, ON_BEAM, lying(level.getBlockState(pos)), 0.5f);
        level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return true;
    }

    /** A log on its side, its grain across the beam. */
    private static Quaternionf lying(BlockState state) {
        Direction facing = Turned.facing(state);
        return facing.getAxis() == Direction.Axis.Z ? new Quaternionf().rotateX((float) (Math.PI / 2))
                : new Quaternionf().rotateZ((float) (Math.PI / 2));
    }

    /** One stroke of {@code saw}; false when there is no log on the horse. */
    static boolean saw(ServerLevel level, BlockPos pos, ItemStack saw, Worker who) {
        ItemStack log = Worktop.get(level, pos, LOG);
        if (log.isEmpty()) return false;
        int done = Math.min(Lumber.SAWHORSE.strokes(), Worktop.work(level, pos, LOG,
                Swing.stroke(who, pos, WORK.strokeTicks(), Skill.LOGGING, WorkBeat.SAW, "lumber")));
        Optional<ServerPlayer> player = who.asPlayer();
        ItemStack planks = Sawing.planks(level, log, Lumber.SAWHORSE);
        level.playSound(null, pos, SoundEvents.WOOD_HIT, SoundSource.BLOCKS, 0.7f, 0.8f + 0.4f * done / Lumber.SAWHORSE.strokes());
        if (log.getItem() instanceof BlockItem block) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, block.getBlock().defaultBlockState()),
                    pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 6, 0.2, 0.05, 0.2, 0.05);
        }
        if (done < Lumber.SAWHORSE.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, Lumber.SAWHORSE.progress(done), planks));
            return true;
        }
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            Cue.spent(player.get());
            return true;   // the last stroke waits for a meal; the count stays where it is
        }
        Worktop.take(level, pos, LOG);
        who.use(saw);
        Cue.made(level, pos, List.of(planks));
        Cue.done(level, pos);
        if (player.isPresent()) {
            com.cybersicilian.exile_core.skills.LoggingPerks.sawn(player.get(), level, pos.above(), planks);
            Block.popResource(level, pos.above(), planks);
            ExileXp.award(player.get(), Skill.LOGGING, XP);
        } else {
            who.receive(planks);
        }
        return true;
    }

    /** The sawhorse's verbs for a worker: a log on, saw strokes; the planks go straight to the worker. */
    public static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            if (Worktop.get(level, pos, LOG).isEmpty()) return Step.Load.batchOf("log", Sawing::isLog, Step.Load.ARMLOAD, new ItemStack(Blocks.OAK_LOG));
            return new Step.Stroke(s -> s.is(Sawing.SAWS), List.of());
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            return lay(level, pos, held, who);
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return tool.is(Sawing.SAWS) && saw(level, pos, tool, who);
        }

        @Override
        public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
            return ItemStack.EMPTY;
        }

        @Override
        public Optional<Skill> skill() {
            return Optional.of(Skill.LOGGING);
        }

        @Override
        public int strokeTicks() {
            return 15;
        }
    };

    /**
     * Read at rest while a player looks (cue/Tell, #2627): with a log on the beam, the sawing dial and the planks it
     * makes, as each stroke's glance shows; the next step (saw it, or lay a log) comes from the horse's station.
     */
    @Override
    public Tell tellAt(ServerLevel level, BlockPos pos) {
        ItemStack log = Worktop.get(level, pos, LOG);
        if (log.isEmpty()) return null;
        int done = Worktop.worked(level, pos, LOG);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Lumber.SAWHORSE.progress(done), Sawing.planks(level, log, Lumber.SAWHORSE)));
    }
}
