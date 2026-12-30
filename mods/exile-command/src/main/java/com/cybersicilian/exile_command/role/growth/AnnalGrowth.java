package com.cybersicilian.exile_command.role.growth;

import com.cybersicilian.exile.rules.growth.VillageGrowth;
import com.cybersicilian.exile.rules.judge.Json;
import com.cybersicilian.exile.rules.sim.AnnalWire;
import com.cybersicilian.exile_command.compat.CommonsTowns;
import com.cybersicilian.exile_command.compat.CoreAnnal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import org.slf4j.Logger;

/**
 * Town growth away, decided in the simulation layer (#3353; Ian 2026-12-11: "make sure the offscreen development
 * happens in the simulation layer"). On a server running the save-local Annal adapter ({@link CoreAnnal}), once a
 * minute each dimension's towns go to Annal's building pack as one round:
 *
 * <ul>
 *   <li>a town in sight sends its store tally and its works (key: the site; plan: blueprint, variant and stage; how far
 *       each has gone; each work's step goods once a session), and the book takes them as they are;</li>
 *   <li>a town out of sight sends, every {@link AwayGrowth#CHOOSE_EVERY}, what it may build next, weighed by
 *       {@link VillageGrowth#options}, each with the goods of its steps; Annal lays the steps its time pays for, server-off
 *       time included, and plans the most wanted its stores cover.</li>
 * </ul>
 *
 * The answer gives, per town out of sight, the steps laid for each work since it was last seen. They become each
 * work's {@link TownBuilds.Work#due} (an upgrade Annal began starts its work here; a new building becomes the town's
 * {@link TownBuilds.Town#awayPick}), and {@link AwayGrowth#catchUp} sets them in the world when the hall loads. The Java
 * books ({@code owed}, {@code away}, {@code choose}) stand down while Annal decides; they remain for servers without it.
 */
