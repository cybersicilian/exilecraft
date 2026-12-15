package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Ageing;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyTree;
import com.cybersicilian.exile_legends.pace.TownPace;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;

/**
 * The glue for {@link Ageing} (#1898): on a town's day, each grown townsperson who is no specialist ages one seen day
 * when a player was near the town (the pace's own count, {@link TownPace}); on the day they turn elder they say they
 * are slowing down; an elder may die of age in their bed, and a founder's trade passes to a grown child in town.
 */
final class AgeHooks {
    /** How long "I'm slowing down" stays on their mind. */
    static final int SLOWING_DAYS = 42;

    private AgeHooks() {}

    /** Seen days grown a newcomer arrives with: none for a child born here or not yet grown. */
    static int arrival(Settlement s, Townsperson p) {
        if (p.grownOn > 0 || p.isChild(s.day)) return 0;
        return Ageing.arrivalAge(new Random(p.id.getLeastSignificantBits() ^ 0x5eed_a9e1L));
    }

    /** An elder's share of the day's work, for Commons' {@link Settlement#WORK}. */
    static double work(Settlement s, Townsperson p) {
        if (p.isSpecialist()) return 1;
        return Towns.server().map(server -> FolkData.get(server).folk.get(p.id))
                .map(f -> Ageing.workFactor(f.age)).orElse(1.0);
    }

    /** One town day: count it, warn, and bury those whose time came. */
    static void day(MinecraftServer server, Settlement s, FolkData data, long day) {
        if (TownPace.get(server).tension(s.id).lastDay() < day - 1) return;   // nobody near: nobody ages
        List<Townsperson> dying = count(s, data.folk, day);
        data.setDirty();
        if (dying.isEmpty()) return;
        Optional<SettlementData.Town> town = Towns.town(server, s);
        if (town.isEmpty()) return;
        for (Townsperson p : dying) {
            if (p.founder && p.profession != null) passOn(FamilyData.get(server).tree, s, p);
            BlockPos at = p.bed != null ? BlockPos.of(p.bed) : null;
            FolkHooks.die(server, new Towns.Found(town.get(), p), "of old age", at);
            for (ServerLevel level : server.getAllLevels()) {   // they don't wake: a body standing in a loaded world goes
                Entity body = level.getEntity(p.id);
                if (body != null) body.discard();
            }
        }
    }

    /**
     * The counting half of {@link #day}, with no server in it (#3329): each grown townsperson who is no specialist
     * ages one seen day, once a day; whoever turns elder today remembers slowing down; those whose time came are
     * returned for the caller to bury. The rolls are seeded by the town and the day, so a day replays the same.
     */
    static List<Townsperson> count(Settlement s, Map<UUID, Folk> folk, long day) {
        Random r = new Random(s.id.getMostSignificantBits() ^ day * 0x9E37_79B9L);
        List<Townsperson> dying = new ArrayList<>();
        for (Townsperson p : s.people) {
            Folk f = folk.get(p.id);
            if (f == null || p.isSpecialist() || p.isChild(s.day) || f.agedOn == day) continue;
            f.agedOn = day;
            f.age++;
            if (Ageing.turnsElder(f.age)) f.remember(new Memory("slowing_down", -3, day, SLOWING_DAYS, null, ""), day);
            if (Ageing.diesToday(f.age, false, r.nextDouble())) dying.add(p);
        }
        return dying;
    }

    /** A founder's trade goes to their eldest grown child in town, who keeps it as the founder did; else it opens. */
    static void passOn(FamilyTree tree, Settlement s, Townsperson dead) {
        List<Ageing.Kin> kin = new ArrayList<>();
        for (UUID child : tree.children(dead.id)) {
            Optional<Townsperson> here = s.person(child);
            long born = tree.get(child).map(m -> m.born).orElse(Long.MAX_VALUE);
            kin.add(new Ageing.Kin(child, born, here.map(c -> !c.isChild(s.day)).orElse(false), here.isPresent(),
                    here.map(Townsperson::keepsRole).orElse(false)));
        }
        Ageing.heir(kin).flatMap(s::person).ifPresent(heir -> {
            heir.profession = dead.profession;
            heir.founder = true;
        });
    }
}
