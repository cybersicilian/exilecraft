package com.cybersicilian.exile_tinkers.act0.knapping;

import com.cybersicilian.exile_core.anim.Beats;
import com.cybersicilian.exile_core.anim.WorkBeat;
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
import net.minecraft.world.item.BlockItem;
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
 *   <li>with a stick, a bone or soft stock such as leather or string ({@code #exile_tinkers:carving_stock}): lay it
 *       down to whittle, carve or cut ({@link CarvingBlock}), its part's top away from the carver; no knife needed
 *       until the cutting. A plain use with a stick plants a stockpile post instead (Exile Core's
 *       {@code StockpileEvents}).</li>
 *   <li>stock that is itself a block (planks, logs, wool, packed ice; not a loose rock) is laid only with its
 *       medium's tool (a knife, a hammerstone) in the other hand, so sneaking to place it still builds (#2574).</li>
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
        if (!(stack.is(Act0.KNAPPING_STONES) || stack.is(Act0.CARVING_STOCK))
                || event.getFace() != Direction.UP
                || !state.isFaceSturdy(level, pos, Direction.UP)) {
            return;
        }
        BlockPos above = pos.above();
        if (!level.getBlockState(above).canBeReplaced() || !layable(player, event.getHand(), stack)) {
            return;
        }
        consume(event);
        if (player instanceof ServerPlayer server) {
            lay(server, (ServerLevel) level, above, stack, event.getHand());
        }
    }

    /**
     * Whether this stock is laid rather than placed: a block item that is not a loose rock needs its medium's tool in
     * the other hand. Decided from item tags only, as the client must decide it too (it has no knapping table): a block
     * in the carving stock is cut with a knife, one in the knapping stones struck with a hammerstone.
     */
    private static boolean layable(Player player, InteractionHand hand, ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem) || stack.is(Act0.LOOSE_ROCKS)) {
            return true;
        }
        return braced(player, hand, stack);
    }

    private static boolean braced(Player player, InteractionHand hand, ItemStack stack) {
        ItemStack other = player.getItemInHand(hand == InteractionHand.MAIN_HAND ? InteractionHand.OFF_HAND
                : InteractionHand.MAIN_HAND);
        return stack.is(Act0.CARVING_STOCK) ? other.is(Act0.CARVING_KNIVES) : other.is(Act0.HAMMERSTONES);
    }

    private static void consume(PlayerInteractEvent.RightClickBlock event) {
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void lay(ServerPlayer player, ServerLevel level, BlockPos at, ItemStack stack, InteractionHand hand) {
        boolean braced = braced(player, hand, stack);
        Optional<KnapTable.Stone> row = KnapTable.stoneFor(stack);
        if (row.isEmpty()) {
            return;
        }
        KnapTable.Stone stone = row.get();
        String material = KnapTable.materialOf(stone, stack);
        if (material.isEmpty() && stone.knappable()) {
            return;   // a row's item with no Tinkers material: nothing to make of it
        }
        if (stone.medium().carved()) {
            BlockState carving = Act0.CARVING.get().defaultBlockState().setValue(CarvingBlock.FACING,
                    player.getDirection());
            level.setBlock(at, carving, Block.UPDATE_ALL);
            if (level.getBlockEntity(at) instanceof CarvingBlockEntity piece && piece.lay(stack, stone, material)) {
                level.playSound(null, at, stone.display().defaultBlockState().getSoundType().getPlaceSound(),
                        SoundSource.BLOCKS, 0.8F, 1.0F);
                Beats.beat(player, braced ? WorkBeat.CLAMP : WorkBeat.LAY, "carpentry");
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
            surface.lay(stack, stone, material);
            Beats.beat(player, braced ? WorkBeat.CLAMP : WorkBeat.LAY, "masonry");
            level.playSound(null, at, stone.display().defaultBlockState().getSoundType().getPlaceSound(),
                    SoundSource.BLOCKS, 0.8F, 1.0F);
            stack.consume(1, player);
        }
    }
}
