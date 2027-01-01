package com.cybersicilian.exile_core.stock;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Rung;
import com.cybersicilian.exile.rules.work.Stock;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import com.cybersicilian.exile_core.part.Part;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.HandStationBlock;
import com.cybersicilian.exile_core.work.HandStationBlockEntity;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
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
public class BenchViseBlock extends HandStationBlock implements Part.Parted, Tell.Source {
    public static final MapCodec<BenchViseBlock> CODEC = simpleCodec(BenchViseBlock::new);
    private static final TagKey<Item> HAND_FILING = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_core", "metal_stock/hand_filing"));

    /** Only simple cuts are available here. Use the same checked bill as powered machining. */
    private static ItemStack filed(ItemStack piece) {
        if (piece.getItem() instanceof Machining.Blank blank) {
            return piece.is(HAND_FILING) ? blank.finish(piece) : ItemStack.EMPTY;
        }
        return MetalStock.filed(piece);
    }

    private static boolean files(ItemStack piece) {
        return piece.getItem() instanceof Machining.Blank ? !filed(piece).isEmpty() : MetalStock.files(piece);
    }

    static final String PIECE = "piece";
    /** The moving jaw and its screw, 1 closed on a piece; the tongs that pull at the draw plate. */
    public static final int JAW = 0, TONGS = 1;
    static final String PLATE = "plate";
    static final String JAWS = "jaws";
    /** Calories a finished piece costs a player: pulling wire is hard work, filing a little less. */
    static final double CALORIES = 2;
    static final double XP = 1.0;
    /** As it faces north: the draw plate on the east side, the jaws on top. */
    private static final List<Part> PARTS = List.of(Part.of(PLATE, 13, 3, 3, 16, 14, 13), Part.of(JAWS, 0, 0, 0, 16, 16, 16));
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 3, 14, 3, 14),      // stone foot
            Block.box(5, 3, 7, 11, 11, 12),     // body
            Block.box(3, 11, 5, 13, 15, 12),    // jaws
            Block.box(13, 3, 4, 14.5, 14, 13));  // draw plate

    public BenchViseBlock(Properties props) {
        super(SHAPE, 2, () -> StockRegistry.BENCH_VISE_BE.get(), props);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override public List<Part> parts(BlockState state) { return PARTS; }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!held.is(MetalStock.FILES) && !MetalStock.isStock(held) && !held.is(HAND_FILING)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) {
            return ItemInteractionResult.SUCCESS;
        }
        Worker who = Worker.of(sp);
        if (held.is(MetalStock.FILES)) {
            if (!file(sl, pos, held, who)) Cue.want(sp, pos, rodSample());
            return ItemInteractionResult.SUCCESS;
        }
        if (!accepts(sl, held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!clamp(sl, pos, held, who)) Cue.no(sp, pos, Why.FULL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        ItemStack piece = Worktop.get(sl, pos, PIECE);
        if (piece.isEmpty()) return InteractionResult.PASS;
        if (Part.is(PLATE, state, pos, hit.getLocation()) && !files(piece)) {
            draw(sl, pos, Worker.of(sp));
            return InteractionResult.SUCCESS;
        }
        ItemStack back = Worktop.take(sl, pos, PIECE, player);
        HandStationBlockEntity.set(sl, pos, JAW, 0);
        if (!player.getInventory().add(back)) player.drop(back, false);
        Cue.took(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** A rod or fileable blank lies across the jaws; an ingot or plate at the draw plate. */
    private static Vector3f where(BlockState state, boolean rod) { return rod ? at(state, 8, 15, 8.75) : at(state, 12, 8.5, 8.5); }

    private static boolean accepts(ServerLevel level, ItemStack piece) {
        if (piece.getItem() instanceof Machining.Blank) return files(piece);
        return Machining.bar(piece, true) != null && (MetalStock.files(piece) || MetalStock.draws(level, piece));
    }

    /** Clamps one piece of stock from {@code held}; false when one is clamped already or it neither draws nor files. */
    static boolean clamp(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.get(level, pos, PIECE).isEmpty()) return false;
        boolean rod = files(held);
        if (!accepts(level, held)) return false;
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, PIECE, one, where(level.getBlockState(pos), rod), Worktop.flat(), 0.5f);
        HandStationBlockEntity.set(level, pos, JAW, 1);
        level.playSound(null, pos, SoundEvents.CHAIN_PLACE, SoundSource.BLOCKS, 0.8f, 0.9f);
        return true;
    }

    /** One pull through the draw plate; false when nothing that draws is clamped. */
    static boolean draw(ServerLevel level, BlockPos pos, Worker who) {
        ItemStack piece = Worktop.get(level, pos, PIECE);
        if (piece.isEmpty() || piece.getItem() instanceof Machining.Blank || files(piece)) return false;
        ItemStack made = MetalStock.at(MetalStock.rolled(level, piece), Stock.DRAWING);
        level.playSound(null, pos, SoundEvents.CHAIN_STEP, SoundSource.BLOCKS, 0.8f, 0.6f);
        FixtureBlockEntity.pulse(level, pos, TONGS);
        sparks(level, pos, 14.75, 8.5, 8.5);
        return work(level, pos, piece, made, Stock.DRAWING, ItemStack.EMPTY, who, WorkBeat.PULL);
    }

    /** One stroke of the file on a clamped rod; false when no fileable piece is clamped. */
    static boolean file(ServerLevel level, BlockPos pos, ItemStack file, Worker who) {
        ItemStack piece = Worktop.get(level, pos, PIECE);
        if (!files(piece)) return false;
        level.playSound(null, pos, SoundEvents.GRINDSTONE_USE, SoundSource.BLOCKS, 0.4f, 1.6f);
        sparks(level, pos, 8, 15.5, 8.75);
        return work(level, pos, piece, MetalStock.at(filed(piece), Stock.FILING), Stock.FILING, file, who, WorkBeat.FILE);
    }

    /** Filings and scale off the work, at a point in texels facing north. */
    private static void sparks(ServerLevel level, BlockPos pos, double x, double y, double z) {
        Vec3 at = Turned.spot(pos, level.getBlockState(pos), x, y, z);
        level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.06, 0.02, 0.06, 0.05);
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
        HandStationBlockEntity.set(level, pos, JAW, 0);
        if (!tool.isEmpty()) who.use(tool);
        ItemStack out = made.isEmpty() ? piece : made;   // its recipe went with a reload: the piece comes back
        Cue.made(level, pos, out, who.body());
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
                return Step.Load.batchOf("metal stock", s -> accepts(level, s), Step.Load.ARMLOAD, MetalStock.ingotSample());
            if (files(piece)) return new Step.Stroke("file", s -> s.is(MetalStock.FILES), List.of());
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
        boolean rod = files(piece);
        Rung rung = rod ? Stock.FILING : Stock.DRAWING;
        ItemStack made = rod ? filed(piece) : MetalStock.rolled(level, piece);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, rung.progress(done), MetalStock.at(made, rung)));
    }
}
