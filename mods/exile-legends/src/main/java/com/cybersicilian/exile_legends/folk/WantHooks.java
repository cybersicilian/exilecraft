package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile.rules.folk.Wants;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownHopes;
import com.cybersicilian.exile_legends.family.FamilyData;
import com.cybersicilian.exile_legends.family.FamilyTree;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;

/**
 * Townsfolk wants in the world (#1899): once a day, after the town's step, each grown person is read into a
 * {@link Wants.Self} and {@link Wants#day} is run for them. A want that came true is remembered for a month
 * ({@code hope_<kind>}), written in the Chronicle, and a player whose own act brought it (a gift while their dish was
 * hoped for) is regarded for it as for a liked gift. What they hope for is said in talk when nothing presses
 * ({@link FolkRules#onMind}) and read by a Busybody on the Census Board ({@link #census}).
 */
public final class WantHooks {
    private WantHooks() {}

    /** Tells Commons which good each person hopes to see in the stores, so it can ask a player for it as an errand. */
    public static void init() {
        TownHopes.good = (s, p) -> Towns.server().map(server -> FolkData.get(server).folk.get(p.id))
                .filter(f -> f.want != null && f.want.kind() == Wants.Kind.DISH && !f.likes.foodCommodity().isEmpty())
                .map(f -> f.likes.foodCommodity());
    }

    /** A grown person of the town as the wants read them today. */
    static Wants.Self self(Settlement s, Townsperson p, Folk f, Map<UUID, Folk> folk, Map<String, Profession> jobs,
                           Set<UUID> parents, Predicate<UUID> married) {
        Profession job = p.profession == null ? null : jobs.get(p.profession);
        RoomType room = RoomType.byId(f.likes.room());
        Map<UUID, Wants.Rival> rivals = new HashMap<>();
        int friends = 0;
        boolean coupled = married.test(p.id);
        for (Tie t : f.ties.values()) {
            Optional<Townsperson> other = s.person(t.other());
            if (t.kind() == Tie.Kind.COUPLE) coupled = true;
            if (other.isEmpty()) continue;
            if (t.kind() == Tie.Kind.FRIEND) friends++;
            if (t.kind() == Tie.Kind.RIVAL) {
                Folk o = folk.get(t.other());
                rivals.put(t.other(), new Wants.Rival(o == null ? "" : o.name, other.get().purse));
            }
        }
        return new Wants.Self(p.id, job == null ? "" : job.id(), job == null ? 0 : p.level(job.skill()),
                room == null ? "" : room.id(), room != null && s.rooms.getOrDefault(room, 0) > 0, coupled,
                parents.contains(p.id), friends, p.housed ? p.homeValue : 0, s.tier.ordinal(),
                s.tier.ordinal() == com.cybersicilian.exile_commons.economy.Tier.values().length - 1, f.likes.foodName(),
                !f.likes.foodCommodity().isEmpty() && s.market.stock(f.likes.foodCommodity()) >= 1, p.purse, rivals);
    }

    /**
     * The day's wants for one town, with no server in it: each grown townsperson who is no specialist is stepped in
     * id order, and those whose want came true today are returned with it. The draws are seeded by the person and the
     * day, so a day replays the same.
     */
    static Map<Townsperson, Wants.Want> step(Settlement s, Map<UUID, Folk> folk, Map<String, Profession> jobs,
                                             Set<UUID> parents, Predicate<UUID> married, long day) {
        List<Townsperson> grown = s.people.stream()
                .filter(p -> folk.containsKey(p.id) && !p.isSpecialist() && !p.isChild(s.day))
                .sorted(java.util.Comparator.comparing(p -> p.id)).toList();
        Map<UUID, Wants.Want> held = new HashMap<>();
        for (Townsperson p : grown) {
            Folk f = folk.get(p.id);
            if (f.want != null) held.put(p.id, f.want);
        }
        Map<Townsperson, Wants.Want> met = new java.util.LinkedHashMap<>();
        for (Townsperson p : grown) {
            Folk f = folk.get(p.id);
            Random r = new Random(p.id.getLeastSignificantBits() ^ day * 0x9E37_79B9L);
            Wants.Step step = Wants.day(new Wants.State(f.want, f.wantMetOn), self(s, p, f, folk, jobs, parents, married),
                    held, day, r);
            f.want = step.state().want();
            f.wantMetOn = step.state().metOn();
            if (f.want != null) held.put(p.id, f.want);
            else held.remove(p.id);
            if (step.met().isPresent()) {
                Wants.Want w = step.met().get();
                f.remember(new Memory("hope_" + w.kind().id(), Wants.MET_WEIGHT, day, Wants.MET_DAYS, w.rival(), w.detail()), day);
                met.put(p, w);
            }
        }
        return met;
    }

    /** The day's wants for a town in the world: steps them, then tells the Chronicle and thanks whoever brought one. */
    static void day(MinecraftServer server, SettlementData.Town town, FolkData data, long day) {
        Settlement s = town.settlement;
        FamilyTree tree = FamilyData.get(server).tree;
        Set<UUID> parents = new HashSet<>();
        for (FamilyTree.Member m : tree.all()) parents.addAll(m.parents);
        Map<Townsperson, Wants.Want> met = step(s, data.folk, DailyTick.professions, parents, tree::married, day);
        if (met.isEmpty()) return;
        Predicate<UUID> players = FolkHooks.players(server);
        for (Map.Entry<Townsperson, Wants.Want> e : met.entrySet()) {
            Townsperson p = e.getKey();
            Wants.Want w = e.getValue();
            Folk f = data.folk.get(p.id);
            Towns.chronicle(server, town, "townsfolk_hope_" + w.kind().id(),
                    Map.of("who", f.name, "town", s.name, "what", w.detail()), List.of(p.id), false);
            for (UUID player : broughtBy(f, w, day)) {
                if (players.test(player)) p.feel(player, Relationship.Event.LIKED_GIFT);
            }
        }
        data.setDirty();
        SettlementData.get(server).setDirty();
    }

    /**
     * The players whose own act met a want: for the dish, whoever gave them a gift they liked while it was counted.
     * A room names no builder (a town's rooms record only the townsperson who sleeps in one), so a liked room built
     * thanks no one by name: the town's regard for building is Commons' own.
     */
    static Set<UUID> broughtBy(Folk f, Wants.Want w, long day) {
        Set<UUID> out = new HashSet<>();
        if (w.kind() == Wants.Kind.DISH) {
            for (Memory m : f.memories()) {
                if (m.kind().equals("gift") && m.about() != null && day - m.day() <= Wants.DISH_DAYS) out.add(m.about());
            }
        }
        return out;
    }

    /** What a Busybody reads of someone's hope on the Census Board, after their ties; empty between hopes. */
    static Optional<Component> census(Folk f) {
        if (f.want == null) return Optional.empty();
        return Optional.of(Component.literal("; ")
                .append(Component.translatable("exile_legends.want." + f.want.kind().id(), f.want.detail())));
    }
}
