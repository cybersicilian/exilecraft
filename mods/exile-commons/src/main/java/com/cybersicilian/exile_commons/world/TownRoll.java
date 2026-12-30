package com.cybersicilian.exile_commons.world;

import static com.cybersicilian.exile_commons.world.TownBook.*;

import com.cybersicilian.exile_commons.resident.CoreArrivals;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.GrowthReport;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Locale;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;

/** Public entries shared by the charter, the hall desk and the Census Board. Reads only the selected town. */
public final class TownRoll {
    private TownRoll() {}

    public static Component capacity(GrowthReport r) {
        return r.closed() ? tr("closed_count", r.residents()) : tr("count", r.residents(), r.openings());
    }

    public static Component boundary(SettlementData.Town t, GrowthReport r) {
        if (r.expansion().isEmpty()) return tr("largest", t.radius());
        var next = r.expansion().get();
        return tr("boundary", t.radius(), tr("tier." + next.tier().name().toLowerCase(Locale.ROOT)),
                next.radius(), r.residents(), next.tier().population);
    }

    /** Give one real example from the installed block tag, even when a pack replaces the default choices. */
    private static Component feature(String id) {
        var name = Component.translatableWithFallback("exile_commons.towns.feature." + id, id.replace('_', ' '));
        var tag = TownFeatures.TAGS.get(id);
        if (tag == null) return name;
        return BuiltInRegistries.BLOCK.getTag(tag).flatMap(set -> set.stream().findFirst())
                .<Component>map(block -> tr("example", name, block.value().getName())).orElse(name);
    }

    static void growth(List<Line> out, SettlementData.Town t, GrowthReport r, boolean loaded) {
        var s = t.settlement;
        fact(out, Tab.TOWN, "population", r.residents());
        fact(out, Tab.TOWN, "rooms", r.openings());
        if (!loaded) note(out, Tab.TOWN, tr("last_count"));
        note(out, Tab.TOWN, boundary(t, r));
        r.expansion().ifPresent(next -> {
            if (next.shortBy() > 0) fact(out, Tab.TOWN, "short", next.shortBy());
            for (String id : next.missing()) note(out, Tab.TOWN, tr("build", feature(id)));
            if (next.ready()) note(out, Tab.TOWN, tr("recount"));
        });
        if (loaded && !r.closed()) SupplyOrders.next(s).ifPresent(line -> note(out, Tab.TOWN, line));
        heading(out, Tab.TOWN, "arrivals");
        if (r.closed()) {
            note(out, Tab.TOWN, tr("closed"));
            return;
        }
        if (r.openings() == 0) note(out, Tab.TOWN, tr("bedroom"));
        if (r.trade().isPresent()) {
            note(out, Tab.TOWN, tr("site_ready", trade(r.trade().get())));
        } else {
            // Offer a site for a trade the town actually lacks. Prefer a source of food in a new town.
            var sites = Workplaces.INSTANCE.coreTrades();
            var missing = sites.keySet().stream().filter(job -> s.people.stream().noneMatch(p -> job.equals(p.profession))).toList();
            if (!missing.isEmpty()) {
                String job = missing.contains("farmer") ? "farmer" : missing.getFirst();
                note(out, Tab.TOWN, tr("site", trade(job), CoreArrivals.siteName(sites.get(job))));
            }
        }
        note(out, Tab.TOWN, tr("survey", SettlementData.TOWN_RADIUS));
        note(out, Tab.TOWN, tr("general", (int) Settlement.GROW_FOOD_DAYS, (int) Mood.GROW_AT_LEAST));
        if (!r.fed()) note(out, Tab.TOWN, tr("stock"));
        if (!r.content()) note(out, Tab.TOWN, tr("cheer"));
        if (r.openings() > 0 && r.fed() && r.content()) note(out, Tab.TOWN, tr("ready"));
        if (BuiltInRegistries.BLOCK.containsKey(ResourceLocation.fromNamespaceAndPath("exile_legends", "census_board")))
            note(out, Tab.TOWN, tr("specialists"));
    }

    private static Component trade(String id) {
        return Component.translatableWithFallback("exile_commons.trade." + id, id.replace('_', ' '));
    }

    static void residents(MinecraftServer server, List<Line> out, Settlement s, GrowthReport r) {
        heading(out, Tab.TOWN, "roll");
        note(out, Tab.TOWN, capacity(r));
        if (r.unhoused() > 0) fact(out, Tab.TOWN, "unhoused", r.unhoused());
        if (s.people.isEmpty()) note(out, Tab.TOWN, tr("vacant"));
        int index = 0;
        for (Townsperson person : s.people) {
            index++;
            Component name = RefusalNotes.residentName(server, person.id).<Component>map(Component::literal)
                    .orElse(tr("unnamed", index));
            Component work;
            if (person.isChild(s.day)) work = tr("child");
            else if (person.isSpecialist()) {
                var id = ResourceLocation.tryParse(person.specialist);
                var def = id == null ? null : ResidentDefinitions.get(id);
                String job = id == null ? person.specialist : id.getPath();
                work = trade(def == null ? job : def.profession().orElse(job));
            } else work = person.profession == null || person.profession.isBlank() ? tr("idle") : trade(person.profession);
            boolean homeless = !person.housed && person.post == null;
            if (homeless) work = tr("no_home", work);
            out.add(new Line(Tab.TOWN, homeless ? Style.WARNING : Style.FACT, name, work));
        }
    }
}
