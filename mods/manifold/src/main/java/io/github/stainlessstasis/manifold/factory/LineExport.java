package io.github.stainlessstasis.manifold.factory;

import io.github.stainlessstasis.manifold.factory_component.belt.BeltLane;
import io.github.stainlessstasis.manifold.factory_component.consumer.Consumer;
import io.github.stainlessstasis.manifold.factory_component.container.Container;
import io.github.stainlessstasis.manifold.factory_component.container.ContainerTank;
import io.github.stainlessstasis.manifold.factory_component.generator.Generator;
import io.github.stainlessstasis.manifold.factory_component.machine.Machine;
import io.github.stainlessstasis.manifold.factory_component.merger.Merger;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.factory_component.splitter.Splitter;
import io.github.stainlessstasis.manifold.factory_power.network.PowerGrid;
import io.github.stainlessstasis.manifold.factory_power.network.PowerNetwork;
import io.github.stainlessstasis.manifold.recipe.RecipeIngredient;
import io.github.stainlessstasis.manifold.rules.FactoryLine;
import io.github.stainlessstasis.manifold.rules.FactoryLine.Flow;
import io.github.stainlessstasis.manifold.rules.FactoryLine.Stage;
import io.github.stainlessstasis.manifold.rules.FactoryLine.Store;
import io.github.stainlessstasis.manifold.rules.PowerUnits;
import net.minecraft.core.GlobalPos;
import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;

/**
 * A network's connected lines as {@link FactoryLine}s (#2214, #1757): what each component holds becomes stores, and
 * what each moves a tick, from its own settings, becomes stages. A producer makes one item per {@code interval}; a
 * machine crafts its recipe per {@code durationTicks}; a lane carries {@code speed / minGap} items a tick; producers,
 * containers, mergers and machine outputs hand one item a tick; a consumer takes one per {@code processTime + 1}; a
 * burner burns one fuel item per its burn time for {@code powerRate} watts. Each line's grid is one energy store:
 * consumers draw their demand from it, the surplus spills (a burner burns whether or not anyone draws), and burners
 * refill it. A scheduled recipe carries its paid bill and remaining ticks. Burners and
 * measured transport keep fractional rates. Manifold lane positions, splitter round robin
 * and partial grid satisfaction remain approximations.
 */
final class LineExport {
    private static final String ENERGY = "energy (J)";
    private static final String GROUND = "ground";
    private static final double BOTTOMLESS = 1e12;

    /** The network's components and links, as the exporter reads them. */
    record View(Map<GlobalPos, Producer> producers, Map<GlobalPos, Machine> machines, Map<GlobalPos, Container> containers,
                Map<GlobalPos, Consumer> consumers, Map<GlobalPos, Splitter> splitters, Map<GlobalPos, Merger> mergers,
                Map<GlobalPos, Generator> generators, LaneManager lanes, PowerGrid grid,
                Function<Object, List<Object>> outputsOf, Function<GlobalPos, Object> resolve,
                Map<GlobalPos, List<GlobalPos>> machineOut, Function<GlobalPos, ContainerTank> tanks) {}

    /** A container tank's store id prefix (#3366); its good is {@link LineBelts#FLUID} and the fluid's id. */
    static final String TANK = "tank:";
    private static final String FLUID = LineBelts.FLUID;

    private LineExport() {}

    /**
     * Every line, its nodes in {@code order} (downstream first) grouped by {@code lineOf}; lines on one power network
     * go together, since they share its energy.
     */
    static List<FactoryLine> export(View v, List<Object> order, Map<Object, Integer> lineOf, long time) {
        List<FactoryLine> lines = new ArrayList<>();
        for (List<Object> nodes : groups(v, order, lineOf).values()) lines.add(new Builder(v, nodes, time).build());
        return lines;
    }

    /** One line's data now. */
    static FactoryLine exportLine(View v, List<Object> nodes, long time) {
        return new Builder(v, nodes, time).build();
    }

