package com.cybersicilian.exile_core.wiring.client;

import com.cybersicilian.exile_core.wiring.WireBundleBlockEntity;
import com.cybersicilian.exile_core.wiring.WireReveal;
import com.cybersicilian.exile_core.wiring.Wiring;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;

/** The wires' client side: their model, the facade paint's tint, and redrawing facades when the reveal changes. */
public final class WiringClient {
    private WiringClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(WiringClient::wrap);
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(Wiring.ACTUATED_BE.get(), ActuatedRenderer::new));   // #3388
        modBus.addListener((RegisterColorHandlersEvent.Block e) -> e.register((state, level, pos, tint) -> {
            if (level == null || pos == null || !(level.getBlockEntity(pos) instanceof WireBundleBlockEntity be)) return -1;
            BlockState paint = be.look().facade();
            return paint == null ? -1 : Minecraft.getInstance().getBlockColors().getColor(paint, level, pos, tint);
        }, Wiring.BUNDLE.get(), Wiring.SIGNAL_BUNDLE.get()));
        NeoForge.EVENT_BUS.addListener(WiringClient::tick);
        NeoForge.EVENT_BUS.addListener((LevelEvent.Unload e) -> {
            if (e.getLevel().isClientSide()) WireReveal.facades().clear();
        });
    }

    private static void wrap(ModelEvent.ModifyBakingResult e) {
        WireBundleModel.clear();
        Map<ModelResourceLocation, BakedModel> models = e.getModels();
        for (Block block : List.of(Wiring.BUNDLE.get(), Wiring.SIGNAL_BUNDLE.get())) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
                BakedModel model = models.get(key);
                if (model != null) models.put(key, new WireBundleModel(model));
            }
        }
    }

    /** Holding a wrench or putting goggles on (or off) redraws every loaded facade. */
    private static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        boolean now = mc.player != null && WireReveal.reveals(mc.player);
        if (now == WireReveal.shown()) return;
        WireReveal.setShown(now);
        for (BlockPos p : WireReveal.facades()) mc.levelRenderer.setBlocksDirty(p.getX(), p.getY(), p.getZ(), p.getX(), p.getY(), p.getZ());
    }
}
