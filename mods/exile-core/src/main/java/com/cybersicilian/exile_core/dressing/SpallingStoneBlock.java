package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import com.cybersicilian.exile_core.stock.Beating;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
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
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.Tags;
import org.joml.Vector3f;

/**
 * The ore ladder's hand rung for breaking (docs/progression/processing-ladders.md, ore; #2336): a stone anvil, a flat
 * slab of hard rock. Use a raw ore on it to lay one down; strike it with any hammer ({@code #exile_core:forming_hammers},
 * hammerstones and Tinkers hammers), a stroke a use. After {@link Dressing#SPALLING}'s strokes the ore spalls into
 * crushed ore ({@link OreDressing#broken}) and a gravel of gangue, the hammer wears by one and the work trains Mining.
 * An empty hand lifts the ore back off. No block entity: the ore is a {@link Worktop} item, its stroke count the
 * worktop's work counter. A townsperson spalls through {@link #WORK}. The same face beats a cold ingot flat into a
 * plate under the hammer ({@link Beating}, the metal stock ladder's hand rung, #2337); one piece lies on it at a time.
 */
public class SpallingStoneBlock extends HorizontalDirectionalBlock implements Tell.Source {
    public static final MapCodec<SpallingStoneBlock> CODEC = simpleCodec(SpallingStoneBlock::new);
    static final String ORE = "ore";
    /** Calories a spalled ore costs a player: hammer work, a little more than the stamp mill's crank. */
    static final double CALORIES = 3;
    static final double XP = 1.5;
    /** The ore lies flat on the anvil's face, ten pixels up (the offset runs from the block's top centre). */
    private static final Vector3f ON_FACE = new Vector3f(0, -0.36f, 0);
    private static final VoxelShape SHAPE = Block.box(1, 0, 2, 15, 10, 14);

    public SpallingStoneBlock(Properties props) {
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
        return SHAPE;
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        boolean hammer = held.is(FormRegistry.FORMING_HAMMERS);
        boolean ingot = !hammer && held.is(Tags.Items.INGOTS);   // a cold ingot beats to a plate here (#2337)
        if (!hammer && !ingot && !OreDressing.isRaw(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        Worker who = Worker.of(sp);
        if (hammer) {
            if (!strike(sl, pos, held, who) && !Beating.strike(sl, pos, held, who)) Cue.want(sp, pos, new ItemStack(Items.RAW_IRON));
        } else if (!Worktop.items(sl, pos).isEmpty()) {
            Cue.no(sp, pos, Why.FULL);
        } else if (ingot) {
            if (!Beating.lay(sl, pos, held, who)) Cue.no(sp, pos, Why.WRONG_TOOL);   // an ingot no press takes
        } else if (!lay(sl, pos, held, who)) {
            Cue.no(sp, pos, Why.WRONG_TOOL);   // a raw material Create doesn't crush
        }
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl)) return InteractionResult.SUCCESS;
        ItemStack ore = Worktop.take(sl, pos, ORE);
        if (ore.isEmpty()) ore = Beating.take(sl, pos);
        if (ore.isEmpty()) return InteractionResult.PASS;
        if (!player.getInventory().add(ore)) player.drop(ore, false);
        Cue.took(sl, pos);
        return InteractionResult.SUCCESS;
    }

    /** Lays one raw ore from {@code held} on the anvil; false when one is there already or it doesn't break. */
    static boolean lay(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!Worktop.items(level, pos).isEmpty() || !OreDressing.breaks(level, held)) return false;
        ItemStack one = held.copyWithCount(1);
        if (who.spends()) held.shrink(1);
        Worktop.place(level, pos, ORE, one, ON_FACE, Worktop.flat(), 0.5f);
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.8f, 1.1f);
        return true;
    }

    /** One blow of {@code hammer}; false when there is no ore on the anvil. */
    static boolean strike(ServerLevel level, BlockPos pos, ItemStack hammer, Worker who) {
        ItemStack ore = Worktop.get(level, pos, ORE);
        if (ore.isEmpty()) return false;
        int done = Math.min(Dressing.SPALLING.strokes(), Worktop.work(level, pos, ORE,
                Swing.stroke(who, pos, WORK.strokeTicks(), Skill.MINING, WorkBeat.STRIKE, "dressing")));
        Optional<ServerPlayer> player = who.asPlayer();
        ItemStack crushed = OreDressing.broken(level, ore, Dressing.SPALLING);
        level.playSound(null, pos, SoundEvents.STONE_HIT, SoundSource.BLOCKS, 0.9f, 0.7f + 0.4f * done / Dressing.SPALLING.strokes());
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ore), pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                6, 0.15, 0.05, 0.15, 0.08);
        if (done < Dressing.SPALLING.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, Dressing.SPALLING.progress(done), crushed));
            return true;
        }
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES)) {
            Cue.spent(player.get());
            return true;   // the last blow waits for a meal; the count stays where it is
        }
        Worktop.take(level, pos, ORE);
        who.use(hammer);
        List<ItemStack> made = made(crushed);
        Cue.made(level, pos, made);
        Cue.done(level, pos);
        if (player.isPresent()) {
            for (ItemStack s : made) Block.popResource(level, pos.above(), s);
            ExileXp.award(player.get(), Skill.MINING, XP);
        } else {
            for (ItemStack s : made) who.receive(s);
        }
        return true;
    }

    private static List<ItemStack> made(ItemStack crushed) {
        List<ItemStack> out = new ArrayList<>(List.of(crushed));
        ItemStack gangue = OreDressing.gangue(Dressing.SPALLING.byproducts());
        if (!gangue.isEmpty()) out.add(gangue);
        return out;
    }

    /** The anvil's verbs for a worker: an ore on, hammer blows; what spalls goes straight to the worker. */
    public static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            if (Worktop.items(level, pos).isEmpty()) return Step.Load.batchOf("raw ore", OreDressing::isRaw, Step.Load.ARMLOAD, new ItemStack(Items.RAW_IRON));
            return new Step.Stroke(s -> s.is(FormRegistry.FORMING_HAMMERS), List.of());
        }

        @Override
        public boolean offer(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
            return lay(level, pos, held, who);
        }

        @Override
        public boolean stroke(ServerLevel level, BlockPos pos, ItemStack tool, Worker who) {
            return tool.is(FormRegistry.FORMING_HAMMERS) && (strike(level, pos, tool, who) || Beating.strike(level, pos, tool, who));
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
            return 15;
        }
    };

    /** Read at rest while a player looks (cue/Tell, #2627): with an ore on the face, the blows dial and what it gives. */
    @Override
    public Tell tellAt(ServerLevel level, BlockPos pos) {
        ItemStack ore = Worktop.get(level, pos, ORE);
        if (ore.isEmpty()) return Beating.tell(level, pos);
        int done = Worktop.worked(level, pos, ORE);
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Dressing.SPALLING.progress(done), OreDressing.broken(level, ore, Dressing.SPALLING)));
    }
}
