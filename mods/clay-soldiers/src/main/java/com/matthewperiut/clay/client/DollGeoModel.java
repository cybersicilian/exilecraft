package com.matthewperiut.clay.client;

import com.matthewperiut.clay.ClayMod;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

/** A GeckoLib model from {@code geo/<name>.geo.json} and {@code animations/<name>.animation.json}, textured per entity. */
public final class DollGeoModel<T extends GeoAnimatable> extends GeoModel<T> {
    private final ResourceLocation geo;
    private final ResourceLocation animation;
    private final Function<T, ResourceLocation> texture;

    public DollGeoModel(String name, Function<T, ResourceLocation> texture) {
        this.geo = ClayMod.id("geo/" + name + ".geo.json");
        this.animation = ClayMod.id("animations/" + name + ".animation.json");
        this.texture = texture;
    }

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return geo;
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return texture.apply(animatable);
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return animation;
    }
}
