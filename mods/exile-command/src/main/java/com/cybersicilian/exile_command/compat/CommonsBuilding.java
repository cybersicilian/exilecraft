package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.CommandRegistries;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.StockOrders;
import com.cybersicilian.exile_commons.town.Absences;
import com.cybersicilian.exile_commons.town.DayPlan;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.TownClock;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.PathfinderMob;

/** Only a live local session can alter a town's sites. Recheck the actual post and current charter on every change. */
public final class CommonsBuilding {
    private CommonsBuilding() {}

    public static boolean mayPlan(ServerPlayer player, Sessions.Session session, CommonsTowns.View town) {
        return maySetPolicy(player, session, town.id());
    }

    /** All permanent civic changes use the same local charter. A session cannot act on a replacement town. */
    public static boolean maySetPolicy(ServerPlayer player, Sessions.Session session, @javax.annotation.Nullable UUID expected) {
        ServerLevel level = player.serverLevel();
        if (session == null || session != Sessions.get(player) || !level.isLoaded(session.post())
                || !level.getBlockState(session.post()).is(CommandRegistries.COMMAND_POST.get())
                || player.distanceToSqr(session.post().getCenter()) > Math.pow(Sessions.REACH + 1, 2)) return false;
        return SettlementData.get(player.server).townAt(level, session.post())
                .filter(t -> (expected == null || t.settlement.id.equals(expected)) && StockOrders.maySignLocally(player, t)).isPresent();
    }

    /** A small work party can start the first workshop before there is room to employ a builder. */
    private static final int PARTY = 2;

    static boolean available(Settlement s, Townsperson person, long time) {
        return !s.jobs.closed("builder") && !person.keepsRole() && !person.employed() && !person.isChild(s.day)
                && person.profession == null && person.post == null && !person.spawnPending && !Absences.away(s, person)
                && s.jobs.pin(person.id).isEmpty() && DayPlan.at(time, DayPlan.offset(person.id)) == DayPlan.Phase.WORK;
    }

    /** Stable roster order, with no reassignment or new paid job. Explicit orders, roles and posts win. */
    public static List<UUID> helpers(ServerLevel level, UUID town) {
        var entry = SettlementData.get(level.getServer()).town(town).orElse(null);
        if (entry == null || !entry.dimension.equals(level.dimension().location().toString())) return List.of();
        long time = TownClock.dayTime(level, entry);
        List<UUID> hands = new ArrayList<>(PARTY);
        for (var resident : entry.settlement.people) {
            if (available(entry.settlement, resident, time)
                    && level.getEntity(resident.id) instanceof TownspersonEntity mob && mob.isAlive()
                    && !mob.isPassenger() && !mob.isSleeping() && !mob.hasData(CommandRegistries.ORDER)
                    && !mob.hasData(CommandRegistries.ROLE) && Roles.hint(mob) == null
                    && Roles.role(mob) == RoleKind.CIVILIAN) hands.add(resident.id);
            if (hands.size() == PARTY) break;
        }
        return List.copyOf(hands);
    }

    /** Count loaded adult residents actually working the builder role, including manual role changes. */
    public static int builders(ServerLevel level, CommonsTowns.View town) {
        var entry = SettlementData.get(level.getServer()).town(town.id());
        if (entry.isEmpty()) return 0;
        var s = entry.get().settlement;
        int count = 0;
        for (var resident : s.people) {
            if (!resident.isChild(s.day) && level.getEntity(resident.id) instanceof PathfinderMob mob
                    && mob.isAlive() && Roles.role(mob) == RoleKind.MENDER) count++;
        }
        return count;
    }
}
