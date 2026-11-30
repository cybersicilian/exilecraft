package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.carving.CarvingBlock;
import com.cybersicilian.exile_tinkers.act0.carving.CarvingBlockEntity;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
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
 * The sneak-use half of knapping, caught before the item or block gets it (sneaking with an item in hand never
 * reaches a block's own use):
 * <ul>
 *   <li>on a knapping surface: turn to the next head on the wheel; on an untouched carving, to the next part;</li>
 *   <li>with a stone from {@code #exile_tinkers:knapping_stones} on the top of any solid block: lay the stone down
 *       as a knapping surface, or, for a soft stone, watch it crumble;</li>
 *   <li>with a stick or a bone ({@code #exile_tinkers:carving_stock}) and a knife in the other hand: lay it down to
 *       whittle or carve ({@link CarvingBlock}), its part's top away from the carver.</li>
 * </ul>
 * Both sides cancel (the client from the synced tag, so the stone isn't placed as a block); the server does the work.
 */
public final class KnapEvents {
    private KnapEvents() {
    }

    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Player player = event.getEntity();
        if (!player.isSecondaryUseActive()) {
            return;
        }
        Level level = event.getLevel();
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(Act0.KNAP_SURFACE.get())) {
            consume(event);
            if (event.getHand() == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server
                    && level.getBlockEntity(pos) instanceof KnapSurfaceBlockEntity surface) {
                surface.cycle(server);
            }
            return;
        }
        if (state.is(Act0.CARVING.get())) {
            consume(event);
            if (event.getHand() == InteractionHand.MAIN_HAND && player instanceof ServerPlayer server
                    && level.getBlockEntity(pos) instanceof CarvingBlockEntity carving) {
                carving.cycle(server);
            }
            return;
        }
        ItemStack stack = event.getItemStack();
        if (!(stack.is(Act0.KNAPPING_STONES) || carving(player, event.getHand(), stack))
                || event.getFace() != Direction.UP
                || !state.isFaceSturdy(level, pos, Direction.UP)) {
            return;
        }
        BlockPos above = pos.above();
        if (!level.getBlockState(above).canBeReplaced()) {
            return;
        }
        consume(event);
        if (player instanceof ServerPlayer server) {
            lay(server, (ServerLevel) level, above, stack);
        }
    }

    /** Stock to whittle or carve, with a knife in the other hand (without one, a stick plants a post as usual). */
    private static boolean carving(Player player, InteractionHand hand, ItemStack stack) {
        InteractionHand other = hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        return stack.is(Act0.CARVING_STOCK) && player.getItemInHand(other).is(Act0.CARVING_KNIVES);
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void lay(ServerPlayer player, ServerLevel level, BlockPos at, ItemStack stack) {
        Optional<KnapTable.Stone> row = KnapTable.stoneFor(stack);
        if (row.isEmpty()) {
            return;
        }
        KnapTable.Stone stone = row.get();
        if (stone.medium().carved()) {
            BlockState carving = Act0.CARVING.get().defaultBlockState().setValue(CarvingBlock.FACING,
                    player.getDirection());
            level.setBlock(at, carving, Block.UPDATE_ALL);
            if (level.getBlockEntity(at) instanceof CarvingBlockEntity piece && piece.lay(stack, stone)) {
                level.playSound(null, at, stone.display().defaultBlockState().getSoundType().getPlaceSound(),
                        SoundSource.BLOCKS, 0.8F, 1.0F);
                stack.consume(1, player);
            } else {
                level.removeBlock(at, false);
            }
            return;
        }
        if (!stone.knappable()) {
            // A soft stone won't hold an edge: it crumbles in the hand.
            level.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, stack.copyWithCount(1)),
                    at.getX() + 0.5, at.getY() + 0.1, at.getZ() + 0.5, 12, 0.15, 0.05, 0.15, 0.08);
            level.playSound(null, at, stone.display().defaultBlockState().getSoundType().getBreakSound(),
                    SoundSource.BLOCKS, 0.8F, 0.7F);
            stack.consume(1, player);
            return;
        }
        level.setBlock(at, Act0.KNAP_SURFACE.get().defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(at) instanceof KnapSurfaceBlockEntity surface) {
            surface.lay(stack, stone);
            level.playSound(null, at, stone.display().defaultBlockState().getSoundType().getPlaceSound(),
                    SoundSource.BLOCKS, 0.8F, 1.0F);
            stack.consume(1, player);
        }
    }
}
