package com.cybersicilian.exile_legends.talk;

import static com.cybersicilian.exile_legends.talk.NeighbourTalk.Page;
import static com.cybersicilian.exile_legends.talk.NeighbourTalk.text;

import com.cybersicilian.exile_commons.economy.Commodity;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.economy.TownWants;
import com.cybersicilian.exile_commons.town.Mood;
import com.cybersicilian.exile_commons.town.Profession;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.world.BuildAsks;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownFeatures;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_core.purse.Purse;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The same settlement, export floors and funded building orders the post and notice board read. */
final class TownSteward {
    record Shelf(int offset) implements NeighbourTalk.Choice {}
    record Stock(String good, int offset, int previous, int requested) implements NeighbourTalk.Choice {}
    record Production(String good, String job, int offset) implements NeighbourTalk.Choice {}
    record Building(String feature) implements NeighbourTalk.Choice {}
    record Delivery(String id, boolean confirm) implements NeighbourTalk.Choice {}

    private static final int BROWSE = -1, PAGE = 4;

    private TownSteward() {}

    static Component growth(NeighbourTalk n) {
        Settlement s = n.town;
        n.add(Page.RECRUIT, text("recruit.ask", s.freeBedrooms, s.freeBeds));
        n.add(Page.WORK, text("work.here"));
        var missing = missing(s);
        for (String feature : missing)
            n.add(new Building(feature), text("feature.ask", text("feature." + feature)));
        if (n.here()) n.add(Page.BUILD, text("build.ask"));
        n.back();
        if (s.tier == Tier.CITY) return text("growth.arrived", s.population());
        Tier next = Tier.values()[s.tier.ordinal() + 1];
        int left = Math.max(0, next.population - s.population());
        if (left == 0 && missing.isEmpty()) return text("growth.ready");
        var answer = Component.empty();
        if (left > 0) answer.append(text("growth." + next.name().toLowerCase(Locale.ROOT), s.population(), next.population));
        if (!missing.isEmpty()) {
            if (left > 0) answer.append(" ");
            var names = Component.empty();
            for (String feature : missing) {
                if (!names.getSiblings().isEmpty()) names.append(", ");
                names.append(text("feature." + feature));
            }
            answer.append(text("growth.missing", names));
        }
        return answer;
    }

    private static List<String> missing(Settlement s) {
        if (s.tier == Tier.CITY) return List.of();
        Tier next = Tier.values()[s.tier.ordinal() + 1];
        return next.features.stream().filter(f -> !s.features.contains(f)).sorted().toList();
    }

    /** Read the actual block tags so a pack override or absent optional mod cannot leave a false recipe. */
    static Component building(NeighbourTalk n, Building q) {
        var tag = TownFeatures.TAGS.get(q.feature());
        if (tag == null || !missing(n.town).contains(q.feature())) return n.changed();
        var examples = BuiltInRegistries.BLOCK.getTag(tag).stream().flatMap(set -> set.stream())
                .map(holder -> new ItemStack(holder.value())).filter(stack -> !stack.isEmpty()).limit(4).toList();
        n.add(Page.GROWTH, text("growth.ask", n.town.population()), examples);
        n.back();
        if (examples.isEmpty()) return text("feature.empty", text("feature." + q.feature()));
        var names = Component.empty();
        for (ItemStack example : examples) {
            if (!names.getSiblings().isEmpty()) names.append(", ");
            names.append(example.getHoverName());
        }
        return text("feature.examples", names);
    }

    static String recruitment(Settlement s) {
        if (Settlement.SHUT.test(s)) return "shut";
        if (s.freeBedrooms <= 0) return "bed";
        if (s.openTrade().isPresent()) return "site";
        if (s.averageMood() < Mood.GROW_AT_LEAST) return "mood";
        return s.fed(DailyTick.goods) ? "ready" : "food";
    }

    static Component recruit(NeighbourTalk n) {
        n.add(Page.GROWTH, text("growth.ask", n.town.population()));
        if (n.here()) n.add(Page.STORES, text("stores.ask"));
        n.back();
        return text("recruit." + recruitment(n.town), n.town.openTrade().map(TownSteward::trade).orElse(Component.empty()));
    }

