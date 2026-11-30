package com.cybersicilian.exile_core.compat.enderio;

import com.cybersicilian.exile.rules.wiring.WireColour;
import com.cybersicilian.exile_core.ExileCore;
import com.enderio.enderio.api.EnderIORegistries;
import com.enderio.enderio.api.conduits.Conduit;
import com.enderio.enderio.api.conduits.ConduitType;
import com.enderio.enderio.api.conduits.connection.path.PriorityConnectionPathComparator;
import com.enderio.enderio.api.conduits.screen.RegisterConduitScreenTypesEvent;
import com.enderio.enderio.client.content.conduits.gui.screen_type.EnergyConduitScreenType;
import com.enderio.enderio.content.conduits.type.energy.EnergyConduitConnectionConfig;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Ender IO is the pack's energy conduit (#22): four energy wire colours, each its own conduit type so all four fit in
 * one tile and never join. Loaded only when Ender IO is ({@code ExileCompat}). Data: the four conduits in
 * {@code data/exile_core/enderio/conduit/}, their recipes in {@code data/exile_core/recipe/wiring/}; the rest of Ender
 * IO is cut by the progression ledger (docs/progression/ledger/wiring.csv). Design notes: docs/wiring-conduits.md.
 */
public final class EnergyWires {
    private static final DeferredRegister<ConduitType<?, ?>> TYPES =
            DeferredRegister.create(EnderIORegistries.CONDUIT_TYPE, ExileCore.MODID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileCore.MODID);

    private static final Map<WireColour, Supplier<ConduitType<EnergyWire, EnergyConduitConnectionConfig>>> BY_COLOUR =
            new EnumMap<>(WireColour.class);

    static {
        for (WireColour colour : WireColour.values()) {
            BY_COLOUR.put(colour, TYPES.register(colour.wirePath(), () -> build(colour)));
        }
    }

    public static final Supplier<RecipeSerializer<FacadePaintRecipe>> PAINT_FACADE =
            SERIALIZERS.register("paint_facade", () -> new SimpleCraftingRecipeSerializer<>(FacadePaintRecipe::new));

    private EnergyWires() {}

    /** Built like Ender IO's own energy type: exposes FE, caches paths, sends by connection priority. */
    private static ConduitType<EnergyWire, EnergyConduitConnectionConfig> build(WireColour colour) {
        return ConduitType.builder(EnergyWire.codec(colour), EnergyConduitConnectionConfig.TYPE)
                .exposeCapability(Capabilities.EnergyStorage.BLOCK)
                .doesRequireNetworkCaches()
                .connectionComparator((a, b) -> Integer.compare(
                        b.connectionConfig(EnergyConduitConnectionConfig.TYPE).priority(),
                        a.connectionConfig(EnergyConduitConnectionConfig.TYPE).priority()))
                .connectionComparerFromReference(new PriorityConnectionPathComparator(conn -> conn.node()
                        .getConnectionConfig(conn.connectionSide(), EnergyConduitConnectionConfig.TYPE).priority()))
                .build();
    }

    public static ConduitType<EnergyWire, EnergyConduitConnectionConfig> type(WireColour colour) {
        return BY_COLOUR.get(colour).get();
    }

    /** The data-defined conduit of one colour, {@code exile_core:<colour>_wire}. */
    public static ResourceKey<Conduit<?, ?>> key(WireColour colour) {
        return ResourceKey.create(EnderIORegistries.Keys.CONDUIT,
                ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, colour.wirePath()));
    }

    public static Holder<Conduit<?, ?>> conduit(HolderLookup.Provider registries, WireColour colour) {
        return registries.lookupOrThrow(EnderIORegistries.Keys.CONDUIT).getOrThrow(key(colour));
    }

    public static void init(IEventBus modBus) {
        TYPES.register(modBus);
        SERIALIZERS.register(modBus);
        if (FMLEnvironment.dist == Dist.CLIENT) Client.init(modBus);
    }

    /** The wires' connection screen is Ender IO's energy screen (insert, extract, redstone control, priority). */
    private static final class Client {
        static void init(IEventBus modBus) {
            modBus.addListener((RegisterConduitScreenTypesEvent e) -> {
                for (WireColour colour : WireColour.values()) e.register(type(colour), new EnergyConduitScreenType());
            });
        }
    }
}
