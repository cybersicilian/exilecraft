package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.compat.fd.FarmersPot;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * One dish under way at the Cook's Table, the kitchen hub (docs/process-command-centers.md, #2671). The table picks a
 * free appliance of a kind the dish needs (its last need first: the pot after the prep board), and the dish runs as a
 * {@link ProcessJob}: the courier carries the ingredients out, the appliance cooks for the dish's whole time (the same
 * clock the table kept when it cooked alone, {@code Kitchen.cookSeconds}), the courier carries the dish back, and it
 * waits on the table to be served. A dish that needs no appliance cooks on the table itself. Each appliance holds one
 * dish, so a kitchen runs as many dishes at once as it has free appliances; the hub never makes a dish faster.
 *
 * <p>A dish that needs prep and cooks at another appliance (the pot, say) runs in two stages (#2856): {@link #PREP_SHARE}
 * of its time at a free prep appliance, the rest where it cooks, with a carry between; the same total, never less. With
 * no prep appliance free it cooks its whole time where it cooks, as before. A prep appliance is free again once its
 * stage is done; where it cooks stays held until the dish is served.
 *
 * <p>A Farmer's Delight cooking-pot recipe ({@link #fdPot}, #3132) carries real ingredients and its container into a
 * heated {@code farmersdelight:cooking_pot}, tracks FD's own cooking clock and heat state, and carries the finished
 * dish back from FD's output slot.
 */
final class Dish {
    /** Kinds that are never a dish's station: where things are kept, bare counters, and room conditions. */
    private static final Set<String> NOT_STATIONS = Set.of(WorkshopScanner.STORAGE, WorkshopScanner.COUNTER,
            WorkshopScanner.HEAT, WorkshopScanner.POWER);
    /** A dish cooking on the table itself: its stage's word. */
    static final String TABLE = "table";
    /** The kind a dish is prepared at before it cooks ({@code exile_core:kitchen/prep}). */
    static final String PREP = "prep";
    /** The share of a two-stage dish's time spent at its prep appliance; where it cooks has the rest. */
    static final double PREP_SHARE = 1.0 / 3;

    /** Where a dish works, and the kind it works as there. */
    record Station(BlockPos at, String kind) {}

    final ResourceLocation recipe;
    /** The dish's stations in order: a prep appliance (when it has one), then where it cooks; the table alone for a table dish. */
    final List<Station> route;
    /** Where it cooks: the route's last station. */
    final BlockPos station;
    final ProcessJob job;
    final int grade, cookLevel;
    final Toxins.Load taint;
    final double hot;
    @Nullable final UUID cook;
    final boolean forTake;
    ListTag ingredients = new ListTag();

    Dish withIngredients(ListTag ids) {
        ingredients = ids;
        return this;
    }
    /** True when this job loads and reads a real Farmer's Delight cooking pot (#3132). */
    final boolean fdPot;
    /** Ingredients carried out to an FD pot (until loaded), or drained remainders carried back on finish. */
    final List<ItemStack> carried;
    /** Container item (e.g. bowl) carried out to an FD pot's side slot until loaded. */
    ItemStack potContainer;
    /** Finished meal extracted from an FD pot's output slot, carried back and served. */
    ItemStack potOut;
    /** True once the courier has loaded the FD pot's slots. */
    boolean potLoaded;

    Dish(ResourceLocation recipe, List<Station> route, ProcessJob job, int grade, int cookLevel, Toxins.Load taint, double hot,
         @Nullable UUID cook, boolean forTake) {
        this(recipe, route, job, grade, cookLevel, taint, hot, cook, forTake, false, List.of(), ItemStack.EMPTY,
                ItemStack.EMPTY, false);
    }

    Dish(ResourceLocation recipe, List<Station> route, ProcessJob job, int grade, int cookLevel, Toxins.Load taint, double hot,
         @Nullable UUID cook, boolean forTake, boolean fdPot, List<ItemStack> carried, ItemStack potContainer,
         ItemStack potOut, boolean potLoaded) {
        if (route.isEmpty()) throw new IllegalArgumentException("a dish with no station");
        this.recipe = recipe;
        this.route = List.copyOf(route);
        this.station = this.route.getLast().at();
        this.job = job;
        this.grade = grade;
        this.cookLevel = cookLevel;
        this.taint = taint;
        this.hot = hot;
        this.cook = cook;
        this.forTake = forTake;
        this.fdPot = fdPot;
        this.carried = new ArrayList<>();
        for (ItemStack s : carried) if (!s.isEmpty()) this.carried.add(s.copy());
        this.potContainer = potContainer.isEmpty() ? ItemStack.EMPTY : potContainer.copy();
        this.potOut = potOut.isEmpty() ? ItemStack.EMPTY : potOut.copy();
        this.potLoaded = potLoaded;
    }

    /**
     * A dish's stages: out to its first station, its time there, on to the next (if any), back to the table, served.
     * The work stages share {@code cookTicks} out: one station has it all; with a prep appliance first, that has
     * {@link #PREP_SHARE} of it and the last station the rest.
     */
    static ProcessJob job(BlockPos table, List<Station> route, int cookTicks) {
        List<ProcessJob.Stage> stages = new ArrayList<>(route.size() * 2 + 2);
        int prep = route.size() > 1 ? Math.max(1, (int) Math.round(cookTicks * PREP_SHARE / (route.size() - 1))) : 0;
        BlockPos from = table;
        for (int i = 0; i < route.size(); i++) {
            Station s = route.get(i);
            stages.add(ProcessJob.Stage.carry(carry(from, s.at())));
            boolean last = i == route.size() - 1;
            stages.add(ProcessJob.Stage.work(s.kind(), last ? cookTicks - prep * (route.size() - 1) : prep));
            from = s.at();
        }
        stages.add(ProcessJob.Stage.carry(carry(from, table)));
        stages.add(ProcessJob.Stage.collect());
        return ProcessJob.of(stages);
    }

    /** A single-station dish's stages (a save from before the route, or a table dish). */
    static ProcessJob job(BlockPos table, BlockPos station, String kind, int cookTicks) {
        return job(table, List.of(new Station(station, kind)), cookTicks);
    }

    private static int carry(BlockPos from, BlockPos to) {
        return from.equals(to) ? 0 : Courier.ticks(from, to);
    }

    /**
     * The route for {@code r}: a free appliance of the dish's last need that has one, else of the needs before it,
     * with a free prep appliance before it when the dish needs prep; the table when the dish needs no appliance and the
     * table holds no dish of its own; null when every appliance it could cook at is busy.
     */
    @Nullable
    static List<Station> pick(WorkshopRecipes.Recipe r, Workshop.Layout kitchen, BlockPos table, Collection<Dish> under) {
        List<BlockPos> busy = under.stream().flatMap(d -> d.holding().stream()).toList();
        List<String> needs = new ArrayList<>(r.needs().stream().filter(Dish::station).toList());
        if (needs.isEmpty()) return busy.contains(table) ? null : List.of(new Station(table, TABLE));
        java.util.Collections.reverse(needs);
        List<Map.Entry<Pos, Set<String>>> blocks = sorted(kitchen);
        for (String need : needs) {
            Station cookAt = free(blocks, need, busy, null);
            if (cookAt == null) continue;
            if (PREP.equals(need) || !needs.contains(PREP)) return List.of(cookAt);
            Station prep = free(blocks, PREP, busy, cookAt.at());
            return prep == null ? List.of(cookAt) : List.of(prep, cookAt);
        }
        return null;
    }

    /** The first free, heated, empty Farmer's Delight cooking pot in {@code kitchen}, or null (#3132). */
    @Nullable
    static BlockPos pickFdPot(@Nullable Level level, Workshop.Layout kitchen, Collection<Dish> under) {
        if (!FarmersPot.loaded() || level == null) return null;
        List<BlockPos> busy = under.stream().flatMap(d -> d.holding().stream()).toList();
        for (var e : sorted(kitchen)) {
            BlockPos at = new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z());
            if (!busy.contains(at) && FarmersPot.heated(level, at) && FarmersPot.isEmpty(level, at)) return at;
        }
        return null;
    }

    /** True when at least one Farmer's Delight cooking pot in {@code kitchen} has heat beneath it. */
    static boolean anyHeatedFdPot(@Nullable Level level, Workshop.Layout kitchen) {
        if (!FarmersPot.loaded() || level == null) return false;
        for (Pos p : kitchen.blocks().keySet()) {
            if (FarmersPot.heated(level, new BlockPos(p.x(), p.y(), p.z()))) return true;
        }
        return false;
    }

    private static List<Map.Entry<Pos, Set<String>>> sorted(Workshop.Layout kitchen) {
        List<Map.Entry<Pos, Set<String>>> blocks = new ArrayList<>(kitchen.blocks().entrySet());
        blocks.sort(Comparator.comparingInt((Map.Entry<Pos, Set<String>> e) -> e.getKey().y())
                .thenComparingInt(e -> e.getKey().x()).thenComparingInt(e -> e.getKey().z()));
        return blocks;
    }

    /** The first free appliance of {@code kind} in scan order, never {@code not}. */
    @Nullable
    private static Station free(List<Map.Entry<Pos, Set<String>>> blocks, String kind, List<BlockPos> busy, @Nullable BlockPos not) {
        for (var e : blocks) {
            BlockPos at = new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z());
            if (e.getValue().contains(kind) && !busy.contains(at) && !at.equals(not)) return new Station(at, kind);
        }
        return null;
    }

    private static boolean station(String kind) {
        return !kind.startsWith(Workshop.CONDITION) && !NOT_STATIONS.contains(kind);
    }

    /** The appliances this dish holds: each before the last until its stage there is done, the last until it is served. */
    List<BlockPos> holding() {
        List<BlockPos> out = new ArrayList<>(route.size());
        int w = 0;
        for (int i = 0; i < job.stages().size(); i++) {
            if (job.stages().get(i).kind() != ProcessJob.Kind.WORK) continue;
            if (w == route.size() - 1 || job.status(i) != ProcessJob.Status.DONE) out.add(route.get(w).at());
            w++;
        }
        return out;
    }

    /** The station a work stage of {@code kind} runs at; where it cooks when none is of that kind. */
    BlockPos workedAt(String kind) {
        for (Station s : route) if (s.kind().equals(kind)) return s.at();
        return station;
    }

    /** Where the dish stands now for the board: the station it is at or going to; where it cooks once all are done. */
    BlockPos at() {
        int w = 0;
        for (int i = 0; i < job.stages().size(); i++) {
            if (job.stages().get(i).kind() != ProcessJob.Kind.WORK) continue;
            if (job.status(i) != ProcessJob.Status.DONE) return route.get(w).at();
            w++;
        }
        return station;
    }

    /** Stop {@code n} of the courier's walk: the table, each station in turn, the table again. */
    private BlockPos stop(BlockPos table, int n) {
        return n <= 0 || n > route.size() ? table : route.get(n - 1).at();
    }

    /** How many stages of {@code kind} come before stage {@code index}. */
    private int before(int index, ProcessJob.Kind kind) {
        int n = 0;
        for (int i = 0; i < index && i < job.stages().size(); i++) if (job.stages().get(i).kind() == kind) n++;
        return n;
    }

    /**
     * One tick: the courier drawn along the leg under way, smoke over a working appliance, the set-down when a carry
     * ends. True when the dish has come back and waits to be served. For an FD pot dish (#3132), the work stage runs
     * on the real pot's own clock: ingredients and container are loaded on arrival and the meal is lifted on finish.
     */
    boolean tick(ServerLevel level, BlockPos table, ItemStack ingredients, ItemStack dish) {
        int index = job.index();
        ProcessJob.Stage now = job.current();
        if (now == null) return false;
        if (fdPot && now.kind() == ProcessJob.Kind.WORK) return tickFdPot(level);
        if (now.kind() == ProcessJob.Kind.CARRY) {
            int leg = before(index, ProcessJob.Kind.CARRY);
            double share = 1 - (job.left() - 1) / (double) Math.max(1, now.ticks());
            ItemStack carriedIcon = leg == route.size() ? (!potOut.isEmpty() ? potOut : dish) : ingredients;
            Courier.step(level, stop(table, leg), stop(table, leg + 1), carriedIcon, share, level.getGameTime());
        } else if (now.kind() == ProcessJob.Kind.WORK && level.getGameTime() % 20 == 0) {
            BlockPos at = route.get(Math.min(route.size() - 1, before(index, ProcessJob.Kind.WORK))).at();
            level.sendParticles(ParticleTypes.SMOKE, at.getX() + 0.5, at.getY() + 1.05, at.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        }
        ProcessJob.Stage ended = job.tick();
        if (ended != null && ended.kind() == ProcessJob.Kind.CARRY) {
            int leg = before(index, ProcessJob.Kind.CARRY);
            Courier.arrive(level, stop(table, leg + 1));
            if (fdPot && leg == 0 && !potLoaded) loadFdPot(level);
        }
        return job.at(ProcessJob.Kind.COLLECT);
    }

    /** Loads the carried ingredients and container into the real FD pot, or stops with {@code busy} if occupied. */
    private void loadFdPot(ServerLevel level) {
        if (!FarmersPot.isPot(level, station)) {
            job.stop("missing");
            return;
        }
        if (FarmersPot.load(level, station, carried, potContainer)) {
            potLoaded = true;
            carried.clear();
            potContainer = ItemStack.EMPTY;
            job.resume();
        } else {
            job.stop("busy");
        }
    }

    /** Tracks the real FD pot's own cooking clock and lifts the finished meal once FD puts it in the output slot. */
    private boolean tickFdPot(ServerLevel level) {
        if (!FarmersPot.isPot(level, station)) {
            job.stop("missing");
            return false;
        }
        if (!potLoaded) {
            loadFdPot(level);
            return false;
        }
        FarmersPot.PotClock clock = FarmersPot.clock(level, station);
        if (clock.outputReady()) {
            ItemStack out = FarmersPot.takeOutput(level, station);
            if (!out.isEmpty()) {
                potOut = out;
                carried.addAll(FarmersPot.drainRemainders(level, station));
                job.resume();
                job.completeWork();
                return job.at(ProcessJob.Kind.COLLECT);
            }
        }
        job.syncLeft(clock.ticksLeft(cookTotal()));
        if (!clock.heated()) {
            job.stop("cold");
            return false;
        }
        job.resume();
        if (level.getGameTime() % 20 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, station.getX() + 0.5, station.getY() + 1.05, station.getZ() + 0.5,
                    2, 0.2, 0.05, 0.2, 0.01);
        }
        return false;
    }

    /** Ticks of work left at every station, the whole time while the ingredients are still on their way out. */
    int cookLeft() {
        int n = 0;
        for (int i = 0; i < job.stages().size(); i++) if (job.stages().get(i).kind() == ProcessJob.Kind.WORK) n += job.leftOn(i);
        return n;
    }

    /** The dish's whole working time, every station's together. */
    int cookTotal() {
        return job.stages().stream().filter(s -> s.kind() == ProcessJob.Kind.WORK).mapToInt(ProcessJob.Stage::ticks).sum();
    }

    CompoundTag save(HolderLookup.Provider provider) {
        CompoundTag t = new CompoundTag();
        if (!ingredients.isEmpty()) t.put("ingredients",ingredients.copy());
        t.putString("recipe", recipe.toString());
        t.putLong("station", station.asLong());
        t.putString("kind", route.getLast().kind());
        ListTag stops = new ListTag();
        for (Station s : route) {
            CompoundTag c = new CompoundTag();
            c.putLong("at", s.at().asLong());
            c.putString("kind", s.kind());
            stops.add(c);
        }
        t.put("route", stops);
        t.putInt("cook", cookTotal());
        t.putInt("stage", job.index());
        t.putInt("left", job.left());
        if (job.stopped() != null) t.putString("why", job.stopped());
        t.putInt("grade", grade);
        t.putInt("cookLevel", cookLevel);
        if (cook != null) t.putUUID("who", cook);
        if (forTake) t.putBoolean("forTake", true);
        if (!taint.clean()) {
            t.putInt("hg", taint.mercury());
            t.putInt("as", taint.arsenic());
        }
        if (hot > 0) t.putDouble("load", hot);
        if (fdPot) {
            t.putBoolean("fdPot", true);
            if (potLoaded) t.putBoolean("potLoaded", true);
            if (!carried.isEmpty()) {
                ListTag items = new ListTag();
                for (ItemStack s : carried) if (!s.isEmpty()) items.add(s.save(provider));
                t.put("carried", items);
            }
            if (!potContainer.isEmpty()) t.put("potContainer", potContainer.save(provider));
            if (!potOut.isEmpty()) t.put("potOut", potOut.save(provider));
        }
        return t;
    }

    /** A saved dish of the table at {@code table}; a save from before the route (#2856) is one station, as it was. */
    @Nullable
    static Dish load(CompoundTag t, BlockPos table, HolderLookup.Provider provider) {
        ResourceLocation id = ResourceLocation.tryParse(t.getString("recipe"));
        if (id == null) return null;
        List<Station> route = new ArrayList<>();
        for (Tag s : t.getList("route", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) s;
            route.add(new Station(BlockPos.of(c.getLong("at")), c.getString("kind")));
        }
        if (route.isEmpty()) route.add(new Station(BlockPos.of(t.getLong("station")), t.getString("kind")));
        int cook = Math.max(1, t.getInt("cook"));
        String why = t.contains("why") ? t.getString("why") : null;
        ProcessJob job = ProcessJob.restore(job(table, route, cook).stages(), t.getInt("stage"), t.getInt("left"), why);
        boolean fd = t.getBoolean("fdPot");
        List<ItemStack> carried = new ArrayList<>();
        if (fd) {
            for (Tag s : t.getList("carried", Tag.TAG_COMPOUND)) {
                ItemStack stack = ItemStack.parseOptional(provider, (CompoundTag) s);
                if (!stack.isEmpty()) carried.add(stack);
            }
        }
        ItemStack container = fd && t.contains("potContainer")
                ? ItemStack.parseOptional(provider, t.getCompound("potContainer")) : ItemStack.EMPTY;
        ItemStack potOut = fd && t.contains("potOut")
                ? ItemStack.parseOptional(provider, t.getCompound("potOut")) : ItemStack.EMPTY;
        return new Dish(id, route, job, t.getInt("grade"), t.getInt("cookLevel"),
                new Toxins.Load(t.getInt("hg"), t.getInt("as")), t.getDouble("load"), t.hasUUID("who") ? t.getUUID("who") : null,
                t.getBoolean("forTake"), fd, carried, container, potOut, fd && t.getBoolean("potLoaded")).withIngredients(t.getList("ingredients",8));
    }
}
