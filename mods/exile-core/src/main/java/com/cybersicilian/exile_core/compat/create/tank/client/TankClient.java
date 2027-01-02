package com.cybersicilian.exile_core.compat.create.tank.client;

import com.cybersicilian.exile_core.compat.create.tank.TankTiers;
import com.simibubi.create.content.fluids.tank.FluidTankBlockEntity;
import com.simibubi.create.content.fluids.tank.FluidTankModel;
import com.simibubi.create.content.fluids.tank.FluidTankRenderer;
import com.simibubi.create.foundation.model.ModelSwapper;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

/** Called only by the optional Create integration on the physical client.
 * The controller owns its level, window toggle, boiler dial and render bounds.
 * Only the block models get the connected skin. The held items keep their trim. */
public final class TankClient {
    private TankClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener(TankClient::layers);
        modBus.addListener(TankClient::renderers);
        modBus.addListener(TankClient::models);
    }

    // Create registers the layer on each block, separately from its model
    // wrapper. Reusing the tank model alone leaves these windows opaque.
    @SuppressWarnings({"deprecation", "removal"})
    private static void layers(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            for (var grade : TankTiers.GRADES)
                ItemBlockRenderTypes.setRenderLayer(grade.block(), RenderType.cutoutMipped());
        });
    }

    private static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        for (var grade : TankTiers.GRADES)
            event.<FluidTankBlockEntity>registerBlockEntityRenderer(grade.type(), VesselRenderer::new);
    }

    /** A player standing at the upper sight may be more than 64 blocks
     * from the bottom controller. Keep Create's cached, sized bounds and
     * the ordinary view range. Only the distance origin changes. */
    private static final class VesselRenderer extends FluidTankRenderer {
        VesselRenderer(BlockEntityRendererProvider.Context context) {
            super(context);
        }

        @Override
        public boolean shouldRender(FluidTankBlockEntity tank, Vec3 camera) {
            if (!tank.isController()) return false;
            double range = getViewDistance();
            return getRenderBoundingBox(tank).distanceToSqr(camera) < range * range;
        }
    }

    private static void models(ModelEvent.ModifyBakingResult event) {
        for (var grade : TankTiers.GRADES) wrap(event, grade.block());
    }

    private static void wrap(ModelEvent.ModifyBakingResult event, Block block) {
        // One wrapper around the entire baked state, including every multipart
        // trim. Create culls internal faces and only shifts its own tank sprites.
        var models = event.getModels();
        for (var key : ModelSwapper.getAllBlockStateModelLocations(block)) {
            models.computeIfPresent(key, (id, original) ->
                    original instanceof FluidTankModel ? original : FluidTankModel.standard(original));
        }
    }
}
