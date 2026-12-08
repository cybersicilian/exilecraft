package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.ProcessJob;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/**
 * One job of the smithy hub (#2674, docs/process-command-centers.md): one part, forged through the room's stations
 * as a {@link ProcessJob}. Its stages are carries by the hub's courier and work at a station, named for the station
 * ({@link #BLOOMERY}, {@link #HEARTH}, {@link #ANVIL}, {@link #QUENCH}), then a collect at the assembly bench, which
 * ends when the part is seated and taken: seating stays the hand's. The piece travels with the job: the ore on its way
 * to the bloomery, the metal from it to the hearth and anvil, the part after.
 *
 * <p>Saved whole in the trip-hammer forge's data. Everything here is plain state; {@link SmithyHub} runs it.
 */
final class SmithyJob {
    static final String BLOOMERY = "bloomery", HEARTH = "hearth", ANVIL = "anvil", QUENCH = "quench", BENCH = "bench";

    ProcessJob job;
    /** What the courier carries, or what the station holds for it now (empty while the bloomery or anvil has it). */
    ItemStack piece;
    final ResourceLocation part, metal;
    @Nullable final UUID smith;
    /** Where the piece is now: the store it came from, or the last station. */
    BlockPos from;
    /** Blows the part takes at the arm, all good ones: what a hand takes at its best. */
    int blows;
    /** Ingots the bloomery must give this job (0 when it took ingots from a store). */
    int ingots;
    /** The part the anvil gave, once caught; the rest of the metal goes back to a store. */
    ItemStack made = ItemStack.EMPTY;

    SmithyJob(List<ProcessJob.Stage> stages, ItemStack piece, ResourceLocation part, ResourceLocation metal,
              @Nullable UUID smith, BlockPos from, int blows, int ingots) {
        this.job = ProcessJob.of(stages);
        this.piece = piece;
        this.part = part;
        this.metal = metal;
        this.smith = smith;
        this.from = from.immutable();
        this.blows = Math.max(1, blows);
        this.ingots = ingots;
    }

    /** The station the job works at now, or the one it is being carried to; "" once done. */
    String station() {
        if (job.finished()) return "";
        ProcessJob.Stage s = job.current();
        if (s.kind() == ProcessJob.Kind.CARRY) {
            int next = job.index() + 1;
            return next < job.stages().size() ? stationOf(job.stages().get(next)) : "";
        }
        return stationOf(s);
    }

    /** A stage's station: a work stage's own name, the bench for the collect. */
    static String stationOf(ProcessJob.Stage s) {
        return s.kind() == ProcessJob.Kind.COLLECT ? BENCH : s.what();
    }

    boolean at(String station) {
        return !job.finished() && job.current().kind() == ProcessJob.Kind.WORK && job.current().what().equals(station);
    }

    boolean carrying() {
        return job.at(ProcessJob.Kind.CARRY);
    }

    /** The stages after the current one: what follows a reheat. */
    List<ProcessJob.Stage> after(String station) {
        List<ProcessJob.Stage> out = new ArrayList<>();
        boolean past = false;
        for (ProcessJob.Stage s : job.stages()) {
            if (past) out.add(s);
            else if (s.kind() == ProcessJob.Kind.WORK && s.what().equals(station)) past = true;
        }
        return out;
    }

    CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag t = new CompoundTag();
        ListTag stages = new ListTag();
        for (ProcessJob.Stage s : job.stages()) {
            CompoundTag st = new CompoundTag();
            st.putString("kind", s.kind().name());
            st.putString("what", s.what());
            st.putInt("ticks", s.ticks());
            stages.add(st);
        }
        t.put("stages", stages);
        t.putInt("index", job.index());
        t.putInt("left", job.left());
        if (job.stopped() != null) t.putString("stopped", job.stopped());
        if (!piece.isEmpty()) t.put("piece", piece.save(registries));
        if (!made.isEmpty()) t.put("made", made.save(registries));
        t.putString("part", part.toString());
        t.putString("metal", metal.toString());
        if (smith != null) t.putUUID("smith", smith);
        t.put("from", NbtUtils.writeBlockPos(from));
        t.putInt("blows", blows);
        t.putInt("ingots", ingots);
        return t;
    }

    @Nullable
    static SmithyJob load(CompoundTag t, HolderLookup.Provider registries) {
        ResourceLocation part = ResourceLocation.tryParse(t.getString("part")), metal = ResourceLocation.tryParse(t.getString("metal"));
        if (part == null || metal == null) return null;
        List<ProcessJob.Stage> stages = new ArrayList<>();
        for (Tag tag : t.getList("stages", Tag.TAG_COMPOUND)) {
            CompoundTag st = (CompoundTag) tag;
            ProcessJob.Kind kind;
            try {
                kind = ProcessJob.Kind.valueOf(st.getString("kind"));
            } catch (IllegalArgumentException e) {
                return null;
            }
            stages.add(new ProcessJob.Stage(kind, st.getString("what"), st.getInt("ticks")));
        }
        if (stages.isEmpty()) return null;
        ItemStack piece = t.contains("piece") ? ItemStack.parse(registries, t.getCompound("piece")).orElse(ItemStack.EMPTY) : ItemStack.EMPTY;
        SmithyJob j = new SmithyJob(stages, piece, part, metal, t.hasUUID("smith") ? t.getUUID("smith") : null,
                NbtUtils.readBlockPos(t, "from").orElse(BlockPos.ZERO), t.getInt("blows"), t.getInt("ingots"));
        j.job = ProcessJob.restore(stages, t.getInt("index"), t.getInt("left"), t.getString("stopped"));
        if (t.contains("made")) j.made = ItemStack.parse(registries, t.getCompound("made")).orElse(ItemStack.EMPTY);
        return j;
    }
}