final class AnnalGrowth {
    private static final Logger LOG = com.mojang.logging.LogUtils.getLogger();
    /** Steps a crew lays in a game day: the away books' minute rate over a day's twenty minutes. */
    static final int RATE = AwayGrowth.STEPS_PER_MINUTE * 20;
    /** The key of a new building, which has no site until its ground loads; Annal takes one at a time per town. */
    static final String NEW = "+";
    private static final ExecutorService OUT = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "exile-command-annal");
        t.setDaemon(true);
        return t;
    });
    /** Dimensions with a round out. */
    private static final Set<ResourceKey<Level>> BUSY = ConcurrentHashMap.newKeySet();
    /** Works whose step goods the book has had this session (by identity; server thread only). */
    private static final Set<TownBuilds.Work> SENT = Collections.newSetFromMap(new WeakHashMap<>());

    private AnnalGrowth() {
    }

    /** Whether Annal decides away growth on this server. */
    static boolean on() {
        return CoreAnnal.on();
    }

    /** A dimension's round, once a minute, after its towns' own pass (server thread). */
    static void round(ServerLevel level, TownBuilds book, long now) {
        if (now % AwayGrowth.AWAY_EVERY != 0) return;
        AnnalWire wire = CoreAnnal.wire().orElse(null);
        ResourceKey<Level> dim = level.dimension();
        if (wire == null || !BUSY.add(dim)) return;
        List<Object> towns = new ArrayList<>();
        Set<UUID> watched = new HashSet<>();
        for (CommonsTowns.View town : CommonsTowns.in(level)) {
            TownBuilds.Town t = book.existing(town.id()).orElse(null);
            if (t == null || t.seen < 0) continue; // never seen: founded when its chunk loads
            // Seen since the last round counts as seen: the book then drops the steps the hall's loading set in the
            // world, so a town in and out of sight between two rounds is never given them twice.
            boolean seen = level.isLoaded(town.hall()) || t.seen > now - AwayGrowth.AWAY_EVERY;
            Map<String, Object> r = new LinkedHashMap<>();
            r.put("id", town.id().toString());
            r.put("seen", seen);
            r.put("rate", RATE);
            layout(t).ifPresent(l -> r.put("most", Math.max(1, l.growth().maxConstructions())));
            if (seen) {
                watched.add(town.id());
                Map<String, Object> stores = new LinkedHashMap<>();
                t.tally.forEach((item, n) -> stores.put(item.toString(), n));
                r.put("stores", stores);
                r.put("works", works(level, t));
            } else if (now % AwayGrowth.CHOOSE_EVERY == 0) {
                r.put("candidates", candidates(level, t, town, now));
            }
            towns.add(r);
        }
        if (towns.isEmpty()) {
            BUSY.remove(dim);
            return;
        }
        Map<String, Object> ask = new LinkedHashMap<>();
        ask.put("time", now);
        ask.put("wall", System.currentTimeMillis());
        ask.put("towns", towns);
        String report = Json.write(ask);
        long previous = book.annalCheckpoint;
        MinecraftServer server = level.getServer();
        OUT.execute(() -> {
            try {
                Map<String, Object> answer = wire.building(previous, dim.location().toString(), report);
                server.execute(() -> {
                    try {
                        if (CoreAnnal.wire().orElse(null) == wire) take(book, answer, watched, now);
                        else SENT.clear();
                    } finally {
                        BUSY.remove(dim);
                    }
                });
            } catch (Throwable ex) { // anything, or the dimension's round stays out for good
                LOG.error("Annal building round failed in {} at checkpoint {}", dim.location(), previous, ex);
                server.execute(() -> {
                    SENT.clear(); // the book may lack what this round carried
                    BUSY.remove(dim);
                });
            }
        });
    }

    /** A town in sight's works, in order: key, plan, how far each has gone, and its steps' goods once a session. */
    private static List<Object> works(ServerLevel level, TownBuilds.Town t) {
        List<Object> out = new ArrayList<>();
        for (TownBuilds.Work w : t.queue()) {
            // The seen report replaces the active queue. Resend the recipe on resuming a held site.
            if (w.policy.paused()) {
                SENT.remove(w);
                continue;
            }
            TownBuilds.Site site = t.sites.get(w.site);
            Optional<BuildWork.Job> job = site == null ? Optional.empty() : BuildWork.job(level, site, w);
            if (job.isEmpty()) continue;
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", w.site);
            m.put("plan", plan(site.blueprint.toString(), site.variant, w.stage));
            m.put("cursor", w.cursor);
            if (SENT.add(w)) m.put("steps", goods(job.get().steps()));
            out.add(m);
        }
        return out;
    }

    /** What a town out of sight may build next, weighed, with each stage's step goods. */
    private static List<Object> candidates(ServerLevel level, TownBuilds.Town t, CommonsTowns.View town, long now) {
        if (com.cybersicilian.exile_command.compat.CommonsBuilding.directed(level, town.id())) return List.of();
        Optional<Blueprints.Layout> layout = layout(t);
        if (layout.isEmpty()) return List.of();
        Blueprints bps = Blueprints.INSTANCE;
        SplittableRandom rng = new SplittableRandom(now ^ town.id().getMostSignificantBits());
        List<Object> out = new ArrayList<>();
        for (VillageGrowth.Candidate c : VillageGrowth.options(t.growth, layout.get().growth(), bps.upTo(town.act()),
                t.buildings(), TownGrowth.needs(level, t, town), now, rng)) {
            if (c.upgrade() ? t.works.containsKey(c.building()) : t.awayPick != null) continue; // one work per key
            VillageGrowth.Stage s = c.stage();
            steps(level, s).ifPresent(goods -> {
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("key", c.upgrade() ? c.building() : NEW);
                m.put("plan", plan(s.blueprint(), s.variant(), s.stage()));
                m.put("want", c.weight());
                m.put("steps", goods);
                out.add(m);
            });
        }
        return out;
    }

    /** Takes in a round's answer (server thread). */
    private static void take(TownBuilds book, Map<String, Object> answer, Set<UUID> watched, long sentAt) {
        book.annalCheckpoint = num(answer.get("checkpoint"));
        book.setDirty();
        for (Object o : (List<?>) answer.get("towns")) {
            Map<?, ?> r = (Map<?, ?>) o;
            UUID id = UUID.fromString((String) r.get("id"));
            TownBuilds.Town t = book.existing(id).orElse(null);
            // A town in sight when asked, or since, is the world's: its builders go on there.
            if (t == null || watched.contains(id) || t.seen > sentAt) continue;
            for (Object wo : (List<?>) r.get("works")) {
                Map<?, ?> w = (Map<?, ?>) wo;
                String key = (String) w.get("key");
                String[] plan = ((String) w.get("plan")).split("\\|");
                if (plan.length != 3) continue;
                int stage = Integer.parseInt(plan[2]);
                int due = (int) Math.min(Integer.MAX_VALUE, num(w.get("due")));
                if (NEW.equals(key)) {
                    t.awayPick = new VillageGrowth.Pending(plan[0], plan[1], stage, null);
                    t.awayDue = due;
                    continue;
                }
                TownBuilds.Work work = t.works.get(key);
                if (work == null) {
                    TownBuilds.Site s = t.sites.get(key);
                    if (s == null || !s.complete || s.stage + 1 != stage) continue;
                    book.upgrade(t, s); // an upgrade Annal began while nobody was near
                    work = t.works.get(key);
                }
                if (work.stage != stage || work.policy.paused()) continue;
                work.due = due;
                SENT.remove(work); // Annal may raise it while away and forget its steps: send them again when seen
            }
        }
    }

    private static Optional<Blueprints.Layout> layout(TownBuilds.Town t) {
        return t.layout == null ? Optional.empty() : Blueprints.INSTANCE.layout(t.layout);
    }

    /** A stage's step goods in order, from its blueprint; empty when its structure is missing. */
    private static Optional<List<String>> steps(ServerLevel level, VillageGrowth.Stage stage) {
        Optional<Blueprint> bp = Blueprints.INSTANCE.get(stage.blueprint());
        Optional<Blueprint.Variant> v = bp.flatMap(b -> b.variant(stage.variant()));
        Optional<Blueprint.Stage> st = v.flatMap(x -> x.stage(stage.stage()));
        if (st.isEmpty()) return Optional.empty();
        return Fittings.steps(level, bp.get(), v.get(), st.get()).map(s -> goods(s.steps()));
    }

    /** Each step's good, "" for a step that takes nothing from the stores. */
    private static List<String> goods(List<StageSteps.Step> steps) {
        List<String> out = new ArrayList<>(steps.size());
        for (StageSteps.Step s : steps) {
            Item cost = s.cost();
            out.add(cost == Items.AIR ? "" : BuiltInRegistries.ITEM.getKey(cost).toString());
        }
        return out;
    }

    static String plan(String blueprint, String variant, int stage) {
        return blueprint + "|" + variant + "|" + stage;
    }

    private static long num(Object o) {
        return o instanceof Number n ? n.longValue() : 0;
    }
}