    /**
     * The stores of an exported {@code line} at its own {@code places}, for the belts that touch it ({@link LineBelts},
     * #2400): a store the line has is found by its id, one it lacks (a good the container holds none of yet) is added.
     * A place that is not the line's gives none.
     */
    static LineBelts.Stores stores(View v, FactoryLine line, List<GlobalPos> places) {
        Builder b = new Builder(v, line);
        Set<GlobalPos> own = new LinkedHashSet<>(places);
        return new LineBelts.Stores() {
            @Override public @Nullable Integer from(GlobalPos place, ResourceLocation good) {
                return own.contains(place) ? b.output(place, good) : null;
            }

            @Override public @Nullable Integer to(GlobalPos place, ResourceLocation good) {
                return own.contains(place) ? b.input(place, good) : null;
            }

            @Override public @Nullable Integer energy(GlobalPos place) {
                return own.contains(place) ? b.energy(place) : null;
            }

            @Override public @Nullable ResourceLocation good(GlobalPos place) {
                return own.contains(place) ? b.goodOut(place) : null;
            }

            @Override public @Nullable Integer fromFluid(GlobalPos place, ResourceLocation fluid) {
                return own.contains(place) ? b.tank(place, fluid, true) : null;
            }

            @Override public @Nullable Integer toFluid(GlobalPos place, ResourceLocation fluid) {
                return own.contains(place) ? b.tank(place, fluid, false) : null;
            }
        };
    }

    /** Each line's nodes (downstream first) by the line's id, lines on one power network together. */
    static Map<String, List<Object>> groups(View v, List<Object> order, Map<Object, Integer> lineOf) {
        Map<Object, Integer> merged = new LinkedHashMap<>();
        Map<UUID, Integer> byNet = new LinkedHashMap<>();
        Map<Integer, Integer> alias = new LinkedHashMap<>();
        for (Object node : order) {
            int line = lineOf.getOrDefault(node, -1);
            PowerNetwork net = node instanceof GlobalPos p ? v.grid().networkOf(p) : null;
            if (net != null) {
                int first = byNet.computeIfAbsent(net.getId(), k -> line);
                if (first != line) alias.put(line, alias.getOrDefault(first, first));
            }
        }
        for (Object node : order) {
            int line = lineOf.getOrDefault(node, -1);
            merged.put(node, alias.getOrDefault(line, line));
        }
        Map<Integer, List<Object>> groups = new LinkedHashMap<>();
        for (Object node : order) groups.computeIfAbsent(merged.get(node), k -> new ArrayList<>()).add(node);
        Map<String, List<Object>> byId = new LinkedHashMap<>();
        for (List<Object> nodes : groups.values()) byId.put(lineId(nodes), nodes);
        return byId;
    }

    /** A line's id: the least of its nodes' places, stable while the line keeps its pieces. */
    static String lineId(List<Object> nodes) {
        return nodes.stream().map(n -> n instanceof GlobalPos p ? where(p) : "lane:" + n).min(Comparator.naturalOrder()).orElse("empty");
    }

    /** Validate the entire hand-back before a single stock slot or scheduler is touched. */
    static boolean compatible(View v, List<Object> nodes, FactoryLine line) {
        var machines = new LinkedHashMap<String, Machine>();
        for (Object node : nodes) if (node instanceof GlobalPos pos && v.machines().containsKey(pos))
            machines.put(where(pos), v.machines().get(pos));
        Set<String> names = new LinkedHashSet<>();
        for (Store s : line.stores) if (!names.add(s.id) || !Double.isFinite(s.amount) || !Double.isFinite(s.capacity)
                || s.amount < 0 || s.amount > s.capacity || s.whole && s.amount != Math.rint(s.amount)) return false;
        try {
            for (Stage stage : line.stages) {
                if (stage.craft == null) continue;
                if (!stage.id.startsWith("craft:")) return false;
                String at = stage.id.substring(6);
                Machine m = machines.remove(at);
                if (m == null || !m.available()) return false;
                var c = stage.craft;
                c.check(stage, line.stores);
                var recipe = m.getRecipe();
                if (!recipe.id().toString().equals(c.recipe) || !recipe.machineType().toString().equals(stage.kind)
                        || !sameSlots("in", at, recipe.inputs(), c.bill.consumes(), line, m)
                        || !sameSlots("out", at, recipe.outputs(), c.bill.makes(), line, m)) return false;
            }
        } catch (IndexOutOfBoundsException | IllegalArgumentException | NullPointerException ex) {
            return false;
        }
        return machines.isEmpty();
    }

