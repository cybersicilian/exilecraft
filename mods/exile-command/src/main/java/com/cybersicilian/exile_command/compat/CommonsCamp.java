package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.job.WorkRota;
import com.cybersicilian.exile_command.net.CampNetwork;
import com.cybersicilian.exile_command.net.CampNetwork.Act;
import com.cybersicilian.exile_command.net.CampNetwork.Result;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_command.role.growth.TownFixtures;
import com.cybersicilian.exile_command.role.work.CrewSupply;
import com.cybersicilian.exile_command.role.work.DistrictStatus;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.FoundingCrew;
import com.cybersicilian.exile_commons.world.CampInvitations;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownRooms;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** A local, guarded view of a town's first hands. The invitation and its cost are rechecked in Commons. */
public final class CommonsCamp {
    private CommonsCamp() {}

    public static CampNetwork.Book order(ServerPlayer p, Sessions.Session session, CampNetwork.Order msg) {
        var level = p.serverLevel();
        var data = SettlementData.get(p.server);
        var t = data.townAt(level, session.post()).orElse(null);
        if (t == null || !CampInvitations.stands(level, t) || !CommonsBuilding.maySetPolicy(p, session, t.settlement.id))
            return CampNetwork.Book.EMPTY;
        var s = t.settlement;
        var crew = s.crew;
        Result result = Result.VIEW;
        if (msg.act() != Act.ASK) {
            boolean applied = s.id.equals(msg.town()) && switch (msg.act()) {
                case ASK -> false;
                case INVITE -> CampInvitations.invite(p, t, msg.revision(), msg.bed(), msg.food(), msg.builder());
                case START, REST -> crew.setActive(msg.act() == Act.START, msg.revision());
                case DIRECT, AUTO -> crew.direct(msg.act() == Act.DIRECT, msg.revision());
            };
            result = !applied ? Result.STALE : msg.act() == Act.INVITE ? Result.SIGNED : Result.CHANGED;
            if (applied) data.setDirty();
        }
        var home = new CommonsRoles.Home(s.id, t.center);
        var supply = CrewSupply.read(level, home);
        var offer = CampInvitations.quote(p, t);
        var look = PostRules.lookout(level, p, session.post(), session.range());
        List<CampNetwork.Resident> rows = new ArrayList<>();
        int builders = 0;
        for (var person : s.people) {
            if ("builder".equals(person.profession)) builders++;
            if (!crew.arrivals().contains(person.id) && (!crew.active() || !(level.getEntity(person.id) instanceof TownspersonEntity mob)
                    || CommonsBuilding.crew(level, mob).isEmpty())) continue;
            if (rows.size() == FoundingCrew.LIMIT) continue;
            String job = person.profession == null ? "" : person.profession;
            String duty = person.spawnPending ? "arriving" : "away";
            int entity = -1;
            Task task = Task.IDLE;
            String name = "";
            if (level.getEntity(person.id) instanceof TownspersonEntity mob && mob.isAlive()) {
                if (look.sees(level, mob)) entity = mob.getId();
                name = mob.getName().getString();
                if (name.length() > 64) name = name.substring(0, 64);
                task = Roles.task(mob);
                duty = RoleGoal.shift(mob).map(d -> d.name().toLowerCase(Locale.ROOT))
                        .orElse(CommonsRoles.workPhase(level, mob) ? "available" : "off_shift");
            }
            rows.add(new CampNetwork.Resident(entity, name, job, duty, task, person.housed));
        }
        var bill = new ArrayList<CampNetwork.Lack>();
        for (boolean timber : new boolean[]{true, false})
            supply.shortfalls().stream().filter(l -> l.timber() == timber).limit(4)
                    .forEach(l -> bill.add(new CampNetwork.Lack(l.item(), l.count(), l.timber())));
        var locations = TownFixtures.yardCenters(level, s.id);
        var usable = locations.stream().filter(level::hasChunkAt).filter(at -> CoreStores.publicPile(level, at)).toList();
        var district = t.districts.largest(DistrictKind.STOCKPILE);
        var marked = usable.stream().filter(pos -> district.filter(d -> d.cells.contains(pos.getX(), pos.getZ())).isPresent()).toList();
        var target = (marked.isEmpty() ? usable : marked).stream().filter(pos -> look.reachesBlock(level, pos)).findFirst();
        var yard = new CampNetwork.Yard(usable.size(), !marked.isEmpty(), locations.size() < TownFixtures.YARD_LIMIT,
                target.isPresent(), target.map(net.minecraft.core.BlockPos::asLong).orElse(0L));
        int guards = (int) s.people.stream().filter(person ->
                com.cybersicilian.exile_commons.town.Duties.GUARD.equals(person.profession)).count();
        var watch = new CampNetwork.Watch(guards, s.watchTarget(), crew.reserved(s).size());
        return new CampNetwork.Book(s.id, crew.revision(), result,
                new CampNetwork.Offer(offer.left(), offer.beds(), offer.bed(), offer.food(), offer.space(), offer.builder()),
                new CampNetwork.State(crew.active(), crew.directed(), builders, s.jobs.posts("builder"),
                        s.rooms.getOrDefault(RoomType.WORKSHOP, 0), TownRooms.loaded(level, t)),
                stock(level, t, DistrictKind.WOODLOT, WorkRota.Duty.FELL, supply.timber(), rows),
                stock(level, t, DistrictKind.MINE, WorkRota.Duty.DIG, supply.stone(), rows), yard, watch, rows, bill);
    }

    private static CampNetwork.Stock stock(ServerLevel level, SettlementData.Town town, DistrictKind kind, WorkRota.Duty duty,
                                            WorkRota.Demand demand, List<CampNetwork.Resident> people) {
        int areas = 0;
        boolean working = people.stream().anyMatch(p -> p.duty().equalsIgnoreCase(duty.name()));
        boolean target = working || !demand.gather();
        boolean tool = working || DistrictStatus.sharedTool(level, town.center, kind).isPresent();
        for (var d : town.districts.all()) if (d.kind == kind) {
            areas++;
            target |= !DistrictStatus.empty(level, d);
            if (!tool && !DistrictStatus.of(level, town.center, d).tool().isEmpty()) tool = true;
        }
        var source = !demand.room() ? CampNetwork.Source.NO_SPACE
                : target ? CampNetwork.Source.READY : CampNetwork.Source.NO_TARGET;
        return new CampNetwork.Stock(areas, tool, duty.allowed(town.settlement.jobs), demand.held(), demand.missing(), source);
    }
}
