package com.cybersicilian.exile_core.compat.movement;

import com.alrex.parcool.api.action.ParCoolActionEvent;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile.rules.agility.AgilityRules;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.stamina.Stamina;
import com.cybersicilian.exile_core.skills.Landing;
import net.neoforged.bus.api.EventPriority;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * ParCool's moves train Agility (#1377). ParCool posts {@code ParCoolActionEvent.Start.Post} on the logical server when
 * a client starts an action ({@code PlayerActionPacket.processPlayer}); each start pays the action's own row in
 * {@code act_xp/parcool.json}, keyed by the action's id ({@code parcool:wall_run}). An action with no row (crawl,
 * fast run, hanging) pays nothing, and one action pays one player at most once per {@value #GAP} ticks, so toggling
 * can't farm it. Applied only with ParCool loaded ({@code ExileCompat}).
 */
public final class ParCoolTraining {
    /** Ticks between two paid starts of one action by one player (5 s). */
    static final long GAP = Landing.GAP;
    private static final Map<UUID, Map<ResourceLocation, Long>> LAST = new HashMap<>();

    private ParCoolTraining() {}

    public static void init(IEventBus game) {
        // 4.0.2.0: Breakfall.onLand checks TryToStart, then calls startExplicitly on the server.
        // Its START packet goes to clients. Only the actual fall can train this move.
        game.addListener(EventPriority.LOWEST, (ParCoolActionEvent.TryToStart e) -> {
            if (!e.isCanceled() && e.getPlayer() instanceof ServerPlayer p && !(p instanceof FakePlayer)
                    && Landing.TIMED.equals(e.getAction().getEntry().id())) Landing.timed(p);
        });
        game.addListener((ParCoolActionEvent.Start.Post e) -> {
            if (e.getPlayer() instanceof ServerPlayer p && !(p instanceof FakePlayer)) started(p, e.getAction().getEntry().id());
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST.remove(e.getEntity().getUUID()));
    }

    /** {@code player} started the ParCool action {@code action}: its row pays, outside the cooldown. */
    static long started(ServerPlayer player, ResourceLocation action) {
        if (Landing.TIMED.equals(action) || ActXpTable.of(action, null) == null) return 0;
        long now = player.serverLevel().getGameTime();
        Map<ResourceLocation, Long> last = LAST.computeIfAbsent(player.getUUID(), u -> new HashMap<>());
        Long before = last.get(action);
        if (before != null && now - before < GAP) return 0;
        last.put(action, now);
        String perk = AgilityRules.FOOTWORK.get(action.getPath());
        if (perk != null && action.getNamespace().equals("parcool") && ExileSkills.has(player, perk))
            Stamina.restore(player, 3f);
        return ActXpTable.award(player, action, null, 0);
    }
}