    private static boolean sameSlots(String side, String at, List<RecipeIngredient> slots,
                                     List<FactoryLine.Quantity> bill, FactoryLine line, Machine machine) {
        if (slots.size() != bill.size()) return false;
        for (int i = 0; i < slots.size(); i++) {
            var q = bill.get(i);
            var store = line.stores.get(q.store());
            boolean input = side.equals("in");
            int cap = input ? machine.getInputCapacity(i) : machine.getOutputCapacity(i);
            int held = input ? machine.getInputAmount(i) : machine.getOutputAmount(i);
            if (store.capacity > Math.max(cap, held)) return false;
            if (!store.id.equals("machine " + side + " " + i + ":" + at)
                    || !store.good.equals(slots.get(i).itemId().toString())
                    || slots.get(i).amount() != q.units()) return false;
        }
        return true;
    }

    /**
     * Writes a replayed line's stores back into its components (#2215), by the ids {@link #export} gave them: buffers,
     * slots, lanes (spread from the front at the lane's gap; positions were not kept), burners and consumers. The
     * scheduled batch is separate from buffers. Older measured lines keep their original restoration.
     */
    static void write(View v, List<Object> nodes, FactoryLine line) {
        Map<String, FactoryLine.Craft> scheduled = new LinkedHashMap<>();
        for (Stage s : line.stages) if (s.craft != null) scheduled.put(s.id, s.craft);
        Map<String, Store> byId = new LinkedHashMap<>();
        for (Store st : line.stores) byId.put(st.id, st);
        for (Object node : nodes) {
            if (node instanceof UUID id) {
                writeLane(v.lanes().getLane(id), "lane:" + id + ":", byId);
                continue;
            }
            GlobalPos p = (GlobalPos) node;
            String at = where(p);
            Producer pr = v.producers().get(p);
            if (pr != null) {
                Store st = byId.get("producer:" + at);
                if (st != null) pr.restoreBuffered(whole(st));
            }
            Machine m = v.machines().get(p);
            if (m != null) {
                int[] in = m.getInputCounts(), out = m.getOutputCounts();
                for (int i = 0; i < in.length; i++) {
                    Store st = byId.get("machine in " + i + ":" + at);
                    if (st != null) in[i] = whole(st);
                }
                for (int i = 0; i < out.length; i++) {
                    Store st = byId.get("machine out " + i + ":" + at);
                    if (st != null) out[i] = whole(st);
                }
                var work = scheduled.get("craft:" + at);
                if (work != null) m.restoreWork(in, out, work.remaining);
                else m.restoreBuffers(in, out); // older measured lines

            }
            Container c = v.containers().get(p);
            if (c != null) {
                List<Store> held = startingWith(byId, "container:" + at + ":");
                if (!held.isEmpty()) {
                    c.clear();
                    for (Store st : held) c.put(ResourceLocation.parse(st.good), whole(st));
                }
                ContainerTank tank = v.tanks().apply(p);
                List<Store> fluid = startingWith(byId, TANK + at + ":");
                if (tank != null && !fluid.isEmpty()) { // a lumen's fluid lane named it (#3366): the keeper's count stands
                    Store st = fluid.getFirst();
                    tank.set(ResourceLocation.parse(st.good.substring(FLUID.length())), whole(st));
                }
            }
            Consumer k = v.consumers().get(p);
            if (k != null) {
                List<ResourceLocation> buffered = new ArrayList<>();
                for (Store st : startingWith(byId, "consumer:" + at + ":")) {
                    for (int i = 0; i < whole(st); i++) buffered.add(ResourceLocation.parse(st.good));
                }
                Map<ResourceLocation, Integer> consumed = new LinkedHashMap<>();
                for (Store st : startingWith(byId, "consumed:" + at + ":")) {
                    consumed.merge(ResourceLocation.parse(st.good), whole(st), Integer::sum);
                }
                k.restoreBuffer(buffered, consumed);
            }
            Generator g = v.generators().get(p);
            if (g != null) {
                Store st = byId.get("burner:" + at);
                if (st != null) g.restoreHeld(ResourceLocation.parse(st.good), whole(st));
            }
        }
    }

    private static void writeLane(@Nullable BeltLane lane, String prefix, Map<String, Store> byId) {
        if (lane == null) return;
        List<Store> held = startingWith(byId, prefix);
        if (held.isEmpty()) return;
        lane.clearItems();
        double position = lane.getTotalLength() - lane.getMinGap() / 2;
        for (Store st : held) {
            for (int i = 0; i < whole(st) && position >= 0; i++, position -= lane.getMinGap()) {
                lane.restoreItem(ResourceLocation.parse(st.good), position, -1);
            }
        }
    }

