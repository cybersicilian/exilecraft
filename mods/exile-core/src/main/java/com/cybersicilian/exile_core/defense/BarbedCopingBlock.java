package com.cybersicilian.exile_core.defense;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.part.Turned;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * Barbed coping (docs/invasions-and-defense.md, the answers to the raider roles; #1907): a wall's top course of stone
 * whose cap hangs a lip of iron barbs out over the outer face. Placed looking out over the wall, the lip leans the way
 * you look. The lip is part of its shape, a ceiling over the outer face a climber can't get past; one whose head meets
 * it is thrown off, out and down, and cut. Legends' {@code WallSurvey} reads it as a lip (the
 * {@code #exile_legends:overhangs} block tag).
 */
public final class BarbedCopingBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<BarbedCopingBlock> CODEC = simpleCodec(BarbedCopingBlock::new);
    /** The lip as the block faces north: the top quarter of the block, four texels out over its north face. */
    public static final AABB LIP = new AABB(0, 0.75, -0.25, 1, 1, 0);
    private static final VoxelShape[] SHAPES = Turned.shapes(Shapes.or(Shapes.block(), Shapes.create(LIP)));
    /** What the barbs cut: two hearts. */
    static final float CUT = 4;
    /** How hard a climber is thrown off, out and down (blocks a tick). */
    static final double THROW = 0.45;
    public static final ResourceKey<DamageType> BARBS =
            ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "barbs"));

    public BarbedCopingBlock(Properties props) {
        super(props);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() { return CODEC; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

    /** The lip leans the way the placer looks: out over the wall from its walk. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext ctx) {
        return defaultBlockState().setValue(FACING, ctx.getHorizontalDirection());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext ctx) {
        return SHAPES[state.getValue(FACING).get2DDataValue()];
    }

    /** The body is a full block; the lip hides nothing beside it. */
    @Override
    protected VoxelShape getOcclusionShape(BlockState state, BlockGetter level, BlockPos pos) { return Shapes.block(); }

    /** The lip of the coping at {@code pos}, in the world. */
    public static AABB lip(BlockState state, BlockPos pos) {
        return Turned.box(LIP, state.getValue(FACING)).move(pos);
    }

    /** A creature whose head met something over it: if that was a coping's lip, it is thrown off and cut. */
    static void onTick(EntityTickEvent.Post e) {
        if (!(e.getEntity() instanceof LivingEntity v) || !v.verticalCollision || v.verticalCollisionBelow
                || !(v.level() instanceof ServerLevel level) || v.isSpectator()) return;
        AABB head = v.getBoundingBox();
        AABB touch = new AABB(head.minX, head.maxY - 0.01, head.minZ, head.maxX, head.maxY + 0.05, head.maxZ);
        int y = Mth.floor(head.maxY);
        for (BlockPos p : BlockPos.betweenClosed(Mth.floor(head.minX) - 1, y, Mth.floor(head.minZ) - 1,
                Mth.floor(head.maxX) + 1, y, Mth.floor(head.maxZ) + 1)) {
            BlockState s = level.getBlockState(p);
            if (s.getBlock() instanceof BarbedCopingBlock && lip(s, p).intersects(touch)) {
                cut(level, v, s.getValue(FACING));
                return;
            }
        }
    }

    /** Thrown off the wall the way the lip leans, and cut by the barbs. */
    static void cut(ServerLevel level, LivingEntity v, Direction out) {
        if (v instanceof Player p && p.getAbilities().invulnerable) return;
        v.hurt(new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BARBS)), CUT);
        v.setDeltaMovement(out.getStepX() * THROW, -THROW, out.getStepZ() * THROW);
        v.hurtMarked = true;
        level.playSound(null, v.blockPosition(), SoundEvents.CHAIN_HIT, SoundSource.BLOCKS, 0.9f, 1.3f);
        level.sendParticles(ParticleTypes.CRIT, v.getX(), v.getBoundingBox().maxY, v.getZ(), 6, 0.25, 0.05, 0.25, 0.1);
    }
}
