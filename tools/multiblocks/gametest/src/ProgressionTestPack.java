package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import java.nio.file.Files;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.Pack;
import net.minecraft.server.packs.repository.PackSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AddPackFindersEvent;

/** The GameTest pack repository can skip ordinary world datapacks. Use the
 * exact progression recipes supplied with this run above the mod defaults. */
@EventBusSubscriber(modid=ExileCore.MODID,bus=EventBusSubscriber.Bus.MOD)
public final class ProgressionTestPack {
    private ProgressionTestPack() {}

    @SubscribeEvent
    public static void discover(AddPackFindersEvent event) {
        if (event.getPackType()!=PackType.SERVER_DATA) return;
        String path="testpacks/progression";
        var mod=ModList.get().getModFileById(ExileCore.MODID).getFile();
        if (!Files.isRegularFile(mod.findResource(path+"/pack.mcmeta"))) return;
        event.addPackFinders(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID,path),
                PackType.SERVER_DATA,Component.literal("Exilecraft Progression"),PackSource.BUILT_IN,true,Pack.Position.TOP);
    }
}
