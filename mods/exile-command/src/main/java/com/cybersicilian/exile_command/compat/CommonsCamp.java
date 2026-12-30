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
import com.cybersicilian.exile_command.net.CampNetwork.Next;
import com.cybersicilian.exile_command.role.work.CampNeeds;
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
                case PIONEER -> CampInvitations.pioneer(p, t, msg.revision());
                case SCOUT, STAY -> crew.scout(s, msg.act() == Act.SCOUT, msg.revision());
                case OPEN, CLOSE -> crew.recruit(s, msg.act() == Act.OPEN, msg.revision());
                case INVITE -> CampInvitations.invite(p, t, msg.revision(), msg.bed(), msg.food(), msg.builder());
                case START, REST -> crew.setActive(msg.act() == Act.START, msg.revision());
                case DIRECT, AUTO -> crew.direct(msg.act() == Act.DIRECT, msg.revision());
            };
            result = !applied ? Result.STALE : msg.act() == Act.INVITE || msg.act() == Act.PIONEER ? Result.SIGNED : Result.CHANGED;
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
            TownspersonEntity resident = null;
            if (level.getEntity(person.id) instanceof TownspersonEntity mob && mob.isAlive()) {
                if (look.sees(level, mob)) entity = mob.getId();
                resident = mob;
                task = Roles.task(mob);
                duty = CommonsSkills.duty(level, mob);
            }
            rows.add(new CampNetwork.Resident(entity, CommonsSkills.name(person, resident), job, duty, task, person.housed));
        }
        var bill = new ArrayList<CampNetwork.Lack>();
        for (boolean timber : new boolean[]{true, false})
            supply.shortfalls().stream().filter(l -> l.timber() == timber).limit(4)
                    .forEach(l -> bill.add(new CampNetwork.Lack(l.item(), l.count(), l.timber())));
        var locations = TownFixtures.yardCenters(level, s.id);
        var usable = locations.stream().filter(level::hasChunkAt).filter(at -> CoreStores.publicPile(level, at)).toList();
        var lots = t.districts.all().stream().filter(d -> d.kind == DistrictKind.STOCKPILE).toList();
        var marked = usable.stream().filter(pos -> lots.stream().anyMatch(d -> d.cells.contains(pos.getX(), pos.getZ()))).toList();
        var target = (marked.isEmpty() ? usable : marked).stream().filter(pos -> look.reachesBlock(level, pos)).findFirst();
        var yard = new CampNetwork.Yard(usable.size(), !marked.isEmpty(), locations.size() < TownFixtures.YARD_LIMIT,
                target.isPresent(), target.map(net.minecraft.core.BlockPos::asLong).orElse(0L), !lots.isEmpty());
        int guards = (int) s.people.stream().filter(person ->
                com.cybersicilian.exile_commons.town.Duties.GUARD.equals(person.profession)).count();
        var watch = new CampNetwork.Watch(guards, s.watchTarget(), crew.reserved(s).size());
        return new CampNetwork.Book(s.id, crew.revision(), result,
                new CampNetwork.Offer(offer.left(), offer.beds(), offer.bed(), offer.food(), offer.space(), offer.builder()),
                new CampNetwork.State(crew.active(), crew.directed(), builders, s.jobs.posts("builder"),
                        s.rooms.getOrDefault(RoomType.WORKSHOP, 0), TownRooms.loaded(level, t)),
                stock(level, t, DistrictKind.WOODLOT, WorkRota.Duty.FELL, supply.timber(), rows),
                stock(level, t, DistrictKind.MINE, WorkRota.Duty.DIG, supply.stone(), rows), yard, watch,
                new CampNetwork.Settlement(crew.emptyCamp(s), crew.homestead(), crew.recruiting(), crew.scouting(), crew.arrivals().size(),
                        crew.places(s) == 0 ? 0 : com.cybersicilian.exile_commons.world.CampSettlement.food(level, t), next(supply.camp())), rows, bill);
    }

    static Next next(CampNeeds n) {
        if (!n.camp()) return Next.READY;
        if (n.hard() && n.knife()) return Next.EDGE;
        if (n.hammer() && n.knife()) return Next.HAMMER;
        if (n.knife()) return Next.KNIFE;
        if (n.sticks() && n.tools()) return Next.TWIGS;
        if (n.fibre()) return Next.FIBRE;
        if (n.pick()) return Next.PICK;
        if (n.axe()) return Next.AXE;
        if (n.hoe()) return Next.KAMA;
        if (n.grain()) return Next.GRAIN;
        if (n.meals() > 0) return Next.BAKE;
        return Next.READY;
    }

    private static CampNetwork.Stock stock(ServerLevel level, SettlementData.Town town, DistrictKind kind, WorkRota.Duty duty,
                                            WorkRota.Demand demand, List<CampNetwork.Resident> people) {
        int areas = 0, active = 0;
        boolean seeking = false;
        boolean working = people.stream().anyMatch(p -> p.duty().equalsIgnoreCase(duty.name()));
        boolean target = working || !demand.gather();
        boolean tool = working || DistrictStatus.sharedTool(level, town.center, kind).isPresent();
        for (var d : town.districts.all()) if (d.kind == kind) {
            areas++;
            if (d.paused()) continue;
            active++;
            seeking |= DistrictStatus.looking(level, d);
            target |= !DistrictStatus.empty(level, d);
            if (!tool && !DistrictStatus.of(level, town.center, d).tool().isEmpty()) tool = true;
        }
        var source = areas > 0 && active == 0 ? CampNetwork.Source.PAUSED
                : !demand.room() ? CampNetwork.Source.NO_SPACE
                : seeking && town.settlement.crew.scouting() && town.settlement.crew.active() ? CampNetwork.Source.SEARCH
                : target ? CampNetwork.Source.READY : CampNetwork.Source.NO_TARGET;
        return new CampNetwork.Stock(areas, tool, duty.allowed(town.settlement.jobs), demand.held(), demand.missing(), source);
    }
}