    static Component work(NeighbourTalk n) {
        Settlement s = n.town;
        String job = n.ctx.person().profession;
        if (n.here()) n.add(Page.STORES, text("stores.ask"));
        n.add(Page.GROWTH, text("growth.ask", s.population()));
        n.back();
        return workforce(s, job);
    }

    static Component workforce(Settlement s, String job) {
        Profession prof = job == null ? null : DailyTick.professions.get(job);
        if (prof == null) return text("jobs.overview", s.people.stream().filter(p ->
                !p.isSpecialist() && !p.isChild(s.day) && p.profession == null).count());
        if (s.jobs.closed(job)) return text("jobs.closed", trade(job));
        var room = prof.workRoom();
        if (s.rooms.getOrDefault(room, 0) == 0)
            return text("jobs.room", trade(job), Component.translatable("exile_commons.room." + room.id()));
        long workers = s.people.stream().filter(p -> job.equals(p.profession) && !p.isChild(s.day)).count();
        int target = s.jobs.posts(job);
        if (workers < target) return text("jobs.posts", workers, target, trade(job));
        if (workers == 0) return text("jobs.vacant", trade(job));
        String output = s.today(DailyTick.goods, prof).getKey();
        var missing = prof.inputs().keySet().stream().sorted().filter(k -> {
            double floor = prof.surplus() ? DailyTick.goods.get(k).map(s::target).orElse(0.0) : 0;
            return prof.inputs().get(k) > 0 && s.market.stock(k) <= floor;
        }).findFirst();
        if (missing.isPresent()) return text("jobs.input", good(missing.get()), good(output));
        return text("jobs.hands", workers, trade(job), good(output));
    }

    /** A public way to trace a shortage up the supply chain. The job book stays at the Command Post. */
    static Component production(NeighbourTalk n, Production line) {
        var job = DailyTick.professions.get(line.job());
        if (job == null || !job.product().equals(line.good()) || !n.here()) return n.changed();
        job.inputs().keySet().stream().sorted().limit(PAGE).forEach(k ->
                DailyTick.goods.get(k).ifPresent(c -> inspect(n, c, line.offset(), "stores.input")));
        DailyTick.goods.get(line.good()).ifPresent(c -> inspect(n, c, line.offset(), "stores.back"));
        n.add(new Shelf(line.offset()), text("stores.ask"));
        n.back();
        return workforce(n.town, line.job());
    }

    private static Component trade(String id) {
        return Component.translatableWithFallback("exile_commons.trade." + id, id.replace('_', ' '));
    }

    private static Component good(String id) {
        return Component.translatableWithFallback("exile_commons.good." + id, id.replace('_', ' '));
    }

    /** Lead with shortages and the speaker's own output, then the remaining goods. Keep prior holds releasable. */
    static List<Commodity> goods(Settlement s, String job) {
        var ids = new LinkedHashSet<String>();
        TownWants.shortages(s, DailyTick.goods, 0.75).forEach(sh -> ids.add(sh.good()));
        var trade = job == null ? null : DailyTick.professions.get(job);
        if (trade != null) ids.add(trade.product());
        ids.addAll(s.keeps.keySet());
        DailyTick.goods.all().stream().map(Commodity::id).sorted().forEach(ids::add);
        return ids.stream().map(DailyTick.goods::get).flatMap(Optional::stream)
                .filter(c -> c.minTier().ordinal() <= s.tier.ordinal() || s.keep(c) > 0).toList();
    }

    static Component stores(NeighbourTalk n) { return stores(n, 0); }

    static Component stores(NeighbourTalk n, int offset) {
        if (!n.here()) return n.changed();
        var rows = goods(n.town, n.ctx.person().profession);
        if (offset >= rows.size()) offset = 0;
        for (int i = offset; i < Math.min(offset + PAGE, rows.size()); i++) {
            inspect(n, rows.get(i), offset, "stores.row");
        }
        if (rows.size() > PAGE)
            n.add(new Shelf(offset + PAGE >= rows.size() ? 0 : offset + PAGE), text("stores.more"));
        n.back();
        return text(n.home.member(n.player) ? "stores.member" : "stores.guest");
    }

    private static void inspect(NeighbourTalk n, Commodity c, int offset, String key) {
        int units = (int) Math.floor(n.town.market.stock(c.id()));
        n.add(new Stock(c.id(), offset, n.town.keep(c), BROWSE), text(key, good(c.id()), units),
                TownShop.goods(c.id()).map(item -> List.of(new ItemStack(item))).orElse(List.of()));
    }

