package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Casting Stone at the end of the Strand's pier (docs/bosses/17-crucible-wyrm.md § Summon and arena; #3459). Use a
 * Starfire lure ({@link StarfireLureItem}) on it and the stone's rod casts it: the line runs out over the glass the
 * way the stone faces, and the Crucible Wyrm rises where it lands, {@link #CAST} blocks out, the basin centred there
 * (so the stone stands on the Strand's edge, where {@link WyrmBasin#strand} has it). Its reveal runs as for any
 * summon: nothing is hurt either way while it does. Any other hand is shown the lure. It is the hall's own stone: it
 * never breaks.
 */
public class CastingStoneBlock extends HorizontalDirectionalBlock {
    public static final MapCodec<CastingStoneBlock> CODEC = simpleCodec(CastingStoneBlock::new);
    /** How far out the lure lands: the basin's centre from the Strand's edge. */
    public static final int CAST = (int) WyrmBasin.STRAND_AT;
    /** No second Wyrm within this of the stone. */
    static final double ALONE = 128.0;
    private static final int RISE = 8;

    public CastingStoneBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override
    protected MapCodec<? extends HorizontalDirectionalBlock> codec() {
        return CODEC;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING);
    }

    /** Set down, it faces the way its placer looks: out over the glass. */
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection());
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    /** Where a lure cast from the stone at {@code pos} lands: the basin's centre. */
    public static BlockPos lands(BlockPos pos, BlockState state) {
        return pos.relative(state.getValue(FACING), CAST);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(WyrmRegistry.STARFIRE_LURE.get())) {
            if (player instanceof ServerPlayer sp) Cue.want(sp, pos, new ItemStack(WyrmRegistry.STARFIRE_LURE.get()));
            return level.isClientSide ? ItemInteractionResult.SUCCESS : ItemInteractionResult.FAIL;
        }
        if (!(level instanceof ServerLevel server)) return ItemInteractionResult.SUCCESS;
        if (cast(server, player, pos) == null) {
            if (player instanceof ServerPlayer sp) {
                sp.playNotifySound(SoundEvents.FISHING_BOBBER_RETRIEVE, SoundSource.PLAYERS, 0.8F, 0.6F);
                Cue.no(sp, pos, Why.PLACE);
            }
            return ItemInteractionResult.FAIL;
        }
        stack.consume(1, player);
        return ItemInteractionResult.SUCCESS;
    }

    /**
     * The cast: the line runs out from the stone at {@code at} and the Crucible Wyrm rises where the lure lands. Null
     * if a Wyrm already swims near or none could be made.
     */
    public static @Nullable CrucibleWyrmEntity cast(ServerLevel server, Player player, BlockPos at) {
        BlockState state = server.getBlockState(at);
        if (!(state.getBlock() instanceof CastingStoneBlock)) return null;
        if (!server.getEntitiesOfClass(CrucibleWyrmEntity.class, player.getBoundingBox().inflate(ALONE)).isEmpty()) return null;
        CrucibleWyrmEntity wyrm = FrontierRegistries.CRUCIBLE_WYRM.get().create(server);
        if (wyrm == null) return null;
        BlockPos centre = lands(at, state);
        BlockPos top = centre;
        for (int up = 0; up < RISE && !server.getBlockState(top).getCollisionShape(server, top).isEmpty(); up++) top = top.above();
        Vec3 rise = Vec3.atBottomCenterOf(top);
        float yaw = (float) (Math.atan2(at.getZ() + 0.5 - rise.z, at.getX() + 0.5 - rise.x) * (180.0 / Math.PI)) - 90.0F;
        wyrm.moveTo(rise.x, rise.y, rise.z, yaw, 0.0F); // it looks at the pier
        wyrm.setYHeadRot(yaw);
        wyrm.setCentre(centre);
        wyrm.setTarget(player);
        wyrm.setPersistenceRequired();
        server.addFreshEntity(wyrm);
        wyrm.reveal(); // the fin line and the head rising: its intro, nothing hurt either way (CrucibleWyrmEntity.onReveal)
        Vec3 from = Vec3.atCenterOf(at).add(0.0, 1.0, 0.0);
        for (int k = 0; k <= CAST * 2; k++) { // the line running out, a low arc from the rod to where the bead lands
            double t = k / (double) (CAST * 2);
            Vec3 p = from.lerp(rise.add(0.0, 0.5, 0.0), t).add(0.0, Math.sin(t * Math.PI) * 4.0, 0.0);
            server.sendParticles(ParticleTypes.SMALL_FLAME, p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        server.playSound(null, at, SoundEvents.FISHING_BOBBER_THROW, SoundSource.PLAYERS, 2.0F, 0.6F);
        server.playSound(null, top, SoundEvents.LAVA_POP, SoundSource.HOSTILE, 3.0F, 0.5F);
        server.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.crucible_wyrm.summoned"), false);
        return wyrm;
    }
}
