package com.cybersicilian.exile.rules.alchemy;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;

/**
 * The cauldron map's state machine (Alchemy tab, "Brewing by hand: the cauldron map"). A marker starts at the
 * centre. Adding an ingredient appends its (ground) path to the end of the path queued from the marker; stirring
 * moves the marker along that path; a ladle of water pulls the marker (and the queued path) straight toward the
 * centre; a salt turns both around the centre; the bellows, pumped while the marker sits on a node, brew that node's
 * effect into the liquid, up to four effects reached in turn. Crossing a curdle patch spoils the brew to sludge.
 * The marker cannot leave the map: a stir that would carry it over the edge stops there until a ladle pulls it in.
 *
 * <p>The cauldron has depth (#1219): reagents move the marker up into the steam or down into the sediment, and nodes
 * and curdles are spheres. Position alone decides what brews (Ian, 1 Dec 2026): whichever reagents and ingredients
 * brought the marker there. Each node is a field, strongest at its centre; pumped where fields overlap, the bellows
 * brew every field there at its own (weaker) strength, so a brew between two nodes holds lesser versions of both.
 * Entering a curdle spoils any brew. A ladle pulls toward the centre in depth too; a salt turns about the vertical
 * axis, leaving depth alone. Depth past the map's range is clamped, so the marker rides along its ceiling or floor.
 *
 * <p>Everything is deterministic: {@link #replay} of {@link #steps()} on a fresh cauldron gives the same state.
 */
public final class AlchemyCauldron {
    private static final double EPS = 1e-9;

    private final AlchemyMap map;
    private final AlchemyConfig cfg;
    private final AlchemySkill.Brewer brewer;
    private Vec3 marker = Vec3.ZERO;
    /** Absolute map positions of the queued path's vertices, nearest first (depth unclamped, so legs still cancel). */
    private final Deque<Vec3> pending = new ArrayDeque<>();
    private final List<AlchemyStep> steps = new ArrayList<>();
    private final List<Landing> landings = new ArrayList<>();
    private final Set<String> elements = new LinkedHashSet<>();
    /** Every ingredient id added, in the order first added (a recipe card's ingredient list). */
    private final Set<String> held = new LinkedHashSet<>();
    private boolean sludge;
    /** The curdle patch Curdle Ward let this brew through, once entered (null until then). */
    private AlchemyMap.Curdle warded;
    private String heatingNode;
    private int heatProgress;

    /** One effect brewed into the liquid: where the marker sat on its node when the bellows finished it. */
    public record Landing(String nodeId, BrewKind kind, double accuracy, boolean deadCentre) {}

    public enum StirOutcome { MOVED, NO_PATH, AT_EDGE, SLUDGE }

    public enum HeatOutcome { NOTHING, HEATING, BREWED, FULL, SLUDGE }

    /**
     * One pump's outcome. {@code nodeId} is the strongest field's node; on {@code BREWED}, {@code blended} lists the
     * other fields brewed in with it, weaker (empty otherwise).
     */
    public record HeatResult(HeatOutcome outcome, String nodeId, int progress, List<String> blended) {
        public HeatResult {
            blended = List.copyOf(blended);
        }

        public HeatResult(HeatOutcome outcome, String nodeId, int progress) { this(outcome, nodeId, progress, List.of()); }
    }

    public AlchemyCauldron(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer) {
        this.map = map;
        this.cfg = cfg;
        this.brewer = brewer;
    }

    /** Rebuilds a cauldron from its steps. Unknown ingredients are skipped (a data pack may have dropped them). */
    public static AlchemyCauldron replay(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                         List<AlchemyStep> steps, Function<String, AlchemyIngredient> ingredients) {
        return replay(map, cfg, brewer, steps, ingredients, null);
    }

    /** During recovery of an old card, observe the physical path once to find catch boundaries. */
    static AlchemyCauldron replay(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                  List<AlchemyStep> steps, Function<String, AlchemyIngredient> ingredients,
                                  java.util.function.Consumer<Vec3> observe) {
        AlchemyCauldron c = new AlchemyCauldron(map, cfg, brewer);
        c.observe = observe;
        for (AlchemyStep s : steps) {
            switch (s) {
                case AlchemyStep.Add a -> {
                    AlchemyIngredient ing = ingredients.apply(a.ingredient());
                    if (ing != null) c.add(ing, a.grind());
                }
                case AlchemyStep.AddEssence ae -> {
                    AlchemyIngredient ing = ingredients.apply(ae.ingredient());
                    if (ing != null) c.addEssence(ing);
                }
                case AlchemyStep.Stir st -> c.stir(st.distance());
                case AlchemyStep.CounterStir cs -> c.counterStir(cs.distance());
                case AlchemyStep.Ladle l -> c.ladle();
                case AlchemyStep.Salt sa -> c.salt(sa.salt(), sa.degrees());
                case AlchemyStep.Heat h -> {
                    if (observe != null) observe.accept(c.marker);
                    c.heat();
                }
            }
        }
        c.observe = null;
        return c;
    }

