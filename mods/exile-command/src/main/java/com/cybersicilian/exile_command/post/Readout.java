package com.cybersicilian.exile_command.post;

import com.cybersicilian.exile.rules.command.Alarm;
import com.cybersicilian.exile.rules.defence.Approach;
import com.cybersicilian.exile.rules.defence.Readiness;
import com.cybersicilian.exile_command.compat.CommonsPosts;
import com.cybersicilian.exile_command.compat.CoreTurrets;
import com.cybersicilian.exile_command.net.DefenceView;
import com.cybersicilian.exile_command.net.Sync;
import com.cybersicilian.exile_command.role.Repairs;
import com.cybersicilian.exile_command.role.RoleKind;
import com.cybersicilian.exile_command.role.Roles;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.fml.ModList;

/**
 * What the post reads of its town's defence (#1908, #1922): the raiders' reading of the edge from the installed
 * {@link Defences} surveyor (kept {@link #SURVEY_EVERY} ticks per town, since it walks the edge), the turrets with
 * nothing to fire, the gaps, the guards against the town's books and the rally point, turned by exile-rules'
 * {@link Readiness} into the prep list.
 */
public final class Readout {
    static final int SURVEY_EVERY = 200;
    /** Without the raiders' survey, the post counts Exile Core's turrets this far round the hall. */
    static final int GUNS = 64;

    private record Cached(long at, Optional<Defences.Survey> survey) {
    }

    private static final Map<UUID, Cached> SURVEYS = new HashMap<>();

    private Readout() {
    }

    /** The view for a post's town; {@code near} are the units round the post (its guards are counted from them). */
    public static DefenceView view(ServerLevel level, Sessions.Session s, List<PathfinderMob> near) {
        UUID town = Alarms.town(level, s.post());
        Optional<AlarmBook.Entry> alarm = AlarmBook.get(level).find(town);
        BlockPos center = Alarms.center(level, town).orElse(s.post());
        Optional<Defences.Survey> survey = survey(level, center, town);
        // The raiders' survey counts every tagged turret; without it, the post reads Exile Core's own round the hall.
        List<BlockPos> turrets = survey.map(Defences.Survey::turrets).orElseGet(() -> CoreTurrets.near(level, center, GUNS));
        List<DefenceView.Gun> guns = turrets.stream().map(p -> CoreTurrets.gun(level, p)).toList();
        int dry = (int) guns.stream().filter(DefenceView.Gun::dry).count();
        Optional<Battles.Report> battle = Battles.report(level, town);
        int guards = (int) near.stream().filter(m -> Roles.role(m) == RoleKind.GUARD).count();
        int wanted = ModList.get().isLoaded("exile_commons") ? CommonsPosts.guardsWanted(level, town) : 0;
        Optional<BlockPos> rally = alarm.flatMap(AlarmBook.Entry::rally);
        List<DefenceView.Post> posts = posts(alarm);
        int unmanned = (int) posts.stream().filter(p -> !p.manned()).count();
        DefenceView.Ward ward = new DefenceView.Ward(guards, wanted,
                ModList.get().isLoaded("exile_commons") ? CommonsPosts.safety(level, town) : -1);
        Readiness.Town t = new Readiness.Town(survey.map(Defences.Survey::fronts).orElse(List.of()),
                survey.map(Defences.Survey::side).orElse(-1), survey.map(Defences.Survey::named).orElse(Set.of()),
                survey.map(Defences.Survey::openStores).orElse(Readiness.UNREAD),
                survey.map(Defences.Survey::burningRoofs).orElse(Readiness.UNREAD),
                survey.map(Defences.Survey::landings).orElse(Readiness.UNREAD),
                survey.map(Defences.Survey::bareGround).orElse(Readiness.UNREAD),
                survey.map(Defences.Survey::outranged).orElse(Readiness.UNREAD), dry,
                Repairs.pending(level, s.post(), s.range()), guards, wanted, rally.isPresent());
        List<Readiness.Line> lines = Readiness.lines(t, unmanned);
        if (survey.isEmpty()) {
            // With nothing reading the edge, nobody is coming that the post knows of: only what it reads itself.
            return new DefenceView(state(alarm), heralded(alarm), rally, center, 0, List.of(), List.of(), -1, Set.of(), Map.of(),
                    guns, lines.stream().filter(l -> l.need() != Readiness.Need.ANSWER).toList(), battle, posts, ward);
        }
        Defences.Survey v = survey.get();
        return new DefenceView(state(alarm), heralded(alarm), rally, center, v.first(), v.fronts(), v.barriers(), v.side(),
                v.named(), v.aims(), guns, List.copyOf(lines), battle, posts, ward);
    }

    /** The town's guard posts as the view draws them (#1923). */
    private static List<DefenceView.Post> posts(Optional<AlarmBook.Entry> alarm) {
        if (alarm.isEmpty()) return List.of();
        AlarmBook.Entry e = alarm.get();
        List<DefenceView.Post> out = new java.util.ArrayList<>(e.posts().size());
        for (int i = 0; i < e.posts().size(); i++) {
            var p = e.posts().get(i);
            out.add(new DefenceView.Post(Posts.pos(p.at()), p.beat().stream().map(Posts::pos).toList(), e.held().containsKey(i)));
        }
        return out;
    }

    private static Alarm.State state(Optional<AlarmBook.Entry> e) {
        return e.map(AlarmBook.Entry::state).orElse(Alarm.State.PEACE);
    }

    private static boolean heralded(Optional<AlarmBook.Entry> e) {
        return e.map(AlarmBook.Entry::heralded).orElse(false);
    }

    private static Optional<Defences.Survey> survey(ServerLevel level, BlockPos center, UUID town) {
        long now = level.getGameTime();
        Cached c = SURVEYS.get(town);
        if (c == null || now - c.at() >= SURVEY_EVERY || now < c.at()) {
            c = new Cached(now, Defences.survey(level, center, town));
            SURVEYS.put(town, c);
        }
        return c.survey();
    }

    /**
     * The bearing (radians, 0 east) a coming wave strikes from, as the town's last survey read it; NaN when none is
     * coming or no view has read the edge lately. Reads the cache only: it never walks the edge itself.
     */
    static double strike(UUID town) {
        Cached c = SURVEYS.get(town);
        return c == null ? Double.NaN
                : c.survey().filter(v -> v.side() >= 0).map(v -> Approach.angle(v.first(), v.side())).orElse(Double.NaN);
    }

    /** The town's alarm or rally moved: every open post over it hears at once, and the next survey reads afresh. */
    static void changed(ServerLevel level, UUID town) {
        SURVEYS.remove(town);
        Sync.defence(level, town);
    }
}
