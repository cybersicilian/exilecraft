package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Rung;
import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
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
 * The metal stock ladder's hand rung for wire, rods and screws (docs/progression/processing-ladders.md, metal stock;
 * #2337): an iron bench vise on a stone foot, a draw plate bolted to its side. Use a piece of stock on it to clamp it.
 * <ul>
 *   <li>An ingot or a plate sits at the draw plate: use the draw plate with an empty hand to pull it through, a hole a
 *       use, until it comes out as the rolling mill's rods (from an ingot) or wire (from a plate);
 *       {@link Stock#DRAWING}.</li>
 *   <li>A metal rod sits in the jaws: use a file on it ({@link MetalStock#FILES}) to cut the thread, a stroke a use,
 *       and it comes off as {@link Stock#SCREWS_PER_ROD} screws; the file wears; {@link Stock#FILING}.</li>
 * </ul>
 * Use the jaws with an empty hand to take the piece back. No block entity: the piece is a {@link Worktop} item and its
 * count the worktop's work counter. The work trains Smithing; a townsperson works it through {@link #WORK}. Parts,
 * not sneak modes: {@link #PLATE}, {@link #JAWS}.
 */
public class BenchViseBlock extends HorizontalDirectionalBlock implements Part.Parted, Tell.Source {
    public static final MapCodec<BenchViseBlock> CODEC = simpleCodec(BenchViseBlock::new);
    static final String PIECE = "piece";
    static final String PLATE = "plate";
    static final String JAWS = "jaws";
    /** Calories a finished piece costs a player: pulling wire is hard work, filing a little less. */
    static final double CALORIES = 2;
    static final double XP = 1.0;
    /** As it faces north: the draw plate on the east side, the jaws on top. */
    private static final List<Part> PARTS = List.of(Part.of(PLATE, 13, 3, 3, 16, 14, 13), Part.of(JAWS, 0, 0, 0, 16, 16, 16));
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(
            Block.box(2, 0, 3, 14, 3, 13),      // stone foot
            Block.box(5, 3, 5, 11, 11, 11),     // body
            Block.box(3, 11, 6, 13, 15, 10),    // jaws
            Block.box(13, 3, 3, 15, 14, 13)));  // draw plate
    /** A rod lies across the jaws; an ingot or plate stands at the draw plate. */
    private static final Vector3f IN_JAWS = new Vector3f(0, -0.06f, 0);
    private static final Vector3f AT_PLATE = new Vector3f(0.3f, -0.45f, 0);

    public BenchViseBlock(Properties props) {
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

    @Override public List<Part> parts(BlockState state) { return PARTS; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!held.is(MetalStock.FILES) && !MetalStock.isStock(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return ItemInteractionResult.SUCCESS;
        }
        Worker who = Worker.of(sp);
        if (held.is(MetalStock.FILES)) {
            if (!file(sl, pos, held, who)) Cue.want(sp, pos, rodSample());
            return ItemInteractionResult.SUCCESS;
        }
        if (!MetalStock.files(held) && !MetalStock.draws(sl, held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!clamp(sl, pos, held, who)) Cue.no(sp, pos, Why.FULL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack piece = Worktop.get(sl, pos, PIECE);
        if (piece.isEmpty()) return InteractionResult.PASS;
        if (Part.is(PLATE, state, pos, hit.getLocation()) && !MetalStock.files(piece)) {
            draw(sl, pos, Worker.of(sp));
            return InteractionResult.SUCCESS;
        }
        ItemStack back = Worktop.take(sl, pos, PIECE);
        if (!player.getInventory().add(back)) player.drop(back, false);
        Cue.took(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** Clamps one piece of stock from {@code held}; false when one is clamped already or it neither draws nor files. */
    static boolean clamp(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.get(level, pos, PIECE).isEmpty()) return false;
        boolean rod = MetalStock.files(held);
        if (!rod && !MetalStock.draws(level, held)) return false;
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, PIECE, one, rod ? IN_JAWS : AT_PLATE, Worktop.flat(), 0.5f);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return true;
    }

    /** One pull through the draw plate; false when nothing that draws is clamped. */
    static boolean draw(ServerLevel level, BlockPos pos, Worker who) {
        ItemStack piece = Worktop.get(level, pos, PIECE);
        if (piece.isEmpty() || MetalStock.files(piece)) return false;
        ItemStack made = MetalStock.at(MetalStock.rolled(level, piece), Stock.DRAWING);
        level.playSound(null, pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.8f, 0.6f);
        return work(level, pos, piece, made, Stock.DRAWING, ItemStack.EMPTY, who, WorkBeat.PULL);
    }

    /** One stroke of the file on a clamped rod; false when no rod is clamped. */
    static boolean file(ServerLevel level, BlockPos pos, ItemStack file, Worker who) {
        ItemStack piece = Worktop.get(level, pos, PIECE);
        if (!MetalStock.files(piece)) return false;
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
        level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 3, 0.1, 0.02, 0.1, 0.05);
        return work(level, pos, piece, MetalStock.at(MetalStock.filed(piece), Stock.FILING), Stock.FILING, file, who, WorkBeat.FILE);
    }

    /** Counts one stroke of {@code rung} on {@code piece}; on the last, hands {@code made} over and wears {@code tool}. */
    private static boolean work(ServerLevel level, BlockPos pos, ItemStack piece, ItemStack made, Rung rung, ItemStack tool, Worker who,
                                WorkBeat verb) {
        int worth = Swing.stroke(who, pos, WORK.strokeTicks(), Skill.SMITHING, verb, "smithy");
        int done = Worktop.work(level, pos, PIECE, worth);
        if (done < rung.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, rung.progress(done), made));
            return true;
        }
        Optional<ServerPlayer> player = who.asPlayer();
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            Worktop.work(level, pos, PIECE, -worth);   // the last stroke waits for a meal
            Cue.spent(player.get());
            return true;
        }
        Worktop.take(level, pos, PIECE);
        if (!tool.isEmpty()) who.use(tool);
        ItemStack out = made.isEmpty() ? piece : made;   // its recipe went with a reload: the piece comes back
        Cue.made(level, pos, List.of(out));
        Cue.done(level, pos);
        who.receive(out);
        player.ifPresent(p -> ExileXp.award(p, Skill.SMITHING, XP));
        return true;
    }

    static ItemStack rodSample() {
        return BuiltInRegistries.ITEM.getTag(MetalStock.RODS).flatMap(set -> set.stream().findFirst())
                .map(item -> new ItemStack(item.value())).orElseGet(MetalStock::ingotSample);
    }

    /** The vise's verbs for a worker: stock in, pulls or file strokes; what comes off goes straight to the worker. */
    public static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            ItemStack piece = Worktop.get(level, pos, PIECE);
            if (piece.isEmpty())
                return Step.Load.batchOf("metal stock", s -> MetalStock.files(s) || MetalStock.draws(level, s), Step.Load.ARMLOAD, MetalStock.ingotSample());
            if (MetalStock.files(piece)) return new Step.Stroke("file", s -> s.is(MetalStock.FILES), List.of());
            return Step.Stroke.bareHanded();
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            return clamp(level, pos, held, who);
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return tool.is(MetalStock.FILES) ? file(level, pos, tool, who) : draw(level, pos, who);
        }

        @Override
        public ItemStack take(ServerLevel level, BlockPos pos, Worker who) {
            return ItemStack.EMPTY;
        }

        @Override
        public Optional<Skill> skill() {
            return Optional.of(Skill.SMITHING);
        }

        @Override
        public int strokeTicks() {
            return 14;
        }
    };

    /** Read at rest while a player looks (cue/Tell, #2627): the strokes dial and what the clamped piece gives. */
    @Override
    public @Nullable Tell tellAt(ServerLevel level, BlockPos pos) {
        ItemStack piece = Worktop.get(level, pos, PIECE);
        if (piece.isEmpty()) return null;
        int done = Worktop.worked(level, pos, PIECE);
        boolean rod = MetalStock.files(piece);
        Rung rung = rod ? Stock.FILING : Stock.DRAWING;
        ItemStack made = rod ? MetalStock.filed(piece) : MetalStock.rolled(level, piece);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, rung.progress(done), MetalStock.at(made, rung)));
    }
}
