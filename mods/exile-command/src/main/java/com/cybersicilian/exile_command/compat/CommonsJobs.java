package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile.rules.work.job.JobBook;
import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.net.WorkDirectory;
import com.cybersicilian.exile_command.role.work.WorkGoals;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Workforce;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.world.Workplaces;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;

/**
 * The Commons side of the Jobs tab (docs/townsfolk-jobs.md): a town's job sheets, read from its people, its job book
 * ({@link Settlement#jobs}), the trades' data and the work goals, and the orders that change the book. A change staffs
 * the town at once ({@link Settlement#restaff}) and dresses those it moved. Loaded only with Commons.
 */
public final class CommonsJobs {
    private CommonsJobs() {}

    public static WorkDirectory.Catalog catalog(JobNetwork.Book book, ServerLevel level, BlockPos post, boolean authorized) {
        var entries = new ArrayList<WorkDirectory.Trade>();
        var town = authorized ? SettlementData.get(level.getServer()).townAt(level, post).map(t -> t.settlement)
                .filter(t -> t.id.equals(book.town())).orElse(null) : null;
        var peers = new HashMap<String, Townsperson>();
        if (town != null) for (var person : town.people) {
            var role = person.profession;
            if (role == null || person.isChild(town.day) || person.isSpecialist()) continue;
            var job = DailyTick.professions.get(role);
            if (job != null) peers.merge(role, person, (a, b) -> a.level(job.skill()) >= b.level(job.skill()) ? a : b);
        }
        var places = town == null ? null : town.places(DailyTick.professions);
        for (var row : book.rows()) {
            var job = DailyTick.professions.get(row.trade());
            if (job == null || row.duty()) continue;
            var id = job.workRoom().id();
            if (job.skill().length() > 64 || id.length() > 64 || job.product().length() > 64) continue;
            var peer = Optional.ofNullable(peers.get(row.trade())).map(p ->
                    new WorkDirectory.Peer(p.id, CommonsSkills.name(p,
                            level.getEntity(p.id) instanceof TownspersonEntity e ? e : null), p.level(job.skill())));
            var inputs = job.inputs().keySet().stream().filter(key -> key.length() <= 64).sorted().limit(8).toList();
            var context = places == null ? Optional.<WorkDirectory.Workplace>empty() :
                    Optional.of(new WorkDirectory.Workplace(Math.max(0, places.getOrDefault(job.workRoom(), 0)), inputs, peer));
            entries.add(new WorkDirectory.Trade(row.trade(), job.skill(), id, job.product(), context));
        }
        var index=town==null ? List.<String>of() :
                com.cybersicilian.exile_commons.town.Workforce.columns(town,DailyTick.professions,WorkDirectory.ROSTER);
        // Preserve ordinary paging on very large packs. A truncated index would omit valid results.
        return new WorkDirectory.Catalog(book.town(), List.copyOf(entries),
                index.size()<=WorkDirectory.MAX_SKILLS ? index : List.of());
    }

