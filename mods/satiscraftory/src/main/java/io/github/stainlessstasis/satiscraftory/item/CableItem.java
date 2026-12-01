package io.github.stainlessstasis.satiscraftory.item;

import io.github.stainlessstasis.manifold.factory_power.network.PowerLinkable;
import io.github.stainlessstasis.manifold.item.power_link.PowerLinkItem;
import net.minecraft.core.GlobalPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;

public class CableItem extends PowerLinkItem {
    public static final double MAX_CABLE_LENGTH = 32.0;

    public CableItem(Properties properties) {
        super(properties);
    }

    @Override
    protected boolean canStartChain(ServerLevel level, GlobalPos pos) {
        return level.getBlockEntity(pos.pos()) instanceof PowerLinkable;
    }

    /** Same dimension, a linkable block, and within {@link #MAX_CABLE_LENGTH}. */
    @Override
    protected boolean canLink(ServerLevel level, GlobalPos fromPos, GlobalPos toPos, ItemStack heldStack) {
        return fromPos.dimension().equals(toPos.dimension())
                && level.getBlockEntity(toPos.pos()) instanceof PowerLinkable
                && Math.sqrt(fromPos.pos().distSqr(toPos.pos())) <= MAX_CABLE_LENGTH;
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