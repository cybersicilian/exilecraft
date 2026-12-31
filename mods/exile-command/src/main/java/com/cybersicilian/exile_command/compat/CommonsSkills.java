package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.CampNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.post.PostRules;
import com.cybersicilian.exile_command.net.PostingNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory;
import com.cybersicilian.exile_commons.world.Payroll;
import com.cybersicilian.exile_command.net.SkillNetwork.*;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_commons.town.Workforce;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_command.role.RoleGoal;
import com.cybersicilian.exile_command.role.Roles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile.rules.names.Sex;
import com.cybersicilian.exile.rules.names.TownVoice;
import com.cybersicilian.exile.rules.work.job.WorkPlan;
import java.util.ArrayList;
import java.util.Locale;
import java.util.SplittableRandom;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/** The roster may be viewed through the local civic session. Only a signer can change its assignments. */
public final class CommonsSkills {
    private CommonsSkills() {}

    /** The camp and work board draw the same name even across chunk unloads. A name tag always wins. */
    static String name(Townsperson p, TownspersonEntity mob) {
        String name = mob != null && mob.hasCustomName() ? mob.getName().getString()
                : PeopleNames.peoples().person("townsfolk", Sex.ANY,
                        new SplittableRandom(p.id.getLeastSignificantBits() ^ p.id.getMostSignificantBits()));
        return name.length() > 64 ? name.substring(0, 64) : name;
    }

    static String duty(net.minecraft.server.level.ServerLevel level, TownspersonEntity mob) {
        if (CommonsRoles.onDayHire(level, mob)) return Task.DAY_HIRE;
        if (mob.isSleeping()) return "sleeping";
        return RoleGoal.shift(mob).map(d -> d.name().toLowerCase(Locale.ROOT))
                .orElseGet(() -> CommonsRoles.workPhase(level, mob) ? "available" : "off_shift");
    }

    /** The counter and the full filtered directory must agree, including employment outside the roster. */
    private record Pool(net.minecraft.server.level.ServerLevel level, SettlementData.Town home, long day, long financeDay) {
        Pool(net.minecraft.server.level.ServerLevel level, SettlementData.Town home) {
            this(level, home, Payroll.today(level), Payroll.today(level.getServer().overworld()));
        }
        TownspersonEntity present(Townsperson p) {
            return level.getEntity(p.id) instanceof TownspersonEntity mob && mob.isAlive() ? mob : null;
        }
        boolean available(Townsperson p) { return available(p, present(p)); }
        boolean available(Townsperson p, TownspersonEntity mob) {
            return mob != null && Workforce.free(home.settlement, p, day)
                    && !home.paidShift(p.id, financeDay) && !CommonsRoles.onDayHire(level, mob);
        }
    }

    /** Only actual workers visible to the simulation count here. An assigned trade alone is insufficient. */
    static boolean productive(Task task) {
        return switch (task) {
            case FETCHING, REPAIRING, HAULING, PATROLLING, HEALING, WORKING, BUILDING,
                    ON_POST, RINGING, LIGHTING, FORAGING, REPLANTING -> true;
            default -> false;
        };
    }

