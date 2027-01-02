package com.cybersicilian.exile_core.compat.movement;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.agility.Agility;
import com.cybersicilian.exile_core.agility.AgilitySync;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;

/** ParCool supplies the move and checks terrain and stamina. Keep both sides on the same injury rule. */
public final class ParCoolGate {
    private ParCoolGate() {}

    public static void init(IEventBus game) {
        game.addListener((ParCoolActionEvent.TryToStart e) -> {
            if (!allows(e.getPlayer(), e.getAction().getEntry().id().getPath())) e.setCanceled(true);
        });
    }

    public static boolean allows(Player player, String action) {
        if (AgilityRules.parcoolOff(action)) return false;
        if (player.isCreative() || action.equals("crawl") || action.equals("hide_in_block")) return true;
        return player instanceof ServerPlayer sp
                ? Agility.parkour(sp) == AgilityRules.Verdict.ALLOWED
                : AgilitySync.clientParkour();
    }
}
