package com.cybersicilian.exile_commons;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_commons.economy.EconomyData;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import com.cybersicilian.exile_commons.world.CoinDrops;
import com.cybersicilian.exile_commons.world.CommonsCommands;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.Keeping;
import com.cybersicilian.exile_commons.world.RoomViewNetwork;
import com.mojang.logging.LogUtils;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

/**
 * Exile Commons: settlements, their market and people, the four coins, and chunk keeping paid by the economy.
 * The economy itself is plain Java in economy/, town/, keeping/ and room/; this class wires it into the game.
 */
@Mod(ExileCommons.MOD_ID)
public final class ExileCommons {
    public static final String MOD_ID = "exile_commons";
    public static final Logger LOG = LogUtils.getLogger();

    public ExileCommons(IEventBus modBus, ModContainer container) {
        CommonsRegistries.register(modBus);
        modBus.addListener(Keeping::registerController);
        modBus.addListener(CommonsRegistries::creativeTab);
        modBus.addListener(CommonsRegistries::capabilities);
        modBus.addListener(RoomViewNetwork::register);
        modBus.addListener((net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent event) ->
                event.put(CommonsRegistries.TOWNSPERSON.get(), TownspersonEntity.createAttributes().build()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.AddReloadListenerEvent event) ->
                event.addListener(new ResidentDefinitions()));

        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent event) -> event.addListener(EconomyData.INSTANCE));
        NeoForge.EVENT_BUS.register(DailyTick.class);
        NeoForge.EVENT_BUS.register(CoinDrops.class);
        NeoForge.EVENT_BUS.addListener(CommonsCommands::register);

        if (FMLEnvironment.dist == Dist.CLIENT) {
            NeoForge.EVENT_BUS.register(com.cybersicilian.exile_commons.client.RoomViewCapture.class);
        }
    }

    public static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
