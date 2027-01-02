package com.cybersicilian.exile_core.greenhouse;

import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.service.ServiceWork;
import com.cybersicilian.exile.rules.GrowRoom;
import com.cybersicilian.exile.rules.multiblock.MultiblockPattern;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.world.GrowRooms;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;
import net.neoforged.neoforge.items.IItemHandler;

/**
 * The greenhouse's nutrient loop (#2348, the Act 9 rung of the one greenhouse ladder, #2490 M8): it doses the
 * {@link HydroponicTrayBlock hydroponic trays} standing in a formed greenhouse's beds with water and fertiliser, so
 * crops on them grow with no soil. It runs only where the greenhouse is sealed in vacuum: an airless place
 * ({@link GrowRooms#vacuum}) and a room that passes the grow room's SEALED test ({@code CleanRoom.sealed}, #1075). So
 * there is no soilless growing before the Moon.
 *
 * <p>Its parts are real blocks in the beds, worked by hand or by pipe: any tank holding water (the reclaimer's, piped
 * in, or a Create fluid tank) and any container holding {@link HydroponicTrays#NUTRIENTS} (the reclaimer's
 * fertiliser). Every {@link #FEED_TICKS} each tray with room for a feed takes {@link #WATER_PER_FEED} mB of water and
 * one fertiliser for {@link #DOSES} doses. The greenhouse's master calls {@link #tick}.</p>
 *
 * <p>Each feed records what held it back ({@link Want}, in the master's data), and {@link #read} sums the loop for the
 * greenhouse's panel (#2609): trays, how many hold doses, the water and fertiliser in the beds.</p>
 */
public final class HydroponicLoop {
    public static final int FEED_TICKS = 200;
    public static final int WATER_PER_FEED = 250;
    /** Doses one feed (a fertiliser and its water) gives a tray. */
    public static final int DOSES = 4;
    private static final Set<GrowRoom.Test> SEALED = Set.copyOf(EnumSet.of(GrowRoom.Test.SEALED));
    /** What the last feed lacked, by {@link Want} ordinal, in the master's data. */
    static final String WANT = "hydro_want";

    /** What held the last feed back: nothing, the seal (or no vacuum), water, or fertiliser. */
    enum Want { NONE, SEAL, WATER, FERTILISER }

    /** The loop at a glance: trays in the beds, those holding a dose, water (mB) and fertiliser there, what it lacks. */
    record Reading(int trays, int dosed, int waterMb, int fertiliser, Want want) {}

    private record Source<T>(BlockPos at, T handler) {}

    private HydroponicLoop() {}

    /** From the greenhouse's master tick: feed the trays when the house is sealed in vacuum. */
    public static void tick(FormedMachine m) {
        if (!(m.level() instanceof ServerLevel level)) return;
        List<BlockPos> trays = trays(m, level);
        if (trays.isEmpty()) return;
        feed(m, level, trays, sealedInVacuum(level, trays.get(0).above()));
    }

    /** Whether the room over {@code crop} is airless and sealed: the Act 9 rung's one test. */
    static boolean sealedInVacuum(ServerLevel level, BlockPos crop) {
        return GrowRooms.vacuum(level) && GrowRooms.judge(level, crop, SEALED).passes();
    }

    /** Feeds every tray with room for a feed while the beds hold water and fertiliser; how many were fed. */
    static int feed(FormedMachine m, ServerLevel level, List<BlockPos> trays, boolean sealedInVacuum) {
        if (!sealedInVacuum) return want(m, Want.SEAL, 0);
        if (!MachineSettings.running(m)) return 0;
        var tank = waterSource(m, level);
        var box = foodSource(m, level);
        int dose = (int) ServiceWork.cost(m, WATER_PER_FEED);
        if (tank == null && TrayDose.held(level, m) < dose) return want(m, Want.WATER, 0);
        if (box == null) return want(m, Want.FERTILISER, 0);
        int fed = 0;
        Want lacks = Want.NONE;
        var actions = new BedWork(m);
        for (BlockPos t : trays) {
            if (!level.isLoaded(t)) continue;
            BlockState s = level.getBlockState(t);
            if (!(s.getBlock() instanceof HydroponicTrayBlock) || s.getValue(HydroponicTrayBlock.NUTRIENT) > HydroponicTrayBlock.MAX - DOSES) continue;
            int slot = slot(box.handler());
            if (slot < 0) { lacks = Want.FERTILISER; break; }
            var result = TrayDose.tryFeed(m, level, tank == null ? null : tank.handler(), box.handler(),
                    box.at(), slot, dose, t, s, actions);
            if (result == null) break;
            if (result != Want.NONE) { lacks = result; break; }
            if (fed++ == 0) level.playSound(null, t, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.4f, 1.2f);
        }
        actions.fed(box.at(), tank == null ? null : tank.at(), dose);
        BedWork.climate(m, level);
        return want(m, lacks, fed);
    }

