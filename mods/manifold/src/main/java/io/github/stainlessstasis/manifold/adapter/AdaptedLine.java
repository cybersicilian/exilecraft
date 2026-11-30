package io.github.stainlessstasis.manifold.adapter;

import io.github.stainlessstasis.manifold.factory_component.Steppable;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_power.GridEnergyBuffer;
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
 * at any of its edges it does nothing: the mod moves the items and FE itself and the edges count them. Once it runs at
 * none, it replays the edges' frozen records through {@link LineReplay}, input-limited, against the engine's
 * containers and FE stores, so it stops when inputs run dry as any measured component does. It never touches the
 * foreign block entities and emits no pollution (the foreign line's own is unknown).
 */
public final class AdaptedLine implements Steppable {
    /** One end of the line: an edge and what crosses it there. */
    record Tap(GlobalPos edge, ResourceLocation resource) {
        boolean isEnergy() { return Flow.FE.equals(resource); }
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

    private void rebuildIfStale() {
        if (builtVersion == owner.version()) return;
        builtVersion = owner.version();
        Map<Tap, Double> takes = new LinkedHashMap<>(), gives = new LinkedHashMap<>();
        for (ForeignEdge member : members) {
            member.record().forEach((flow, rate) ->
                    (flow.intoEngine() ? gives : takes).merge(new Tap(member.pos(), flow.resource()), rate, Double::sum));
        }
        inputs = List.copyOf(takes.keySet());
        outputs = List.copyOf(gives.keySet());
        double[] takesPerTick = rates(takes), givesPerTick = rates(gives);
        boolean[] wholeIn = whole(inputs), wholeOut = whole(outputs);
        replay = LineReplay.adaptable(takesPerTick, givesPerTick, wholeOut)
                ? new LineReplay(takesPerTick, wholeIn, givesPerTick, wholeOut) : null;
    }

    private static double[] rates(Map<Tap, Double> flows) {
        return flows.values().stream().mapToDouble(Double::doubleValue).toArray();
    }

    private static boolean[] whole(List<Tap> taps) {
        boolean[] whole = new boolean[taps.size()];
        for (int i = 0; i < whole.length; i++) whole[i] = !taps.get(i).isEnergy();
        return whole;
    }

    /** The engine side: the edges' containers (items) and FE stores, read and written directly, never via the edge. */
    private final LineReplay.Engine engine = new LineReplay.Engine() {
        @Override
        public double available(int input) {
            Tap tap = inputs.get(input);
            if (tap.isEnergy()) {
                GridEnergyBuffer store = owner.energyAt(tap.edge());
                return store == null ? 0 : store.storedFe();
            }
            Container container = owner.containerAt(tap.edge());
            return container == null ? 0 : container.countOf(tap.resource());
        }

        @Override
        public void take(int input, double amount) {
            Tap tap = inputs.get(input);
            if (tap.isEnergy()) {
                GridEnergyBuffer store = owner.energyAt(tap.edge());
                if (store != null) store.setStoredFe(store.storedFe() - amount);
                return;
            }
            Container container = owner.containerAt(tap.edge());
            if (container != null) container.take(tap.resource(), (int) amount);
        }

        @Override
        public double room(int output) {
            Tap tap = outputs.get(output);
            if (tap.isEnergy()) {
                GridEnergyBuffer store = owner.energyAt(tap.edge());
                return store == null ? 0 : store.capacityFe() - store.storedFe();
            }
            Container container = owner.containerAt(tap.edge());
            return container == null ? 0 : container.roomFor(tap.resource());
        }

        @Override
        public void give(int output, double amount) {
            Tap tap = outputs.get(output);
            if (tap.isEnergy()) {
                GridEnergyBuffer store = owner.energyAt(tap.edge());
                if (store != null) store.setStoredFe(store.storedFe() + amount);
                return;
            }
            Container container = owner.containerAt(tap.edge());
            if (container != null) container.put(tap.resource(), (int) amount);
        }
    };
}