    private static List<Store> startingWith(Map<String, Store> byId, String prefix) {
        List<Store> out = new ArrayList<>();
        for (var e : byId.entrySet()) if (e.getKey().startsWith(prefix)) out.add(e.getValue());
        return out;
    }

    private static int whole(Store st) {
        return (int) Math.max(0, Math.round(st.amount));
    }

    /** The position text used in store and stage ids: dimension and block. */
    static String where(GlobalPos pos) {
        return pos.dimension().location() + "@" + pos.pos().getX() + "," + pos.pos().getY() + "," + pos.pos().getZ();
    }

    private static final class Builder {
        private final View v;
        private final List<Object> nodes;
        private final FactoryLine line;
        private final Map<String, Integer> index = new LinkedHashMap<>();
        private final Map<Object, Set<ResourceLocation>> carries = new LinkedHashMap<>();
        private final List<Stage> power = new ArrayList<>();
        private final Map<String, double[]> grids = new LinkedHashMap<>(); // grid store id -> {supply, demand, outside} J/t

        Builder(View v, List<Object> nodes, long time) {
            this.v = v;
            this.nodes = nodes;
            this.line = new FactoryLine(LineExport.lineId(nodes), time);
        }

        /** Over a line already exported, to find (or add) its stores at its places ({@link #stores}). */
        Builder(View v, FactoryLine line) {
            this.v = v;
            this.nodes = List.of();
            this.line = line;
            for (int i = 0; i < line.stores.size(); i++) index.put(line.stores.get(i).id, i);
        }

        /** The store a node gives {@code good} out of: a container's, a machine's output, a producer's buffer. */
        /** What a place gives out: a producer's good, a machine's first output, the first good a container holds. */
        @Nullable ResourceLocation goodOut(GlobalPos p) {
            Producer pr = v.producers().get(p);
            if (pr != null) return pr.getItemId();
            Machine m = v.machines().get(p);
            if (m != null) {
                List<RecipeIngredient> outs = m.getRecipe().outputs();
                return outs.isEmpty() ? null : outs.getFirst().itemId();
            }
            if (!v.containers().containsKey(p)) return null;
            String prefix = "container:" + where(p) + ":";
            for (Store st : line.stores) {
                if (st.id.startsWith(prefix) && st.amount > 0) return ResourceLocation.tryParse(st.id.substring(prefix.length()));
            }
            return null;
        }

        @Nullable Integer output(GlobalPos p, ResourceLocation good) {
            String at = where(p);
            Container c = v.containers().get(p);
            if (c != null) return store("container:" + at + ":" + good, good(good), c.countOf(good), c.countOf(good) + c.roomFor(good), true);
            Machine m = v.machines().get(p);
            if (m != null) {
                List<RecipeIngredient> outs = m.getRecipe().outputs();
                for (int i = 0; i < outs.size(); i++) {
                    if (outs.get(i).itemId().equals(good)) {
                        return store("machine out " + i + ":" + at, good(good), m.getOutputAmount(i), m.getOutputCapacity(i), true);
                    }
                }
                return null;
            }
            Producer pr = v.producers().get(p);
            if (pr != null && good.equals(pr.getItemId())) {
                return store("producer:" + at, good(good), pr.getBufferedCount(), pr.getBufferCapacity(), true);
            }
            return null;
        }

        /**
         * The store of a container's fluid tank ({@code ContainerTank}) for {@code fluid}, or null: one that gives it out
         * holds it now; one that takes it in has room for it (#3366, a lumen's fluid lane). Its good is
         * {@code fluid:<id>}, so it never meets an item store of the same id.
         */
        @Nullable Integer tank(GlobalPos p, ResourceLocation fluid, boolean out) {
            if (!v.containers().containsKey(p)) return null;
            ContainerTank t = v.tanks().apply(p);
            if (t == null) return null;
            int have = t.countOf(fluid), room = t.roomFor(fluid);
            if (out ? have <= 0 : room <= 0 && have <= 0) return null;
            return store(TANK + where(p) + ":" + fluid, FLUID + fluid, have, have + room, true);
        }

        /** The grid store already in the line for the power network at {@code p}, or null. */
        @Nullable Integer energy(GlobalPos p) {
            PowerNetwork net = v.grid().networkOf(p);
            return index.get("grid:" + (net != null ? net.getId().toString() : where(p)));
        }

