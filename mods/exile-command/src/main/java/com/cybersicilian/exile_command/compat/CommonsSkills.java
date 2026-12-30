package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile_command.net.SkillNetwork;
import com.cybersicilian.exile_command.net.SkillNetwork.*;
import com.cybersicilian.exile_command.post.Sessions;
import com.cybersicilian.exile_commons.town.Workforce;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;

/** The roster may be viewed through the local civic session. Only a signer can change its assignments. */
public final class CommonsSkills {
    private CommonsSkills() {}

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
        if (request.change().isPresent()) {
            var move = request.change().get();
            if (mayEdit && Workforce.pin(town, jobs, move.worker(), move.before(), move.release() ? "" : q.trade())) {
                CommonsJobs.restaff(level, data, town);
            } else changed = true;
        }
        var page = Workforce.compare(town, jobs, q.trade(), q.group(), q.sort(), q.page(), SkillNetwork.WIDTH, SkillNetwork.PAGE);
        var header = new Header(new Query(town.id, q.trade(), page.group(), page.sort(), page.page()),
                page.groups(), page.population(), mayEdit, changed);
        var rows = new ArrayList<Row>();
        for (var p : page.people()) {
            String name = "";
            if (level.getEntity(p.id) instanceof TownspersonEntity e && e.hasCustomName()) {
                name = e.getName().getString();
                if (name.length() > 64) name = name.substring(0, 64);
            }
            var cells = page.skills().stream()
                    .map(id -> new Cell(p.skillXp.getOrDefault(id, 0L), p.skills.learning(id))).toList();
            rows.add(new Row(p.id, name, Objects.toString(p.profession, ""), town.jobs.pin(p.id).orElse(""),
                    Workforce.held(town, p), cells));
        }
        return new Book(request.serial(), header, page.skills(), List.copyOf(rows));
    }
}
