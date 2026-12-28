package net.minecraft.client.renderer;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.util.HashMap;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

/** Only model target creation and lookup. This fixture cannot validate GL state or pixels. */
public class PostChain {
    private final HashMap<String, RenderTarget> targets = new HashMap<>();
    public PostChain(TextureManager textures, ResourceProvider resources, RenderTarget screen, ResourceLocation id) {
        for (String name : new String[]{"swap", "final"}) addTempTarget(name, screen.viewWidth, screen.viewHeight);
    }
    public void addTempTarget(String name, int w, int h) {
        RenderTarget target = new RenderTarget();
        target.resize(w, h, false);
        targets.put(name, target);
    }
    public RenderTarget getTempTarget(String name) { return targets.get(name); }
    public void resize(int w, int h) {}
    public void process(float time) {}
    public void close() { targets.clear(); }
}