    private java.util.function.Consumer<Vec3> observe;

    public AlchemyMap map() { return map; }

    public AlchemySkill.Brewer brewer() { return brewer; }

    public Vec3 marker() { return marker; }

    public List<Vec3> pendingPath() { return List.copyOf(pending); }

    public List<AlchemyStep> steps() { return Collections.unmodifiableList(steps); }

    public List<Landing> landings() { return Collections.unmodifiableList(landings); }

    public Set<String> elements() { return Collections.unmodifiableSet(elements); }

    /** Ingredient ids in the brew, in the order first added. */
    public Set<String> held() { return Collections.unmodifiableSet(held); }

    public boolean isSludge() { return sludge; }

    public String heatingNode() { return heatingNode; }

    public int heatProgress() { return heatProgress; }

    /** True once anything has been done: an untouched cauldron is just its base. */
    public boolean isEmpty() { return steps.isEmpty(); }

    /** The kind of brew this is becoming, from its first effect. */
    public Optional<BrewKind> kind() {
        if (sludge) return Optional.of(BrewKind.DRAUGHT);
        return landings.isEmpty() ? Optional.empty() : Optional.of(landings.get(0).kind());
    }

    // --- actions -------------------------------------------------------------------------------------------

    /** Adds a ground ingredient: its path is queued after the current one. Returns false on a spoiled brew. */
    public boolean add(AlchemyIngredient ing, double grind) {
        if (sludge) return false;
        double g = Math.max(0, Math.min(1, grind));
        Vec3 at = pending.isEmpty() ? marker : pending.peekLast();
        for (Vec3 leg : ing.path(g, cfg)) {
            at = at.plus(leg);
            pending.addLast(at);
        }
        if (ing.element() != null) elements.add(ing.element());
        held.add(ing.id());
        steps.add(new AlchemyStep.Add(ing.id(), g));
        return true;
    }

    /**
     * Adds a distilled essence ({@code alchemy.essences}, #1819): queues a single straight leg equal to the
     * ingredient's net displacement with zero side drift. Returns false on a spoiled brew.
     */
    public boolean addEssence(AlchemyIngredient ing) {
        if (sludge) return false;
        Vec3 at = pending.isEmpty() ? marker : pending.peekLast();
        Vec3 net = ing.end();
        if (net.length() > EPS) pending.addLast(at.plus(net));
        if (ing.element() != null) elements.add(ing.element());
        held.add(ing.id());
        steps.add(new AlchemyStep.AddEssence(ing.id()));
        return true;
    }

    /** One stroke of the paddle, at the brewer's stir step. */
    public StirOutcome stir() { return stir(brewer.stirStep(cfg)); }

    /** Moves the marker {@code distance} map units along the queued path. */
    public StirOutcome stir(double distance) {
        if (sludge) return StirOutcome.SLUDGE;
        if (pending.isEmpty() || distance <= 0) return StirOutcome.NO_PATH;
        steps.add(new AlchemyStep.Stir(distance));
        double left = distance;
        while (left > EPS && !pending.isEmpty()) {
            Vec3 vertex = pending.peekFirst();
            Vec3 target = vertex.atDepth(map.clampDepth(vertex.z()));   // ride the ceiling or floor to the vertex
            double d = marker.distance(target);
            boolean whole = d <= left + EPS;
            Vec3 to = whole ? target : marker.lerp(target, left / d);
            left = whole ? left - d : 0;
            StirOutcome moved = moveTo(to);
            if (moved != StirOutcome.MOVED) return moved;
            if (whole) pending.removeFirst();
        }
        return StirOutcome.MOVED;
    }

    /** One reverse stroke of the paddle ({@code alchemy.counter_stir}, #1819), at the brewer's stir step. */
    public StirOutcome counterStir() { return counterStir(brewer.stirStep(cfg)); }

    /** Moves the marker {@code distance} map units along the negated queued path legs without distorting remaining legs. */
    public StirOutcome counterStir(double distance) {
        if (sludge) return StirOutcome.SLUDGE;
        if (pending.isEmpty() || distance <= 0) return StirOutcome.NO_PATH;
        steps.add(new AlchemyStep.CounterStir(distance));
        double left = distance;
        while (left > EPS && !pending.isEmpty()) {
            Vec3 vertex = pending.peekFirst();
            Vec3 mirrored = marker.plus(marker.minus(vertex));
            Vec3 target = mirrored.atDepth(map.clampDepth(mirrored.z()));
            double d = marker.distance(target);
            if (d <= EPS) {
                pending.removeFirst();
                continue;
            }
            boolean whole = d <= left + EPS;
            Vec3 to = whole ? target : marker.lerp(target, left / d);
            left = whole ? left - d : 0;
            Vec3 before = marker;
            StirOutcome moved = moveTo(to);
            if (moved == StirOutcome.SLUDGE) return moved;
            shiftPending(marker.minus(before).scale(2.0));
            if (moved != StirOutcome.MOVED) return moved;
            if (whole) pending.removeFirst();
        }
        return StirOutcome.MOVED;
    }

