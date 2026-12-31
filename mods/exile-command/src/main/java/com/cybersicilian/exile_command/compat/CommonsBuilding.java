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
        if (session == null || session != Sessions.civic(player) || !level.isLoaded(session.post())
                || !session.planning() && !level.getBlockState(session.post()).is(CommandRegistries.COMMAND_POST.get())
                || player.distanceToSqr(session.post().getCenter()) > Math.pow(Sessions.REACH + 1, 2)) return false;
        return SettlementData.get(player.server).townAt(level, session.post())
                .filter(t -> (expected == null || t.settlement.id.equals(expected)) && StockOrders.maySignLocally(player, t)).isPresent();
    }

    /** A small work party can start the first workshop before there is room to employ a builder. */
    private static final int PARTY = 2;

    static boolean available(Settlement s, Townsperson person, long time) {
        return !s.jobs.closed("builder") && person.profession == null && free(s, person, time);
    }

    private static boolean free(Settlement s, Townsperson person, long time) {
        return s.jobs.pin(person.id).isEmpty() && onShift(s, person, time);
    }

    private static boolean onShift(Settlement s, Townsperson person, long time) {
        return !person.keepsRole() && !person.employed() && !person.isChild(s.day)
                && person.post == null && !person.spawnPending && !Absences.away(s, person)
                && DayPlan.at(time, DayPlan.offset(person.id)) == DayPlan.Phase.WORK;
    }

    /** A charter holder can enlist up to four spare adults. A founding builder can still supply their own site. */
    public static java.util.Optional<CommonsRoles.Home> crew(ServerLevel level, PathfinderMob mob) {
        if (!(mob instanceof TownspersonEntity t) || t.home() == null || !mob.isAlive() || mob.isPassenger() || mob.isSleeping()
                || mob.hasData(CommandRegistries.ORDER) || mob.hasData(CommandRegistries.ROLE) || Roles.hint(mob) != null
                || Roles.station(mob).isPresent()) return java.util.Optional.empty();
        var town = SettlementData.get(level.getServer()).townAt(level, t.home()).orElse(null);
        if (town == null || !town.settlement.crew.active()
                || !com.cybersicilian.exile_commons.world.CampInvitations.stands(level, town)) return java.util.Optional.empty();
        var s = town.settlement;
        var person = s.person(t.getUUID()).orElse(null);
        if (person == null || !onShift(s, person, TownClock.dayTime(level, town))) return java.util.Optional.empty();
        // A founding hand can raise the very workshop that their pin is waiting for.
        if (s.jobs.pin(person.id).isPresent() && !s.crew.holds(person.id)) return java.util.Optional.empty();
        if (person.profession == null ? Roles.role(mob) != RoleKind.CIVILIAN
                : !("builder".equals(person.profession) && s.crew.holds(person.id) && Roles.role(mob) == RoleKind.MENDER))
            return java.util.Optional.empty();
        if (!s.crew.holds(person.id)) {
            // A paid enterprise hand cannot take another slot, or crowd out the next volunteer.
            if (!CommonsRoles.canWork(level, mob)) return java.util.Optional.empty();
            int places = com.cybersicilian.exile_commons.town.FoundingCrew.LIMIT;
            for (var p : s.people) if (s.crew.holds(p.id) && (p.profession == null || "builder".equals(p.profession))) places--;
            for (var p : s.people) {
                if (p == person || places <= 0) break;
                if (!s.crew.holds(p.id) && p.profession == null && free(s, p, TownClock.dayTime(level, town))
                        && volunteer(level, p)) places--;
            }
            if (places <= 0) return java.util.Optional.empty();
        }
        return java.util.Optional.of(new CommonsRoles.Home(s.id, town.center));
    }

    /** Directed towns author their own new starts. Existing work and paid away progress remain live. */
    public static boolean directed(ServerLevel level, UUID town) {
        return SettlementData.get(level.getServer()).town(town).filter(t -> t.charteredBy != null && t.settlement.crew.directed()).isPresent();
    }

    public static boolean pioneering(ServerLevel level, UUID town) {
        return SettlementData.get(level.getServer()).town(town).filter(t -> t.settlement.crew.homestead()
                && t.settlement.crew.active() && com.cybersicilian.exile_commons.world.CampInvitations.stands(level, t)).isPresent();
    }

    public static boolean scouting(ServerLevel level, UUID town) {
        return pioneering(level, town) && SettlementData.get(level.getServer()).town(town)
                .filter(t -> t.settlement.crew.scouting()).isPresent();
    }

    public static int mealsNeeded(ServerLevel level, UUID town) {
        var t = SettlementData.get(level.getServer()).town(town).orElse(null);
        if (t == null || !t.settlement.crew.homestead()) return 0;
        int seats = t.settlement.crew.places(t.settlement);
        return seats == 0 ? 0 : Math.max(0, seats * com.cybersicilian.exile_commons.town.FoundingCrew.MEALS
                - com.cybersicilian.exile_commons.world.CampSettlement.food(level, t));
    }

    /** A borrowed tool is temporarily absent from the pile. Avoid ordering another at every hand-off. */
    public static boolean carrying(ServerLevel level, UUID town, java.util.function.Predicate<net.minecraft.world.item.ItemStack> item) {
        var t = SettlementData.get(level.getServer()).town(town).orElse(null);
        if (t == null) return false;
        for (var p : t.settlement.people) {
            if (!(level.getEntity(p.id) instanceof TownspersonEntity body) || !body.isAlive()) continue;
            if (com.cybersicilian.exile_command.role.work.WorkLoad.recorded(body)
                    && (item.test(body.getMainHandItem()) || com.cybersicilian.exile_command.role.work.WorkLoad.cargo(body)
                        .stream().anyMatch(item))) return true;
        }
        return false;
    }

    public static boolean crewing(ServerLevel level, net.minecraft.core.BlockPos hall) {
        return SettlementData.get(level.getServer()).townAt(level, hall).filter(t -> t.settlement.crew.active()).isPresent();
    }

    public static boolean active(ServerLevel level, UUID town) {
        return SettlementData.get(level.getServer()).town(town)
                .filter(t -> t.settlement.crew.active() && com.cybersicilian.exile_commons.world.CampInvitations.stands(level, t)).isPresent();
    }

    public static boolean allows(ServerLevel level, UUID town, com.cybersicilian.exile.rules.work.job.WorkRota.Duty duty) {
        return SettlementData.get(level.getServer()).town(town)
                .filter(t -> t.settlement.crew.active() && duty.allowed(t.settlement.jobs)).isPresent();
    }

    /** A pit or a tree may not dismantle a hall, room or planned building. */
    public static boolean protectedGround(ServerLevel level, net.minecraft.core.BlockPos p) {
        return SettlementData.get(level.getServer()).townAt(level, p).filter(t -> {
            int x = p.getX(), z = p.getZ();
            if (t.charteredBy != null && Math.abs(t.center.getX() - x) <= 2 && Math.abs(t.center.getZ() - z) <= 2) return true;
            for (var room : t.placedRooms) {
                if (x >= room.min().getX() - 1 && x <= room.max().getX() + 1
                        && z >= room.min().getZ() - 1 && z <= room.max().getZ() + 1) return true;
            }
            return com.cybersicilian.exile_command.role.growth.Sites.taken(level, t.settlement.id, x, z, x + 1, z + 1);
        }).isPresent();
    }

    private static boolean volunteer(ServerLevel level, Townsperson person) {
        return level.getEntity(person.id) instanceof TownspersonEntity mob && mob.isAlive()
                && !mob.isPassenger() && !mob.isSleeping() && !mob.hasData(CommandRegistries.ORDER)
                && !mob.hasData(CommandRegistries.ROLE) && Roles.hint(mob) == null && Roles.station(mob).isEmpty()
                && Roles.role(mob) == RoleKind.CIVILIAN && CommonsRoles.canWork(level, mob);
    }

    /** Stable roster order, with no reassignment or new paid job. Explicit orders, roles and posts win. */
    public static List<UUID> helpers(ServerLevel level, UUID town) {
        var entry = SettlementData.get(level.getServer()).town(town).orElse(null);
        if (entry == null || !entry.dimension.equals(level.dimension().location().toString())) return List.of();
        long time = TownClock.dayTime(level, entry);
        List<UUID> hands = new ArrayList<>(PARTY);
        for (var resident : entry.settlement.people) {
            if (available(entry.settlement, resident, time) && volunteer(level, resident)) hands.add(resident.id);
            if (hands.size() == PARTY) break;
        }
        return List.copyOf(hands);
    }

    /** Distinguish founding hands from permanent builders and the extra help available for a priority order. */
    public record Shift(int hands, int extra, boolean crafts) {}

    public static Shift shift(ServerLevel level, UUID town) {
        var extra = new ArrayList<>(helpers(level, town));
        var t = SettlementData.get(level.getServer()).town(town).orElse(null);
        if (t == null || !t.settlement.crew.active()) return new Shift(0, extra.size(), false);
        boolean build = !t.settlement.jobs.closed("builder");
        boolean make = com.cybersicilian.exile.rules.work.job.WorkRota.Duty.MAKE.allowed(t.settlement.jobs);
        int hands = 0;
        boolean crafts = false;
        for (var person : t.settlement.people) {
            if (!(level.getEntity(person.id) instanceof TownspersonEntity mob) || crew(level, mob).isEmpty()) continue;
            if (make) crafts = true;
            if (build && person.profession == null) {
                hands++;
                extra.remove(person.id);
            }
        }
        return new Shift(hands, extra.size(), crafts);
    }

    /** Count loaded adult residents actually working the builder role, including manual role changes. */
    public static int builders(ServerLevel level, CommonsTowns.View town) {
        var entry = SettlementData.get(level.getServer()).town(town.id());
        if (entry.isEmpty()) return 0;
        var s = entry.get().settlement;
        int count = 0;
        for (var resident : s.people) {
            if (!resident.isChild(s.day) && level.getEntity(resident.id) instanceof PathfinderMob mob
                    && mob.isAlive() && Roles.role(mob) == RoleKind.MENDER && !Absences.away(s, resident)) count++;
        }
        return count;
    }
}
