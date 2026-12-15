package com.cybersicilian.exile.compat.trains;

import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackModel;
import java.util.Map;
import net.minecraft.client.renderer.block.BlockModelShaper;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * Our tracks' block models wrapped in Create's {@link TrackModel}, as Create's registrate does for its own tracks
 * ({@code CreateRegistrate.blockModel(() -> TrackModel::new)}): it bends a track on a girder or slope to its neighbours.
 * Their cutout render type is in the models' JSON.
 */
final class PackTracksClient {
    private PackTracksClient() {}

    static void install(IEventBus modBus) {
        modBus.addListener(PackTracksClient::wrap);
    }

    private static void wrap(ModelEvent.ModifyBakingResult event) {
        Map<ModelResourceLocation, BakedModel> models = event.getModels();
        for (DeferredBlock<TrackBlock> track : PackTracks.TRACKS) {
            for (BlockState state : track.get().getStateDefinition().getPossibleStates()) {
                ModelResourceLocation key = BlockModelShaper.stateToModelLocation(state);
                BakedModel model = models.get(key);
                if (model != null && !(model instanceof TrackModel)) models.put(key, new TrackModel(model));
            }
        }
    }
}
