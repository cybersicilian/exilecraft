package com.cybersicilian.exile_core.compat.botania;

import com.cybersicilian.exile.rules.units.ResonanceUnit;
import com.cybersicilian.exile_core.compat.resonance.ResonanceFluidHandler;
import com.cybersicilian.exile_core.compat.resonance.ResonanceStore;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import vazkii.botania.api.mana.ManaPool;
import vazkii.botania.common.block.block_entity.BotaniaBlockEntities;
import vazkii.botania.common.block.mana.ManaPoolBlock;

/**
 * Botania's mana pools get a Liquid Resonance face (#384, docs/progression/magic-roots.md, Hold): Create pipes fill
 * and drain every pool, diluted and fabulous ones included, at 1 mB = 100 mana. Loaded only when Botania and CEI are
 * ({@code ExileCompat}). The creative pool gets no face: it always reads full, so a pump on it would be an endless
 * Resonance tap, and nothing is infinite before Act 7.
 */
public final class ManaPools {
    private ManaPools() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(ManaPools::register);
    }

    private static void register(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, BotaniaBlockEntities.MANA_POOL, (pool, side) ->
                pool.getBlockState().getBlock() instanceof ManaPoolBlock block && !block.isCreative()
                        ? new ResonanceFluidHandler(new PoolStore(pool))
                        : null);
    }

    /** A pool's mana as a {@link ResonanceStore}, through Botania's public {@link ManaPool} API. */
    record PoolStore(ManaPool pool) implements ResonanceStore {
        @Override
        public ResonanceUnit unit() {
            return ResonanceUnit.BOTANIA_MANA;
        }

        @Override
        public long stored() {
            return pool.getCurrentMana();
        }

        @Override
        public long capacity() {
            return pool.getMaxMana();
        }

        @Override
        public void add(long amount) {
            pool.receiveMana(Math.toIntExact(amount));
        }
    }
}
