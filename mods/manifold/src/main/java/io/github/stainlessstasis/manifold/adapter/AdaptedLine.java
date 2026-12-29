package io.github.stainlessstasis.manifold.adapter;

import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.rules.LineReplay;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The edges that serve one foreign line, as one component on the factory clock (#1144). While the foreign mod runs
 * at any of its edges it does nothing: the mod moves the items, fluid and FE itself and the edges count them. Once it
 * runs at none, it replays the edges' frozen records through {@link LineReplay}, input-limited, against the engine's
 * containers, tanks and FE stores, so it stops when inputs run dry as any measured component does. It never touches
 * the foreign block entities and emits no pollution (the foreign line's own is unknown).
 */
public final class AdaptedLine implements Steppable {
    /** One end of the line: an edge and what crosses it there. */
    record Tap(ForeignEdge member, Flow flow) {
        GlobalPos edge() { return member.pos(); }
        Flow.Kind kind() { return flow.kind(); }
        ResourceLocation resource() { return flow.resource(); }
        double remainder() { return member.remainder(flow); }
        void remember(double fraction) { member.remember(flow, fraction); }
    }

    private final ForeignLines owner;
    private final List<ForeignEdge> members;
    private final List<GlobalPos> anchors;
    private boolean replaying;
    private int builtVersion = -1;
    private List<Tap> inputs = List.of();
    private List<Tap> outputs = List.of();
    private @Nullable LineReplay replay;

    AdaptedLine(ForeignLines owner, List<ForeignEdge> members) {
        this.owner = owner;
        this.members = List.copyOf(members);
        List<GlobalPos> positions = new ArrayList<>(members.size());
        for (ForeignEdge member : members) positions.add(member.pos());
        this.anchors = List.copyOf(positions);
    }

    /** The edges' positions: the clock's anchors. */
    public List<GlobalPos> anchors() { return anchors; }
    List<ForeignEdge> members() { return members; }

    /** Whether the foreign mod has stopped at every edge, so the line is the engine's to run. */
    public boolean isReplaying() { return replaying; }

    /** Whether the frozen records describe a line that may replay ({@link LineReplay#adaptable}). */
    public boolean isAdapted() {
        rebuildIfStale();
        return replay != null;
    }

    void refreshReplaying() {
        boolean stopped = true;
        for (ForeignEdge member : members) stopped &= !member.running();
        replaying = stopped;
    }

    @Override
    public void step(long currentTick, int dt) {
        if (!replaying) return;
        rebuildIfStale();
        if (replay != null && replay.step(dt, engine) > 0) owner.saveNeeded();
    }

    /** Only copy partial inputs and products at a save, regroup or measurement change. */
    void checkpoint() {
        if (replay == null) return;
        LineReplay.Remainders state = replay.remainders();
        double[] stock = state.stock(), credit = state.credit();
        for (int i = 0; i < stock.length; i++) inputs.get(i).remember(stock[i]);
        for (int i = 0; i < credit.length; i++) outputs.get(i).remember(credit[i]);
    }

    private void rebuildIfStale() {
        if (builtVersion == owner.version()) return;
        checkpoint();
        builtVersion = owner.version();
        Map<Tap, Double> takes = new LinkedHashMap<>(), gives = new LinkedHashMap<>();
        for (ForeignEdge member : members) {
            member.record().forEach((flow, rate) -> (flow.intoEngine() ? gives : takes)
                    .merge(new Tap(member, flow), rate, Double::sum));
        }
        inputs = List.copyOf(takes.keySet());
        outputs = List.copyOf(gives.keySet());
        double[] takesPerTick = rates(takes), givesPerTick = rates(gives);
        boolean[] matterIn = matter(inputs), matterOut = matter(outputs);
        replay = LineReplay.adaptable(takesPerTick, givesPerTick, matterOut)
                ? new LineReplay(takesPerTick, matterIn, givesPerTick, matterOut) : null;
        if (replay != null) replay.restore(new LineReplay.Remainders(
                inputs.stream().mapToDouble(Tap::remainder).toArray(),
                outputs.stream().mapToDouble(Tap::remainder).toArray()));
    }

    private static double[] rates(Map<Tap, Double> flows) {
        return flows.values().stream().mapToDouble(Double::doubleValue).toArray();
    }

    /** Items and fluid move whole (items, mB) and never come from nothing; FE is continuous. */
    private static boolean[] matter(List<Tap> taps) {
        boolean[] matter = new boolean[taps.size()];
        for (int i = 0; i < matter.length; i++) matter[i] = taps.get(i).kind().matter();
        return matter;
    }

    /** The engine side: each tap's store ({@link EdgeStore}), looked up per call so a removed block reads as empty. */
    private final LineReplay.Engine engine = new LineReplay.Engine() {
        @Override
        public double available(int input) {
            Tap tap = inputs.get(input);
            EdgeStore store = owner.storeAt(tap.edge(), tap.kind());
            return store == null ? 0 : store.available(tap.resource());
        }

        @Override
        public void take(int input, double amount) {
            Tap tap = inputs.get(input);
            EdgeStore store = owner.storeAt(tap.edge(), tap.kind());
            if (store != null) store.withdraw(tap.resource(), amount);
        }

        @Override
        public double room(int output) {
            Tap tap = outputs.get(output);
            EdgeStore store = owner.storeAt(tap.edge(), tap.kind());
            return store == null ? 0 : store.room(tap.resource());
        }

        @Override
        public void give(int output, double amount) {
            Tap tap = outputs.get(output);
            EdgeStore store = owner.storeAt(tap.edge(), tap.kind());
            if (store != null) store.deposit(tap.resource(), amount);
        }
    };
}