    /** Records what the feed lacked (only on a change) and passes {@code fed} through. */
    private static int want(FormedMachine m, Want want, int fed) {
        if (m.data().getInt(WANT) != want.ordinal()) {
            m.data().putInt(WANT, want.ordinal());
            m.changed();
        }
        return fed;
    }

    /** The loop for the panel; zero trays where none stand in the beds. */
    static Reading read(FormedMachine m, ServerLevel level) {
        List<BlockPos> trays = trays(m, level);
        if (trays.isEmpty()) return new Reading(0, 0, 0, 0, Want.NONE);
        int dosed = 0;
        for (BlockPos t : trays) if (level.getBlockState(t).getValue(HydroponicTrayBlock.NUTRIENT) > 0) dosed++;
        int water = TrayDose.held(level, m);
        IFluidHandler w = water(m, level);
        if (w != null) for (int i = 0; i < w.getTanks(); i++) if (w.getFluidInTank(i).is(FluidTags.WATER)) water += w.getFluidInTank(i).getAmount();
        int fertiliser = 0;
        IItemHandler f = nutrients(m, level);
        if (f != null) for (int i = 0; i < f.getSlots(); i++) if (f.getStackInSlot(i).is(HydroponicTrays.NUTRIENTS)) fertiliser += f.getStackInSlot(i).getCount();
        Want[] wants = Want.values();
        int want = m.data().getInt(WANT);
        return new Reading(trays.size(), dosed, water, fertiliser, want >= 0 && want < wants.length ? wants[want] : Want.NONE);
    }

    /** The trays standing in the beds. */
    static List<BlockPos> trays(FormedMachine m, ServerLevel level) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : beds(m)) if (level.isLoaded(p) && level.getBlockState(p).getBlock() instanceof HydroponicTrayBlock) out.add(p);
        return out;
    }

    private static List<BlockPos> beds(FormedMachine m) {
        List<BlockPos> out = new ArrayList<>();
        for (MultiblockPattern.Cell c : m.layout().interior()) out.add(m.controllerPos().offset(c.dx(), c.dy(), c.dz()));
        return out;
    }

    /** The first tank in the beds that holds water. */
    @Nullable
    static IFluidHandler water(FormedMachine m, ServerLevel level) {
        var source = waterSource(m, level);
        return source == null ? null : source.handler();
    }

    @Nullable
    private static Source<IFluidHandler> waterSource(FormedMachine m, ServerLevel level) {
        for (BlockPos p : beds(m)) {
            if (!level.isLoaded(p)) continue;
            IFluidHandler h = level.getCapability(Capabilities.FluidHandler.BLOCK, p, null);
            if (h == null) continue;
            for (int i = 0; i < h.getTanks(); i++) if (h.getFluidInTank(i).is(FluidTags.WATER)) return new Source<>(p, h);
        }
        return null;
    }

    /** The first container in the beds that holds fertiliser. */
    @Nullable
    static IItemHandler nutrients(FormedMachine m, ServerLevel level) {
        var source = foodSource(m, level);
        return source == null ? null : source.handler();
    }

    @Nullable
    private static Source<IItemHandler> foodSource(FormedMachine m, ServerLevel level) {
        for (BlockPos p : beds(m)) {
            if (!level.isLoaded(p)) continue;
            IItemHandler h = level.getCapability(Capabilities.ItemHandler.BLOCK, p, null);
            if (h != null && slot(h) >= 0) return new Source<>(p, h);
        }
        return null;
    }

    private static int slot(IItemHandler h) {
        for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).is(HydroponicTrays.NUTRIENTS)) return i;
        return -1;
    }
}
