package com.cybersicilian.exile_core.multiblock.form.client;

import com.cybersicilian.exile_core.ui.client.machine.InfoPanelRenderer;
import com.cybersicilian.exile_core.multiblock.form.FormRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/**
 * Client side of forming (#2298): the master's renderer, and every model under {@code models/formed/} loaded as a
 * standalone model. The {@code form} blocks are server data, so the client loads the whole folder rather than the
 * models the definitions name; a definition's {@code "model": "<ns>:formed/<name>"} is one of them.
 */
public final class FormClient {
    private FormClient() {}

    private static final String FOLDER = "models/formed";

    public static void init(IEventBus modBus) {
        com.cybersicilian.exile_core.ui.client.machine.MachinePanelScreen.install();   // machine panels (#2552)
        FaceScreen.install();
        JoinedFrames.init(modBus);
        FormPlayback.install();   // unforming played back (#2547)
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(FormRegistry.MASTER_BE.get(), FormedMasterRenderer::new);
            e.registerBlockEntityRenderer(FormRegistry.PART_BE.get(), FacadeRenderer::new);
            e.registerBlockEntityRenderer(FormRegistry.INFO_BE.get(), InfoPanelRenderer::new);
            IntakeRotor.register(e);
            e.registerBlockEntityRenderer(com.cybersicilian.exile_core.multiblock.form.UpgradeLine.ENTITY.get(), LineRenderer::new);
        });
        modBus.addListener((ModelEvent.RegisterAdditional e) -> Minecraft.getInstance().getResourceManager()
                .listResources(FOLDER, file -> file.getPath().endsWith(".json")).keySet().forEach(file -> {
                    String path = file.getPath();
                    String name = path.substring("models/".length(), path.length() - ".json".length());
                    e.register(ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(file.getNamespace(), name)));
                }));
    }
}
