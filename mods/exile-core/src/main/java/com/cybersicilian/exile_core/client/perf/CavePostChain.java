package com.cybersicilian.exile_core.client.perf;

import com.mojang.blaze3d.pipeline.RenderTarget;
import java.io.IOException;
import java.util.Collections;
import java.util.WeakHashMap;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;

/** Alex's Caves 1.1.3. Compile at reload and expand the two private buffers just before their first draw. */
public final class CavePostChain extends PostChain {
    private static final Set<CavePostChain> expanded = Collections.newSetFromMap(new WeakHashMap<>());
    private int width, height;
    private boolean used;

    public static PostChain create(TextureManager textures, ResourceProvider provider, RenderTarget screen,
                                   ResourceLocation id) throws IOException {
        return create(textures, provider, screen, id, true);
    }

    /** Only color-only swap targets participate. Ordinary RenderTargets stay independent. */
    public interface Scratch {
        interface Pass extends AutoCloseable {
            @Override void close();
        }
        Pass beginPasses();
    }

    private static Scratch.Pass begin(PostChain chain) {
        return chain.getTempTarget("swap") instanceof Scratch scratch ? scratch.beginPasses() : null;
    }

    /** An optional reserve only handles the registry's final target. */
    public interface Output {
        void activate();
        void leave();
    }

    /** Marker for chains whose owners immediately resize all targets before drawing. */
    public static final class Eager extends PostChain {
        private final boolean loaded;
        private final Output output;

        private Eager(TextureManager textures, ResourceProvider provider, RenderTarget screen,
                      ResourceLocation id) throws IOException {
            super(textures, provider, screen, id);
            output = getTempTarget("final") instanceof Output target ? target : null;
            loaded = true;
        }

        /** A null result delegates custom chains to the original constructor. */
        public static Eager screenEffect(TextureManager textures, ResourceProvider provider, RenderTarget screen,
                                         ResourceLocation id) throws IOException {
            if (!id.getNamespace().equals("minecraft") || screen.viewWidth <= 1 || screen.viewHeight <= 1)
                return null;
            if (!id.getPath().equals("shaders/post/blur.json")
                    && !id.getPath().equals("shaders/post/entity_outline.json")) return null;
            var resource = provider.getResource(id).orElse(null);
            if (resource == null || resource.source() == null || !"vanilla".equals(resource.sourcePackId()))
                return null;
            return new Eager(textures, provider, screen, id);
        }

        @Override public void close() {
            if (output != null) output.leave();
            super.close();
        }

        @Override public void process(float time) {
            if (output != null) output.activate();
            try (var pass = begin(this)) {
                super.process(time);
            }
        }

        /** PostChain adds the bundled targets inside its constructor. */
        public boolean loadingTargets() {
            return !loaded;
        }
    }

    public static PostChain create(TextureManager textures, ResourceProvider provider, RenderTarget screen,
                                   ResourceLocation id, boolean defer) throws IOException {
        if (screen.viewWidth > 1 && screen.viewHeight > 1 && bundled(provider, id))
            return defer ? new CavePostChain(textures, provider, screen, id)
                    : new Eager(textures, provider, screen, id);
        return new PostChain(textures, provider, screen, id);
    }

    private static boolean bundled(ResourceProvider provider, ResourceLocation id) {
        if (!"alexscaves".equals(id.getNamespace())) return false;
        return switch (id.getPath()) {
            case "shaders/post/irradiated.json", "shaders/post/hologram.json", "shaders/post/purple_witch.json" -> {
                var resource = provider.getResource(id).orElse(null);
                yield resource != null && resource.source() != null && "mod/alexscaves".equals(resource.sourcePackId());
            }
            default -> false;
        };
    }

    private CavePostChain(TextureManager textures, ResourceProvider provider, RenderTarget screen,
                          ResourceLocation id) throws IOException {
        super(textures, provider, screen, id);
        width = screen.viewWidth;
        height = screen.viewHeight;
    }

    @Override public void addTempTarget(String name, int w, int h) {
        // Called virtually by PostChain's constructor. Its full-size list excludes these two
        // placeholders. Keep the original target identities, depth, stencil and pass references.
        if (width == 0 && ("swap".equals(name) || "final".equals(name)))
            super.addTempTarget(name, 1, 1);
        else super.addTempTarget(name, w, h);
    }

    @Override public void resize(int w, int h) {
        super.resize(w, h); // Keep projection and pass matrices current even while idle.
        width = w;
        height = h;
        if (used) resizeTargets();
    }

    private void resizeTargets() {
        getTempTarget("swap").resize(width, height, Minecraft.ON_OSX);
        getTempTarget("final").resize(width, height, Minecraft.ON_OSX);
    }

    public void prepareForDraw() {
        if (used) return;
        TargetBindings.preserving(this::resizeTargets);
        used = true;
        expanded.add(this);
    }

    /** Run between frames at the menu. Leave bound targets alone and retain the latest window size. */
    public static void releaseAtMenu() {
        if (expanded.isEmpty()) return;
        var it = expanded.iterator();
        while (it.hasNext()) {
            var chain = it.next();
            var swap = chain.getTempTarget("swap");
            var output = chain.getTempTarget("final");
            if (TargetBindings.bound(swap) || TargetBindings.bound(output)) continue;
            TargetBindings.preserving(() -> {
                swap.resize(1, 1, Minecraft.ON_OSX);
                output.resize(1, 1, Minecraft.ON_OSX);
            });
            chain.used = false;
            it.remove();
        }
    }

    @Override public void close() {
        expanded.remove(this);
        super.close();
    }

    @Override public void process(float time) {
        prepareForDraw(); // A queued effect can run without an earlier getRenderTargetFor.
        try (var pass = begin(this)) {
            super.process(time);
        }
    }
}
