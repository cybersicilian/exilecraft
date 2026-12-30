package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.command.BuildQueue;
import com.cybersicilian.exile_command.compat.CommonsBuilding;
import com.cybersicilian.exile_command.compat.CommonsJobs;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.net.BuildNetwork;
import com.cybersicilian.exile_command.net.StampNetwork;
import com.cybersicilian.exile_command.net.StampNetwork.Pin;
import com.cybersicilian.exile_command.net.BuildNetwork.Feedback;
import com.cybersicilian.exile_command.net.BuildNetwork.Need;
import com.cybersicilian.exile_command.net.BuildNetwork.Phase;
import com.cybersicilian.exile_command.role.PlanBook;
import com.cybersicilian.exile_command.role.work.Mender;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** The same site order guides builders and the stores forecast. A site may still work with a partial bill. */
public final class WorksBook {
    private WorksBook() {}

    static boolean change(UUID town, TownBuilds.Town builds, BuildNetwork.Order msg) {
        if (!town.equals(msg.townId()) || msg.change() < 0 || msg.change() >= BuildQueue.Change.values().length) return false;
        var w = builds.works.get(msg.site());
        if (w == null) return false;
        var action = BuildQueue.Change.values()[msg.change()];
        if (action == BuildQueue.Change.ERASE_DRAFT) return builds.eraseDraft(w, msg.stage(), msg.revision());
        return w.change(msg.stage(), msg.revision(), action);
    }

    /** For local town work. Player orders must supply the current lookout through apply. */
    static boolean change(ServerLevel level, CommonsTowns.View town, BuildNetwork.Order msg) {
        Feedback result = apply(level, town, msg, p -> true);
        return result == Feedback.CHANGED || result == Feedback.ERASED;
    }

    public static Feedback apply(ServerLevel level, CommonsTowns.View town, BuildNetwork.Order msg,
                                 java.util.function.Predicate<BlockPos> visible) {
        TownBuilds book = TownBuilds.get(level);
        var t = book.existing(town.id()).orElse(null);
        if (t == null || !town.id().equals(msg.townId())) return Feedback.STALE;
        var w = t.works.get(msg.site());
        if (w == null || w.stage != msg.stage() || w.policy.revision() != msg.revision()) return Feedback.STALE;
        if (msg.change() == BuildQueue.Change.TOGGLE.ordinal() && w.policy.mode() == BuildQueue.Mode.DRAFT) {
            var site = t.sites.get(w.site);
            if (site == null || !Stamps.ready(level, town, site, visible)) return Feedback.SURVEY;
        }
        if (!change(town.id(), t, msg)) return Feedback.STALE;
        book.setDirty();
        if (!t.works.containsKey(msg.site())) return Feedback.ERASED;
        BuilderDispatch.refresh(PlanBook.get(level), w);
        return Feedback.CHANGED;
    }

    /** Give loaded footprints to the local planner. No bill scans, chunk requests or other towns. */
    public static List<Pin> pins(ServerLevel level, UUID townId) {
        var town = TownBuilds.get(level).existing(townId);
        if (town.isEmpty()) return List.of();
        List<Pin> result = new ArrayList<>();
        for (var w : town.get().queue()) {
            var s = town.get().sites.get(w.site);
            if (s == null || !level.isLoaded(s.origin)) continue;
            Sites.rect(s).ifPresent(r -> result.add(new Pin(w.site, s.blueprint.toString(), s.origin,
                    r.x1() - r.x0(), r.z1() - r.z0(), w.policy.mode())));
            if (result.size() >= StampNetwork.MAX_ROWS) break;
        }
        return List.copyOf(result);
    }

    static int page(List<TownBuilds.Work> queue, int first, String focus) {
        if (!focus.isEmpty()) {
            for (int i = 0; i < queue.size(); i++) if (focus.equals(queue.get(i).site)) {
                first = i;
                break;
            }
        }
        return Math.clamp(first, 0, Math.max(0, queue.size() - 1)) / BuildNetwork.MAX_ROWS * BuildNetwork.MAX_ROWS;
    }

