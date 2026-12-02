package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.commission.Commissions;
import com.cybersicilian.exile_core.cue.Marks;
import com.cybersicilian.exile_core.cue.Marks.Mark;
import java.util.List;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;

/** Townsfolk's marks (#1811): their verb's quest, their open commissions, else the shop they keep. */
public final class TownMarks {
    private TownMarks() {}

    public static void init() {
        Marks.register(TownMarks::of);
    }

    private static Mark of(ServerPlayer player, Entity who) {
        ServerLevel level = player.serverLevel();
        if (!(who instanceof TownspersonEntity e) || e.isSleeping() || e.refusesTalk(level, player)) return Mark.NONE;
        Mark verb = TownTalk.verb(player, e).map(v -> v.verb().mark(v.context())).orElse(Mark.NONE);
        Mark brief = e.residentId().flatMap(id -> e.talkTown(level).map(t -> Commissions.mark(player, t, id))).orElse(Mark.NONE);
        return Marks.strongest(List.of(verb, brief, TownShop.keeps(level, e.getUUID()) ? Mark.SHOP : Mark.NONE));
    }
}