        FactoryLine build() {
            goods();
            for (Object node : nodes) stages(node);
            for (var g : grids.entrySet()) { // surplus spills: what the draws leave of a step's supply
                double surplus = Math.max(0, g.getValue()[0] - g.getValue()[1]);
                if (surplus <= 0) continue;
                Stage spill = new Stage("spill:" + g.getKey(), "spill");
                spill.takes.add(new Flow(index.get(g.getKey()), surplus));
                spill.gives.add(new Flow(store("spilled:" + g.getKey(), ENERGY, 0, BOTTOMLESS, false), surplus));
                line.stages.add(spill.sized());
            }
            for (var g : grids.entrySet()) { // what the network's other producers supply (a grid interface, a turbine)
                double outside = g.getValue()[2];
                if (outside <= 0) continue;
                Stage supply = new Stage("supply:" + g.getKey(), "supply");
                supply.takes.add(new Flow(store("ground:" + g.getKey(), GROUND, BOTTOMLESS, BOTTOMLESS, false), outside));
                supply.gives.add(new Flow(index.get(g.getKey()), outside));
                power.add(supply);
            }
            for (Stage s : power) line.stages.add(s.sized());
            for (var g : grids.entrySet()) line.stores.get(index.get(g.getKey())).capacity = 2 * FactoryLine.STEP_TICKS * g.getValue()[0];
            return line;
        }

        /** Which goods each node holds or is handed, from upstream to downstream (nodes are downstream first). */
        private void goods() {
            for (Object node : nodes) carries.put(node, new LinkedHashSet<>(holds(node)));
            for (int pass = 0; pass < 2; pass++) {
                for (int i = nodes.size() - 1; i >= 0; i--) {
                    Object node = nodes.get(i);
                    for (Object out : v.outputsOf().apply(node)) {
                        Set<ResourceLocation> to = carries.get(out);
                        if (to != null && passes(out)) to.addAll(emits(node));
                    }
                }
            }
        }

        private boolean passes(Object node) {
            return !(node instanceof GlobalPos p) || !v.machines().containsKey(p);
        }

        private List<ResourceLocation> holds(Object node) {
            List<ResourceLocation> out = new ArrayList<>();
            if (node instanceof UUID id) {
                BeltLane lane = v.lanes().getLane(id);
                if (lane != null) lane.getItemSnapshots().forEach(s -> out.add(s.itemId()));
            } else if (node instanceof GlobalPos p) {
                Producer pr = v.producers().get(p);
                if (pr != null) out.add(pr.getItemId());
                Container c = v.containers().get(p);
                if (c != null) c.snapshotSlots().forEach(s -> { if (s != null) out.add(s.itemId()); });
                Generator g = v.generators().get(p);
                if (g != null && g.getHeldItemId() != null) out.add(g.getHeldItemId());
                Merger m = v.mergers().get(p);
                if (m != null) m.getAllBufferedItemIds().forEach(out::addAll);
            }
            return out;
        }

        private Set<ResourceLocation> emits(Object node) {
            if (node instanceof GlobalPos p && v.machines().containsKey(p)) {
                Set<ResourceLocation> out = new LinkedHashSet<>();
                for (RecipeIngredient r : v.machines().get(p).getRecipe().outputs()) out.add(r.itemId());
                return out;
            }
            return carries.getOrDefault(node, Set.of());
        }

        private int store(String id, String good, double amount, double capacity, boolean whole) {
            return index.computeIfAbsent(id, k -> {
                line.stores.add(new Store(id, good, amount, Math.max(capacity, amount), whole));
                return line.stores.size() - 1;
            });
        }

        private static String good(ResourceLocation id) {
            return id.toString();
        }

