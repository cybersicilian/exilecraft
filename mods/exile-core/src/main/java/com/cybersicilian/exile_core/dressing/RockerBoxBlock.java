package com.cybersicilian.exile_core.dressing;

import com.cybersicilian.exile_core.progress.WorkEvidence;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.work.Dressing;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Tell;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.part.FixtureBlockEntity;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.HandStationBlock;
import com.cybersicilian.exile_core.work.HeldPieceBlockEntity;
import com.cybersicilian.exile_core.work.Step;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Workable;
import com.cybersicilian.exile_core.work.Worker;
import com.cybersicilian.exile_core.worktop.Worktop;
import com.mojang.serialization.MapCodec;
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
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The ore ladder's hand rung for washing (docs/progression/processing-ladders.md, ore; #2336): a rocker box, a wooden
 * cradle on rockers, set at a stream. Use a crushed ore on it to tip it into the hopper; rock it with an empty hand, a
 * stroke a use, while water stands beside it (any side, or under it). After {@link Dressing#ROCKER_BOX}'s strokes the
 * light rock has washed out over the riffles and the heavy fraction stays: what Create's fan washing guarantees for that
 * ore ({@link OreDressing#washed}, nuggets). No tool wears; the work trains Mining. The ore lies on the
 * hopper's screen and rocks with the cradle ({@link #lying}). A townsperson rocks it through {@link #WORK}.
 */
public class RockerBoxBlock extends HandStationBlock implements Tell.Source {
    public static final MapCodec<RockerBoxBlock> CODEC = simpleCodec(RockerBoxBlock::new);
    /** The {@link Worktop} slot ore lay in before the box held it itself. */
    private static final String ORE = "ore";
    /** The cradle, rocking after a stroke; the water over the riffles, in and out with it. */
    public static final int CRADLE = 0, WASH = 1;
    /** The cradle's rocking: ticks to and fro, ticks it fades over, and how far it leans either way about {@link #PIVOT}. */
    public static final float PERIOD = 14, FADE = 12, LEAN = 10;
    /** The height it rocks about, over the block's middle, in texels. */
    public static final float PIVOT = 12;
    /** Where the hopper's screen is, and how far the ore slides on it to the low side. */
    private static final float SCREEN = 10, SCREEN_Z = 4, SLIDE = 1;
    static final double CALORIES = 2;
    static final double XP = 1;
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(2, 0, 1, 14, 3, 15),      // rockers
            Block.box(3, 3, 1, 13, 9, 15),      // the box and its riffles
            Block.box(2, 9, 1, 14, 13, 7));    // the hopper at the head

    public RockerBoxBlock(Properties props) {
        super(SHAPE, 2, () -> DressingRegistry.ROCKER_BOX_BE.get(), props);
    }

    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeldPieceBlockEntity(DressingRegistry.ROCKER_BOX_BE.get(), pos, state, 2, RockerBoxBlock::lying);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        HeldPieceBlockEntity.spill(level, pos, state, next);
        super.onRemove(state, level, pos, next, moved);
    }

    /** The ore flat on the screen, leaning as the cradle does and sliding to its low side. */
    private static Shows.Shown lying(PartState parts, ItemStack ore, double now) {
        float share = parts.sway(CRADLE, PERIOD, FADE, now), lean = Mth.lerp(share, -LEAN, LEAN);
        float cos = Mth.cos(lean * Mth.DEG_TO_RAD), sin = Mth.sin(lean * Mth.DEG_TO_RAD);
        float along = -SLIDE * lean / LEAN, under = SCREEN - PIVOT;
        // flat, then leant about z: in the renderer's order of turns (y, x, z) that is 90, 90 - lean, 90
        return new Shows.Shown(ore, 8 + along * cos - under * sin, PIVOT + along * sin + under * cos, SCREEN_Z, 90 - lean, 90, 90, Worktop.SCALE);
    }

    /** The box at {@code pos}; ore left on it as a {@link Worktop} item by an older world is tipped in first. */
    private static Optional<HeldPieceBlockEntity> box(ServerLevel level, BlockPos pos) {
        if (!(level.getBlockEntity(pos) instanceof HeldPieceBlockEntity box)) return Optional.empty();
        if (box.piece().isEmpty()) {
            // Read before take removes the legacy display and its work counter.
            int worked = Mth.clamp(Worktop.worked(level, pos, ORE), 0, Dressing.ROCKER_BOX.strokes());
            ItemStack left = Worktop.take(level, pos, ORE);
            if (!left.isEmpty()) {
                box.put(left);
                box.work(worked);
            }
        }
        return Optional.of(box);
    }

    /** The ore in the hopper, or {@link ItemStack#EMPTY}. */
    private static ItemStack ore(ServerLevel level, BlockPos pos) { return box(level, pos).map(HeldPieceBlockEntity::piece).orElse(ItemStack.EMPTY); }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
        if (!OreDressing.isCrushed(held)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return ItemInteractionResult.SUCCESS;
        if (!ore(sl, pos).isEmpty()) Cue.no(sp, pos, Why.FULL);
        else if (!tip(sl, pos, held, Worker.of(sp))) Cue.no(sp, pos, Why.WRONG_TOOL);
        return ItemInteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (!sp.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (sp.isShiftKeyDown() && !ore(sl, pos).isEmpty()) {
            sp.getInventory().placeItemBackInInventory(box(sl, pos).orElseThrow().take());
            Cue.took(sl, pos);
        } else if (ore(sl, pos).isEmpty()) {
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

    /** A lateral current carries the light fraction off the screen with each stroke. */
    static boolean sluicing(Level level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            var water = level.getFluidState(pos.relative(d));
            if (water.is(FluidTags.WATER) && !water.isSource()) return true;
        }
        return false;
    }

    /** Opposite logs brace the cradle. The current must cross the open side of the channel. */
    static boolean banked(Level level, BlockPos pos) {
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (!level.hasChunkAt(pos.relative(d)) || !level.hasChunkAt(pos.relative(d.getClockWise()))
                    || !level.hasChunkAt(pos.relative(d.getCounterClockWise()))) continue;
            var water = level.getFluidState(pos.relative(d));
            if (water.is(FluidTags.WATER) && !water.isSource()
                    && level.getBlockState(pos.relative(d.getClockWise())).is(BlockTags.LOGS)
                    && level.getBlockState(pos.relative(d.getCounterClockWise())).is(BlockTags.LOGS))
                return true;
        }
        return false;
    }

    /** Tips a single charge or a braced batch from {@code held} into the hopper; false when one is there already or it doesn't wash. */
    static boolean tip(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        HeldPieceBlockEntity box = box(level, pos).orElse(null);
        if (box == null || !box.piece().isEmpty() || !OreDressing.washes(level, held)) return false;
        int limit = banked(level, pos) ? Dressing.BANKED_ROCKER.batch() : Dressing.ROCKER_BOX.batch();
        ItemStack load = held.copyWithCount(Math.min(limit, held.getCount()));
        if (who.spends()) held.shrink(load.getCount());
        box.put(load);
        level.playSound(null, pos, SoundEvents.GRAVEL_PLACE, SoundSource.BLOCKS, 0.8f, 1.0f);
        return true;
    }

    private static ItemStack catchFor(ServerLevel level, BlockPos pos, ItemStack ore) {
        var rung = ore.getCount() > 1 ? Dressing.BANKED_ROCKER : Dressing.ROCKER_BOX;
        if (ore.getCount() > rung.batch() || ore.getCount() > 1 && !banked(level, pos)) return ItemStack.EMPTY;
        var one = OreDressing.washed(level, ore, rung);
        int count = one.getCount() * ore.getCount();
        return one.isEmpty() || count > one.getMaxStackSize() ? ItemStack.EMPTY : one.copyWithCount(count);
    }

    /** One rock of the cradle; false when the hopper is empty or no water stands beside the box. */
    static boolean rock(ServerLevel level, BlockPos pos, Worker who) {
        HeldPieceBlockEntity box = box(level, pos).orElse(null);
        if (box == null || box.piece().isEmpty() || !watered(level, pos)) return false;
        ItemStack ore = box.piece();
        ItemStack heavy = catchFor(level, pos, ore);
        if (heavy.isEmpty()) {
            if (ore.getCount() > 1 && !banked(level, pos))
                who.cue(p -> Cue.want(p, pos, new ItemStack(sluicing(level, pos) ? Items.OAK_LOG : Items.WATER_BUCKET)));
            else who.cue(p -> Cue.no(p, pos, Why.WRONG_TOOL));
            return false;
        }
        int done = Math.min(Dressing.ROCKER_BOX.strokes(), box.work(
                Swing.stroke(who, pos, WORK.strokeTicks(), Skill.MINING, WorkBeat.ROCK, "dressing") * (sluicing(level, pos) ? 2 : 1)));
        Optional<ServerPlayer> player = who.asPlayer();
        level.playSound(null, pos, SoundEvents.BOAT_PADDLE_WATER, SoundSource.BLOCKS, 0.7f, 0.8f + 0.3f * done / Dressing.ROCKER_BOX.strokes());
        FixtureBlockEntity.pulse(level, pos, CRADLE);
        FixtureBlockEntity.pulse(level, pos, WASH);
        Vec3 tail = Turned.spot(pos, level.getBlockState(pos), 8, 5, 12), screen = Turned.spot(pos, level.getBlockState(pos), 8, 9, 4);
        level.sendParticles(ParticleTypes.SPLASH, tail.x, tail.y, tail.z, 8, 0.2, 0.03, 0.2, 0.05);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, ore), screen.x, screen.y, screen.z, 3, 0.15, 0.02, 0.1, 0.02);
        if (done < Dressing.ROCKER_BOX.strokes()) {
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, Dressing.ROCKER_BOX.progress(done), heavy));
            return true;
        }
        if (player.isPresent() && who.spends() && !ExileXp.of(player.get()).calories().trySpend(CALORIES * ore.getCount())) {
            Cue.spent(player.get());
            return true;   // the last rock waits for a meal
        }
        box.take();
        Cue.made(level, pos, List.of(heavy));
        Cue.done(level, pos);
        if (player.isPresent()) {
            Block.popResource(level, pos.above(), heavy);
            if (!heavy.isEmpty()) WorkEvidence.credit(player.get(), "wash_ore");
            ExileXp.award(player.get(), Skill.MINING, XP * ore.getCount());
        } else {
            who.receive(heavy);
        }
        return true;
    }

    /** The box's verbs for a worker: a crushed ore in, bare-handed rocks; the heavy fraction goes to the worker. */
    public static final Workable WORK = new Workable() {
        @Override
        public Step next(ServerLevel level, BlockPos pos) {
            if (ore(level, pos).isEmpty()) return Step.Load.batchOf("crushed ore", OreDressing::isCrushed, Step.Load.ARMLOAD, OreDressing.crushedSample());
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
        HeldPieceBlockEntity box = box(level, pos).orElse(null);
        if (box == null || box.piece().isEmpty()) return null;
        ItemStack ore = box.piece();
        int done = box.worked();
        return Tell.Reading.of(Tell.Dial.of(Cue.Gauge.PROGRESS, Dressing.ROCKER_BOX.progress(done), catchFor(level, pos, ore)));
    }
}