    public static WorkDirectory.Roll roll(ServerPlayer player, Sessions.Session session,
                                           CampNetwork.Book page) {
        var level = player.serverLevel();
        if (session != Sessions.civic(player) || level.dimension() != session.dimension()) return null;
        var home = SettlementData.get(player.server).townAt(level, session.post()).orElse(null);
        // This is a readback of the successful, permission-checked camp request on the server thread.
        if (home == null || !home.settlement.id.equals(page.town()) || !CommonsBuilding.maySetPolicy(player, session, page.town())) return null;
        var town = home.settlement;
        var pool = new Pool(level, home);
        int busy = 0, free = 0, housed = 0, asleep = 0;
        var faces = new ArrayList<WorkDirectory.Face>();
        var view = session.planning() ? PostRules.lookout(level, player, session.post(), session.range()) : null;
        var seats = Workforce.seats(town);
        for (var person : town.people) {
            var mob = pool.present(person);
            if (person.housed) housed++;
            if (mob != null) {
                Task activity = Roles.task(mob);
                if (mob.isSleeping()) asleep++;
                else if (productive(activity)) busy++;
                if (view != null && faces.size() < WorkDirectory.Census.LIMIT && !mob.isInvisibleTo(player)
                        && view.sees(level, mob)) {
                    var row = new CampNetwork.Resident(mob.getId(), name(person, mob),
                            Objects.toString(person.profession, ""), duty(level, mob), activity, person.housed);
                    faces.add(new WorkDirectory.Face(person.id, row));
                }
            }
            if (pool.available(person, mob)) free++;
        }
        String vacancy = "";
        int missing = 0;
        for (var entry : DailyTick.professions.entrySet()) {
            String trade = entry.getKey();
            if (trade.length() > 64 || town.jobs.closed(trade)) continue;
            int gap = seats.missing(trade,town.jobs.posts(trade));
            if (gap <= 0) continue;
            missing += gap;
            if (vacancy.isEmpty() || trade.compareTo(vacancy) < 0) vacancy = trade;
        }
        String name = Objects.toString(town.name, "");
        if (name.length() > 64) name = name.substring(0, 64);
        var counts = new WorkDirectory.Counts(town.population(), home.surveyedBeds(), busy, free);
        var census = new WorkDirectory.Census(counts.beds() < 0 ? -1 : housed, asleep, seats.filled().size(), faces);
        return new WorkDirectory.Roll(town.id, page.revision(), name, counts, vacancy, missing, census);
    }

    private static Cell cell(Townsperson p, String id) {
        return id.isEmpty() ? new Cell(0, 1) : new Cell(p.skillXp.getOrDefault(id, 0L), p.skills.learning(id));
    }

    private static int round(double n) { return (int) Math.round(n); }

    public static Book request(ServerPlayer player, Sessions.Session session, Request request) {
        return request(player, session, request, WorkDirectory.Filter.ALL);
    }

    public static Book request(ServerPlayer player, Sessions.Session session, Request request, WorkDirectory.Filter filter) {
        return request(player, session, request, filter, null);
    }

    /** Only expose a local shift for the same charter, named person and current pinned trade. */
    public static PostingNetwork.Reading reading(ServerPlayer player, Sessions.Session session,
                                                  PostingNetwork.Follow post, boolean accepted) {
        var level = player.serverLevel();
        if (session != Sessions.civic(player) || level.dimension() != session.dimension()
                || !CommonsBuilding.maySetPolicy(player, session, post.town())) return null;
        var home = SettlementData.get(level.getServer()).townAt(level, session.post()).orElse(null);
        if (home == null || !home.settlement.id.equals(post.town())) return null;
        var town = home.settlement;
        var person = town.person(post.worker()).orElse(null);
        boolean pinned = person != null && town.jobs.pin(person.id).filter(post.trade()::equals).isPresent();
        boolean active = pinned && post.trade().equals(person.profession);
        var made = town.outputToday(post.worker()).filter(row -> active && row.trade().equals(post.trade())
                && row.good().length() <= 64).map(row -> new PostingNetwork.Yield(row.good(), row.units()));
        int filled = Workforce.seats(town).workers(post.trade());
        var issue = town.missedToday(post.worker(),post.trade())
                .filter(i -> active && made.isEmpty() && !i.subject().isBlank() && i.subject().length()<=64);
        var crew = new PostingNetwork.Crew(filled, town.jobs.posts(post.trade()), issue);
        return new PostingNetwork.Reading(post, town.day, accepted, pinned, active, made, crew);
    }

