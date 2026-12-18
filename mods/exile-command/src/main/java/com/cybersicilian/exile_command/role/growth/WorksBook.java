package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile_command.compat.CommonsJobs;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.net.BuildNetwork;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;

/**
 * A town's works as its page shows them (docs/commissions.md): every building under way, how far along, and its bill
 * of materials, which is what the work still owes the stores beside what they hold. A line the stores can't cover is
 * marked when the town's craftsfolk can make the item ({@link BuildCrafts}), so the keeper knows whether to bring the
 * thing itself or the raw stock it is made of.
 */
public final class WorksBook {
    private WorksBook() {}

    public static BuildNetwork.Works of(ServerLevel level, Optional<CommonsTowns.View> town, String note, String kind, String trade) {
        if (town.isEmpty()) return new BuildNetwork.Works(false, note, kind, trade, 0, List.of());
        CommonsTowns.View view = town.get();
        int craftsfolk = CommonsJobs.count(level, view.hall(), BuildCrafts.CRAFTSFOLK);
        Optional<TownBuilds.Town> builds = TownBuilds.get(level).existing(view.id());
        if (builds.isEmpty()) return new BuildNetwork.Works(true, note, kind, trade, craftsfolk, List.of());
        TownBuilds.Town t = builds.get();
        Map<ResourceLocation, Long> stock = TownGrowth.stores(level, t, view.hall());
        TownTemplates kept = TownTemplates.get(level);
        List<BuildNetwork.Row> rows = new ArrayList<>();
        // Newest first: the outline just drawn is the row the keeper wants.
        List<TownBuilds.Work> works = new ArrayList<>(t.works.values());
        for (int i = works.size() - 1; i >= 0 && rows.size() < BuildNetwork.MAX_ROWS; i--) {
            TownBuilds.Work w = works.get(i);
            TownBuilds.Site site = t.sites.get(w.site);
            Optional<BuildWork.Job> job = site == null ? Optional.empty() : BuildWork.job(level, site, w);
            if (job.isEmpty()) continue;
            int steps = Math.max(1, job.get().steps().size());
            List<BuildNetwork.Need> needs = new ArrayList<>();
            for (Map.Entry<Item, Integer> e : BuildWork.owing(level, w, job.get()).entrySet()) {
                ResourceLocation id = BuiltInRegistries.ITEM.getKey(e.getKey());
                int have = (int) Math.min(Integer.MAX_VALUE, stock.getOrDefault(id, 0L));
                needs.add(new BuildNetwork.Need(id.toString(), e.getValue(), have, have < e.getValue() && BuildCrafts.makeable(level, e.getKey())));
            }
            needs.sort(Comparator.comparingInt((BuildNetwork.Need n) -> Math.min(0, n.have() - n.need())).thenComparing(BuildNetwork.Need::item));
            if (needs.size() > BuildNetwork.MAX_NEEDS) needs = new ArrayList<>(needs.subList(0, BuildNetwork.MAX_NEEDS));
            rows.add(new BuildNetwork.Row(site.blueprint.toString(), kept.kind(site.blueprint),
                    Math.min(100, w.cursor * 100 / steps), List.copyOf(needs)));
        }
        return new BuildNetwork.Works(true, note, kind, trade, craftsfolk, rows);
    }
}
