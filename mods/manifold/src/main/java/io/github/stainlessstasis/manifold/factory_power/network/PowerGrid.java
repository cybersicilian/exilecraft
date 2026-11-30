package io.github.stainlessstasis.manifold.factory_power.network;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.github.stainlessstasis.manifold.ManifoldConfig;
import net.minecraft.core.GlobalPos;
import org.jetbrains.annotations.Nullable;

import java.util.*;

/**
 * Power networks over cable links. Every rate is in watts (#35; {@code rules.PowerUnits}): producers add supply,
 * consumers reserve demand, and storage nodes (the FE edge) cover a shortfall or soak up a surplus. A network whose
 * supply plus storage meets its demand powers all its consumers; otherwise none of them.
 */
public class PowerGrid {
    public static final int DEFAULT_MAX_CONNECTIONS = 2;
    private final Map<GlobalPos, Integer> maxConnectionsByNode = new HashMap<>();

    private final Set<GlobalPos> nodes = new HashSet<>();
    private final Map<GlobalPos, Set<GlobalPos>> adjacency = new HashMap<>();

    private final Map<GlobalPos, GlobalPos> parent = new HashMap<>();
    private final Map<GlobalPos, Integer> rank = new HashMap<>();

    private boolean dirty = true;
    private boolean edgesDirtySinceSync = true;
    private Runnable dirtyListener = () -> {};

    private List<PowerNetwork> networks = List.of();
    private final Map<GlobalPos, PowerNetwork> networkByNode = new HashMap<>();
    private final Map<GlobalPos, Double> supplyByNode = new HashMap<>();
    private final Map<GlobalPos, Double> demandByNode = new HashMap<>();
    private final Map<GlobalPos, Double> satisfactionByNode = new HashMap<>();
    private final Map<GlobalPos, Boolean> poweredByNode = new HashMap<>();

    private final Map<GlobalPos, PowerStateListener> consumerListeners = new HashMap<>();
    private final Map<GlobalPos, Storage> storageByNode = new HashMap<>();
    private static final double POWERED_EPSILON = 1e-9;

    public interface PowerStateListener {
        void onPowerStateChanged(boolean powered);
    }

    /**
     * A node that holds energy. When a network's supply falls short it draws on its storage, and a surplus charges
     * it; storage never makes demand of its own, so it cannot unpower a network. Registered live (not saved): its
     * owner registers it on load and drops it on unload.
     */
    public interface Storage {
        /** The most watts this node can give over the next {@code dtTicks}. */
        double dischargeLimitW(double dtTicks);

        /** The most watts this node can take over the next {@code dtTicks}. */
        double chargeLimitW(double dtTicks);

        /** The grid settled: {@code watts} > 0 were drawn from this node over {@code dtTicks}, < 0 were put in. */
        void settle(double watts, double dtTicks);
    }

    public void setDirtyListener(Runnable listener) {
        this.dirtyListener = listener != null ? listener : () -> {};
    }

    private void notifyChanged() {
        dirtyListener.run();
    }

    /**
     * Adds a bare node with no connections yet (e.g. a pole placed with nothing wired to it)
     */
    public void addNode(GlobalPos pos) {
        if (nodes.add(pos)) {
            adjacency.put(pos, new HashSet<>());
            registerInUnionFind(pos);
            dirty = true;
            notifyChanged();
        }
    }

    public void registerProducer(GlobalPos pos, double supplyWatts) {
        addNode(pos);
        Double previous = supplyByNode.put(pos, supplyWatts);
        if (previous == null || previous != supplyWatts) notifyChanged();
    }

    public void unregisterProducer(GlobalPos pos) {
        supplyByNode.remove(pos);
        notifyChanged();
    }


    public void registerConsumer(GlobalPos pos, double demandWatts, @Nullable PowerStateListener listener) {
        addNode(pos);
        Double previousDemand = demandByNode.put(pos, demandWatts);
        consumerListeners.put(pos, listener);
        if (previousDemand == null || previousDemand != demandWatts) notifyChanged();
    }