    /** The sheets of the town round {@code post}, or empty when it stands in none. */
    public static Optional<JobNetwork.Book> book(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> {
            Settlement s = t.settlement;
            var seats = Workforce.seats(s);
            TreeSet<String> trades = new TreeSet<>(DailyTick.professions.keySet());
            trades.addAll(Duties.ids);
            List<JobNetwork.Row> rows = new ArrayList<>();
            for (String trade : trades) {
                Profession job = DailyTick.professions.get(trade);
                boolean duty = Duties.is(trade);
                List<JobNetwork.Task> tasks = new ArrayList<>();
                // No work room for the trade: name the room, and the building an outline would raise for it (docs/commissions.md).
                String lack = job != null && s.rooms.getOrDefault(job.workRoom(), 0) <= 0 ? "no_room:" + job.workRoom().id()
                        + com.cybersicilian.exile_command.role.growth.Commissions.kindOf(trade).map(k -> ":" + k.id()).orElse("") : "";
                for (WorkGoal g : WorkGoals.tasks(trade)) {
                    if (tasks.size() >= JobNetwork.MAX_TASKS) break;
                    List<String> yields = WorkGoals.yields(g);
                    if (yields.isEmpty() && job != null && g.handler().equals(WorkGoal.STATION)) yields = List.of(job.product());
                    if (yields.size() > JobNetwork.MAX_GOODS) yields = yields.subList(0, JobNetwork.MAX_GOODS);
                    tasks.add(new JobNetwork.Task(g.id(), WorkGoals.icon(g).map(CommonsJobs::id).orElse(""), s.jobs.off(g.id()), yields));
                    Optional<DistrictKind> kind = g.districtKind();
                    if (lack.isEmpty() && kind.isPresent() && t.districts.all().stream().noneMatch(d -> d.kind == kind.get())) {
                        lack = "no_district:" + kind.get().id();
                    }
                }
                String icon = Workplaces.INSTANCE.held(trade).map(i -> BuiltInRegistries.ITEM.getKey(i).toString()).orElse("");
                rows.add(new JobNetwork.Row(trade, icon, seats.workers(trade), s.jobs.posts(trade),
                        seats.reserved(trade), s.jobs.closed(trade), duty, lack, List.copyOf(tasks)));
            }
            // The trades the town works first, most hands first; then the rest by name.
            rows.sort(Comparator.comparingInt((JobNetwork.Row r) -> -r.people()).thenComparing(JobNetwork.Row::trade));
            return new JobNetwork.Book(s.id, seats.jobless(), List.copyOf(rows.subList(0, Math.min(rows.size(), JobNetwork.MAX_ROWS))),
                    false, false, s.jobs.pinVersion());
        });
    }

    /**
     * What the town with its hall at {@code hall} is short of, as a commissioned outline weighs it (docs/commissions.md):
     * per trade, posts nobody fills, people whose trade has no work room at all, and each jobless adult counted toward
     * the trade they are best at; and the best level anyone has in each trade's skill.
     */
    public static com.cybersicilian.exile.rules.growth.Commission.Demand demand(ServerLevel level, BlockPos hall, int bedsShort, boolean storesFull) {
        Map<String, Integer> wanting = new HashMap<>(), skill = new HashMap<>();
        SettlementData.get(level.getServer()).townAt(level, hall).ifPresent(t -> {
            Settlement s = t.settlement;
            Map<String, Integer> people = new HashMap<>();
            for (Townsperson p : s.people) {
                if (p.isSpecialist() || p.isChild(s.day)) continue;
                String best = null;
                int bestLevel = 0;
                for (Map.Entry<String, Profession> e : DailyTick.professions.entrySet()) {
                    int lv = p.level(e.getValue().skill());
                    skill.merge(e.getKey(), lv, Math::max);
                    if (lv > bestLevel && !s.jobs.closed(e.getKey())) {
                        bestLevel = lv;
                        best = e.getKey();
                    }
                }
                if (p.profession != null) people.merge(p.profession, 1, Integer::sum);
                else if (best != null) wanting.merge(best, 1, Integer::sum);
            }
            for (Map.Entry<String, Profession> e : DailyTick.professions.entrySet()) {
                int here = people.getOrDefault(e.getKey(), 0);
                int unfilled = Math.max(0, s.jobs.posts(e.getKey()) - here);
                int roomless = s.rooms.getOrDefault(e.getValue().workRoom(), 0) <= 0 ? here : 0;
                if (unfilled + roomless > 0) wanting.merge(e.getKey(), unfilled + roomless, Integer::sum);
            }
        });
        return new com.cybersicilian.exile.rules.growth.Commission.Demand(wanting, skill, bedsShort, storesFull);
    }

    /** How many adults of the town with its hall at {@code hall} work one of {@code trades}. */
    public static int count(ServerLevel level, BlockPos hall, java.util.Set<String> trades) {
        return SettlementData.get(level.getServer()).townAt(level, hall).map(t -> {
            int n = 0;
            for (Townsperson p : t.settlement.people) {
                if (p.profession != null && trades.contains(p.profession) && !p.isChild(t.settlement.day)) n++;
            }
            return n;
        }).orElse(0);
    }

    private static String id(ItemStack stack) {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
    }

    /**
     * Applies one order to the book of the town round {@code post}; false when there is no town there, the trade or
     * task is not known, or the order asks for what the book refuses (posts on a duty, which the town keeps itself).
     */
    public static boolean apply(ServerLevel level, BlockPos post, JobNetwork.Order order) {
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> town = data.townAt(level, post);
        if (town.isEmpty()) return false;
        Settlement s = town.get().settlement;
        JobBook book = s.jobs;
        if (!order.current(s.id, book)) return false;
        boolean trade = DailyTick.professions.containsKey(order.id());
        switch (order.act()) {
            case POSTS -> {
                if (!trade) return false;
                book.posts(order.id(), order.value());
            }
            case CLOSE -> {
                if (!trade) return false;
                book.close(order.id(), order.value() != 0);
            }
            case TASK -> {
                if (WorkGoals.all().stream().noneMatch(g -> g.id().equals(order.id()))) return false;
                book.off(order.id(), order.value() != 0);
            }
            case PIN -> {
                if (!order.id().isEmpty() && !trade) return false;
                boolean any = false;
                for (int unit : order.units()) {
                    if (!(level.getEntity(unit) instanceof TownspersonEntity e)) continue;
                    any |= Workforce.pin(s, DailyTick.professions, e.getUUID(), book.pin(e.getUUID()).orElse(""), order.id());
                }
                if (!any) return false;
            }
            default -> {
                return false;
            }
        }
        restaff(level, data, s);
        return true;
    }

    static void restaff(ServerLevel level, SettlementData data, Settlement s) {
        s.restaff(DailyTick.professions);
        for (Townsperson p : s.people) {     // those it moved wear their new trade now, not at dawn
            if (!p.isSpecialist() && level.getEntity(p.id) instanceof TownspersonEntity e) e.setOutfit(p.profession);
        }
        data.setDirty();
    }
}
