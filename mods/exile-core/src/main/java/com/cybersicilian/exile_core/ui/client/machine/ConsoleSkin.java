package com.cybersicilian.exile_core.ui.client.machine;

import static com.cybersicilian.exile_core.ui.client.machine.InstrumentBook.*;

import com.google.gson.JsonObject;
import net.minecraft.resources.ResourceLocation;

/** A multiply-tinted panel, directional metal stock, and the depth of the
 * seats cut into this casting. Resource packs can override any one field. */
record ConsoleSkin(ResourceLocation backing,ResourceLocation grain,int casting,int trim,int glaze,double recess,RadiantGlass radiance) {
    static final ConsoleSkin STANDARD=new ConsoleSkin(
            ResourceLocation.fromNamespaceAndPath("exile_core","textures/formed/mill/stock_g_414651.png"),
            SurfaceMesh.WHITE,0x534948,0xb98540,0x886b60,1,RadiantGlass.DEFAULT);

    ConsoleSkin patch(JsonObject value) {
        fields(value,"backing","grain","casting","trim","glaze","recess","radiance");
        return new ConsoleSkin(texture(value,"backing",backing),texture(value,"grain",grain),
                colour(value,"casting",casting),colour(value,"trim",trim),colour(value,"glaze",glaze),
                number(value,"recess",.5,1.5,recess),
                value.has("radiance")?radiance.patch(object(value,"radiance")):radiance);
    }

    private static ResourceLocation texture(JsonObject value,String name,ResourceLocation fallback) {
        if (!value.has(name)) return fallback;
        var texture=ResourceLocation.tryParse(string(value,name));
        check(texture!=null && texture.getPath().startsWith("textures/") && texture.getPath().endsWith(".png")
                && !texture.getPath().contains(".."),"Invalid housing "+name+" texture");
        return texture;
    }

    static int colour(JsonObject value,String key,int fallback) {
        if(!value.has(key))return fallback;
        var code=string(value,key);
        check(code.matches("[A-Fa-f0-9]{6}"),"Expected an RGB housing colour");
        return Integer.parseInt(code,16);
    }
}