    public static BuildNetwork.Works of(ServerLevel level, Optional<CommonsTowns.View> town, String note, String kind,
                                        String trade, boolean sign, int start, Feedback feedback, String focus) {
        if (town.isEmpty()) return new BuildNetwork.Works(false, note, kind, trade, 0, 0, 0, 0, false, false,
                BuildNetwork.Works.NONE.townId(), 0, 0, 0, feedback, List.of(), List.of());
        var view = town.get();
        int crafts = CommonsJobs.count(level, view.hall(), BuildCrafts.CRAFTSFOLK);
        int hands = CommonsBuilding.builders(level, view);
        var shift = CommonsBuilding.shift(level, view.id());
        var t = TownBuilds.get(level).existing(view.id()).orElse(null);
        int completed = t == null ? 0 : (int) t.sites.values().stream().filter(site -> site.complete).count();
        if (t == null || t.works.isEmpty()) return new BuildNetwork.Works(true, note, kind, trade, crafts, hands, shift.extra(),
                shift.hands(), shift.crafts(), sign, view.id(), 0, 0, completed, feedback, List.of(), List.of());
        var physical = TownGrowth.physicalStores(level, t, view.hall());
        var combined = new java.util.HashMap<>(physical);
        t.supply.includeIn(combined);
        var stock = new BuildQueue.Stock<>(combined);
        var kept = TownTemplates.get(level);
        var plans = PlanBook.get(level);
        List<BuildNetwork.Row> rows = new ArrayList<>();
        var queue = t.queue();
        queue.removeIf(w -> !t.sites.containsKey(w.site));
        if (!focus.isEmpty() && queue.stream().noneMatch(w -> w.site.equals(focus))) feedback = Feedback.STALE;
        int first = page(queue, start, focus);
        for (int i = 0; i < queue.size() && rows.size() < BuildNetwork.MAX_ROWS; i++) {
            TownBuilds.Work w = queue.get(i);
            var site = t.sites.get(w.site);
            var job = BuildWork.job(level, site, w);
            List<Need> needs = bill(level, stock, w, job, i >= first);
            if (i < first) continue;
            int shortBy = needs.stream().mapToInt(n -> Math.max(0, n.need() - n.have())).sum();
            int omitted = Math.max(0, needs.size() - BuildNetwork.MAX_NEEDS);
            int assigned = 0;
            for (long pos : w.issued.keySet()) {
                var gap = plans.at(BlockPos.of(pos)).orElse(null);
                if (gap != null && ConstructionSupply.issued(w, gap) && Mender.assigned(level, gap)) assigned++;
            }
            var detail = new BuildNetwork.Site(site.id, w.stage, w.policy.revision(), site.origin, w.policy.mode(),
                    phase(level, site, w, job), assigned, w.skipped, shortBy, omitted);
            int done = job.map(j -> BuildQueue.progress(w.cursor, w.outstanding.size(), w.skipped, j.steps().size())).orElse(0);
            rows.add(new BuildNetwork.Row(site.blueprint.toString(), kept.kind(site.blueprint), done, detail,
                    List.copyOf(needs.subList(0, needs.size() - omitted))));
        }
        return new BuildNetwork.Works(true, note, kind, trade, crafts, hands, shift.extra(), shift.hands(),
                shift.crafts(), sign, view.id(), first, queue.size(), completed, feedback, rows, batches(level, rows, physical, CommonsBuilding.pioneering(level, view.id())));
    }

    /** Use the bench's actual input choice. The same item on several sites needs one example on this page. */
    private static List<BuildNetwork.Batch> batches(ServerLevel level, List<BuildNetwork.Row> rows,
                                                     Map<ResourceLocation, Long> physical, boolean settling) {
        var camp = settling ? new CampWorkshop(physical) : null;
        List<BuildNetwork.Batch> batches = new ArrayList<>();
        var products = rows.stream().flatMap(row -> row.needs().stream())
                .filter(Need::makes).map(Need::item).distinct().limit(BuildNetwork.MAX_BATCHES);
        products.forEach(id -> {
            var item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            var recipeFor = BuildCrafts.plain(level, item, physical);
            (camp == null ? recipeFor : camp.route(id, recipeFor)).filter(r -> r.inputs().size() <= BuildNetwork.MAX_PARTS)
                    .ifPresent(recipe -> {
                        List<Need> inputs = new ArrayList<>();
                        for (var in : recipe.inputs().entrySet()) {
                            var key = ResourceLocation.parse(in.getKey());
                            int have = (int) Math.min(in.getValue(), physical.getOrDefault(key, 0L));
                            boolean makes = have < in.getValue() && (BuildCrafts.makeable(level, BuiltInRegistries.ITEM.get(key))
                                    || camp != null && camp.route(in.getKey(), Optional.empty()).isPresent());
                            inputs.add(new Need(in.getKey(), in.getValue(), have, makes));
                        }
                        inputs.sort(Comparator.comparingInt((Need n) -> n.have() - n.need()).thenComparing(Need::item));
                        batches.add(new BuildNetwork.Batch(id, recipe.gives(), inputs));
                    });
        });
        return List.copyOf(batches);
    }

    private static List<Need> bill(ServerLevel level, BuildQueue.Stock<ResourceLocation> stock, TownBuilds.Work work,
                                   Optional<BuildWork.Job> job, boolean visible) {
        if (job.isEmpty()) return List.of();
        List<Need> needs = new ArrayList<>();
        for (var e : BuildWork.owing(level, work, job.get()).entrySet()) {
            var id = BuiltInRegistries.ITEM.getKey(e.getKey());
            int n = e.getValue(), have = stock.available(id, n, work.policy.paused());
            if (visible) needs.add(new Need(id.toString(), n, have, have < n && BuildCrafts.makeable(level, e.getKey())));
        }
        needs.sort(Comparator.comparingInt((Need n) -> Math.min(0, n.have() - n.need())).thenComparing(Need::item));
        return needs;
    }

    private static Phase phase(ServerLevel level, TownBuilds.Site s, TownBuilds.Work w, Optional<BuildWork.Job> job) {
        if (job.isEmpty()) return Phase.UNAVAILABLE;
        if (!level.isLoaded(s.origin)) return Phase.UNLOADED;
        if (!w.grounded) return w.outstanding.isEmpty() ? Phase.PLANNED : Phase.GROUND;
        var steps = job.get().steps();
        if (steps.isEmpty()) return Phase.LAST;
        int cursor = w.cursor - (w.outstanding.isEmpty() ? 0 : 1);
        return Phase.valueOf(steps.get(Math.clamp(cursor, 0, steps.size() - 1)).phase().name());
    }
}