    /** A ladle of water: the marker and its queued path move straight toward the centre, depth included. */
    public StirOutcome ladle() {
        if (sludge) return StirOutcome.SLUDGE;
        steps.add(new AlchemyStep.Ladle());
        double len = marker.length();
        if (len < EPS) return StirOutcome.NO_PATH;
        Vec3 delta = marker.scale(-Math.min(cfg.ladleStep(), len) / len);
        StirOutcome out = moveTo(marker.plus(delta));
        if (out == StirOutcome.SLUDGE) return out;
        shiftPending(delta);
        return StirOutcome.MOVED;
    }

    /** A pinch of salt turns the marker and its path clockwise about the vertical axis by {@code degrees}. */
    public StirOutcome salt(String saltId, double degrees) {
        if (sludge) return StirOutcome.SLUDGE;
        steps.add(new AlchemyStep.Salt(saltId, degrees));
        int n = Math.max(1, cfg.saltSamples());
        Vec3 start = marker;
        Vec3 prev = start;
        for (int i = 1; i <= n; i++) {
            Vec3 p = start.rotate(degrees * i / n);
            double t = curdleHit(prev, p);
            if (t >= 0) {
                marker = prev.lerp(p, t);
                spoil();
                return StirOutcome.SLUDGE;
            }
            resetHeatOutside(p);
            prev = p;
        }
        marker = start.rotate(degrees);
        Deque<Vec3> turned = new ArrayDeque<>();
        for (Vec3 p : pending) turned.addLast(p.rotate(degrees));
        pending.clear();
        pending.addAll(turned);
        return StirOutcome.MOVED;
    }

    /** Where a salt would turn the marker (the Steersman perks' preview). */
    public Vec3 previewSalt(double degrees) { return marker.rotate(degrees); }

    /**
     * One pump of the bellows. In a node's field (one this brew may take: same kind as its first effect, not brewed
     * yet), heat builds on the strongest field; after enough pumps its effect is brewed in, and with it every other
     * field at the marker whose strength reaches the blend floor, strongest first, while the brew has room. Each effect
     * is graded by its own field's strength there, so a blend's effects are weaker. Leaving the strongest field, or
     * pumping outside every field, loses the heat built so far.
     */
    public HeatResult heat() {
        if (sludge) return new HeatResult(HeatOutcome.SLUDGE, null, 0);
        steps.add(new AlchemyStep.Heat());
        Optional<AlchemyMap.Node> caught = catching();
        if (caught.isEmpty()) {
            heatingNode = null;
            heatProgress = 0;
            return new HeatResult(HeatOutcome.NOTHING, null, 0);
        }
        AlchemyMap.Node node = caught.get();
        if (landings.size() >= brewer.maxEffects(cfg)) return new HeatResult(HeatOutcome.FULL, node.id(), 0);
        if (node.id().equals(heatingNode)) heatProgress++;
        else {
            heatingNode = node.id();
            heatProgress = 1;
        }
        if (heatProgress < cfg.heatPumps()) return new HeatResult(HeatOutcome.HEATING, node.id(), heatProgress);
        List<String> blended = new ArrayList<>();
        for (AlchemyMap.Node n : fields()) {
            if (landings.size() >= brewer.maxEffects(cfg)) break;
            if (n != node && n.strength(marker, brewer.catchMultiplier()) < cfg.blendFloor()) continue;
            double d = marker.distance(n.pos());
            boolean centre = d <= cfg.deadCentre() * n.catchRadius();
            double accuracy = centre && brewer.wideCentre() ? 1 : Math.max(0, Math.min(1, 1 - d / n.catchRadius()));
            landings.add(new Landing(n.id(), n.kind(), accuracy, centre));
            if (n != node) blended.add(n.id());
        }
        heatingNode = null;
        heatProgress = 0;
        return new HeatResult(HeatOutcome.BREWED, node.id(), cfg.heatPumps(), blended);
    }

    /** The strongest field the bellows would heat now, if any. */
    public Optional<AlchemyMap.Node> catching() {
        List<AlchemyMap.Node> f = fields();
        return f.isEmpty() ? Optional.empty() : Optional.of(f.get(0));
    }

