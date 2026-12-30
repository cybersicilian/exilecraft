package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.world.CampInvitations;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.StockOrders;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Optional Commons entry point. Plain use still opens the local Town Book. */
public final class CharterPlanning {
    private CharterPlanning() {}

    public static void register(IEventBus bus) {
        bus.addListener(CharterPlanning::use);
        bus.addListener((ItemTooltipEvent e) -> {
            if (e.getItemStack().is(CommonsRegistries.CHARTER_ITEM.get()))
                e.getToolTip().add(Component.translatable("screen.exile_command.camp.charter"));
        });
    }

    private static void use(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !e.getEntity().isShiftKeyDown()
                || !e.getItemStack().isEmpty() || !e.getLevel().getBlockState(e.getPos()).is(CommonsRegistries.CHARTER.get())) return;
        e.setCancellationResult(InteractionResult.sidedSuccess(e.getLevel().isClientSide));
        e.setCanceled(true);
        if (!(e.getEntity() instanceof ServerPlayer player)) return;
        var town = SettlementData.get(player.server).townAt(player.serverLevel(), e.getPos()).orElse(null);
        if (town == null || !town.center.equals(e.getPos()) || !CampInvitations.stands(player.serverLevel(), town)
                || !StockOrders.maySign(player, town)) {
            Cue.no(player, e.getPos(), Why.OWNED);
            return;
        }
        Sessions.plan(player, e.getPos(), town.settlement.id);
    }

    public static boolean valid(ServerPlayer player, Sessions.Session s) {
        var level = player.serverLevel();
        if (!s.planning() || s.dimension() != level.dimension()
                || player.distanceToSqr(s.post().getCenter()) > Math.pow(Sessions.REACH + 1, 2)) return false;
        return SettlementData.get(player.server).townAt(level, s.post())
                .filter(t -> t.settlement.id.equals(s.charter()) && t.center.equals(s.post())
                        && CampInvitations.stands(level, t) && StockOrders.maySign(player, t)).isPresent();
    }
}
