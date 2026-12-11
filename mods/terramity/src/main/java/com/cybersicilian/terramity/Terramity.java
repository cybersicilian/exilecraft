package com.cybersicilian.terramity;

import com.cybersicilian.terramity.block.PortBlocks;
import com.cybersicilian.terramity.entity.PortEntities;
import com.cybersicilian.terramity.item.PortItems;
import com.cybersicilian.terramity.registry.PortEffects;
import com.cybersicilian.terramity.registry.PortParticles;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Terramity (Aurukel), trimmed and ported to NeoForge 1.21.1 for Exilecraft with the author's permission.
 * What is kept and cut is in FORK.md; the plan is issue #668.
 */
@Mod(Terramity.MOD_ID)
public final class Terramity {
    public static final String MOD_ID = "terramity";

    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MOD_ID);

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("terramity", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.terramity"))
                    .icon(() -> new ItemStack(PortBlocks.get("moonstone_bricks").get()))
                    .displayItems((params, out) -> {
                        PortBlocks.BLOCK_ITEMS.values().forEach(item -> out.accept(item.get()));
                        PortItems.accept(out::accept);
                    })
                    .build());

    public Terramity(IEventBus modBus) {
        PortBlocks.register(modBus);
        com.cybersicilian.terramity.block.MoondrillCannon.init();
        com.cybersicilian.terramity.block.SpireBlocks.init();
        com.cybersicilian.terramity.block.StygianBlood.register(modBus);
        PortItems.register(modBus);
        PortSounds.register(modBus);
        PortEntities.register(modBus);
        PortEffects.register(modBus);
        PortParticles.register(modBus);
        TABS.register(modBus);
        modBus.addListener(Terramity::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        // TerraBlender is optional: without it the Scorched Caves simply don't generate.
        if (ModList.get().isLoaded("terrablender")) {
            event.enqueueWork(com.cybersicilian.terramity.world.ScorchedCavesRegion::register);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
