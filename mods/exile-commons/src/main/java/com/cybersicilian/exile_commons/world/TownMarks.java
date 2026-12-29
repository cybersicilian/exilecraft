package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Marks.Mark;
import java.util.Collection;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/**
 * Townsfolk's marks (#1811): their verb's quest, else the shop they keep. Their commissions are asks (#2490 M4), marked
 * by Exile Core's {@link Asks} with every other quest giver's.
 */
public final class TownMarks {
    private TownMarks() {}

    public static void init() {
        Marks.register(TownMarks::of);
        Asks.register(new Asks.Source() {
            @Override
            public Collection<Ask> of(ServerPlayer player, Entity who) {
                ServerLevel level = player.serverLevel();
                if (!(who instanceof TownspersonEntity e) || e.isSleeping() || e.refusesTalk(level, player)) return List.of();
                return e.residentId().flatMap(id -> e.talkTown(level).map(t -> Commissions.asks(level, t, id, e.getUUID())))
                        .orElse(List.of());
            }

            @Override
            public boolean canHandIn(ServerPlayer player, Ask ask) {
                return ask.kind() == Ask.Kind.COMMISSION && Commissions.meets(player, ask);
            }
        });
    }

    private static Mark of(ServerPlayer player, Entity who) {
        ServerLevel level = player.serverLevel();
        if (!(who instanceof TownspersonEntity e) || e.isSleeping() || e.refusesTalk(level, player)) return Mark.NONE;
        Mark verb = TownTalk.verb(player, e).map(v -> v.verb().mark(v.context())).orElse(Mark.NONE);
        boolean shop = TownShop.keeps(level, e.getUUID(), town ->
                SettlementData.get(player.server).markerKeepers(level, town));
        return Marks.strongest(List.of(verb, shop ? Mark.SHOP : Mark.NONE));
    }
}
