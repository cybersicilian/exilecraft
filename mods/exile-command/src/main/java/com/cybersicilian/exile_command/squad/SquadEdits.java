package com.cybersicilian.exile_command.squad;

import com.cybersicilian.exile.rules.command.Squads;
import com.cybersicilian.exile_command.compat.CoreWork;
import com.cybersicilian.exile_command.net.CommandNetwork;
import com.cybersicilian.exile_command.order.Lookout;
import com.cybersicilian.exile_command.order.Sight;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.phys.AABB;

/**
 * Server side of the view's squad changes (#1049): only from an open session at a post, on that post's town's
 * squads, with units the commander may order and sees. Every commander of the town gets the result.
 */
public final class SquadEdits {
    private SquadEdits() {
    }

    /** Applies one change; false when it was refused (no session, no such squad, nobody to make it from). */
    public static boolean apply(ServerPlayer p, CommandNetwork.SquadEdit msg) {
        Sessions.Session s = Sessions.get(p);
        if (s == null || !Squads.valid(msg.number())) return false;
        ServerLevel level = p.serverLevel();
        UUID town = SquadTowns.key(level, s.post());
        SquadData data = SquadData.get(level.getServer());
        Squads squads = data.squads(town);
        Lookout look = PostRules.lookout(level, p, s.post(), s.range());
        boolean done = switch (msg.op()) {
            case ASSIGN -> assign(level, p, look, s, town, data, msg);
            case RENAME -> squads.rename(msg.number(), msg.name());
            case SPLIT -> squads.split(msg.number()).isPresent();
            case MERGE -> squads.merge(msg.number(), msg.other());
            case DISBAND -> squads.disband(msg.number()).isPresent();
            case SUPPLY -> {
                boolean ok = CoreWork.loaded() && CoreWork.isInCrate(level, msg.at()) && look.reachesBlock(level, msg.at())
                        && squads.supply(msg.number(), OptionalLong.of(msg.at().asLong()));
                if (ok) Cue.done(level, msg.at());
                yield ok;
            }
        };
        if (!done) return false;
        data.tidy();
        data.setDirty();
        SquadSync.push(level.getServer(), town);
        return true;
    }

    /** Makes or refills the squad from the selected units this commander may order and sees. */
    private static boolean assign(ServerLevel level, ServerPlayer p, Lookout look, Sessions.Session s, UUID town, SquadData data,
                                  CommandNetwork.SquadEdit msg) {
        List<UUID> selected = new ArrayList<>();
        for (int id : msg.units()) {
            Entity e = level.getEntity(id);
            if (e != null && Sight.commandable(e, p) && look.sees(level, e)) selected.add(e.getUUID());
        }
        if (selected.isEmpty()) return false;
        selected.forEach(m -> data.leaveOtherTowns(town, m));
        Set<UUID> seen = new HashSet<>();
        for (PathfinderMob e : level.getEntitiesOfClass(PathfinderMob.class, new AABB(s.post()).inflate(s.range()),
                e -> Sight.commandable(e, p) && look.sees(level, e))) {
            seen.add(e.getUUID());
        }
        return data.squads(town).assign(msg.number(), selected, seen::contains).isPresent();
    }
}
