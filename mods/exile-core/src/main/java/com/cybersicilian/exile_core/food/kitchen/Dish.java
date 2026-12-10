package com.cybersicilian.exile_core.food.kitchen;

import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile.rules.Workshop;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.workshop.WorkshopRecipes;
import com.cybersicilian.exile_core.workshop.WorkshopScanner;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/**
 * One dish under way at the Cook's Table, the kitchen hub (docs/process-command-centers.md, #2671). The table picks a
 * free appliance of a kind the dish needs (its last need first: the pot after the prep board), and the dish runs as a
 * {@link ProcessJob}: the courier carries the ingredients out, the appliance cooks for the dish's whole time (the same
 * clock the table kept when it cooked alone, {@code Kitchen.cookSeconds}), the courier carries the dish back, and it
 * waits on the table to be served. A dish that needs no appliance cooks on the table itself. Each appliance holds one
 * dish, so a kitchen runs as many dishes at once as it has free appliances; the hub never makes a dish faster.
 */
final class Dish {
    /** Kinds that are never a dish's station: where things are kept, bare counters, and room conditions. */
    private static final java.util.Set<String> NOT_STATIONS = java.util.Set.of(WorkshopScanner.STORAGE, WorkshopScanner.COUNTER,
            WorkshopScanner.HEAT, WorkshopScanner.POWER);
    /** A dish cooking on the table itself: its stage's word. */
    static final String TABLE = "table";

    final ResourceLocation recipe;
    final BlockPos station;
    final ProcessJob job;
    final int grade, cookLevel;
    final Toxins.Load taint;
    final double hot;
    @Nullable final UUID cook;
    final boolean forTake;

    Dish(ResourceLocation recipe, BlockPos station, ProcessJob job, int grade, int cookLevel, Toxins.Load taint, double hot,
         @Nullable UUID cook, boolean forTake) {
        this.recipe = recipe;
        this.station = station;
        this.job = job;
        this.grade = grade;
        this.cookLevel = cookLevel;
        this.taint = taint;
        this.hot = hot;
        this.cook = cook;
        this.forTake = forTake;
    }

    /** A dish's stages: out to its station, its whole cooking time there, back to the table, and served. */
    static ProcessJob job(BlockPos table, BlockPos station, String kind, int cookTicks) {
        int carry = station.equals(table) ? 0 : Courier.ticks(table, station);
        return ProcessJob.of(List.of(ProcessJob.Stage.carry(carry), ProcessJob.Stage.work(kind, cookTicks),
                ProcessJob.Stage.carry(carry), ProcessJob.Stage.collect()));
    }

    /** Where a dish cooks, and the kind it cooks as there. */
    record Station(BlockPos at, String kind) {}

    /**
     * The station for {@code r}: a free appliance of the dish's last need that has one, else of the needs before it;
     * the table when the dish needs no appliance and the table holds no dish of its own; null when every appliance it
     * could use is busy.
     */
    @Nullable
    static Station pick(WorkshopRecipes.Recipe r, Workshop.Layout kitchen, BlockPos table, Collection<Dish> under) {
        List<BlockPos> busy = under.stream().map(d -> d.station).toList();
        List<String> needs = new ArrayList<>(r.needs().stream().filter(Dish::station).toList());
        if (needs.isEmpty()) return busy.contains(table) ? null : new Station(table, TABLE);
        java.util.Collections.reverse(needs);
        List<java.util.Map.Entry<Pos, java.util.Set<String>>> blocks = new ArrayList<>(kitchen.blocks().entrySet());
        blocks.sort(Comparator.comparingInt((java.util.Map.Entry<Pos, java.util.Set<String>> e) -> e.getKey().y())
                .thenComparingInt(e -> e.getKey().x()).thenComparingInt(e -> e.getKey().z()));
        for (String need : needs) {
            for (var e : blocks) {
                BlockPos at = new BlockPos(e.getKey().x(), e.getKey().y(), e.getKey().z());
                if (e.getValue().contains(need) && !busy.contains(at)) return new Station(at, need);
            }
        }
        return null;
    }

    private static boolean station(String kind) {
        return !kind.startsWith(Workshop.CONDITION) && !NOT_STATIONS.contains(kind);
    }

    /**
     * One tick: the courier drawn along the leg under way, smoke over a cooking appliance, the set-down when a carry
     * ends. True when the dish has come back and waits to be served.
     */
    boolean tick(ServerLevel level, BlockPos table, net.minecraft.world.item.ItemStack ingredients, net.minecraft.world.item.ItemStack dish) {
        ProcessJob.Stage now = job.current();
        if (now == null) return false;
        if (now.kind() == ProcessJob.Kind.CARRY) {
            boolean out = job.index() == 0;
            BlockPos from = out ? table : station, to = out ? station : table;
            double share = 1 - (job.left() - 1) / (double) Math.max(1, now.ticks());
            Courier.step(level, from, to, out ? ingredients : dish, share, level.getGameTime());
        } else if (now.kind() == ProcessJob.Kind.WORK && level.getGameTime() % 20 == 0) {
            level.sendParticles(ParticleTypes.SMOKE, station.getX() + 0.5, station.getY() + 1.05, station.getZ() + 0.5, 2, 0.2, 0.05, 0.2, 0.01);
        }
        ProcessJob.Stage ended = job.tick();
        if (ended != null && ended.kind() == ProcessJob.Kind.CARRY) Courier.arrive(level, job.index() >= 3 ? table : station);
        return job.at(ProcessJob.Kind.COLLECT);
    }

    /** Ticks of cooking left at the station, the whole time while the ingredients are still on their way out. */
    int cookLeft() {
        return job.index() == 0 ? job.stages().get(1).ticks() : job.leftOn(1);
    }

    int cookTotal() { return job.stages().get(1).ticks(); }

    CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putString("recipe", recipe.toString());
        t.putLong("station", station.asLong());
        t.putString("kind", job.stages().get(1).what());
        t.putInt("carry", job.stages().get(0).ticks());
        t.putInt("cook", cookTotal());
        t.putInt("stage", job.index());
        t.putInt("left", job.left());
        t.putInt("grade", grade);
        t.putInt("cookLevel", cookLevel);
        if (cook != null) t.putUUID("who", cook);
        if (forTake) t.putBoolean("forTake", true);
        if (!taint.clean()) {
            t.putInt("hg", taint.mercury());
            t.putInt("as", taint.arsenic());
        }
        if (hot > 0) t.putDouble("load", hot);
        return t;
    }

    @Nullable
    static Dish load(CompoundTag t) {
        ResourceLocation id = ResourceLocation.tryParse(t.getString("recipe"));
        if (id == null) return null;
        int carry = t.getInt("carry"), cook = Math.max(1, t.getInt("cook"));
        List<ProcessJob.Stage> stages = List.of(ProcessJob.Stage.carry(carry), ProcessJob.Stage.work(t.getString("kind"), cook),
                ProcessJob.Stage.carry(carry), ProcessJob.Stage.collect());
        ProcessJob job = ProcessJob.restore(stages, t.getInt("stage"), t.getInt("left"), null);
        return new Dish(id, BlockPos.of(t.getLong("station")), job, t.getInt("grade"), t.getInt("cookLevel"),
                new Toxins.Load(t.getInt("hg"), t.getInt("as")), t.getDouble("load"), t.hasUUID("who") ? t.getUUID("who") : null,
                t.getBoolean("forTake"));
    }
}
