package com.cybersicilian.exile_tinkers.forge.trip;

import com.cybersicilian.exile.rules.ProcessJob;
import com.cybersicilian.exile.rules.forging.ForgeHeat;
import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.process.hub.Courier;
import com.cybersicilian.exile_core.smelting.BlastFurnaceBlockEntity;
import com.cybersicilian.exile_tinkers.assembly.AssemblyBlockEntity;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.cybersicilian.exile_tinkers.forge.ForgeEvents;
import com.cybersicilian.exile_tinkers.forge.ForgeTable;
import com.cybersicilian.exile_tinkers.forge.Heat;
import com.cybersicilian.exile_tinkers.forge.Smith;
import com.cybersicilian.exile_tinkers.forge.Work;
import com.cybersicilian.exile_tinkers.forge.WorkpieceBlockEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * One tick of one smithy job (#2674), stage by stage: the courier's carry and its set-down at the next station, and
 * each station's work on its own clock (see {@link SmithyHub}). A stage that can't go on (a station missing or busy, a
 * cold bloomery, no smith at the anvil) stops the job with its why, in place, and it runs on when that clears. The
 * hearth heats a piece to halfway between working heat and the fire ({@link #target}), the heat a smith takes it at by
 * eye, so it is still workable after the walk to the anvil.
 */
final class SmithyRun {
    private SmithyRun() {}

    /** One tick; true when the job changed in a way worth saving. */
    static boolean step(FormedMachine m, ServerLevel level, SmithyJob j) {
        long now = level.getGameTime();
        ProcessJob job = j.job;
        if (job.finished()) return true;
        ProcessJob.Stage s = job.current();
        return switch (s.kind()) {
            case CARRY -> carry(m, level, j, now);
            case COLLECT -> collect(m, j);
            case WORK -> switch (s.what()) {
                case SmithyJob.BLOOMERY -> bloomery(m, j);
                case SmithyJob.HEARTH -> hearth(m, j, now);
                case SmithyJob.ANVIL -> anvil(m, level, j, now);
                default -> {   // the quench happened as the piece was set in the bath
                    job.tick();
                    yield true;
                }
            };
        };
    }

    // ---- the courier --------------------------------------------------------------------------------------------

    private static boolean carry(FormedMachine m, ServerLevel level, SmithyJob j, long now) {
        String dest = j.station();
        BlockPos to = where(m, dest);
        if (to == null) return hold(j, "missing");
        ItemStack shown = j.piece.isEmpty() ? j.made : j.piece;
        Courier.step(level, j.from, to, shown, j.job.progress(), now);
        if (j.job.left() <= 1) {
            ItemStack before = shown.copy();
            String why = arrive(m, level, j, dest, to, now);
            if (!SmithyJob.QUENCH.equals(dest)) {
                // The bloomery can take only part of a load, leaving the courier waiting.
                int moved = SmithyJob.BLOOMERY.equals(dest) ? before.getCount() - j.piece.getCount()
                        : why == null ? before.getCount() : 0;
                HammerMotion.transferred(m, dest, j.from, to, before, moved, Math.round(Heat.of(before, now)));
            }
            if (why != null) return hold(j, why);
            Courier.arrive(level, to);
            j.from = to;
            resume(j);
            j.job.tick();
            return true;
        }
        boolean changed = resume(j);
        j.job.tick();
        return changed;
    }

    /** Sets the piece down at {@code dest}; null when it went, else why it can't yet. */
    @Nullable
    private static String arrive(FormedMachine m, ServerLevel level, SmithyJob j, String dest, BlockPos to, long now) {
        switch (dest) {
            case SmithyJob.BLOOMERY -> {
                BlastFurnaceBlockEntity b = SmithyHub.room(m).bloomeryAt(level);
                if (b == null) return "missing";
                j.piece = b.handler().insertItem(0, j.piece, false);
                return j.piece.isEmpty() ? null : "busy";
            }
            case SmithyJob.ANVIL -> {
                Optional<ForgeTable.Part> part = ForgeTable.part(j.part);
                if (part.isEmpty()) return "missing";
                return WorkpieceBlockEntity.layForHub(level, to, SmithyHub.facing(m), j.piece, part.get(), m.controllerPos(), now)
                        ? clear(j) : "busy";
            }
            case SmithyJob.QUENCH -> {
                ServerPlayer smith = SmithyHub.smith(m, j);
                if (smith == null) return "no_smith";
                Optional<ForgeTable.Quench> bath = ForgeTable.quenchAt(level.getBlockState(to), level.getFluidState(to));
                Optional<ForgeTable.Metal> metal = ForgeTable.metal(j.metal);
                if (bath.isEmpty() || metal.isEmpty()) return "missing";
                long heat = Math.round(Heat.of(j.piece, now));
                if (ForgeEvents.quench(smith, j.piece, metal.get(), bath.get(), to, now))
                    HammerMotion.transferred(m, dest, j.from, to, j.piece, j.piece.getCount(), heat);
                j.made = j.piece.copy();
                return null;
            }
            case SmithyJob.BENCH -> {
                AssemblyBlockEntity b = SmithyHub.bench(m);
                if (b == null) return "missing";
                if (j.made.isEmpty()) j.made = j.piece.copy();
                return b.layFromHub(j.piece) ? clear(j) : "busy";
            }
            default -> {
                return null;   // the hearth: the piece is in the fire
            }
        }
    }

    @Nullable
    private static String clear(SmithyJob j) {
        j.piece = ItemStack.EMPTY;
        return null;
    }

    @Nullable
    static BlockPos where(FormedMachine m, String station) {
        return switch (station) {
            case SmithyJob.BLOOMERY -> SmithyHub.room(m).bloomery();
            case SmithyJob.HEARTH -> TripHammerForge.hearthPos(m);
            case SmithyJob.ANVIL -> TripHammerForge.anvil(m);
            case SmithyJob.QUENCH -> SmithyHub.room(m).bath();
            case SmithyJob.BENCH -> SmithyHub.room(m).bench();
            default -> null;
        };
    }

    // ---- the stations -------------------------------------------------------------------------------------------

    /** The bloomery smelts the ore on its own clock; the stage ends when it has tapped this job's metal. */
    private static boolean bloomery(FormedMachine m, SmithyJob j) {
        BlastFurnaceBlockEntity b = SmithyHub.room(m).bloomeryAt(m.level());
        if (b == null) return hold(j, "missing");
        if (!BlastRules.smelting(b.celsius())) return hold(j, "bloomery_cold");
        boolean changed = resume(j);
        if (j.job.left() > 1) {
            j.job.tick();
            return changed;
        }
        IItemHandler h = b.handler();
        int have = 0;
        for (int i = 1; i < h.getSlots(); i++) if (isMetal(j, h.getStackInSlot(i))) have += h.getStackInSlot(i).getCount();
        if (have < j.ingots) return changed;   // its time is up but the metal isn't out yet: wait for it
        ItemStack got = ItemStack.EMPTY;
        int need = j.ingots;
        for (int i = h.getSlots() - 1; i >= 1 && need > 0; i--) {
            if (!isMetal(j, h.getStackInSlot(i))) continue;
            if (!got.isEmpty() && !ItemStack.isSameItemSameComponents(got, h.getStackInSlot(i))) continue;
            ItemStack out = h.extractItem(i, need, false);
            need -= out.getCount();
            if (got.isEmpty()) got = out;
            else got.grow(out.getCount());
        }
        j.piece = got;
        j.job.tick();
        return true;
    }

    private static boolean isMetal(SmithyJob j, ItemStack s) {
        return SmithyHub.ingotMetal(s).map(ForgeTable.Metal::id).filter(j.metal::equals).isPresent();
    }

    /**
     * The hearth heats the piece one tick, as holding it there does. The stage ends at its time once the piece is at
     * its {@link #target} heat and the anvil is free; till then it stays in the fire.
     */
    private static boolean hearth(FormedMachine m, SmithyJob j, long now) {
        Optional<ForgeTable.Metal> metal = ForgeTable.metal(j.metal);
        if (metal.isEmpty() || j.piece.isEmpty()) return hold(j, "missing");
        double fire = TripHammerForge.hearth(m).celsius();
        ServerPlayer smith = SmithyHub.smith(m, j);
        // One tick in the fire. Not through Heat.set: a cold ingot's first tick leaves it under ForgeHeat.COLD, where
        // set drops the heat, and it would start from the air's heat again every tick and never warm.
        double temp = ForgeHeat.heated(Heat.of(j.piece, now), fire, 1);
        j.piece.set(Forge.HEAT.get(), new Heat((float) temp, now, smith == null ? 0f : (float) Smith.heatRetention(smith)));
        boolean changed = resume(j);
        if (j.job.left() <= 1 && (temp < target(metal.get(), fire) - 1.0 || anvilClaimed(m, j))) return changed;
        j.job.tick();
        return changed || j.job.left() <= 0;
    }

    /** The heat the hearth takes a piece to: halfway from its working heat to the fire. */
    static double target(ForgeTable.Metal metal, double fire) {
        return metal.workTemp() + Math.max(0.0, fire - metal.workTemp()) * 0.5;
    }

    /** Whether another job has the anvil, is on its way to it, or is reheating a piece it has begun there. */
    private static boolean anvilClaimed(FormedMachine m, SmithyJob j) {
        if (!m.level().getBlockState(TripHammerForge.anvil(m)).canBeReplaced()) return true;
        for (SmithyJob o : SmithyHub.jobs(m)) {
            if (o == j || !o.made.isEmpty()) continue;
            Work w = o.piece.get(Forge.WORK.get());
            // on its way to the anvil, or a piece under way gone back to the hearth: the anvil stays its own
            if (SmithyJob.ANVIL.equals(o.station()) || w != null && w.started()) return true;
        }
        return false;
    }

    /**
     * The arm works the piece; each blow is a stroke off this stage ({@link SmithyHub#struck}), and time alone takes
     * nothing off it. When the part is caught, the stage ends. A piece too cold to strike goes back to the hearth.
     */
    private static boolean anvil(FormedMachine m, ServerLevel level, SmithyJob j, long now) {
        if (!j.made.isEmpty()) {
            resume(j);
            while (j.at(SmithyJob.ANVIL) && j.job.tick() == null) {
                // run the stage out: the part is made
            }
            j.from = TripHammerForge.anvil(m);
            return true;
        }
        WorkpieceBlockEntity w = SmithyHub.anvilPiece(m);
        if (w == null || !m.controllerPos().equals(w.hub())) return hold(j, "lifted");
        Optional<ForgeTable.Metal> metal = ForgeTable.metal(j.metal);
        ItemStack piece = w.piece();
        Work work = piece.get(Forge.WORK.get());
        if (metal.isPresent() && work != null && !work.draw().done() && !TripHammerForge.workable(piece, metal.get(), now)) {
            reheat(m, level, j, w, metal.get(), now);
            return true;
        }
        if (!MachineSettings.running(m)) return hold(j, "forge_held");
        if (TripHammerForge.speed(m) <= 0f) return hold(j, "arm_still");
        if (!SmithyHub.smithAtAnvil(m)) return hold(j, "no_smith");
        return resume(j);
    }

    /** Lifts a cooled piece off the anvil and sends it back through the hearth, the blows still owed after. */
    private static void reheat(FormedMachine m, ServerLevel level, SmithyJob j, WorkpieceBlockEntity w, ForgeTable.Metal metal, long now) {
        BlockPos anvil = TripHammerForge.anvil(m);
        ItemStack taken = w.takePiece();
        HammerMotion.transferred(m, "reheat", anvil, anvil, taken, taken.getCount(), Math.round(Heat.of(taken, now)));
        level.removeBlock(anvil, false);
        j.piece = taken;
        List<ProcessJob.Stage> stages = new ArrayList<>(SmithyHub.forging(m, SmithyHub.room(m), anvil, metal, Heat.of(taken, now),
                SmithyHub.blowsLeft(taken)));
        stages.addAll(j.after(SmithyJob.ANVIL));
        j.blows = SmithyHub.blowsLeft(taken);
        j.job = ProcessJob.of(stages);
        j.from = anvil;
    }

    /** At the bench: waits for the part to be seated and taken; the job ends then. */
    private static boolean collect(FormedMachine m, SmithyJob j) {
        AssemblyBlockEntity b = SmithyHub.bench(m);
        ItemStack part = j.made;
        if (b == null || part.isEmpty() || b.parts().stream().noneMatch(p -> ItemStack.isSameItemSameComponents(p, part))) {
            j.job.collect();
            return true;
        }
        return false;
    }

    // ---- stopping and running on --------------------------------------------------------------------------------

    private static boolean hold(SmithyJob j, String why) {
        if (why.equals(j.job.stopped())) return false;
        j.job.stop(why);
        return true;
    }

    private static boolean resume(SmithyJob j) {
        if (j.job.stopped() == null) return false;
        j.job.resume();
        return true;
    }
}