        /** The store a node takes {@code good} in at, or null if it takes none. */
        private @Nullable Integer input(Object node, ResourceLocation good) {
            if (node instanceof UUID id) {
                BeltLane lane = v.lanes().getLane(id);
                if (lane == null) return null;
                double held = lane.getItemSnapshots().stream().filter(s -> s.itemId().equals(good)).count();
                return store("lane:" + id + ":" + good, good(good), held, Math.floor(lane.getTotalLength() / lane.getMinGap()), true);
            }
            GlobalPos p = (GlobalPos) node;
            String at = where(p);
            Machine m = v.machines().get(p);
            if (m != null) {
                List<RecipeIngredient> ins = m.getRecipe().inputs();
                for (int i = 0; i < ins.size(); i++) {
                    if (ins.get(i).itemId().equals(good)) {
                        return store("machine in " + i + ":" + at, good(good), m.getInputAmount(i), m.getInputCapacity(i), true);
                    }
                }
                return null;
            }
            Container c = v.containers().get(p);
            if (c != null) return store("container:" + at + ":" + good, good(good), c.countOf(good), c.countOf(good) + c.roomFor(good), true);
            Consumer k = v.consumers().get(p);
            if (k != null) {
                double held = k.getBufferedItemIds().stream().filter(good::equals).count();
                return store("consumer:" + at + ":" + good, good(good), held, k.getCapacity(), true);
            }
            Generator g = v.generators().get(p);
            if (g != null) return store("burner:" + at, good(good), good.equals(g.getHeldItemId()) ? g.getHeldCount() : 0, g.getCapacity(), true);
            Merger mg = v.mergers().get(p);
            if (mg != null) {
                double held = mg.getAllBufferedItemIds().stream().flatMap(List::stream).filter(good::equals).count();
                return store("merger:" + at + ":" + good, good(good), held, Merger.MAX_INPUTS, true);
            }
            if (v.splitters().containsKey(p)) return store("splitter:" + at + ":" + good, good(good), 0, 1, true);
            return null;
        }

        /** Items a tick a node hands on (a lane its throughput, everything else one). */
        private double handRate(Object node) {
            if (node instanceof UUID id) {
                BeltLane lane = v.lanes().getLane(id);
                return lane == null ? 0 : lane.getSpeed() / lane.getMinGap();
            }
            return 1;
        }

        private void move(String id, int from, Object to, ResourceLocation good, double rate) {
            Integer in = input(to, good);
            if (in == null) return;
            double r = Math.min(rate, to instanceof UUID ? handRate(to) : rate);
            Stage s = new Stage(id, "move");
            s.takes.add(new Flow(from, r));
            s.gives.add(new Flow(in, r));
            line.stages.add(s.sized());
        }

        /** Hands every good a node carries to each of its outputs. */
        private void handOn(Object node, String at) {
            for (ResourceLocation g : carries.getOrDefault(node, Set.of())) {
                Integer from = input(node, g);
                if (from == null) continue;
                for (Object out : v.outputsOf().apply(node)) move("hand:" + at + ":" + g, from, out, g, handRate(node));
            }
        }

        /** The grid store a powered node draws from or a burner feeds, keyed by its power network. */
        private int grid(GlobalPos pos) {
            PowerNetwork net = v.grid().networkOf(pos);
            String id = "grid:" + (net != null ? net.getId().toString() : where(pos));
            grids.computeIfAbsent(id, k -> {
                double[] figures = new double[3];
                if (net != null) {
                    for (GlobalPos member : net.getMembers()) {
                        if (!v.generators().containsKey(member)) figures[2] += v.grid().getSupply(member) / PowerUnits.TICKS_PER_SECOND;
                    }
                    figures[0] = figures[2];
                }
                return figures;
            });
            return store(id, ENERGY, 0, 0, false);
        }

        private void draw(Stage s, GlobalPos pos) {
            double watts = v.grid().getDemand(pos);
            if (watts <= 0) return;
            double perTick = watts / PowerUnits.TICKS_PER_SECOND;
            int g = grid(pos);
            grids.get(line.stores.get(g).id)[1] += perTick;
            s.takes.add(new Flow(g, perTick));
        }

