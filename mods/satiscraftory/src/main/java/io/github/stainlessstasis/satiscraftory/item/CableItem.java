package io.github.stainlessstasis.satiscraftory.item;

import io.github.stainlessstasis.manifold.factory_power.network.PowerLinkable;
import io.github.stainlessstasis.manifold.item.power_link.PowerLinkItem;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

public class CableItem extends PowerLinkItem {
    /** The span most ends take; a span between two transmission towers reaches further (#1351). */
    public static final double MAX_CABLE_LENGTH = PowerLinkable.DEFAULT_CABLE_SPAN;

    public CableItem(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean canStartChain(ServerLevel level, GlobalPos pos) {
        return level.getBlockEntity(pos.pos()) instanceof PowerLinkable;
    }

    /**
     * Same dimension, linkable blocks at both ends, and no longer than the shorter end's span
     * ({@link PowerLinkable#spanBetween}): 128 blocks tower to tower, {@link #MAX_CABLE_LENGTH} otherwise.
     */
    @Override
    protected boolean canLink(ServerLevel level, GlobalPos fromPos, GlobalPos toPos, ItemStack heldStack) {
        return fromPos.dimension().equals(toPos.dimension())
                && level.getBlockEntity(fromPos.pos()) instanceof PowerLinkable from
                && level.getBlockEntity(toPos.pos()) instanceof PowerLinkable to
                && Math.sqrt(fromPos.pos().distSqr(toPos.pos())) <= PowerLinkable.spanBetween(from, to);
    }

    @Override
    protected void onLinkCreated(UseOnContext context, GlobalPos fromPos, GlobalPos toPos) {
        Player player = context.getPlayer();
        if (player == null) return;

        //noinspection DataFlowIssue - gamemode is nullable but should not be null here
        if (!player.isCreative()) {
            context.getItemInHand().shrink(1);
        }
    }
}
