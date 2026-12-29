package com.cybersicilian.exile_core.workshop;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.anim.WorkBeat;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.part.PartState;
import com.cybersicilian.exile_core.part.Shows;
import com.cybersicilian.exile_core.part.Turned;
import com.cybersicilian.exile_core.work.HandStationBlock;
import com.cybersicilian.exile_core.work.HeldPieceBlockEntity;
import com.cybersicilian.exile_core.work.Swing;
import com.cybersicilian.exile_core.work.Worker;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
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
import net.neoforged.neoforge.common.util.FakePlayer;

/**
 * The spinning wheel (#2909): the textile room's tier 3 part beside the sewing kit and the drying rack
 * ({@code exile_core:workshop/textile/wheel}, station_ladders/textile.json), and a verb of its own: wool used on it goes
 * on the distaff and is spun into yarn, {@link #STROKES} strokes of the treadle a wool, worked in time ({@link Swing},
 * #3571). The wool thins and the bobbin fills as it goes. Three string a wool, which is what the power loom (tier 4)
 * weaves back into cloth. Four string make a wool there, so spinning and weaving never make wool from nothing.
 */
public final class SpinningWheelBlock extends HandStationBlock {
    public static final MapCodec<SpinningWheelBlock> CODEC = simpleCodec(SpinningWheelBlock::new);
    /** String spun from one wool, the strokes that takes, and the tempo they are worked in. */
    static final int STRING = 3, STROKES = 4, TEMPO = 12;
    private static final VoxelShape SHAPE = Shapes.or(Block.box(2, 0, 4, 14, 4, 12), Block.box(6, 4, 3, 10, 15, 13),
            Block.box(10.5, 4, 8.5, 12.5, 14, 10.5), Block.box(2.5, 4, 7, 5, 10.25, 9));
    /** The wheel, once round a stroke; how much of the wool is yarn on the bobbin. */
    public static final int WHEEL = 0, YARN = 1;
    /** Ticks a whole wool takes to be seen winding on: quick enough to keep up with a full swing. */
    public static final float WINDING = 18;
    /** The wool on the distaff, whole and all but spun: its scale, and how many texels a side a block is at scale 1. */
    private static final float WHOLE = 0.45f, SPUN = 0.14f, SIDE = 8;

    public SpinningWheelBlock(Properties props) {
        super(SHAPE, 2, () -> Workshops.SPINNING_WHEEL_BE.get(), props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new HeldPieceBlockEntity(Workshops.SPINNING_WHEEL_BE.get(), pos, state, 2, SpinningWheelBlock::fleece);
    }

    @Override
    protected void onRemove(BlockState state, Level level, BlockPos pos, BlockState next, boolean moved) {
        HeldPieceBlockEntity.spill(level, pos, state, next);
        super.onRemove(state, level, pos, next, moved);
    }

    /** The wool standing on the distaff's cup, smaller as it is drawn out. */
    private static Shows.Shown fleece(PartState parts, ItemStack wool, double now) {
        float scale = Mth.lerp(parts.forward(YARN, WINDING, now), WHOLE, SPUN);
        return new Shows.Shown(wool, 11.5f, 10 + SIDE * scale / 2, 9.5f, 0, 0, 0, scale);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack held, BlockState state, Level level, BlockPos pos, Player player,
            InteractionHand hand, BlockHitResult hit) {
        if (!held.is(ItemTags.WOOL)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) spin(sl, pos, held, Worker.of(sp));
        return ItemInteractionResult.SUCCESS;
    }

    /** The last wool is finished with nothing more in hand. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof HeldPieceBlockEntity wheel) || wheel.piece().isEmpty()) return InteractionResult.PASS;
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) spin(sl, pos, ItemStack.EMPTY, Worker.of(sp));
        return InteractionResult.SUCCESS;
    }

    /**
     * One stroke of the treadle; a bare distaff takes a wool from {@code held} first, so nothing is spent on loading.
     * False when there is no wool on it or in hand. A machine's hand has no rhythm to keep and spins a wool a use.
     */
    static boolean spin(ServerLevel level, BlockPos pos, ItemStack held, Worker who) {
        if (!(level.getBlockEntity(pos) instanceof HeldPieceBlockEntity wheel)) return false;
        if (wheel.piece().isEmpty() && !dress(wheel, held, who)) return false;
        ItemStack wool = wheel.piece();
        boolean machine = who.asPlayer().filter(FakePlayer.class::isInstance).isPresent();
        int done = wheel.work(machine ? STROKES : Swing.stroke(who, pos, TEMPO, Skill.TAILORING, WorkBeat.CRANK, "textile"));
        wheel.parts().pulse(wheel, WHEEL);
        Vec3 fibre = Turned.spot(pos, wheel.getBlockState(), 11.5, 11.5, 9.5);
        level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, wool.copyWithCount(1)), fibre.x, fibre.y, fibre.z, 3, 0.08, 0.05, 0.08, 0.02);
        level.playSound(null, pos, SoundEvents.WOOL_PLACE, SoundSource.BLOCKS, 0.6f, 0.7f + 0.3f * Math.min(1f, done / (float) STROKES));
        ItemStack string = new ItemStack(Items.STRING, STRING);
        if (done < STROKES) {
            wound(wheel);
            who.cue(p -> Cue.glance(p, pos, Cue.Gauge.PROGRESS, done / (double) STROKES, string));
            return true;
        }
        wheel.take();
        level.playSound(null, pos, SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 0.6f, 1.2f);
        Cue.made(level, pos, string, who.body());
        Cue.done(level, pos);
        who.receive(string.copy());
        // One result per use: a flourish can nearly finish the next wool, but cannot queue another result.
        if (done > STROKES && dress(wheel, held, who)) wheel.work(Math.min(STROKES - 1, done - STROKES));
        wound(wheel);
        return true;
    }

    /** Puts one wool from {@code held} on the bare distaff; false when it holds none. */
    private static boolean dress(HeldPieceBlockEntity wheel, ItemStack held, Worker who) {
        if (!held.is(ItemTags.WOOL)) return false;
        wheel.put(held.copyWithCount(1));
        if (who.spends()) held.shrink(1);
        return true;
    }

    /** The bobbin shows what is spun. */
    private static void wound(HeldPieceBlockEntity wheel) {
        wheel.parts().set(wheel, YARN, Mth.clamp(wheel.worked() / (float) STROKES, 0, 1));
        wheel.setChanged();
    }
}