        private void stages(Object node) {
            if (node instanceof UUID) {
                handOn(node, "lane:" + node);
                return;
            }
            GlobalPos p = (GlobalPos) node;
            String at = where(p);
            Producer pr = v.producers().get(p);
            if (pr != null) {
                ResourceLocation item = pr.getItemId();
                int buf = store("producer:" + at, good(item), pr.getBufferedCount(), pr.getBufferCapacity(), true);
                Stage make = new Stage("make:" + at, kind(pr.getKind(), "producer"));
                double rate = pr.isActive() ? 1.0 / Math.max(1, pr.getInterval()) : 0;
                make.takes.add(new Flow(store("ground:" + at, GROUND, BOTTOMLESS, BOTTOMLESS, false), rate));
                draw(make, p);
                make.gives.add(new Flow(buf, rate));
                line.stages.add(make.sized()); // the scheduler makes before the clock hands on, as here
                for (Object out : v.outputsOf().apply(node)) move("hand:" + at, buf, out, item, 1);
                return;
            }
            Machine m = v.machines().get(p);
            if (m != null) {
                craft(m, p, at);
                return;
            }
            Consumer k = v.consumers().get(p);
            if (k != null) {
                for (ResourceLocation g : carries.getOrDefault(node, Set.of())) {
                    Integer in = input(node, g);
                    if (in == null) continue;
                    double rate = 1.0 / (k.getProcessTime() + 1);
                    Stage s = new Stage("consume:" + at + ":" + g, "consumer");
                    s.takes.add(new Flow(in, rate));
                    s.gives.add(new Flow(store("consumed:" + at + ":" + g, good(g), 0, BOTTOMLESS, true), rate));
                    s.sized();
                    if (g.equals(k.getProcessingItemId())) s.stock.set(0, 1d);
                    line.stages.add(s);
                }
                return;
            }
            Generator gen = v.generators().get(p);
            if (gen != null) {
                burn(gen, p, at);
                return;
            }
            handOn(node, at); // a container, splitter or merger
        }

        private void craft(Machine m, GlobalPos p, String at) {
            var recipe = m.getRecipe();
            List<Integer> outs = new ArrayList<>();
            for (int i = 0; i < recipe.outputCount(); i++) {
                RecipeIngredient r = recipe.outputs().get(i);
                outs.add(store("machine out " + i + ":" + at, good(r.itemId()), m.getOutputAmount(i), m.getOutputCapacity(i), true));
            }
            long duration = Math.max(1, m.durationTicks());
            Stage s = new Stage("craft:" + at, recipe.machineType().toString());
            var takes = new ArrayList<FactoryLine.Quantity>();
            var gives = new ArrayList<FactoryLine.Quantity>();
            // Equal ingredients in separate recipe slots must retain their own buffers.
            for (int i = 0; i < recipe.inputCount(); i++) {
                var r = recipe.inputs().get(i);
                int index = store("machine in " + i + ":" + at, good(r.itemId()),
                        m.getInputAmount(i), m.getInputCapacity(i), true);
                takes.add(new FactoryLine.Quantity(index, r.amount()));
                s.takes.add(new Flow(index, r.amount() / (double) duration));
            }
            draw(s, p);
            for (int i = 0; i < outs.size(); i++) {
                int count = recipe.outputs().get(i).amount();
                gives.add(new FactoryLine.Quantity(outs.get(i), count));
                s.gives.add(new Flow(outs.get(i), count / (double) duration));
            }
            s.sized();
            s.craft = new FactoryLine.Craft(recipe.id().toString(), new FactoryLine.Recipe(takes, gives, duration),
                    m.remainingWork(), m.isPowered());
            line.stages.add(s); // the craft finishes before its outputs are handed on, as on the scheduler
            List<GlobalPos> to = v.machineOut().getOrDefault(p, List.of());
            for (int i = 0; i < outs.size(); i++) {
                Object target = i < to.size() && to.get(i) != null ? v.resolve().apply(to.get(i)) : null;
                if (target != null) move("hand:" + at + ":" + i, outs.get(i), target, recipe.outputs().get(i).itemId(), 1);
            }
        }

        private void burn(Generator gen, GlobalPos p, String at) {
            ResourceLocation fuel = gen.getHeldItemId() != null ? gen.getHeldItemId() : gen.getBurningItemId();
            long burnTicks = gen.getBurnDurationTicks();
            if (fuel == null || burnTicks <= 0) return; // never burned: its fuel's burn time is unknown here
            int in = input(p, fuel);
            int grid = grid(p);
            double perTick = gen.getPowerRate() / PowerUnits.TICKS_PER_SECOND;
            grids.get(line.stores.get(grid).id)[0] += perTick;
            Stage s = new Stage("burn:" + at, gen.getGeneratorType().toString());
            s.takes.add(new Flow(in, 1.0 / burnTicks));
            s.gives.add(new Flow(grid, perTick));
            s.sized();
            if (gen.isBurning()) s.stock.set(0, Math.max(0, gen.getBurnEndTick() - line.time) / (double) burnTicks);
            power.add(s);
        }

        private static String kind(@Nullable ResourceLocation kind, String fallback) {
            return kind != null ? kind.toString() : fallback;
        }
    }
}
