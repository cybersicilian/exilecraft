package com.cybersicilian.exile_core.compat.astikor.client;

import com.cybersicilian.exile_core.compat.astikor.Wheelbarrows;
import com.jusipat.astikorcartsredux.AstikorCartsRedux;
import com.jusipat.astikorcartsredux.client.renderer.texture.AssembledTexture;
import com.jusipat.astikorcartsredux.client.renderer.texture.AssembledTextureFactory;
import com.jusipat.astikorcartsredux.client.renderer.texture.Material;
import java.util.Map;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.TextureAtlasStitchedEvent;

/**
 * The barrow's renderer, model layer and textures. Each wood's texture is painted when the block atlas is stitched, as
 * Astikor paints its carts: the tray from the planks, the rails, handles and spokes from the stripped log, hub and
 * legs from the log, and the tyre from the anvil's iron. A resource pack file at the same path wins.
 */
public final class WheelbarrowClient {
    /** Astikor's names for the woods whose log is not a "log". */
    private static final Map<WoodType, String> LOG = Map.of(WoodType.CRIMSON, "stem", WoodType.WARPED, "stem", WoodType.BAMBOO, "block");

    private WheelbarrowClient() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) ->
                e.registerLayerDefinition(WheelbarrowModel.LAYER, WheelbarrowModel::createLayer));
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) ->
                e.registerEntityRenderer(Wheelbarrows.ENTITY.get(), WheelbarrowRenderer::new));
        modBus.addListener(WheelbarrowClient::paint);
    }

    public static ResourceLocation texture(WoodType wood) {
        return ResourceLocation.fromNamespaceAndPath("exile_core", "textures/entity/wheelbarrow/" + wood.name() + ".png");
    }

    private static void paint(TextureAtlasStitchedEvent event) {
        if (!event.getAtlas().location().equals(TextureAtlas.LOCATION_BLOCKS)) return;
        AssembledTextureFactory factory = new AssembledTextureFactory();
        Material tyre = new Material(ResourceLocation.withDefaultNamespace("block/anvil"), 16).fill(56, 8, 6, 4);
        for (WoodType wood : AstikorCartsRedux.VANILLA_WOOD_TYPES) {
            String log = LOG.getOrDefault(wood, "log");
            factory.add(new AssembledTexture(texture(wood), 64, 64)
                    .add(new Material(block(wood.name() + "_planks"), 16)
                            .fill(0, 0, 56, 22)              // floor, sides, boards
                            .fill(0, 22, 30, 14))
                    .add(new Material(block("stripped_" + wood.name() + "_" + log), 16)
                            .fill(0, 36, 54, 27, Material.R90) // rails and handles, grain along them
                            .fill(56, 14, 4, 3))             // spokes
                    .add(new Material(block(wood.name() + "_" + log), 16)
                            .fill(30, 22, 20, 4)             // axle and hub
                            .fill(56, 0, 4, 5))              // legs
                    .add(tyre));
        }
        factory.bake();
    }

    private static ResourceLocation block(String name) {
        return ResourceLocation.withDefaultNamespace("block/" + name);
    }
}
