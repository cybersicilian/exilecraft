package com.cybersicilian.exile_command.compat;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile.rules.work.job.JobBook;
import com.cybersicilian.exile_command.net.JobNetwork;
import com.cybersicilian.exile_command.role.work.WorkGoals;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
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

    /** The sheets of the town round {@code post}, or empty when it stands in none. */
    public static Optional<JobNetwork.Book> book(ServerLevel level, BlockPos post) {
        return SettlementData.get(level.getServer()).townAt(level, post).map(t -> {
            Settlement s = t.settlement;
            Map<String, Integer> people = new HashMap<>(), pinned = new HashMap<>();
            int jobless = 0;
            for (Townsperson p : s.people) {
                if (p.isSpecialist() || p.isChild(s.day)) continue;
                if (p.profession == null) jobless++;
                else people.merge(p.profession, 1, Integer::sum);
                if (p.profession != null && s.jobs.pin(p.id).isPresent()) pinned.merge(p.profession, 1, Integer::sum);
            }
            TreeSet<String> trades = new TreeSet<>(DailyTick.professions.keySet());
            trades.addAll(Duties.ids);
            List<JobNetwork.Row> rows = new ArrayList<>();
            for (String trade : trades) {
                Profession job = DailyTick.professions.get(trade);
                boolean duty = Duties.is(trade);
                List<JobNetwork.Task> tasks = new ArrayList<>();
                String lack = job != null && s.rooms.getOrDefault(job.workRoom(), 0) <= 0 ? "no_room:" + job.workRoom().id() : "";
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
                rows.add(new JobNetwork.Row(trade, icon, people.getOrDefault(trade, 0), s.jobs.posts(trade),
                        pinned.getOrDefault(trade, 0), s.jobs.closed(trade), duty, lack, List.copyOf(tasks)));
            }
            // The trades the town works first, most hands first; then the rest by name.
            rows.sort(Comparator.comparingInt((JobNetwork.Row r) -> -r.people()).thenComparing(JobNetwork.Row::trade));
            return new JobNetwork.Book(jobless, rows.size() > JobNetwork.MAX_ROWS ? List.copyOf(rows.subList(0, JobNetwork.MAX_ROWS)) : rows);
        });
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
                    Optional<Townsperson> p = s.person(e.getUUID());
                    if (p.isEmpty() || p.get().keepsRole() || p.get().isChild(s.day)) continue;   // founders and specialists keep their own
                    book.pin(p.get().id, order.id());
                    any = true;
                }
                if (!any) return false;
            }
            default -> {
                return false;
            }
        }
        s.restaff(DailyTick.professions);
        for (Townsperson p : s.people) {     // those it moved wear their new trade now, not at dawn
            if (!p.isSpecialist() && level.getEntity(p.id) instanceof TownspersonEntity e) e.setOutfit(p.profession);
        }
        data.setDirty();
        return true;
    }
}
