package com.cybersicilian.exile.rules.order;

import com.cybersicilian.exile.rules.realm.calc.Geo;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.TownId;
import com.cybersicilian.exile.rules.realm.world.TownRank;
import com.cybersicilian.exile.rules.realm.world.TownView;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SplittableRandom;
import java.util.TreeSet;

/**
 * The living Vigil's cells (docs/factions.md § Joining and ranks, #2119): which towns of a world hide a cell, which of
 * their townsfolk carry the hidden mark ({@link CoreStandings#seesMark}), and the rumour chain a letter starts ("someone
 * knows you woke") that leads a character from the town they are near to a member. Pure and seeded: a world's seed and
 * its towns give the same cells every time, so nothing is saved but the seed.
 *
 * <p>A townsperson is a resident slot of its town, {@code 0} to {@code population - 1}; the adapter maps slots to the
 * townsfolk it spawns, as rumours already map a teller id. Hamlets are too small to hide a cell; of the larger towns
 * one in {@link #SHARE} holds one, and every world with such a town has at least one.
 *
 * @param cells the cells, by town id
 */
public record VigilCells(List<Cell> cells) {
    /** One town in this many (of villages and larger) hides a cell. */
    public static final int SHARE = 3;
    /** Members of a cell: one per this many residents, within {@link #FEWEST} and {@link #MOST}. */
    public static final int PER = 25, FEWEST = 2, MOST = 5;
    /** The most links a rumour chain has, the member's included. */
    public static final int CHAIN = 3;

    /** A cell: its town, the land it is on and the resident slots that carry the mark, in order. */
    public record Cell(TownId town, LandId land, List<Integer> members) {
        public Cell {
            members = List.copyOf(members);
        }
    }

    /** A link of a rumour chain: who in which town tells the next part; the last link's teller is a member. */
    public record Link(TownId town, int teller, boolean member) {
    }

    public VigilCells {
        cells = cells.stream().sorted(Comparator.comparingInt(c -> c.town().v())).toList();
    }

    /** The cells of a world: its towns, a seed of its own. */
    public static VigilCells plan(List<TownView> towns, long seed) {
        List<TownView> fit = towns.stream().filter(t -> t.rank() != TownRank.HAMLET && t.population() >= FEWEST)
                .sorted(Comparator.comparingLong(t -> mix(seed, t.id().v()))).toList();
        int n = fit.isEmpty() ? 0 : Math.max(1, fit.size() / SHARE);
        List<Cell> out = new ArrayList<>();
        for (TownView t : fit.subList(0, n)) {
            int size = size(t.population());
            SplittableRandom r = new SplittableRandom(mix(seed ^ 0x5161L, t.id().v()));
            TreeSet<Integer> members = new TreeSet<>();
            while (members.size() < size) members.add(r.nextInt(t.population()));
            out.add(new Cell(t.id(), t.land(), new ArrayList<>(members)));
        }
        return new VigilCells(out);
    }

    public Optional<Cell> at(TownId town) {
        return cells.stream().filter(c -> c.town().equals(town)).findFirst();
    }

    /** Whether a resident slot of a town carries the hidden mark. */
    public boolean member(TownId town, int slot) {
        return at(town).map(c -> c.members().contains(slot)).orElse(false);
    }

    /**
     * The rumour chain a letter starts for a character near {@code from}: the nearest cell (by hops, then town id), and
     * towns on the way that each stand nearer to it, one teller in each, at most {@link #CHAIN} links; the last is the
     * cell's first member. Empty when the world has no cell.
     */
    public List<Link> chain(TownView from, List<TownView> towns, Geo geo, long seed) {
        Optional<Cell> goal = cells.stream().min(Comparator.<Cell>comparingInt(c -> geo.hops(from.land(), c.land()))
                .thenComparingInt(c -> c.town().v()));
        if (goal.isEmpty()) return List.of();
        Cell cell = goal.get();
        List<Link> out = new ArrayList<>();
        TownView here = from;
        while (out.size() < CHAIN - 1 && !here.id().equals(cell.town())) {
            int left = geo.hops(here.land(), cell.land());
            TownView at = here;
            out.add(new Link(here.id(), teller(here, seed), false));
            Optional<TownView> next = towns.stream().filter(t -> !t.id().equals(at.id()))
                    .filter(t -> geo.hops(t.land(), cell.land()) < left && !t.id().equals(cell.town()))
                    .min(Comparator.<TownView>comparingInt(t -> geo.hops(at.land(), t.land()))
                            .thenComparingInt(t -> t.id().v()));
            if (next.isEmpty()) break;
            here = next.get();
        }
        out.add(new Link(cell.town(), cell.members().get(0), true));
        return out;
    }

    /** A teller in a town who is no member: the gossip who passes the rumour on. */
    private int teller(TownView t, long seed) {
        int pop = Math.max(1, t.population());
        int slot = new SplittableRandom(mix(seed ^ 0x7e11L, t.id().v())).nextInt(pop);
        for (int i = 0; i < pop && member(t.id(), slot); i++) slot = (slot + 1) % pop;
        return slot;
    }

    /** How many members a cell of {@code population} residents keeps: one per {@link #PER}, within the bounds. */
    public static int size(int population) {
        return Math.max(FEWEST, Math.min(MOST, population / PER));
    }

    /**
     * Whether a town hides a cell, by a number of its own ({@code town}, a hash of its id): one in {@link #SHARE}.
     * Unlike {@link #plan}, one town's answer never changes as the world gains towns, so a live world whose towns are
     * founded one by one (Exile Legends' {@code VigilMarks}) keeps its cells where they were.
     */
    public static boolean hides(long seed, long town) {
        return Math.floorMod(mix(seed ^ 0xC311L, Long.hashCode(town)), SHARE) == 0;
    }

    /** A resident's place in line to carry a cell's mark, lowest first: members are the first {@link #size} in line. */
    public static long order(long seed, long person) {
        return mix(seed ^ 0x5161L, Long.hashCode(person));
    }

    private static long mix(long seed, int id) {
        long z = seed + 0x9E3779B97F4A7C15L * (id + 1L);
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }
}
