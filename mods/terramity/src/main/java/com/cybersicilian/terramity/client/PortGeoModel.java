package com.cybersicilian.terramity.client;

import com.cybersicilian.terramity.Terramity;
import java.util.function.Function;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

/**
 * A GeckoLib model named by Terramity's file stems: {@code geo/<geo>.geo.json}, {@code animations/<anim>.animation.json}
 * and {@code textures/entities/<texture>.png}, with the texture chosen per entity (fairy colours, boss phases).
 */
public final class PortGeoModel<T extends GeoAnimatable> extends GeoModel<T> {
    private final ResourceLocation geo;
    private final ResourceLocation animation;
    private final Function<T, String> texture;

    public PortGeoModel(String geo, String animation, Function<T, String> texture) {
        this.geo = Terramity.id("geo/" + geo + ".geo.json");
        this.animation = Terramity.id("animations/" + animation + ".animation.json");
        this.texture = texture;
    }

    public static ResourceLocation entityTexture(String stem) {
        return Terramity.id("textures/entities/" + stem + ".png");
    }

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return geo;
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return entityTexture(texture.apply(animatable));
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return animation;
    }
}
