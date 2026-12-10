package com.cybersicilian.exile_wilderness.world.atlas;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.block.WildBlocks;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The atlas's registrations: its contents component, the item, and the server tick that draws its maps. */
public final class Atlases {
    public static final DeferredRegister<DataComponentType<?>> COMPONENTS =
            DeferredRegister.create(Registries.DATA_COMPONENT_TYPE, ExileWilderness.MODID);
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AtlasContents>> CONTENTS =
            COMPONENTS.register("atlas", () -> DataComponentType.<AtlasContents>builder()
                    .persistent(AtlasContents.CODEC).networkSynchronized(AtlasContents.STREAM_CODEC).build());
    public static final DeferredItem<AtlasItem> ATLAS = WildBlocks.ITEMS.register("atlas", () -> new AtlasItem(new Item.Properties()));

    private Atlases() {
    }

    public static void register(IEventBus modBus) {
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener(AtlasTicker::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(AtlasTicker::onLogout);
        modBus.addListener(AtlasBind::register);
    }
}
