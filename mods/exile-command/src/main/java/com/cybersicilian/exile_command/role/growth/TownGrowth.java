package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile_command.ExileCommand;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreStores;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Towns grow by their layouts (#2508; Kinniken's village growth, adapted): each loaded town's works go forward every
 * second, and every ten seconds {@link VillageGrowth} picks what it builds next, from its layout's open slots and the
 * next stages of what it has, weighed by what it needs, and paid for from its stores. Affording a stage counts the
 * stores within {@link #STORES} of the hall; the falling-back choice counts them after what the works under way still
 * owe (Millénaire's reservations). A town draws a layout suiting its hall's biome, and passes over any stage past its
 * act (its ring's first act, #2535). A cavern town also cuts rooms into its walls while it is short of beds
 * ({@link CavernRooms}, #2784); the room's dressing is one of the town's claims, and its digging waits until the stores
 * hold it (#2791). Nothing is shown by name: a building is known by what it is for.
 *
 * <p>Since 2026-12-11 (Ian: "structures should develop over time, even if the player isn't around") a town also grows
 * while unloaded, on its books ({@link AwayGrowth}), and its works are set in the world when it loads; each work stands
 * in scaffolding ({@link Scaffolds}); every town ropes a stockpile yard and stands notice and census boards by its hall
 * ({@link TownFixtures}); and its ground gives it a specialty its growth leans to ({@link Specialty}).
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class TownGrowth {
    /** How often works go forward, and how often a town chooses (ticks). */
    static final int WORK_EVERY = 20, GROW_EVERY = 200;
    /** How far round the hall growth counts the town's stores. */
    public static final int STORES = VillageGrowth.STORE_RADIUS;

    private TownGrowth() {
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post e) {
        if (!(e.getLevel() instanceof ServerLevel level) || level.getGameTime() % WORK_EVERY != 0) return;
        if (!ModList.get().isLoaded("exile_commons")) return;
        long now = level.getGameTime();
        // Outlines whose plans came in from Wayworks are stamped, and their keepers told (docs/commissions.md).
        Commissions.tick(level, com.cybersicilian.exile_command.net.BuildNetwork::tell);
        TownBuilds book = TownBuilds.get(level);
        for (CommonsTowns.View town : CommonsTowns.in(level)) {
            if (!level.isLoaded(town.hall())) {
                // Nobody near: the town builds on its books, and its works are set in the world when it loads (Ian 2026-12-11).
                book.existing(town.id()).ifPresent(t -> {
                    if (AwayGrowth.away(level, book, t, town, now)) book.setDirty();
                });
                continue;
            }
            TownBuilds.Town t = book.town(town.id());
            TownPlan.Ground ground = LiveGround.of(level, town);
            if (AwayGrowth.seen(level, t, town, now)) book.setDirty();
            if (AwayGrowth.site(level, book, t, town, now)) book.setDirty();
            if (AwayGrowth.catchUp(level, t, town, ground)) book.setDirty();
            if (work(level, t, ground)) book.setDirty();
            if (now % GROW_EVERY == 0) {
                if (Specialty.read(level, t, town.hall())) book.setDirty();
                if (TownFixtures.lay(level, t, town, ground)) book.setDirty();
                if (scaffold(level, t, ground)) book.setDirty();
            }
            boolean directed = com.cybersicilian.exile_command.compat.CommonsBuilding.directed(level, town.id());
            if (!directed && now % GROW_EVERY == 0 && grow(level, book, t, town, now)) book.setDirty();
            // A cavern town's cut rooms (#2784): the room being cut goes forward, and while beds are short another is begun.
            if (CavernRooms.work(level, t)) book.setDirty();
            if (!directed && now % GROW_EVERY == 0 && CavernRooms.grow(level, t, town)) book.setDirty();
        }
        // With Annal deciding, the dimension's towns go to its building pack once a minute (#3353).
        AnnalGrowth.round(level, book, now);
    }

    /**
     * One pass over a town's works, and the fittings of its standing sites whose crates were in chunks not loaded when
     * they were chalked (#2796), chalked now where they are; true when anything changed. On the open surface.
     */
    static boolean work(ServerLevel level, TownBuilds.Town t) {
        return work(level, t, LiveGround.surface(level, level.getMinBuildHeight()));
    }

    /** As {@link #work(ServerLevel, TownBuilds.Town)}, levelling new sites on the town's {@code ground} (#2829). */
    static boolean work(ServerLevel level, TownBuilds.Town t, TownPlan.Ground ground) {
        boolean changed = false;
        for (TownBuilds.Site s : t.sites.values()) {
            if (s.unchalked && Fittings.chalk(level, s)) {
                s.unchalked = false;
                changed = true;
            }
        }
        for (TownBuilds.Work w : t.queue()) {
            if (w.policy.paused()) continue;
            TownBuilds.Site site = t.sites.get(w.site);
            Optional<BuildWork.Job> job = site == null ? Optional.empty() : BuildWork.job(level, site, w);
            if (job.isEmpty()) {
                Scaffolds.strike(level, w);
                t.works.remove(w.site); // its blueprint left the data: the site keeps what stands
                if (site != null) site.complete = true;
                changed = true;
                continue;
            }
            if (!level.isLoaded(site.origin)) continue;
            int before = w.cursor, out = w.outstanding.size();
            if (!w.grounded) {
                w.grounded = BuildWork.groundwork(level, site, w, job.get(), ground);
                if (w.grounded || w.outstanding.size() != out) changed = true;
                if (!w.grounded) continue;
            }
            if (BuildWork.advance(level, site, w, job.get())) {
                BuildWork.finish(site, w, job.get());
                site.unchalked = !Fittings.chalk(level, site, job.get()); // a workshop's in crates take their samples (#2451, #2796)
                Scaffolds.strike(level, w);
                t.works.remove(w.site);
                t.growth.finished();
                changed = true;
            } else if (w.cursor != before || w.outstanding.size() != out) {
                changed = true;
            }
        }
        return changed;
    }

    /** Raises the scaffolding round each of a town's works under way ({@link Scaffolds}); true when a pole went up. */
    static boolean scaffold(ServerLevel level, TownBuilds.Town t, TownPlan.Ground ground) {
        boolean raised = false;
        for (TownBuilds.Work w : t.works.values()) {
            if (w.policy.paused()) continue;
            TownBuilds.Site site = t.sites.get(w.site);
            if (site == null || !level.isLoaded(site.origin)) continue;
            Optional<BuildWork.Job> job = BuildWork.job(level, site, w);
            if (job.isPresent()) raised |= Scaffolds.raise(level, site, w, job.get(), ground);
        }
        return raised;
    }

    /**
     * What a town's growth weighs as short: its own needs, its specialty's trades ({@link Specialty}), and storehouses
     * while its stores are full (Commons' keepers had goods to carry out and no room for them; #3340).
     */
    static VillageGrowth.Needs needs(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town) {
        VillageGrowth.Needs n = Specialty.needs(t, town.needs());
        boolean full = CommonsTowns.storesFull(town.id()), bath = wantsBaths(t);
        if (!full && !bath) return n;
        java.util.Set<String> trades = new java.util.HashSet<>(n.shortTrades());
        if (full) trades.add(Blueprint.STOREHOUSE);
        if (bath) trades.add(Blueprint.BATHHOUSE);
        return new VillageGrowth.Needs(n.bedroomsShort(), java.util.Set.copyOf(trades));
    }

    /** Buildings a town stands before it wants baths: past a hamlet (#3340). */
    static final int BATHS_FROM = 8;

    /** A town of {@link #BATHS_FROM} buildings or more with no bathhouse among them. */
    static boolean wantsBaths(TownBuilds.Town t) {
        int built = 0;
        for (TownBuilds.Site s : t.sites.values()) {
            if (t.draft(s)) continue;
            if (Blueprint.BATHHOUSES.contains(s.blueprint.getPath())) return false;
            built++;
        }
        return built >= BATHS_FROM;
    }

    /** One growth choice for a town; true when it started something or its memory changed. */
    static boolean grow(ServerLevel level, TownBuilds book, TownBuilds.Town t, CommonsTowns.View town, long now) {
        Blueprints bps = Blueprints.INSTANCE;
        if (t.layout == null || bps.layout(t.layout).isEmpty()) {
            // A town drawing its layout here (not laid at generation) builds in its leading people's style (#3339).
            Optional<Blueprints.Layout> l = bps.layoutFor(town.culture(), Blueprints.biome(level.getBiome(town.hall())),
                    town.id().getMostSignificantBits() ^ town.id().getLeastSignificantBits(),
                    PeopleStyles.of(CommonsTowns.leadSpecies(level, town.id()).orElse("")));
            if (l.isEmpty()) return false;
            t.layout = l.get().id();
        }
        Blueprints.Layout layout = bps.layout(t.layout).orElseThrow();
        // The stores and the claims are read on the first affordability check that needs them (#3088): an evaluation
        // that stops for its rest time, the works cap or no candidate never scans them. Both last this one evaluation only.
        Once<Map<ResourceLocation, Long>> stock = new Once<>(() -> stores(level, t, town.hall()));
        Once<Map<Item, Integer>> claims = new Once<>(() -> claims(level, t));
        VillageGrowth.Purse purse = (stage, afterClaims) -> lacking(level, stage, stock.get(), afterClaims ? claims.get() : Map.of()).isEmpty();
        SplittableRandom rng = new SplittableRandom(now ^ town.id().getLeastSignificantBits());
        Optional<VillageGrowth.Candidate> c = VillageGrowth.evaluate(t.growth, layout.growth(), bps.upTo(town.act()), t.buildings(), t.activeWorks(),
                needs(level, t, town), purse, now, rng);
        if (c.isEmpty()) return true; // idle time and the pending project are remembered
        launch(level, book, t, town, c.get(), now);
        return true;
    }

    /** A value worked out on its first use and kept for the rest of one growth choice (#3088). */
    private static final class Once<T> implements Supplier<T> {
        private Supplier<T> make;
        private T value;

        Once(Supplier<T> make) {
            this.make = make;
        }

        @Override
        public T get() {
            if (make != null) {
                value = make.get();
                make = null;
            }
            return value;
        }
    }

    static void launch(ServerLevel level, TownBuilds book, TownBuilds.Town t, CommonsTowns.View town, VillageGrowth.Candidate c, long now) {
        if (c.upgrade()) {
            TownBuilds.Site s = t.sites.get(c.building());
            if (s != null && s.complete) book.upgrade(t, s);
            return;
        }
        String id = c.stage().blueprint();
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(id);
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(c.stage().variant()));
        if (v.isEmpty()) return;
        Optional<Sites.Placement> at = Sites.find(level, town, bp.get(), v.get(), t.sites.values());
        if (at.isEmpty()) {
            t.growth.struck(id, now);
            return;
        }
        t.growth.placed(id);
        book.start(t, bp.get().id(), v.get().name(), at.get().origin(), at.get().rotation());
    }

    /**
     * What the town's stores hold, by item: those within {@link #STORES} of the hall, and the containers at its raised
     * buildings' store points beyond that (#2519), each counted once.
     */
    static Map<ResourceLocation, Long> stores(ServerLevel level, TownBuilds.Town t, BlockPos hall) {
        Map<ResourceLocation, Long> stock = physicalStores(level, t, hall);
        t.supply.includeIn(stock);
        return stock;
    }

    static Map<ResourceLocation, Long> physicalStores(ServerLevel level, TownBuilds.Town t, BlockPos hall) {
        boolean fixed = ModList.get().isLoaded("exile_commons")
                && com.cybersicilian.exile_command.compat.CommonsBuilding.crewing(level, hall);
        Map<ResourceLocation, Long> out = new HashMap<>(fixed ? CoreStores.publicStock(level, hall, STORES)
                : CoreStores.contents(level, hall, STORES));
        java.util.Set<Long> seen = new java.util.HashSet<>();
        for (SitePoints.At p : SitePoints.of(t, SitePoints.STORES)) {
            BlockPos q = p.pos();
            boolean nearHall = Math.abs(q.getX() - hall.getX()) <= STORES && Math.abs(q.getY() - hall.getY()) <= STORES
                    && Math.abs(q.getZ() - hall.getZ()) <= STORES;
            if (nearHall || !seen.add(q.asLong()) || !level.isLoaded(q)) continue;
            (fixed ? CoreStores.publicStock(level, q, 0) : CoreStores.contentsAt(level, q))
                    .forEach((item, n) -> out.merge(item, n, Long::sum));
        }
        return out;
    }

    /**
     * What the works under way still owe the stores, by item (their reservations), the cavern room being cut or waiting
     * on its dressing among them (#2791).
     */
    static Map<Item, Integer> claims(ServerLevel level, TownBuilds.Town t) {
        Map<Item, Integer> out = workClaims(level, t);
        CavernRooms.owing(level, t).forEach((i, n) -> out.merge(i, n, Integer::sum));
        return out;
    }

    /** What the layout's works under way still owe the stores, by item, without the cavern room. */
    static Map<Item, Integer> workClaims(ServerLevel level, TownBuilds.Town t) {
        Map<Item, Integer> out = new HashMap<>();
        for (TownBuilds.Work w : t.works.values()) {
            if (w.policy.paused()) continue;
            TownBuilds.Site site = t.sites.get(w.site);
            if (site == null) continue;
            BuildWork.job(level, site, w).ifPresent(j -> BuildWork.owing(level, w, j).forEach((i, n) -> out.merge(i, n, Integer::sum)));
        }
        return out;
    }

    /** What the stores lack to pay for a stage, after {@code claims}, by item; empty when they can pay. */
    static Map<Item, Integer> lacking(ServerLevel level, VillageGrowth.Stage stage, Map<ResourceLocation, Long> stock, Map<Item, Integer> claims) {
        Map<Item, Integer> out = new HashMap<>();
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(stage.blueprint());
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(stage.variant()));
        Optional<Blueprint.Stage> st = v.flatMap(x -> x.stage(stage.stage()));
        if (st.isEmpty()) return out;
        Optional<StageSteps.Steps> steps = Fittings.steps(level, bp.get(), v.get(), st.get()); // fittings are paid for too (#2451)
        if (steps.isEmpty()) {
            out.put(net.minecraft.world.item.Items.BARRIER, 1); // a stage with no structure is never affordable
            return out;
        }
        return lacking(steps.get().cost(), stock, claims);
    }

    /** What the stores lack to pay {@code cost}, after {@code claims}, by item; empty when they can pay. */
    static Map<Item, Integer> lacking(Map<Item, Integer> cost, Map<ResourceLocation, Long> stock, Map<Item, Integer> claims) {
        Map<Item, Integer> out = new HashMap<>();
        cost.forEach((item, n) -> {
            long have = stock.getOrDefault(BuiltInRegistries.ITEM.getKey(item), 0L) - claims.getOrDefault(item, 0);
            if (have < n) out.put(item, (int) (n - Math.max(0, have)));
        });
        return out;
    }

    /**
     * What a town's growth waits on, by item: the pending project's lack plus what its works under way (a cavern room's
     * dressing among them, #2791) still owe and its stores don't hold. A hook for the errand lane (Asks, #2279) to ask for building goods; nothing here posts it.
     */
    public static Map<Item, Integer> wanted(ServerLevel level, UUID town, BlockPos hall) {
        return wanted(level, town, hall, false);
    }

    /** The subsets only diverge for work a paid unit cannot satisfy, such as a player plan at the same address. */
    public static Map<Item, Integer> funded(ServerLevel level, UUID town, BlockPos hall) {
        return wanted(level, town, hall, true);
    }

    private static Map<Item, Integer> wanted(ServerLevel level, UUID town, BlockPos hall, boolean board) {
        Optional<TownBuilds.Town> t = TownBuilds.get(level).existing(town);
        if (t.isEmpty()) return Map.of();
        Map<ResourceLocation, Long> stock = stores(level, t.get(), hall);
        Map<Item, Integer> claims = claims(level, t.get());
        Map<Item, Integer> out = new HashMap<>();
        claims.forEach((item, n) -> {
            long have = stock.getOrDefault(BuiltInRegistries.ITEM.getKey(item), 0L);
            if (have < n) out.merge(item, (int) (n - have), Integer::sum);
        });
        VillageGrowth.Pending p = t.get().growth.pending;
        if (p != null && !com.cybersicilian.exile_command.compat.CommonsBuilding.directed(level, town)) {
            VillageGrowth.Stage s = new VillageGrowth.Stage(p.blueprint(), p.variant(), p.stage(), 0, 0, java.util.Set.of(),
                    java.util.Set.of(), java.util.Set.of(), java.util.Set.of(), java.util.Set.of());
            lacking(level, s, stock, claims).forEach((item, n) -> out.merge(item, n, Integer::sum));
        }
        ConstructionSupply.outside(com.cybersicilian.exile_command.role.PlanBook.get(level), t.get()).forEach((item, foreign) -> {
            int shortBy = out.getOrDefault(item, 0);
            long physical = stock.getOrDefault(BuiltInRegistries.ITEM.getKey(item), 0L) - t.get().supply.count(item);
            int n = board ? Math.max(0, shortBy - foreign) : Math.max(shortBy, (int) Math.max(0, foreign - physical));
            if (n > 0) out.put(item, n);
            else out.remove(item);
        });
        out.remove(net.minecraft.world.item.Items.BARRIER);
        out.remove(net.minecraft.world.item.Items.AIR);
        return out;
    }
}