    public void unregisterConsumer(GlobalPos pos) {
        demandByNode.remove(pos);
        consumerListeners.remove(pos);
        poweredByNode.remove(pos);
        satisfactionByNode.remove(pos);
        notifyChanged();
    }

    public void registerStorage(GlobalPos pos, Storage storage) {
        addNode(pos);
        storageByNode.put(pos, storage);
    }

    public void unregisterStorage(GlobalPos pos) {
        storageByNode.remove(pos);
    }

    /**
     * Removes a node and every edge touching it.
     * May split its former network in two, so this triggers a full rebuild.
     * Also clears any supply/demand/listener registration for this node
     */
    public void removeNode(GlobalPos pos) {
        if (!nodes.remove(pos)) return;

        Set<GlobalPos> neighbors = adjacency.remove(pos);
        boolean hadEdges = neighbors != null && !neighbors.isEmpty();
        if (neighbors != null) {
            for (GlobalPos neighbor : neighbors) {
                Set<GlobalPos> reverse = adjacency.get(neighbor);
                if (reverse != null) reverse.remove(pos);
            }
        }
        parent.remove(pos);
        rank.remove(pos);

        supplyByNode.remove(pos);
        demandByNode.remove(pos);
        consumerListeners.remove(pos);
        storageByNode.remove(pos);
        satisfactionByNode.remove(pos);
        poweredByNode.remove(pos);
        maxConnectionsByNode.remove(pos);

        rebuildUnionFindFromEdges();
        dirty = true;
        if (hadEdges) edgesDirtySinceSync = true;
        notifyChanged();
    }

    public void setMaxConnections(GlobalPos pos, int maxConnections) {
        addNode(pos);
        Integer previous = maxConnectionsByNode.put(pos, maxConnections);
        if (previous == null || previous != maxConnections) notifyChanged();
    }

    public int getMaxConnections(GlobalPos pos) {
        return maxConnectionsByNode.getOrDefault(pos, DEFAULT_MAX_CONNECTIONS);
    }

    public int getConnectionCount(GlobalPos pos) {
        return adjacency.getOrDefault(pos, Set.of()).size();
    }

    /**
     *  Connects two nodes, registering either endpoint as a node if needed
     */
    public boolean addEdge(GlobalPos nodeA, GlobalPos nodeB) {
        if (nodeA.equals(nodeB)) return false;
        if (hasEdge(nodeA, nodeB)) return true;

        addNode(nodeA);
        addNode(nodeB);
        if (getConnectionCount(nodeA) >= getMaxConnections(nodeA)) return false;
        if (getConnectionCount(nodeB) >= getMaxConnections(nodeB)) return false;

        adjacency.get(nodeA).add(nodeB);
        adjacency.get(nodeB).add(nodeA);
        union(nodeA, nodeB);
        dirty = true;
        edgesDirtySinceSync = true;
        notifyChanged();
        return true;
    }

    /**
     * Removes the connection between two nodes, if one exists.
     * May split their shared network in two, so this triggers nodeA full rebuild
     */
    public void removeEdge(GlobalPos nodeA, GlobalPos nodeB) {
        Set<GlobalPos> aNeighbors = adjacency.get(nodeA);
        Set<GlobalPos> bNeighbors = adjacency.get(nodeB);
        boolean existed = (aNeighbors != null && aNeighbors.remove(nodeB)) | (bNeighbors != null && bNeighbors.remove(nodeA));
        if (!existed) return;

        rebuildUnionFindFromEdges();
        dirty = true;
        edgesDirtySinceSync = true;
        notifyChanged();
    }

    public boolean hasEdge(GlobalPos nodeA, GlobalPos nodeB) {
        Set<GlobalPos> neighbors = adjacency.get(nodeA);
        return neighbors != null && neighbors.contains(nodeB);
    }

    public boolean areEdgesDirtySinceSync() {
        return edgesDirtySinceSync;
    }

    public void markEdgesSynced() {
        edgesDirtySinceSync = false;
    }

