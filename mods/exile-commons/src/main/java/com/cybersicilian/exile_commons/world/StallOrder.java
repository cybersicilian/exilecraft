package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.economy.Market;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** A local tray quote. Holding Use repeats every few ticks, so require a fresh crouch before spending the pile. */
@EventBusSubscriber(modid = ExileCommons.MOD_ID)
public record StallOrder(UUID customer, UUID keeper, UUID town, BlockPos pos, int tray, String good,
                         BlockState pile, Market.Quote price) {
    private static final Map<Player, Pending> ORDERS = new WeakHashMap<>();
    private record Pending(StallOrder order, int expires, int stood) {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer p) update(p);
    }

    static void update(Player p) {
        Pending pending = ORDERS.get(p);
        if (pending == null) return;
        if (p.tickCount >= pending.expires || !p.isAlive() || !p.blockPosition().closerThan(pending.order.pos, 8)) {
            cancel(p);
        } else if (!p.isShiftKeyDown() && pending.stood < 0) {
            ORDERS.put(p, new Pending(pending.order, pending.expires, p.tickCount));
        }
    }

    static void cancel(Player p) { ORDERS.remove(p); }

    /** Ignore a held click as the player stands up. */
    static boolean releasing(Player p) {
        Pending pending = ORDERS.get(p);
        return pending != null && (pending.stood < 0 || p.tickCount - pending.stood < 6);
    }

    boolean confirm(Player p) {
        Pending pending = ORDERS.get(p);
        if (pending != null && p.tickCount < pending.expires && equals(pending.order)) {
            if (pending.stood < 0) return false;
            cancel(p);
            return true;
        }
        ORDERS.put(p, new Pending(this, p.tickCount + 200, -1));
        return false;
    }
}
