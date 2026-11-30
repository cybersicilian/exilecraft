package com.cybersicilian.exile_tinkers.assembly;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The sneak-use half of assembly, caught before the bench gets it:
 * <ul>
 *   <li>with a part, on the top of a bench with room above: lay the part down, starting a tool;</li>
 *   <li>with an empty hand, on laid parts: take them back.</li>
 * </ul>
 * Both sides cancel (the client from the item and block it can see), and the server does the work.
 */
public final class AssemblyEvents {
    private AssemblyEvents() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive() || event.getHand() != InteractionHand.MAIN_HAND) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        ItemStack stack = event.getItemStack();
        if (state.is(Assembly.ASSEMBLY.get()) && stack.isEmpty()) {
            consume(event);
            if (player instanceof ServerPlayer && level.getBlockEntity(pos) instanceof AssemblyBlockEntity bench) {
                for (ItemStack part : bench.takeAll()) {
                    if (!player.getInventory().add(part)) {
                        player.drop(part, false);
                    }
                }
                level.removeBlock(pos, false);
            }
            return;
        }
        if (!state.is(Assembly.BENCHES) || event.getFace() != Direction.UP || !ToolPlans.canStart(stack)) {
            return;
        }
        BlockPos above = pos.above();
        if (!level.getBlockState(above).canBeReplaced()) {
            return;
        }
        consume(event);
        if (player instanceof ServerPlayer server) {
            Direction right = player.getDirection().getClockWise();
            level.setBlock(above, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, right),
                    Block.UPDATE_ALL);
            if (level.getBlockEntity(above) instanceof AssemblyBlockEntity bench) {
                bench.add(server, stack);
            }
        }
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }
}
