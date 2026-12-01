package com.cybersicilian.exile_core.vanity.dye.client;

import com.cybersicilian.exile_core.ExileCore;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.io.IOException;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;

/**
 * The core shader {@code exile_core:rendertype_dyed_armor}: one program switch over the eighteen dye programs. It reads
 * the piece's texture, takes its luminance and maps it through the program and palette, keeping vanilla's entity
 * lighting, overlay and fog. Each dyed render type sets the uniforms for its own look when it is drawn.
 */
public final class DyeShader {
    private DyeShader() {}

    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rendertype_dyed_armor");

    private static ShaderInstance shader;

    static final RenderStateShard.ShaderStateShard STATE = new RenderStateShard.ShaderStateShard(() -> shader);

    static void register(RegisterShadersEvent e) {
        try {
            e.registerShader(new ShaderInstance(e.getResourceProvider(), ID, DefaultVertexFormat.NEW_ENTITY), s -> shader = s);
        } catch (IOException ex) { // no shader: dyed pieces fall back to a plain tint
            ExileCore.LOGGER.warn("Could not load the dye shader: {}", ex.getMessage());
            shader = null;
        }
    }

    /** Whether dyed pieces can draw through the shader: it loaded, and no shader pack replaces core shaders. */
    static boolean usable() { return shader != null && !ShaderPacks.inUse(); }

    /** The state that sets {@code look}'s uniforms as its render type is drawn (one batch per look). */
    static RenderStateShard.TexturingStateShard uniforms(DyeLook look) {
        float[] palette = look.uniform();
        int program = look.program().ordinal(), size = Math.min(look.palette().size(), DyeLook.SLOTS);
        float speed = look.program().speed;
        return new RenderStateShard.TexturingStateShard("exile_core_dye_uniforms", () -> {
            ShaderInstance s = shader;
            if (s == null) return;
            s.safeGetUniform("Program").set(program);
            s.safeGetUniform("Palette").set(palette);
            s.safeGetUniform("PaletteSize").set(size);
            s.safeGetUniform("Speed").set(speed);
        }, () -> {});
    }
}
