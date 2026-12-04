package com.cybersicilian.exile_primal.carve;

import com.cybersicilian.exile_primal.PrimalRegistry;
import com.cybersicilian.exile_primal.data.PrimalTables;
import com.cybersicilian.exile_primal.sculpt.SculptBlockEntity;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The sneak-use half of carving and sculpting, caught before the item or block gets it (sneaking with an item in hand
 * never reaches a block's own use):
 * <ul>
 *   <li>on a piece being carved: turn to the next pattern;</li>
 *   <li>with stock laid from the hand (a stone to knap, a clay ball) on the top of a solid block: lay it down, or,
 *       for stock that won't hold an edge, watch it crumble;</li>
 *   <li>with a tool (a knife, a chisel) on a placed block that is stock for a surface laid in place (a log to
 *       whittle, a stone block to carve): take that block up as a piece to carve.</li>
 * </ul>
 * Both sides cancel (the client from the synced tables, so the item isn't placed as a block); the server does the work.
 */
public final class CarveEvents {
    private CarveEvents() {
    }

    private static final List<String> LAY_TOOLS = List.of(PrimalTables.KNIFE, PrimalTables.CHISEL, PrimalTables.HAMMER);

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(PrimalRegistry.CARVING.get())) {
            consume(event);
            if (player instanceof ServerPlayer server && level.getBlockEntity(pos) instanceof CarveBlockEntity carving) {
                carving.cycle(server);
            }
            return;
        }
        if (state.is(PrimalRegistry.SCULPTING.get())) {
            return; // the sculpting block takes sneak-use itself (take a voxel back)
        }
        ItemStack stack = event.getItemStack();

        // A tool on a placed block of stock: work it where it stands.
        for (String role : LAY_TOOLS) {
            if (!PrimalTables.is(stack, role)) {
                continue;
            }
            Optional<PrimalTables.Stock> row = PrimalTables.stockFor(state, role);
            if (row.isPresent()) {
                consume(event);
                if (player instanceof ServerPlayer server) {
                    takeUp(server, (ServerLevel) level, pos, state, row.get());
                }
                return;
            }
        }

        // Stock from the hand, laid on a flat top.
        Optional<PrimalTables.Stock> row = PrimalTables.stockFor(stack);
        if (row.isEmpty() || event.getFace() != Direction.UP || !state.isFaceSturdy(level, pos, Direction.UP)) {
            return;
        }
        BlockPos above = pos.above();
        if (!level.getBlockState(above).canBeReplaced()) {
            return;
        }
        consume(event);
        if (player instanceof ServerPlayer server) {
            lay(server, (ServerLevel) level, above, stack, row.get());
        }
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void lay(ServerPlayer player, ServerLevel level, BlockPos at, ItemStack stack, PrimalTables.Stock row) {
        PrimalTables.Surface surface = PrimalTables.surface(row.surface());
        if (surface == null) {
            return;
        }
        if (!row.workable()) {
            // Stock that won't hold an edge crumbles in the hand.
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)),
                    at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 12, 0.15, 0.05, 0.15, 0.08);
            level.playSound(null, at, row.display().defaultBlockState().getSoundType().getBreakSound(),
                    SoundSource.BLOCKS, 0.8F, 0.7F);
            stack.consume(1, player);
            return;
        }
        if (surface.kind() == PrimalTables.Kind.SCULPT) {
            level.setBlock(at, PrimalRegistry.SCULPTING.get().defaultBlockState(), Block.UPDATE_ALL);
            if (level.getBlockEntity(at) instanceof SculptBlockEntity sculpt) {
                sculpt.start(player, surface, row);
                stack.consume(1, player);
            }
            return;
        }
        level.setBlock(at, PrimalRegistry.CARVING.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof CarveBlockEntity carving) {
            carving.lay(stack, row, surface);
            level.playSound(null, at, row.display().defaultBlockState().getSoundType().getPlaceSound(),
                    SoundSource.BLOCKS, 0.8F, 1.0F);
            stack.consume(1, player);
        }
    }

    private static void takeUp(ServerPlayer player, ServerLevel level, BlockPos pos, BlockState state, PrimalTables.Stock row) {
        PrimalTables.Surface surface = PrimalTables.surface(row.surface());
        if (surface == null || surface.kind() != PrimalTables.Kind.CARVE) {
            return;
        }
        if (!row.workable()) {
            com.cybersicilian.exile_primal.api.PrimalHooks.feedback().no(player, pos);
            return;
        }
        ItemStack as = new ItemStack(state.getBlock());
        level.setBlock(pos, PrimalRegistry.CARVING.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof CarveBlockEntity carving) {
            carving.lay(as, row, surface);
            level.playSound(null, pos, row.display().defaultBlockState().getSoundType().getHitSound(),
                    SoundSource.BLOCKS, 0.8F, 1.0F);
        }
    }
}
