package com.cybersicilian.exile_core.compat.ars.runes;

import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
import com.cybersicilian.exile_core.compat.resonance.ResonanceFluidHandler;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.*;
import java.util.function.Supplier;

public final class Runes {
    static final String ID="exile_core";
    private static final DeferredRegister.Blocks BLOCKS=DeferredRegister.createBlocks(ID);
    private static final DeferredRegister.Items ITEMS=DeferredRegister.createItems(ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES=DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE,ID);
    static final DeferredBlock<RuneBlock> RUNE=BLOCKS.register("resonance_rune",RuneBlock::new);
    static final Supplier<BlockEntityType<RuneEntity>> TYPE=ENTITIES.register("resonance_rune",
        ()-> BlockEntityType.Builder.of(RuneEntity::new,RUNE.get()).build(null));

    public static void init(IEventBus bus) {
        ITEMS.registerSimpleBlockItem("resonance_rune",RUNE);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        RuneSites.init();
        RuneFeeder.init();
        CropSignals.init();
        if(net.neoforged.fml.loading.FMLEnvironment.dist.isClient())CircleInk.init(bus);
        if (ModList.get().isLoaded(LiquidResonance.MOD)) {
            bus.addListener((RegisterCapabilitiesEvent event) ->
                    event.registerBlockEntity(Capabilities.FluidHandler.BLOCK, TYPE.get(),
                            (rune, side) -> new ResonanceFluidHandler(rune.inlet)));
        }
    }
}
