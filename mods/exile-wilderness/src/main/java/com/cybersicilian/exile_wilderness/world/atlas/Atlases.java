package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The atlas's registrations: its contents component, the item, its copy recipe, and the server tick that draws its maps. */
public final class Atlases {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ExileWilderness.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AtlasContents>> CONTENTS =
            COMPONENTS.register("atlas", () -> DataComponentType.<AtlasContents>builder()
                    .persistent(AtlasContents.CODEC).networkSynchronized(AtlasContents.STREAM_CODEC).build());
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<AtlasPin>>> PINS =
            COMPONENTS.register("atlas_pins", () -> DataComponentType.<List<AtlasPin>>builder()
                    .persistent(AtlasPin.CODEC).networkSynchronized(AtlasPin.STREAM).build());
    public static final DeferredItem<AtlasItem> ATLAS = WildBlocks.ITEMS.register("atlas", () -> new AtlasItem(new Item.Properties()));
    public static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS =
            DeferredRegister.create(Registries.RECIPE_SERIALIZER, ExileWilderness.MODID);
    /** Atlas + book: a second atlas with the same maps ({@link AtlasCopyRecipe}, #2974). */
    public static final Supplier<RecipeSerializer<AtlasCopyRecipe>> COPY = SERIALIZERS.register("atlas_copy",
            () -> new SimpleCraftingRecipeSerializer<>(AtlasCopyRecipe::new));

    private Atlases() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        SERIALIZERS.register(modBus);
        NeoForge.EVENT_BUS.addListener(AtlasTicker::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AtlasTicker::onLogout);
        NeoForge.EVENT_BUS.addListener(AtlasTicker::onClone);
        CompassBearing.init(modBus);
        modBus.addListener(AtlasBind::register);
        modBus.addListener(AtlasPin.Edit::register);
        modBus.addListener(PartySignals::register);
        NeoForge.EVENT_BUS.addListener(PartySignals::tick);
        NeoForge.EVENT_BUS.addListener(PartySignals::logout);
        NeoForge.EVENT_BUS.addListener(PartySignals::unload);
        NeoForge.EVENT_BUS.addListener(PartySignals::stop);
        NeoForge.EVENT_BUS.addListener(PartySignals::changedWorld);
        NeoForge.EVENT_BUS.addListener(PartySignals::clonePlayer);
        modBus.addListener(SurveyReadings::register); // the theodolite's and star chart's layers (#1790)
    }
}
