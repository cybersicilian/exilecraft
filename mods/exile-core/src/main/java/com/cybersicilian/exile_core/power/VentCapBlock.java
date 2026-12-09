package com.cybersicilian.exile_core.power;

import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.BaseEntityBlock;
import com.mojang.serialization.MapCodec;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * The vent cap (#1118): a steel hood bolted over a {@link GeothermalVents#VENTS geothermal vent}. Set on a vent, it
 * is a boiler heater as hot as a seething blaze burner ({@link #HEAT}) that never needs feeding, so a Create tank on it
 * raises steam for the steam engines with no fuel; anywhere else it is a cold lid. Create reads it through its boiler
 * heater registry (registered in {@code compat.CreateCompat}). It is the Act 7 gate: vents lie in the Nether from Act 4,
 * but the cap is made from nickel at the engineering bench. Its needle shows the heat and its flap lifts as it breathes.
 */
public final class VentCapBlock extends BaseEntityBlock {
    public static final MapCodec<VentCapBlock> CODEC = simpleCodec(VentCapBlock::new);
    private static final VoxelShape SHAPE = Shapes.or(box(0, 0, 0, 16, 5, 16), box(1, 5, 1, 15, 8, 15), box(3, 8, 3, 13, 11, 13),
            box(4, 11, 4, 12, 14, 12), box(6, 14, 6, 10, 16, 10));
    /** Create's heat level for a seething blaze burner; a boiler reads -1 as no heat at all. */
    public static final float HEAT = 2, NO_HEAT = -1;

    public VentCapBlock(Properties props) {
        super(props);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }

    @Override
    protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) { return SHAPE; }

    /** A boiler stands on it, and pipes meet its sides, as on a full block. */
    @Override
    protected VoxelShape getBlockSupportShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.block(); }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new VentCapBlockEntity(pos, state); }

    public static boolean vented(BlockGetter level, BlockPos cap) {
        return level.getBlockState(cap.below()).is(GeothermalVents.VENTS);
    }

    /** The heat a boiler above the cap at {@code cap} reads. */
    public static float heat(BlockGetter level, BlockPos cap) {
        return vented(level, cap) ? HEAT : NO_HEAT;
    }

    /** On a vent it settles with a hiss and a gout of steam; anywhere else the knock, and a ghost of the vent it wants. */
    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        if (!(level instanceof ServerLevel sl)) return;
        if (vented(level, pos)) {
            Cue.burst(sl, Vec3.atCenterOf(pos).add(0, 0.6, 0), SoundEvents.FIRE_EXTINGUISH, 0.8f, 0.7f, ParticleTypes.CLOUD, 16);
        } else if (placer instanceof ServerPlayer p) {
            Cue.want(p, pos, GeothermalVents.VENT_ITEM.get());
        }
    }

    /** A capped vent leaks steam from under the hood's skirt, so a working cap is seen from across the cavern. */
    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!vented(level, pos) || random.nextInt(3) != 0) return;
        double a = random.nextDouble() * Math.PI * 2;
        level.addParticle(ParticleTypes.CLOUD, pos.getX() + 0.5 + Math.cos(a) * 0.55, pos.getY() + 0.1,
                pos.getZ() + 0.5 + Math.sin(a) * 0.55, Math.cos(a) * 0.02, 0.04, Math.sin(a) * 0.02);
    }
}
