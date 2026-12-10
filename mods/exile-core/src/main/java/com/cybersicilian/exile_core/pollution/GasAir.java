package com.cybersicilian.exile_core.pollution;

import com.cybersicilian.exile.rules.world.AirMix.Compound;
import com.cybersicilian.exile.rules.world.AirMix.Mix;
import com.cybersicilian.exile_core.ExileCore;
import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;
import javax.annotation.Nullable;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.SimpleJsonResourceReloadListener;
import net.minecraft.tags.TagKey;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.profiling.ProfilerFiller;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.fluids.FluidStack;

/**
 * Gas let into the open and gas burnt off (#954), from the {@code "gases"} section of the {@code exile/pollution/*.json}
 * files (air_mixes.json holds it):
 * <pre>{ "gases": { "vent_per_bucket": 0.1, "flare_per_bucket": 0.025, "vented_mix": { "carbon_dioxide": 1 },
 *   "rows": { "chemlib:methane_fluid": { "vent": 0.3, "vented": { "carbon_dioxide": 1 }, "flared": { "carbon_dioxide": 1 } },
 *             "chemlib:hydrogen_fluid": { "vent": 0, "flare": 0 }, "#c:some_gas": { ... } } } }</pre>
 * A gas is any fluid lighter than air (ChemLib's own test) or one with a row. Venting a bucket raw puts {@code vent}
 * air of its {@code vented} makeup in the region ({@link PollutionService#vent}); burning it in a flare puts in
 * {@code flare} air of its {@code flared} makeup, the burner's own smoke mix by default ({@link #flaring}). A row's
 * missing figure takes the section's default. Flaring is meant to be the milder road: keep {@code flare} under
 * {@code vent}. Burners other mods own are read through a {@link #meter}, which says what one burns and how fast.
 */
public final class GasAir extends SimpleJsonResourceReloadListener {
    public static final GasAir INSTANCE = new GasAir();
    /** Ticks in a minute of play: a burner's mB a tick times this is its mB a minute. */
    static final double TICKS_PER_MINUTE = 1200;

    private static final List<Meter> METERS = new CopyOnWriteArrayList<>();

    /** Air of one makeup that a release puts in the region (per minute, for a burner). */
    public record Release(double air, Mix mix) {}

    /** One gas's row; a null field takes the section's default. */
    record Row(@Nullable Double vent, @Nullable Mix vented, @Nullable Double flare, @Nullable Mix flared) {}

    /** A fluid burner another mod owns: which entities it knows, what one burns now, and how fast (mB a tick). */
    private record Meter(Predicate<BlockEntity> knows, Function<BlockEntity, FluidStack> fuel, ToDoubleFunction<BlockEntity> mbPerTick) {}

    private volatile double ventPerBucket = 0.1;
    private volatile double flarePerBucket = 0.025;
    private volatile Mix ventedMix = Mix.of(Map.of(Compound.CARBON_DIOXIDE, 1.0));
    private volatile Map<ResourceLocation, Row> byFluid = Map.of();
    private volatile List<Map.Entry<TagKey<Fluid>, Row>> byTag = List.of();

    private GasAir() { super(new Gson(), "exile/pollution"); }

    /**
     * Registers a burner whose smoke follows the gas it burns (a compat adapter, as {@link PollutionTable#workProbe}):
     * {@code knows} picks the entities, {@code fuel} says what one burns, {@code mbPerTick} how fast (0 when idle).
     */
    public static void meter(Predicate<BlockEntity> knows, Function<BlockEntity, FluidStack> fuel, ToDoubleFunction<BlockEntity> mbPerTick) {
        METERS.add(new Meter(knows, fuel, mbPerTick));
    }

    /** Whether a fluid counts as a gas: lighter than air, or given a row. */
    public boolean gas(Fluid fluid) {
        return fluid != Fluids.EMPTY && (fluid.getFluidType().isLighterThanAir() || row(fluid) != null);
    }

    /** What venting this gas raw puts in the air: its row's air per bucket, of its vented makeup. */
    public Release vented(FluidStack gas) {
        Row r = row(gas.getFluid());
        double per = r != null && r.vent() != null ? r.vent() : ventPerBucket;
        return new Release(Math.max(0, per) * gas.getAmount() / 1000.0, r != null && r.vented() != null ? r.vented() : ventedMix);
    }

