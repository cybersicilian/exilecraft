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
 * effect into the liquid, up to three effects reached in turn. Crossing a curdle patch spoils the brew to sludge.
 * The marker cannot leave the map: a stir that would carry it over the edge stops there until a ladle pulls it in.
 *
 * <p>Everything is deterministic: {@link #replay} of {@link #steps()} on a fresh cauldron gives the same state.
 */
public final class AlchemyCauldron {
    private static final double EPS = 1e-9;

    private final AlchemyMap map;
    private final AlchemyConfig cfg;
    private final AlchemySkill.Brewer brewer;
    private Vec2 marker = Vec2.ZERO;
    /** Absolute map positions of the queued path's vertices, nearest first. */
    private final Deque<Vec2> pending = new ArrayDeque<>();
    private final List<AlchemyStep> steps = new ArrayList<>();
    private final List<Landing> landings = new ArrayList<>();
    private final Set<String> elements = new LinkedHashSet<>();
    private boolean sludge;
    private String heatingNode;
    private int heatProgress;

    /** One effect brewed into the liquid: where the marker sat on its node when the bellows finished it. */
    public record Landing(String nodeId, BrewKind kind, double accuracy, boolean deadCentre) {}

    public enum StirOutcome { MOVED, NO_PATH, AT_EDGE, SLUDGE }

    public enum HeatOutcome { NOTHING, HEATING, BREWED, FULL, SLUDGE }

    public record HeatResult(HeatOutcome outcome, String nodeId, int progress) {}

    public AlchemyCauldron(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer) {
        this.map = map;
        this.cfg = cfg;
        this.brewer = brewer;
    }

    /** Rebuilds a cauldron from its steps. Unknown ingredients are skipped (a data pack may have dropped them). */
    public static AlchemyCauldron replay(AlchemyMap map, AlchemyConfig cfg, AlchemySkill.Brewer brewer,
                                         List<AlchemyStep> steps, Function<String, AlchemyIngredient> ingredients) {
        AlchemyCauldron c = new AlchemyCauldron(map, cfg, brewer);
        for (AlchemyStep s : steps) {
            switch (s) {
                case AlchemyStep.Add a -> {
                    AlchemyIngredient ing = ingredients.apply(a.ingredient());
                    if (ing != null) c.add(ing, a.grind());
                }
                case AlchemyStep.Stir st -> c.stir(st.distance());
                case AlchemyStep.Ladle l -> c.ladle();
                case AlchemyStep.Salt sa -> c.salt(sa.salt(), sa.degrees());
                case AlchemyStep.Heat h -> c.heat();
            }
        }
        return c;
    }

    public AlchemyMap map() { return map; }

    public AlchemySkill.Brewer brewer() { return brewer; }

    public Vec2 marker() { return marker; }

    public List<Vec2> pendingPath() { return List.copyOf(pending); }

    public List<AlchemyStep> steps() { return Collections.unmodifiableList(steps); }

    public List<Landing> landings() { return Collections.unmodifiableList(landings); }

    public Set<String> elements() { return Collections.unmodifiableSet(elements); }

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
        Vec2 at = pending.isEmpty() ? marker : pending.peekLast();
        for (Vec2 leg : ing.path(g, cfg)) {
            at = at.plus(leg);
            pending.addLast(at);
        }
        if (ing.element() != null) elements.add(ing.element());
        steps.add(new AlchemyStep.Add(ing.id(), g));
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
            Vec2 target = pending.peekFirst();
            double d = marker.distance(target);
            boolean whole = d <= left + EPS;
            Vec2 to = whole ? target : marker.lerp(target, left / d);
            left = whole ? left - d : 0;
            StirOutcome moved = moveTo(to);
            if (moved != StirOutcome.MOVED) return moved;
            if (whole) pending.removeFirst();
        }
        return StirOutcome.MOVED;
    }

    /** A ladle of water: the marker and its queued path move straight toward the centre. */
    public StirOutcome ladle() {
        if (sludge) return StirOutcome.SLUDGE;
        steps.add(new AlchemyStep.Ladle());
        double len = marker.length();
        if (len < EPS) return StirOutcome.NO_PATH;
        Vec2 delta = marker.scale(-Math.min(cfg.ladleStep(), len) / len);
        StirOutcome out = moveTo(marker.plus(delta));
        if (out == StirOutcome.SLUDGE) return out;
        shiftPending(delta);
        return StirOutcome.MOVED;
    }

    /** A pinch of salt turns the marker and its path clockwise around the centre by {@code degrees}. */
    public StirOutcome salt(String saltId, double degrees) {
        if (sludge) return StirOutcome.SLUDGE;
        steps.add(new AlchemyStep.Salt(saltId, degrees));
        int n = Math.max(1, cfg.saltSamples());
        Vec2 start = marker;
        Vec2 prev = start;
        for (int i = 1; i <= n; i++) {
            Vec2 p = start.rotate(degrees * i / n);
            double t = map.firstCurdleHit(prev, p);
            if (t >= 0) {
                marker = prev.lerp(p, t);
                spoil();
                return StirOutcome.SLUDGE;
            }
            resetHeatOutside(p);
            prev = p;
        }
        marker = start.rotate(degrees);
        Deque<Vec2> turned = new ArrayDeque<>();
        for (Vec2 p : pending) turned.addLast(p.rotate(degrees));
        pending.clear();
        pending.addAll(turned);
        return StirOutcome.MOVED;
    }

    /** Where a salt would turn the marker (the Steersman perks' preview). */
    public Vec2 previewSalt(double degrees) { return marker.rotate(degrees); }

    /**
     * One pump of the bellows. On a node that catches the marker (and that this brew may take: same kind as its
     * first effect, not brewed yet, its element's reagent added), heat builds; after enough pumps the node's effect
     * is brewed in. Leaving the node, or pumping off any node, loses the heat built so far.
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
        double d = marker.distance(node.pos());
        double accuracy = Math.max(0, Math.min(1, 1 - d / node.catchRadius()));
        landings.add(new Landing(node.id(), node.kind(), accuracy, d <= cfg.deadCentre() * node.catchRadius()));
        heatingNode = null;
        heatProgress = 0;
        return new HeatResult(HeatOutcome.BREWED, node.id(), cfg.heatPumps());
    }

    /** The node the bellows would heat now, if any. */
    public Optional<AlchemyMap.Node> catching() {
        double mult = brewer.catchMultiplier();
        Optional<BrewKind> kind = kind();
        for (AlchemyMap.Node n : map.nodesByDistance(marker)) {
            // Nodes are sorted by centre distance, not by their independently sized catch radii.
            if (n.pos().distance(marker) > n.catchRadius() * mult) continue;
            if (kind.isPresent() && kind.get() != n.kind()) continue;
            if (n.element() != null && !elements.contains(n.element())) continue;
            if (brewed(n.id())) continue;
            return Optional.of(n);
        }
        return Optional.empty();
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
        return Optional.of(new AlchemyBrew(map.id(), landings.get(0).kind(), effects, false, masterwork, brewer.lasting()));
    }

    // --- movement ------------------------------------------------------------------------------------------

    /** Moves the marker straight to {@code to}, stopping at the map edge or spoiling on a curdle patch. */
    private StirOutcome moveTo(Vec2 to) {
        Vec2 end = to;
        boolean edge = false;
        double reach = map.outerRadius();
        if (to.length() > reach + EPS) {
            double t = exitShare(marker, to, reach);
            end = marker.lerp(to, t);
            edge = true;
        }
        double hit = map.firstCurdleHit(marker, end);
        if (hit >= 0) {
            marker = marker.lerp(end, hit);
            spoil();
            return StirOutcome.SLUDGE;
        }
        marker = end;
        resetHeatOutside(marker);
        return edge ? StirOutcome.AT_EDGE : StirOutcome.MOVED;
    }

    private void resetHeatOutside(Vec2 position) {
        if (heatingNode != null && map.node(heatingNode)
                .filter(n -> n.pos().distance(position) <= n.catchRadius() * brewer.catchMultiplier()).isEmpty()) {
            heatingNode = null;
            heatProgress = 0;
        }
    }

    /** Share of a to b at which the segment leaves the circle of radius r (a inside it). */
    private static double exitShare(Vec2 a, Vec2 b, double r) {
        Vec2 d = b.minus(a);
        double qa = d.dot(d), qb = 2 * a.dot(d), qc = a.dot(a) - r * r;
        if (qa < EPS) return 0;
        double disc = Math.max(0, qb * qb - 4 * qa * qc);
        double t = (-qb + Math.sqrt(disc)) / (2 * qa);
        return Math.max(0, Math.min(1, t));
    }

    private void shiftPending(Vec2 delta) {
        Deque<Vec2> moved = new ArrayDeque<>();
        for (Vec2 p : pending) moved.addLast(p.plus(delta));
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