    /**
     * The fields this brew may take at the marker, strongest first (ties by id): same kind as the brew (or, before its
     * first effect, as the strongest field), not brewed yet, and covering the marker at the brewer's catch multiplier.
     * None until an ingredient is in: the bare base brews nothing, wherever the marker sits (Ian, 2026-12-03).
     */
    public List<AlchemyMap.Node> fields() {
        if (held.isEmpty()) return List.of();
        double mult = brewer.catchMultiplier();
        List<AlchemyMap.Node> out = new ArrayList<>();
        for (AlchemyMap.Node n : map.nodes()) if (n.covers(marker, mult) && !brewed(n.id())) out.add(n);
        out.sort(java.util.Comparator.comparingDouble((AlchemyMap.Node n) -> -n.strength(marker, mult))
                .thenComparing(AlchemyMap.Node::id));
        BrewKind k = kind().orElse(out.isEmpty() ? null : out.get(0).kind());
        out.removeIf(n -> n.kind() != k);
        return out;
    }

    public boolean brewed(String nodeId) {
        for (Landing l : landings) if (l.nodeId().equals(nodeId)) return true;
        return false;
    }

    /** The finished brew, or empty while nothing has been brewed in (plain base). A spoiled brew is sludge. */
    public Optional<AlchemyBrew> result() {
        if (sludge) return Optional.of(AlchemyBrew.sludge(map.id()));
        if (landings.isEmpty()) return Optional.empty();
        List<AlchemyBrew.Effect> effects = new ArrayList<>();
        boolean masterwork = false;
        for (Landing l : landings) {
            effects.add(new AlchemyBrew.Effect(l.nodeId(), AlchemyPotency.grade(brewer.gradeAccuracy(l.accuracy()), brewer.level(), 0, cfg),
                    l.accuracy()));
            masterwork |= l.deadCentre() && AlchemySkill.canMasterwork(brewer.level());
        }
        return Optional.of(new AlchemyBrew(map.id(), landings.get(0).kind(), effects, false, masterwork, brewer.lasting(effects.size())));
    }

    // --- movement ------------------------------------------------------------------------------------------

    /**
     * Moves the marker straight to {@code to} (its depth clamped to the map's), stopping at the map edge or spoiling on
     * a curdle patch that spoils this brew.
     */
    private StirOutcome moveTo(Vec3 target) {
        Vec3 to = target.atDepth(map.clampDepth(target.z()));
        Vec3 end = to;
        boolean edge = false;
        double reach = map.outerRadius();
        if (to.flat().length() > reach + EPS) {
            double t = exitShare(marker, to, reach);
            end = marker.lerp(to, t);
            edge = true;
        }
        double hit = curdleHit(marker, end);
        if (hit >= 0) {
            marker = marker.lerp(end, hit);
            spoil();
            return StirOutcome.SLUDGE;
        }
        marker = end;
        resetHeatOutside(marker);
        return edge ? StirOutcome.AT_EDGE : StirOutcome.MOVED;
    }

    /**
     * The earliest entry along a to b into a curdle patch that spoils this brew, as a share, or -1. With Curdle Ward the
     * first patch the brew enters is warded: it passes through that patch, in and out, for the rest of the brew.
     */
    private double curdleHit(Vec3 a, Vec3 b) {
        while (true) {
            double best = -1;
            AlchemyMap.Curdle first = null;
            for (AlchemyMap.Curdle c : map.curdles()) {
                if (c.equals(warded)) continue;
                double t = c.firstHit(a, b);
                if (t >= 0 && (best < 0 || t < best)) {
                    best = t;
                    first = c;
                }
            }
            if (first == null || !brewer.curdleWard() || warded != null) return best;
            warded = first;   // the ward takes this patch; look again past it
        }
    }

    private void resetHeatOutside(Vec3 position) {
        if (observe != null) observe.accept(position);
        if (heatingNode != null && map.node(heatingNode)
                .filter(n -> n.pos().distance(position) <= n.catchRadius() * brewer.catchMultiplier()).isEmpty()) {
            heatingNode = null;
            heatProgress = 0;
        }
    }

    /** Share of a to b at which the segment leaves the column of radius r across the plan (a inside it). */
    private static double exitShare(Vec3 a3, Vec3 b3, double r) {
        Vec2 a = a3.flat(), d = b3.flat().minus(a);
        double qa = d.dot(d), qb = 2 * a.dot(d), qc = a.dot(a) - r * r;
        if (qa < EPS) return 0;
        double disc = Math.max(0, qb * qb - 4 * qa * qc);
        double t = (-qb + Math.sqrt(disc)) / (2 * qa);
        return Math.max(0, Math.min(1, t));
    }

    private void shiftPending(Vec3 delta) {
        Deque<Vec3> moved = new ArrayDeque<>();
        for (Vec3 p : pending) moved.addLast(p.plus(delta));
        pending.clear();
        pending.addAll(moved);
    }

    private void spoil() {
        sludge = true;
        pending.clear();
        heatingNode = null;
        heatProgress = 0;
    }
}
