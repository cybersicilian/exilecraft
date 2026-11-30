package com.matthewperiut.clay.client;

import com.matthewperiut.clay.entity.horse.HorseDollEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/** A doll horse in its kind's texture. */
public class HorseDollRenderer extends GeoEntityRenderer<HorseDollEntity> {
    public HorseDollRenderer(EntityRendererProvider.Context context, ResourceLocation texture) {
        super(context, new DollGeoModel<>("doll_horse", horse -> texture));
        shadowRadius = 0.1F;
    }
}
