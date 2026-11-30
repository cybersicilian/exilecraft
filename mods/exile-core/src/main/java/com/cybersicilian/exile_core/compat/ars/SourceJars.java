package com.cybersicilian.exile_core.compat.ars;

import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.ResonanceFluidHandler;
import com.cybersicilian.exile_core.compat.resonance.ResonanceStore;
import com.hollingsworth.arsnouveau.api.source.ISourceCap;
import com.hollingsworth.arsnouveau.setup.registry.BlockRegistry;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;

/**
 * Ars Nouveau's Source jars get a Liquid Resonance face (#384, docs/progression/magic-roots.md, Hold): Create pipes
 * fill and drain them at 1 mB = 1 Source, so pipes are the Source jar's filler now that Ars' sourcelinks are cut.
 * Loaded only when Ars and CEI are ({@code ExileCompat}). The creative jar is its own block entity type and gets no
 * face: it would be an endless tap.
 */
public final class SourceJars {
    private SourceJars() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(SourceJars::register);
    }

    private static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BlockRegistry.SOURCE_JAR_TILE.get(),
                (jar, side) -> new ResonanceFluidHandler(new JarStore(jar.getSourceStorage())));
    }

    /** A jar's Source as a {@link ResonanceStore}, through Ars' public {@link ISourceCap}. */
    record JarStore(ISourceCap source) implements ResonanceStore {
        @Override
        public ResonanceUnit unit() {
            return ResonanceUnit.ARS_SOURCE;
        }

        @Override
        public long stored() {
            return source.getSource();
        }

        @Override
        public long capacity() {
            return source.getSourceCapacity();
        }

        @Override
        public void add(long amount) {
            if (amount > 0) source.receiveSource(Math.toIntExact(amount), false);
            else if (amount < 0) source.extractSource(Math.toIntExact(-amount), false);
        }

        @Override
        public long maxIn() {
            return source.canReceive() ? source.getMaxReceive() : 0;
        }

        @Override
        public long maxOut() {
            return source.canExtract() ? source.getMaxExtract() : 0;
        }
    }
}
