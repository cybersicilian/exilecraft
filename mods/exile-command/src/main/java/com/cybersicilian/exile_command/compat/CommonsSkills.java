package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.SkillNetwork;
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

    private static Cell cell(Townsperson p, String id) {
        return id.isEmpty() ? new Cell(0, 1) : new Cell(p.skillXp.getOrDefault(id, 0L), p.skills.learning(id));
    }

    private static int round(double n) { return (int) Math.round(n); }

    public static Book request(ServerPlayer player, Sessions.Session session, Request request) {
        Query q = request.query();
        var level = player.serverLevel();
        var data = SettlementData.get(level.getServer());
        var town = data.townAt(level, session.post()).map(t -> t.settlement).orElse(null);
        var jobs = DailyTick.professions;
        if (session != Sessions.civic(player) || town == null || !q.town().equals(town.id)
                || !jobs.containsKey(q.trade())) return Book.unavailable(request);
        boolean mayEdit = CommonsBuilding.maySetPolicy(player, session, town.id);
        boolean changed = false;
        if (request.order().isPresent()) {
            var order = request.order().get();
            if (mayEdit && request.change().isEmpty()
                    && Workforce.priority(town, order.worker(), order.work(), order.before(), order.after())) {
                data.setDirty();
            } else changed = true;
        } else if (request.change().isPresent()) {
            var move = request.change().get();
            if (mayEdit && Workforce.pin(town, jobs, move.worker(), move.before(), move.release() ? "" : q.trade())) {
                CommonsJobs.restaff(level, data, town);
            } else changed = true;
        }
        var by = WorkPlan.Work.byId(q.work());
        var page = Workforce.compare(town, jobs, q.trade(), q.group(), q.sort(), q.page(), SkillNetwork.WIDTH, SkillNetwork.PAGE, by);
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
