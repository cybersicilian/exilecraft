package com.cybersicilian.exile_core.progress;

import java.util.function.BiConsumer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The act a player is in: the highest act whose tab root they have earned (0 before any). Act tab roots open when
 * the previous act's required nodes are earned, or by their own {@code opens} criteria. Reaching one shows the act
 * title card ({@link ActCard}) and tells {@link #listen listeners} (Tinkers world tiers, Chronicle).
 */
public final class Acts {
    private Acts() {}

    public static int of(ServerPlayer player) {
        int act = 0;
        for (ProgressTabs.Tab t : ProgressTabs.INSTANCE.tabs()) {
            if (t.isAct() && t.act() > act && Progress.has(player, t.root())) act = t.act();
        }
        return act;
    }

    /** Called on the server thread with each act a player reaches. */
    public static void listen(BiConsumer<ServerPlayer, Integer> listener) { ActCard.listen(listener); }
}
