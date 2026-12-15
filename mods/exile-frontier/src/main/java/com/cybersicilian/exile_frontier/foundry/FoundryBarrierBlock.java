package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_frontier.boss.FoundryKeeperEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

/**
 * The Foundry's two barriers, and the hangars' one. A Cast Lock bars a vault until you use a Cast Key on it (the key
 * is spent and the whole lock opens). A hangar lock (#3002) is a Cast Lock of the Act 9 hangars that takes a hangar
 * key, cast from chiavellite, in the same way. A Keeper's Seal closes the way to the Deep level until the Foundry Keeper falls; its death
 * breaks every seal, and any left over open by hand once the Keeper is gone.
 */
public class FoundryBarrierBlock extends Block {
    public enum Mode { CAST_LOCK, HANGAR_LOCK, KEEPER_SEAL }

    /** Whether this barrier is a keyed lock (a Cast Lock or a hangar lock), which a key opens; a Keeper's Seal is not. */
    public boolean keyed() { return mode != Mode.KEEPER_SEAL; }

    /** The key a keyed lock takes. */
    private net.minecraft.world.item.Item key() {
        return mode == Mode.HANGAR_LOCK
                ? com.cybersicilian.exile_frontier.boss.harrier.HarrierRegistry.HANGAR_KEY.get()
                : FrontierRegistries.CAST_KEY.get();
    }

    private final Mode mode;

    public FoundryBarrierBlock(Mode mode, Properties properties) {
        super(properties);
        this.mode = mode;
    }

    @Override
    protected net.minecraft.world.phys.shapes.VoxelShape getVisualShape(BlockState state,
            net.minecraft.world.level.BlockGetter level, BlockPos pos,
            net.minecraft.world.phys.shapes.CollisionContext context) {
        return mode == Mode.KEEPER_SEAL ? net.minecraft.world.phys.shapes.Shapes.empty()
                : super.getVisualShape(state, level, pos, context);
    }

    @Override
    protected boolean propagatesSkylightDown(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return mode == Mode.KEEPER_SEAL || super.propagatesSkylightDown(state, level, pos);
    }

    @Override
    protected float getShadeBrightness(BlockState state, net.minecraft.world.level.BlockGetter level, BlockPos pos) {
        return mode == Mode.KEEPER_SEAL ? 1.0F : super.getShadeBrightness(state, level, pos);
    }

    @Override
    protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
            Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide) {
            return ItemInteractionResult.SUCCESS;
        }
        ServerLevel server = (ServerLevel) level;
        if (keyed()) {
            if (!stack.is(key())) {
                if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    Cue.want(sp, pos, new ItemStack(key()));   // the keyhole wants its key
                    com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_frontier:sealed",
                            mode == Mode.HANGAR_LOCK ? "hangar_lock" : "cast_lock");
                }
                return ItemInteractionResult.CONSUME;
            }
            if (!player.getAbilities().instabuild) {
                stack.shrink(1);
            }
            open(server, pos, state.getBlock());
            return ItemInteractionResult.CONSUME;
        }
        if (FoundryData.get(server.getServer()).hasFlag(FoundryKeeperEntity.FLAG)) {
            open(server, pos, state.getBlock());
        } else {
            // the seal holds: a deep iron knock; the Notes say what it answers to
            level.playSound(null, pos, net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, net.minecraft.sounds.SoundSource.BLOCKS, 1f, 0.5f);
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                Cue.no(sp, pos, Why.OWNED);
                com.cybersicilian.exile_core.hints.ExileHints.fire(sp, "exile_frontier:sealed", "keeper_seal");
            }
        }
        return ItemInteractionResult.CONSUME;
    }

    /** Removes this barrier and every barrier of the same kind touching it. */
    public static void open(ServerLevel level, BlockPos from, Block kind) {
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        queue.add(from);
        seen.add(from);
        while (!queue.isEmpty() && seen.size() < 64) {
            BlockPos p = queue.poll();
            level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 4, 0.3, 0.3, 0.3, 0.01);
            for (Direction d : Direction.values()) {
                BlockPos n = p.relative(d);
                if (level.getBlockState(n).is(kind) && seen.add(n)) {
                    queue.add(n);
                }
            }
        }
        level.playSound(null, from, SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1.0F, 0.6F);
    }
}