    /**
     *  Every connection currently in the grid
     */
    public Set<Edge> getEdges() {
        Set<Edge> allEdges = new HashSet<>();
        for (var adjacencyEntry : adjacency.entrySet()) {
            for (GlobalPos neighborPos : adjacencyEntry.getValue()) {
                allEdges.add(Edge.canonical(adjacencyEntry.getKey(), neighborPos));
            }
        }
        return allEdges;
    }

    /**
     *  A connection between two nodes
     */
    public record Edge(GlobalPos nodeA, GlobalPos nodeB) {
        public static final Codec<Edge> CODEC = RecordCodecBuilder.create(i -> i.group(
                GlobalPos.CODEC.fieldOf("nodeA").forGetter(Edge::nodeA),
                GlobalPos.CODEC.fieldOf("nodeB").forGetter(Edge::nodeB)
        ).apply(i, Edge::canonical));

        static Edge canonical(GlobalPos firstNode, GlobalPos secondNode) {
            return firstNode.toString().compareTo(secondNode.toString()) <= 0
                    ? new Edge(firstNode, secondNode)
                    : new Edge(secondNode, firstNode);
        }
    }

    public Set<GlobalPos> getNodes() {
        return Set.copyOf(nodes);
    }

    public Set<GlobalPos> getNeighbors(GlobalPos pos) {
        return Set.copyOf(adjacency.getOrDefault(pos, Set.of()));
    }

    /**
     *  The network a given node currently belongs to, or null if it isn't a registered node
     */
    public @Nullable PowerNetwork networkOf(GlobalPos pos) {
        if (dirty) rebuild();
        return networkByNode.get(pos);
    }

    public List<PowerNetwork> getNetworks() {
        if (dirty) rebuild();
        return networks;
    }

    /**
     * How much of this node's network's demand is currently met, from 0-1
     */
    public double getSatisfaction(GlobalPos pos) {
        return satisfactionByNode.getOrDefault(pos, 0d);
    }

    /**
     *  True if this node's network is fully meeting demand (satisfaction >= 1)
     */
    public boolean isPowered(GlobalPos pos) {
        return poweredByNode.getOrDefault(pos, false);
    }

    /**
     * The supply at this node in watts, or 0 if it isn't a producer
     */
    public double getSupply(GlobalPos pos) {
        return supplyByNode.getOrDefault(pos, 0d);
    }

    /**
     * The demand at this node in watts, or 0 if it isn't a consumer
     */
    public double getDemand(GlobalPos pos) {
        return demandByNode.getOrDefault(pos, 0d);
    }

    public void tick() {
        tick(1);
    }

    /** Settles every network over {@code dtTicks}: storage covers a shortfall or takes a surplus, then consumers switch. */
    public void tick(double dtTicks) {
        if (ManifoldConfig.POWER_REQUIRED.isFalse()) {
            for (GlobalPos consumerPos : demandByNode.keySet()) {
                satisfactionByNode.put(consumerPos, 1d);
                Boolean previouslyPowered = poweredByNode.put(consumerPos, true);
                if (previouslyPowered == null || !previouslyPowered) {
                    PowerStateListener listener = consumerListeners.get(consumerPos);
                    if (listener != null) listener.onPowerStateChanged(true);
                }
            }
            return;
        }

        for (PowerNetwork network : getNetworks()) {
            double totalSupply = 0;
            double totalDemand = 0;
            for (GlobalPos member : network.getMembers()) {
                totalSupply += supplyByNode.getOrDefault(member, 0d);
                totalDemand += demandByNode.getOrDefault(member, 0d);
            }

            double fromStorage = settleStorage(network, totalSupply - totalDemand, dtTicks);
            double supplyDemandRatio = totalDemand <= 0 ? 1 : Math.min(1, (totalSupply + fromStorage) / totalDemand);
            boolean powered = supplyDemandRatio >= 1 - POWERED_EPSILON;

            for (GlobalPos member : network.getMembers()) {
                satisfactionByNode.put(member, supplyDemandRatio);

                if (!demandByNode.containsKey(member)) continue; // only consumers have a powered/unpowered state
                Boolean previous = poweredByNode.put(member, powered);
                if (previous == null || previous != powered) {
                    PowerStateListener listener = consumerListeners.get(member);
                    if (listener != null) listener.onPowerStateChanged(powered);
                }
            }
        }
    }

