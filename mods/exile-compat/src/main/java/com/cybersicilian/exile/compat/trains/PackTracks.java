package com.cybersicilian.exile.compat.trains;

import com.cybersicilian.exile.compat.ExileCompat;
import com.simibubi.create.content.trains.track.TrackBlock;
import com.simibubi.create.content.trains.track.TrackBlockItem;
import com.simibubi.create.content.trains.track.TrackMaterial;
import com.simibubi.create.content.trains.track.TrackMaterialFactory;
import com.tterrag.registrate.util.nullness.NonNullSupplier;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Steam 'n' Rails track in every pack wood it lacks (#958): a Create track material per wood in the table, registered
 * the way Steam 'n' Rails registers its own woods' (its {@code TrackCompatUtils}) but under our namespace, and only when
 * the wood's mod is loaded. The slab is the sleeper ({@code recipe/train_parts/track_<wood>}); the models and textures are
 * Steam 'n' Rails' compat ones on the wood's own colours (gen_train_parts.py). Create's track block entity takes every
 * material's block ({@code TrackMaterial.allBlocks()}, read when the block entity type registers, after the blocks).
 */
public final class PackTracks {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCompat.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCompat.MOD_ID);
    /** The tracks registered this run (their woods' mods loaded), for the client's models and the creative tab. */
    static final List<DeferredBlock<TrackBlock>> TRACKS = new ArrayList<>();

    private PackTracks() {}

    public static void install(IEventBus modBus, List<TrainPartsTable.Track> tracks) {
        for (TrainPartsTable.Track t : tracks) {
            if (ModList.get().isLoaded(t.mod())) register(t);
        }
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TrainTabs.after(modBus, ResourceLocation.fromNamespaceAndPath("railways", "track_oak"), TRACKS);
        if (FMLEnvironment.dist == Dist.CLIENT) PackTracksClient.install(modBus);
    }

    private static void register(TrainPartsTable.Track t) {
        String name = t.blockName();
        DeferredBlock<TrackBlock> self = DeferredBlock.createBlock(id(name));
        NonNullSupplier<TrackBlock> block = self::get;
        TrackMaterial material = TrackMaterialFactory.make(id(t.wood()))
                .lang(t.name())
                .block(() -> block)
                .particle(t.particle())
                .customModels(partial(t, "tie"), partial(t, "segment_left"), partial(t, "segment_right"))
                .build();
        BLOCKS.register(name, () -> material.createBlock(BlockBehaviour.Properties.of()
                .mapColor(MapColor.METAL).strength(0.8F).sound(SoundType.METAL).noOcclusion()));
        ITEMS.register(name, () -> new TrackBlockItem(self.get(), new Item.Properties()));
        TRACKS.add(self);
    }

    /** One of the three models Create draws a curved track from, made only on the client (Create's factory asks there). */
    private static Supplier<Supplier<PartialModel>> partial(TrainPartsTable.Track t, String part) {
        ResourceLocation model = id("block/track/" + t.wood() + "/" + part);
        return () -> () -> PartialModel.of(model);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCompat.MOD_ID, path);
    }
}