    public static Book request(ServerPlayer player, Sessions.Session session, Request request, WorkDirectory.Filter filter,
                               PostingNetwork.Opening opening) {
        Query q = request.query();
        var level = player.serverLevel();
        var data = SettlementData.get(level.getServer());
        var home = data.townAt(level, session.post()).orElse(null);
        var town = home == null ? null : home.settlement;
        var jobs = DailyTick.professions;
        if (session != Sessions.civic(player) || town == null || !q.town().equals(town.id)
                || !jobs.containsKey(q.trade())) return Book.unavailable(request);
        boolean mayEdit = CommonsBuilding.maySetPolicy(player, session, town.id);
        var pool = new Pool(player.serverLevel(), home);
        String term = filter.name().strip().toLowerCase(Locale.ROOT);
        java.util.function.Predicate<Townsperson> named =
                p -> term.isEmpty() || name(p, pool.present(p)).toLowerCase(Locale.ROOT).contains(term);
        var include = !filter.free() ? named : named.and(pool::available);
        boolean changed = false;
        if (request.order().isPresent()) {
            var order = request.order().get();
            if (mayEdit && request.change().isEmpty() && town.person(order.worker()).filter(include).isPresent()
                    && Workforce.priority(town, order.worker(), order.work(), order.before(), order.after())) {
                data.setDirty();
            } else changed = true;
        } else if (request.change().isPresent()) {
            var move = request.change().get();
            // A free-hand review must never silently turn into a transfer or an extra pin.
            boolean current = opening == null || filter.free() && !move.release() && move.before().isEmpty()
                    && mayEdit && town.places(jobs).getOrDefault(jobs.get(q.trade()).workRoom(), 0) > 0
                    && CommonsJobs.book(level, session.post()).filter(b -> b.town().equals(q.town()))
                        .filter(b -> b.rows().stream().anyMatch(row ->
                                opening.fits(b, row, q.trade(), jobs.get(q.trade()).skill()))).isPresent();
            if (current && mayEdit && town.person(move.worker()).filter(include).isPresent()
                    && Workforce.pin(town, jobs, move.worker(), move.before(), move.release() ? "" : q.trade())) {
                CommonsJobs.restaff(level, data, town);
            } else changed = true;
        }
        var by = WorkPlan.Work.byId(q.work());
        // A successful pin moves this person out of the free list. Show their actual post or reservation.
        boolean followPin = filter.free() && !changed && request.change().filter(m -> !m.release()).isPresent();
        var reveal = followPin ? request.change().map(Change::worker) : filter.reveal();
        var page = Workforce.compare(town, jobs, q.trade(), q.group(), q.sort(), q.page(),
                SkillNetwork.WIDTH, SkillNetwork.PAGE, by, followPin ? named : include, reveal);
        var header = new Header(new Query(town.id, q.trade(), page.group(), page.sort(), page.page(),
                by.map(WorkPlan.Work::id).orElse("")),
                page.groups(), page.population(), mayEdit, changed);
        var rows = new ArrayList<Row>();
        for (var p : page.people()) {
            var mob = level.getEntity(p.id) instanceof TownspersonEntity e && e.isAlive() ? e : null;
            String duty = mob == null ? (p.spawnPending ? "arriving" : "away") : duty(level, mob);
            var n = p.needs;
            var needs = new Needs(round(n.food), round(n.home), round(n.work), round(n.safety),
                    round(n.community), round(n.mood()));
            String skill = Workforce.tradeSkill(p, jobs);
            String friend = p.routine.friend() == null ? "" : town.person(p.routine.friend())
                    .map(other -> name(other, level.getEntity(other.id) instanceof TownspersonEntity e ? e : null))
                    .orElse("");
            var social = com.cybersicilian.exile_commons.town.WorkerContacts.of(town, p);
            var tie = social.tie(p.routine.friend()).name().toLowerCase(java.util.Locale.ROOT);
            var outlook = new SkillNetwork.Outlook(social.message(), social.detail(), social.warning(), tie, p.routine.lesson(town.day));
            var profile = new Profile(TownVoice.forPerson(p.id, p.profession).temperament().key(), friend,
                    p.routine.effort(town.day), skill, java.util.Arrays.stream(WorkPlan.Work.values())
                    .map(job -> cell(p, job.skill(skill))).toList(), outlook);
            String held = Task.DAY_HIRE.equals(duty) ? Task.DAY_HIRE : Workforce.held(town, p);
            var state = new State(held, p.workPlan.bits(), duty,
                    mob == null ? Task.IDLE : Roles.task(mob), needs, profile);
            var cells = page.skills().stream().map(id -> cell(p, id)).toList();
            rows.add(new Row(p.id, name(p, mob), Objects.toString(p.profession, ""), town.jobs.pin(p.id).orElse(""),
                    state, cells));
        }
        return new Book(request.serial(), header, page.skills(), List.copyOf(rows));
    }
}
