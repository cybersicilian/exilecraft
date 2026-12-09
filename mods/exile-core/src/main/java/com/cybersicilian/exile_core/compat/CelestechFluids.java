package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.registries.DeferredHolder;

/**
 * CelesTech's fluids on the pack's one pipe system and one set of gases (#940). Its machines open their fluid ports to
 * Create's pipes ({@link #CONDUITS}): a Create fluid part beside a machine face counts as a conduit that serves every
 * liquid and gas port there, chosen on the machine's screen as with CelesTech's own pipes, which are cut. Its code-made
 * hydrogen, oxygen, helium, argon and nitrogen are ChemLib's ({@link #chemLib}); its liquid gases, deuterium, nebula
 * and enriched gas, air and plasma stay its own. CelesTech is named by string, so Exile Core needs no CelesTech on its
 * compile path; with its API changed, the pipe bridge logs once and stays off.
 */
public final class CelestechFluids {
    /** Blocks that carry fluid to a CelesTech machine face: Create's pipes, pumps, valves and tanks. */
    public static final TagKey<Block> CONDUITS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "celestech_fluid_conduits"));

    private static final String PKG = "com.crist.celestech.";
    /** CelesTech fluid ids (its {@code Fluido.id}) that are ChemLib elements. */
    private static final Set<String> ELEMENTS = Set.of("hydrogen", "oxygen", "helium", "argon", "nitrogen");
    private static final Set<String> FLUID_PORTS = Set.of("LIQUIDO", "GAS", "FLUIDO");
    private static final Map<String, DeferredHolder<Fluid, Fluid>> GASES = new ConcurrentHashMap<>();

    private static volatile Boolean chemLibLoaded;
    private static volatile boolean tried;
    private static Object conduit;
    private static MethodHandle portType;

    private CelestechFluids() {}

    /** ChemLib's fluid for CelesTech's fluid {@code id}, or null when CelesTech keeps its own. */
    @Nullable
    public static DeferredHolder<Fluid, Fluid> chemLib(String id) {
        if (!ELEMENTS.contains(id)) return null;
        if (chemLibLoaded == null) chemLibLoaded = ModList.get().isLoaded("chemlib");
        if (!chemLibLoaded) return null;
        return GASES.computeIfAbsent(id, k -> DeferredHolder.create(Registries.FLUID,
                ResourceLocation.fromNamespaceAndPath("chemlib", k + "_fluid")));
    }

    /** CelesTech's conduit record for a Create fluid part at {@code pos}, or null when none stands there. */
    @Nullable
    public static Object conduitAt(Level level, BlockPos pos) {
        return level.getBlockState(pos).is(CONDUITS) ? conduit() : null;
    }

    /** Whether {@code conduit} is the Create one, and so serves {@code port} when that port carries a fluid. */
    public static boolean isCreate(Object conduit) { return conduit != null && conduit == CelestechFluids.conduit; }

    public static boolean fluidPort(Object port) {
        try {
            return FLUID_PORTS.contains(((Enum<?>) portType.invoke(port)).name());
        } catch (Throwable t) {
            throw new IllegalStateException("CelesTech port read failed", t);
        }
    }

    @Nullable
    private static Object conduit() {
        if (tried) return conduit;
        synchronized (CelestechFluids.class) {
            if (tried) return conduit;
            try {
                Class<?> type = Class.forName(PKG + "automatizacion.TipoPuerto"), mode = Class.forName(PKG + "bloque.CableBE$Modo");
                Class<?> record = Class.forName(PKG + "automatizacion.Automatizacion$Conducto");
                portType = MethodHandles.publicLookup().findVirtual(Class.forName(PKG + "automatizacion.Puerto"), "tipo",
                        MethodType.methodType(type));
                conduit = record.getConstructor(type, mode, Fluid.class, Component.class).newInstance(type.getField("LIQUIDO").get(null),
                        mode.getField("NORMAL").get(null), null, Component.translatable("block.create.fluid_pipe"));
            } catch (ReflectiveOperationException | LinkageError e) {
                ExileCore.LOGGER.error("Create pipes stay off CelesTech's machines: its port API changed ({})", e.toString());
                conduit = null;
            }
            tried = true;
            return conduit;
        }
    }
}
