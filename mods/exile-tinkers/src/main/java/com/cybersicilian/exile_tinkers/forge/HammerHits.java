package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile_tinkers.assembly.AssemblyBlock;
import com.cybersicilian.exile_tinkers.vise.ViseBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A hit with a hammer on hammered work is a blow, never a break (Ian, 2026-12-07, #2551). Assemblies, workpieces and
 * vises take their blows as a use with a hammer; a player who hits instead used to break the block and drop the work.
 * Here the hit is cancelled on both sides and, on the server, played as the same use, aimed where the crosshair rests.
 *
 * <p>Holding attack repeats the start of a dig every tick, so blows by hit are paced by the hammer's cooldown
 * ({@link #PACE} ticks, shown on the hotbar like any item cooldown). Without a hammer, the blocks break as before.
 */
public final class HammerHits {
    /** Ticks between blows by hit: the workpiece's own pace between blows. */
    static final int PACE = 8;

    private HammerHits() {
    }

    @SubscribeEvent
    public static void onHit(PlayerInteractEvent.LeftClickBlock event) {
        Player player = event.getEntity();
        ItemStack hammer = player.getMainHandItem();
        BlockState state = event.getLevel().getBlockState(event.getPos());
        if (!hammer.is(Forge.HAMMERS) || !hammered(state)) {
            return;
        }
        event.setCanceled(true);
        if (event.getLevel().isClientSide
                || event.getAction() != PlayerInteractEvent.LeftClickBlock.Action.START
                || player.getCooldowns().isOnCooldown(hammer.getItem())) {
            return;
        }
        player.getCooldowns().addCooldown(hammer.getItem(), PACE);
        state.useItemOn(hammer, event.getLevel(), player, InteractionHand.MAIN_HAND, aim(player, event.getPos(), event));
    }

    private static boolean hammered(BlockState state) {
        return state.getBlock() instanceof AssemblyBlock
                || state.getBlock() instanceof WorkpieceBlock
                || state.getBlock() instanceof ViseBlock;
    }

    /** Where the crosshair rests on the block, so a workpiece blow lands on the pixel aimed at; else the face's middle. */
    private static BlockHitResult aim(Player player, BlockPos pos, PlayerInteractEvent.LeftClickBlock event) {
        HitResult seen = player.pick(player.blockInteractionRange(), 1.0F, false);
        if (seen instanceof BlockHitResult block && block.getType() == HitResult.Type.BLOCK && block.getBlockPos().equals(pos)) {
            return block;
        }
        Direction face = event.getFace() == null ? Direction.UP : event.getFace();
        Vec3 at = Vec3.atCenterOf(pos).add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.5));
        return new BlockHitResult(at, face, pos, false);
    }
}