    /** What burning {@code mb} of this fuel in a flare puts in the air; {@code own} is the burner's smoke mix. */
    public Release flared(FluidStack fuel, double mb, Mix own) {
        Row r = fuel.isEmpty() ? null : row(fuel.getFluid());
        double per = r != null && r.flare() != null ? r.flare() : flarePerBucket;
        return new Release(Math.max(0, per) * mb / 1000.0, r != null && r.flared() != null ? r.flared() : own);
    }

    /** The air per minute a metered burner puts in the air now, or null when no meter knows it or it is idle. */
    @Nullable
    public Release flaring(BlockEntity be) {
        if (METERS.isEmpty()) return null;
        for (Meter m : METERS) {
            if (!m.knows().test(be)) continue;
            double rate = m.mbPerTick().applyAsDouble(be);
            if (!(rate > 0)) return null;
            return flared(m.fuel().apply(be), rate * TICKS_PER_MINUTE, AirMixes.INSTANCE.block(be.getBlockState()));
        }
        return null;
    }

    @Nullable
    private Row row(Fluid fluid) {
        Row r = byFluid.get(BuiltInRegistries.FLUID.getKey(fluid));
        if (r == null) for (Map.Entry<TagKey<Fluid>, Row> t : byTag) if (fluid.is(t.getKey())) return t.getValue();
        return r;
    }

    @Nullable
    private static Double number(JsonObject o, String key) { return o.has(key) ? GsonHelper.getAsDouble(o, key) : null; }

    @Nullable
    private static Mix mix(JsonObject o, String key) { return o.has(key) ? AirMixes.parse(GsonHelper.getAsJsonObject(o, key)) : null; }

    @Override
    protected void apply(Map<ResourceLocation, JsonElement> files, ResourceManager rm, ProfilerFiller profiler) {
        Map<ResourceLocation, Row> fluids = new HashMap<>();
        Map<TagKey<Fluid>, Row> tags = new LinkedHashMap<>();
        double[] per = {0.1, 0.025};
        Mix[] vented = {Mix.of(Map.of(Compound.CARBON_DIOXIDE, 1.0))};
        files.forEach((file, json) -> {
            try {
                JsonObject root = json.getAsJsonObject();
                if (!root.has("gases")) return;
                JsonObject g = GsonHelper.getAsJsonObject(root, "gases");
                if (g.has("vent_per_bucket")) per[0] = GsonHelper.getAsDouble(g, "vent_per_bucket");
                if (g.has("flare_per_bucket")) per[1] = GsonHelper.getAsDouble(g, "flare_per_bucket");
                if (g.has("vented_mix")) vented[0] = AirMixes.parse(GsonHelper.getAsJsonObject(g, "vented_mix"));
                if (!g.has("rows")) return;
                for (Map.Entry<String, JsonElement> e : GsonHelper.getAsJsonObject(g, "rows").entrySet()) {
                    JsonObject o = e.getValue().getAsJsonObject();
                    Row row = new Row(number(o, "vent"), mix(o, "vented"), number(o, "flare"), mix(o, "flared"));
                    if (e.getKey().startsWith("#")) tags.put(TagKey.create(Registries.FLUID, ResourceLocation.parse(e.getKey().substring(1))), row);
                    else fluids.put(ResourceLocation.parse(e.getKey()), row);
                }
            } catch (RuntimeException ex) {
                ExileCore.LOGGER.error("Bad gas rows in {}: {}", file, ex.getMessage());
            }
        });
        ventPerBucket = Math.max(0, per[0]);
        flarePerBucket = Math.max(0, per[1]);
        ventedMix = vented[0];
        byFluid = Map.copyOf(fluids);
        byTag = List.copyOf(new ArrayList<>(tags.entrySet()));
        ExileCore.LOGGER.info("Exile Core: {} gas rows, {} air a bucket vented, {} flared", byFluid.size() + byTag.size(), ventPerBucket, flarePerBucket);
    }
}