    // A household directive concerns only outbound inter-town shipments. Neither staffing nor withdrawals live here.
    static boolean valid(Stock q, Commodity c, Settlement s, boolean member) {
        if (!member || !c.id().equals(q.good()) || s.keep(c) != q.previous() || q.requested() == q.previous()) return false;
        if (q.requested() == 0) return true;
        return c.minTier().ordinal() <= s.tier.ordinal() && (q.requested() == Settlement.KEEP_ALL ||
                q.requested() > 0 && q.requested() <= Settlement.KEEP_ALL && q.requested() == reserve(s, c));
    }

    /** Households may put one more day's use above the usual target, or suspend export of that good. */
    static int reserve(Settlement s, Commodity c) {
        return (int) Math.min(Settlement.KEEP_ALL, Math.ceil(s.target(c)) + Math.max(1, Math.ceil(TownWants.perDay(s, c))));
    }

    static Component stock(NeighbourTalk n, Stock q) {
        if (!n.here()) return n.changed();
        var current = DailyTick.goods.get(q.good());
        if (current.isEmpty()) return n.changed();
        Commodity c = current.get();
        Settlement s = n.town;
        boolean member = n.home.member(n.player);
        if (q.requested() != BROWSE) {
            if (!valid(q, c, s, member)) return n.changed();
            s.setKeep(c.id(), q.requested());
            SettlementData.get(n.player.server).setDirty();
        }
        int kept = s.keep(c);
        DailyTick.professions.values().stream().filter(job -> c.id().equals(job.product()))
                .map(Profession::id).sorted().limit(PAGE).forEach(job ->
                        n.add(new Production(c.id(), job, q.offset()), text("stores.producer", trade(job))));
        if (member) {
            int extra = reserve(s, c);
            if (c.minTier().ordinal() <= s.tier.ordinal()) {
                if (extra != kept && extra < Settlement.KEEP_ALL)
                    n.add(new Stock(c.id(), q.offset(), kept, extra), text("stores.keep", good(c.id()), extra));
                if (kept != Settlement.KEEP_ALL)
                    n.add(new Stock(c.id(), q.offset(), kept, Settlement.KEEP_ALL), text("stores.stop", good(c.id())));
            }
            if (kept > 0) n.add(new Stock(c.id(), q.offset(), kept, 0), text("stores.free", good(c.id())));
        }
        n.add(new Shelf(q.offset()), text("stores.ask"));
        n.back();
        return text(kept == Settlement.KEEP_ALL ? "stores.held" : kept == 0 ? "stores.normal" : "stores.floor",
                good(c.id()), (int) Math.floor(s.market.stock(c.id())), (int) Math.ceil(s.target(c)), kept);
    }

    static Component build(NeighbourTalk n) {
        if (!n.here()) return n.changed();
        var notes = BuildAsks.postings(n.player, n.home);
        for (var note : notes) {
            n.add(new Delivery(note.id(), false), text("build.row", note.remaining(), note.icon().getHoverName(),
                    Purse.format(note.each())), List.of(note.icon()));
        }
        n.back();
        return text(notes.isEmpty() ? "build.none" : "build.list");
    }

    static Component sell(NeighbourTalk n, Delivery delivery) {
        if (!n.here()) return n.changed();
        n.add(Page.BUILD, text("build.again"));
        n.back();
        var live = BuildAsks.postings(n.player, n.home).stream().filter(p -> p.id().equals(delivery.id())).findFirst();
        if (live.isEmpty()) return text("build.changed");
        var note = live.get();
        Component item = note.icon().getHoverName();
        if (!note.ready()) return text("build.need", item, note.remaining());
        if (!delivery.confirm()) {
            String total = Purse.format(note.lot().payment(note.handIn()));
            n.add(new Delivery(note.id(), true), text("build.sell", note.handIn(), item, total), List.of(note.icon()));
            return text("build.check", item, note.handIn(), total);
        }
        long before = Purse.balance(n.player);
        if (!BuildAsks.deliver(n.player, n.home, note.id(), true)) return text("build.changed");
        long paid = Purse.balance(n.player) - before;
        return text("build.paid", paid / note.each(), item, Purse.format(paid));
    }
}