    /**
     * Shares a network's imbalance among its storage nodes in proportion to what each can take or give.
     *
     * @return the watts storage gave the network (0 when it took a surplus instead)
     */
    private double settleStorage(PowerNetwork network, double balanceWatts, double dtTicks) {
        if (balanceWatts == 0 || storageByNode.isEmpty()) return 0;
        boolean discharging = balanceWatts < 0;
        List<Storage> storages = new ArrayList<>();
        List<Double> limits = new ArrayList<>();
        double totalLimit = 0;
        for (GlobalPos member : network.getMembers()) {
            Storage storage = storageByNode.get(member);
            if (storage == null) continue;
            double limit = Math.max(0, discharging ? storage.dischargeLimitW(dtTicks) : storage.chargeLimitW(dtTicks));
            storages.add(storage);
            limits.add(limit);
            totalLimit += limit;
        }
        if (totalLimit <= 0) return 0;

        double moved = Math.min(Math.abs(balanceWatts), totalLimit);
        for (int i = 0; i < storages.size(); i++) {
            double share = moved * limits.get(i) / totalLimit;
            storages.get(i).settle(discharging ? share : -share, dtTicks);
        }
        return discharging ? moved : 0;
    }

    /**
     * Clears all nodes, connections, and power registrations from the grid
     */
    public void clear() {
        nodes.clear();
        adjacency.clear();
        parent.clear();
        rank.clear();

        supplyByNode.clear();
        demandByNode.clear();
        satisfactionByNode.clear();
        poweredByNode.clear();
        consumerListeners.clear();
        storageByNode.clear();
        maxConnectionsByNode.clear();

        networkByNode.clear();
        networks = List.of();
        dirty = false;
        edgesDirtySinceSync = true;
    }

    private void registerInUnionFind(GlobalPos pos) {
        parent.putIfAbsent(pos, pos);
        rank.putIfAbsent(pos, 0);
    }

    private void rebuildUnionFindFromEdges() {
        parent.clear();
        rank.clear();

        for (GlobalPos pos : nodes) {
            registerInUnionFind(pos);
        }

        for (var entry : adjacency.entrySet()) {
            for (GlobalPos neighbor : entry.getValue()) {
                union(entry.getKey(), neighbor);
            }
        }
    }

    private GlobalPos find(GlobalPos pos) {
        GlobalPos parentOf = parent.get(pos);
        if (parentOf == null) {
            registerInUnionFind(pos);
            return pos;
        }
        if (!parentOf.equals(pos)) {
            GlobalPos root = find(parentOf);
            parent.put(pos, root);
            return root;
        }
        return pos;
    }

    private void union(GlobalPos nodeA, GlobalPos nodeB) {
        GlobalPos rootA = find(nodeA);
        GlobalPos rootB = find(nodeB);
        if (rootA.equals(rootB)) return;

        int rankA = rank.getOrDefault(rootA, 0);
        int rankB = rank.getOrDefault(rootB, 0);

        if (rankA < rankB) {
            parent.put(rootA, rootB);
        } else if (rankA > rankB) {
            parent.put(rootB, rootA);
        } else {
            parent.put(rootB, rootA);
            rank.put(rootA, rankA + 1);
        }
    }

    private void rebuild() {
        Map<GlobalPos, List<GlobalPos>> groups = new HashMap<>();
        for (GlobalPos pos : nodes) {
            GlobalPos root = find(pos);
            groups.computeIfAbsent(root, unused -> new ArrayList<>()).add(pos);
        }

        List<PowerNetwork> result = new ArrayList<>(groups.size());
        networkByNode.clear();
        for (List<GlobalPos> members : groups.values()) {
            PowerNetwork network = new PowerNetwork(Set.copyOf(members));
            result.add(network);
            for (GlobalPos member : members) networkByNode.put(member, network);
        }

        this.networks = List.copyOf(result);
        this.dirty = false;
    }
}