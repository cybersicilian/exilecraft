package com.cybersicilian.exile_core.spellcraft;

import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Resonance seeps (docs/progression/thaumaturgy.md § 2, #2507): a Starfall crater, where Resonium fell, gives
 * Liquid Resonance, slowly, to whoever pipes it out. Agent default, the smallest version: the crater's own sky stone
 * shell is the seep and any Create pump or pipe on it is the tap, so there is no new block, feature or sprite. Sky stone
 * outside a crater gives nothing, so a mined block carried home is no seep. Each crater gives at most {@link #RATE} mB a
 * tick and {@link #DAILY} mB a day, whichever of its blocks it is drawn from, and refills each morning: a fourth Draw
 * source, finite per day (README rule 5). Liquid Resonance has its uses from Act 3, where the doc puts taps.
 */
public final class Seeps {
    /** AE2's sky stone, the shell of every Starfall crater (exile-frontier's crater is AE2's meteorite, #2490). */
    static final ResourceLocation SKY_STONE = ResourceLocation.fromNamespaceAndPath("ae2", "sky_stone_block");
    static final ResourceKey<Structure> CRATER =
            ResourceKey.create(Registries.STRUCTURE, ResourceLocation.fromNamespaceAndPath("exile_frontier", "starfall_crater"));
    /** mB a crater gives per game tick, and per day. */
    public static final int RATE = 5, DAILY = 1000;

    private Seeps() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterCapabilitiesEvent e) -> BuiltInRegistries.BLOCK.getOptional(SKY_STONE).ifPresent(sky ->
                e.registerBlock(Capabilities.FluidHandler.BLOCK, (level, pos, state, be, side) ->
                        level instanceof ServerLevel sl ? seep(sl, pos) : null, sky)));
    }

    /** The seep at {@code pos}: a drain-only face when it is in a Starfall crater, else null. */
    static IFluidHandler seep(ServerLevel level, BlockPos pos) {
        Structure kind = level.registryAccess().registryOrThrow(Registries.STRUCTURE).get(CRATER);
        if (kind == null) return null;
        StructureStart crater = level.structureManager().getStructureWithPieceAt(pos, kind);
        if (!crater.isValid()) return null;
        return new Face(level, crater.getChunkPos().toLong());
    }

    /**
     * What a draw of {@code want} mB gets from a crater that has given {@code givenToday} today and {@code givenThisTick}
     * this tick: never past {@link #RATE} a tick or {@link #DAILY} a day.
     */
    public static int allowed(int want, int givenToday, int givenThisTick) {
        return Math.max(0, Math.min(want, Math.min(RATE - givenThisTick, DAILY - givenToday)));
    }

    /** The drain-only face of one crater. Holds no state; the crater's tally is {@link Tally}'s. */
    record Face(ServerLevel level, long crater) implements IFluidHandler {
        /** The lens reads the day's supply, independently of this tick's pump allowance. */
        int dailyLeft() { return Tally.of(level).dailyLeft(level, crater); }

        @Override public int getTanks() { return 1; }

        @Override public FluidStack getFluidInTank(int tank) {
            return tank == 0 ? LiquidResonance.stack(Tally.of(level).left(level, crater)) : FluidStack.EMPTY;
        }

        @Override public int getTankCapacity(int tank) { return tank == 0 ? DAILY : 0; }

        @Override public boolean isFluidValid(int tank, FluidStack stack) { return false; }

        @Override public int fill(FluidStack resource, FluidAction action) { return 0; }

        @Override public FluidStack drain(FluidStack resource, FluidAction action) {
            return LiquidResonance.is(resource) ? drain(resource.getAmount(), action) : FluidStack.EMPTY;
        }

        @Override public FluidStack drain(int maxDrain, FluidAction action) {
            int mb = Tally.of(level).take(level, crater, maxDrain, action.execute());
            return LiquidResonance.stack(mb);
        }
    }

    /** What each crater has given: today's total and this tick's, by the crater's start chunk. Saved with the level. */
    static final class Tally extends SavedData {
        private static final String NAME = "exile_core_seeps";
        private final Map<Long, long[]> given = new HashMap<>();   // crater -> {day, today, tick, this tick}

        static Tally of(ServerLevel level) {
            return level.getDataStorage().computeIfAbsent(new SavedData.Factory<>(Tally::new, Tally::load, null), NAME);
        }

        private long[] row(long day, long tick, long crater) {
            long[] r = given.computeIfAbsent(crater, k -> new long[] {day, 0, tick, 0});
            if (r[0] != day) { r[0] = day; r[1] = 0; }
            if (r[2] != tick) { r[2] = tick; r[3] = 0; }
            return r;
        }

        int left(ServerLevel level, long crater) {
            long[] r = row(level.getDayTime() / 24000L, level.getGameTime(), crater);
            return allowed(DAILY, (int) r[1], (int) r[3]);
        }

        int dailyLeft(ServerLevel level, long crater) {
            return dailyLeft(level.getDayTime() / 24000L, level.getGameTime(), crater);
        }

        int dailyLeft(long day, long tick, long crater) {
            return Math.max(0, DAILY - (int) row(day, tick, crater)[1]);
        }

        int take(ServerLevel level, long crater, int want, boolean execute) {
            return take(level.getDayTime() / 24000L, level.getGameTime(), crater, want, execute);
        }

        int take(long day, long tick, long crater, int want, boolean execute) {
            long[] r = row(day, tick, crater);
            int mb = allowed(want, (int) r[1], (int) r[3]);
            if (execute && mb > 0) { r[1] += mb; r[3] += mb; setDirty(); }
            return mb;
        }

        static Tally load(CompoundTag tag, HolderLookup.Provider provider) {
            Tally t = new Tally();
            for (String k : tag.getAllKeys()) {
                long[] r = tag.getLongArray(k);
                if (r.length == 4) t.given.put(Long.parseLong(k), r);
            }
            return t;
        }

        @Override public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
            given.forEach((k, r) -> tag.putLongArray(Long.toString(k), r));
            return tag;
        }
    }
}
