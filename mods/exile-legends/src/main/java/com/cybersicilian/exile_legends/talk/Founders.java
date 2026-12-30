package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.SleeperRegister;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkHooks;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.record.RecordData;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;

/** A younger resident can point to an elder. Only an elder supplies the town's account. */
final class Founders {
    private Founders() {}

    static String ask(ServerPlayer p, Mob m) {
        if (!(m instanceof TownspersonEntity) || !m.isAlive() || m.isBaby() || m.isSleeping()
                || m.level() != p.level() || p.distanceToSqr(m) > 36 || !p.hasLineOfSight(m)) return "";
        var found = Towns.find(p.server,m.getUUID()).orElse(null);
        if (found == null || !found.town().dimension.equals(p.level().dimension().location().toString())) return "";
        var town = found.town();
        var s = town.settlement;
        var adults = s.people.stream().filter(r -> !r.isChild(s.day)).map(r -> FolkHooks.ensure(p.server,s,r)).toList();
        Folk oldest = adults.stream().max(Comparator.comparingInt((Folk f) -> f.age).thenComparing(f -> f.id)).orElse(null);
        Folk asked = adults.stream().filter(f -> f.id.equals(m.getUUID())).findFirst().orElse(null);
        if (oldest == null || asked == null || asked.refuses(Characters.id(p),Towns.day(p.server))) return "";
        if (asked.age < oldest.age) {
            if (p.serverLevel().getEntity(oldest.id) instanceof TownspersonEntity elder && elder.isAlive())
                Cue.mark(p,elder.blockPosition());
            return "Ask " + oldest.name + ", our eldest.";
        }
        Optional<String> name = RecordData.founderOf(p.server,s.id).filter(n -> !n.isBlank());
        String action = " founded ";
        if (name.isEmpty() && town.charteredBy != null) {
            var awake = Characters.awake(p.server,town.charteredBy);
            name = awake != null ? Optional.of(Characters.name(awake))
                    : SleeperRegister.get(p.server).sleeper(town.charteredBy).map(r -> r.name()).filter(n -> !n.isBlank());
            action = " chartered ";
        }
        if (name.isEmpty()) {
            name = s.people.stream().filter(r -> r.founder).map(r -> FolkHooks.ensure(p.server,s,r).name)
                    .filter(n -> !n.isBlank()).findFirst();
            action = " helped found ";
        }
        if (name.isEmpty()) return "No founder is named in the records of " + s.name + ".";
        for (var e : ExileServices.chronicle().events(p.server)) {
            if ((e.kind().equals("town_founded") || e.kind().equals("record_town_remembered"))
                    && e.within(town.dimension,town.center.getX(),town.center.getZ(),0)) History.learn(p,e);
        }
        return name.get() + action + s.name + ".";
    }
}
