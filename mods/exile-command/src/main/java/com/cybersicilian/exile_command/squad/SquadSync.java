package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile.rules.command.SquadUpkeep;
import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.net.SquadView;
import com.cybersicilian.exile_command.post.Sessions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;

/** Sends a town's squads to the commanders looking out over it: on opening the view, after a change, and with the town line. */
public final class SquadSync {
    private SquadSync() {
    }

    /** The town's squads as its commanders see them, with each member's upkeep today. */
    public static CommandNetwork.SquadList list(ServerLevel level, UUID town) {
        SquadData data = SquadData.get(level.getServer());
        long day = Payday.today(level);
        List<SquadView> out = new ArrayList<>();
        for (Squads.Squad s : data.squads(town).all()) {
            List<SquadView.Member> members = new ArrayList<>();
            for (UUID m : s.members()) {
                members.add(new SquadView.Member(m, data.upkeepIfAny(m).map(u -> u.status(day)).orElse(SquadUpkeep.Status.OK)));
            }
            Optional<BlockPos> supply = s.supply().isPresent() ? Optional.of(BlockPos.of(s.supply().getAsLong())) : Optional.empty();
            out.add(new SquadView(s.number(), s.name(), supply, members));
        }
        return new CommandNetwork.SquadList(out);
    }

    /** This commander's view of its post's town's squads. */
    public static void send(ServerPlayer p, Sessions.Session s) {
        PacketDistributor.sendToPlayer(p, list(p.serverLevel(), SquadTowns.key(p.serverLevel(), s.post())));
    }

    /** Every commander looking out over {@code town} gets its squads now. */
    public static void push(MinecraftServer server, UUID town) {
        Sessions.open().forEach((id, s) -> {
            ServerPlayer p = server.getPlayerList().getPlayer(id);
            if (p == null || p.level().dimension() != s.dimension()) return;
            if (SquadTowns.key(p.serverLevel(), s.post()).equals(town)) send(p, s);
        });
    }
}
