package com.cybersicilian.exile_portals.client;

import com.mojang.blaze3d.platform.GlStateManager;
import java.util.Map;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

/**
 * Exile Lantern lights a window's far side by the far world's rules (#1601). Its terrain programs declare
 * {@code uniform int exileWindow}: 0 for the near world's own terrain, else 1 + the DIM_* code of the world the window
 * shows. Iris knows nothing of it, so this sets it straight through GL on the program Iris has bound for a chunk layer,
 * for the length of the window's draw, and puts it back to 0. A pack that doesn't declare it has no location for it:
 * {@link #supported} is false and the window keeps the flat fallback.
 */
final class LanternWindow {
    static final String UNIFORM = "exileWindow";
    /**
     * Exile Lantern's DIM_* codes ({@code shaders/exile-lantern/shaders/lib/common.glsl}) by dimension id, as its
     * {@code dimension.properties} folders map them. Change the three together.
     */
    private static final Map<String, Integer> WORLDS = Map.ofEntries(
            Map.entry("minecraft:overworld", 0), Map.entry("minecraft:the_nether", 1), Map.entry("minecraft:the_end", 2),
            Map.entry("exile_frontier:gearward", 3), Map.entry("exile_frontier:kiln", 4),
            Map.entry("exile_frontier:stormwire", 5), Map.entry("exile_frontier:prism", 6),
            Map.entry("exile_frontier:dark_realm", 7), Map.entry("aether:the_aether", 8),
            Map.entry("twilightforest:twilight_forest", 9), Map.entry("deeperdarker:otherside", 10),
            Map.entry("rocketnautics:moon", 11), Map.entry("rocketnautics:deep_space", 11));
    /** DIM_ELSEWHERE: every world the pack doesn't name (the Undergarden among them). */
    private static final int ELSEWHERE = 12;

    private LanternWindow() {
    }

    /** The uniform's value for a window onto {@code far}. */
    static int code(ResourceKey<Level> far) {
        return 1 + WORLDS.getOrDefault(far.location().toString(), ELSEWHERE);
    }

    /** Whether the pack's solid-terrain program reads the uniform. Ask inside the level pass, where Iris swaps it in. */
    static boolean supported() {
        return location(GameRenderer.getRendertypeSolidShader()) >= 0;
    }

    private static int location(@Nullable ShaderInstance shader) {
        return shader == null ? -1 : GL20.glGetUniformLocation(shader.getId(), UNIFORM);
    }

    /**
     * Sets the uniform on {@code shader}'s program. A program keeps the value until it is set again. The program bound
     * before is bound again after, never 0: {@link ShaderInstance#apply} skips its glUseProgram when it thinks its
     * program is still bound, so leaving another one bound would draw the far mesh with the wrong program.
     */
    static void set(@Nullable ShaderInstance shader, int value) {
        int loc = location(shader);
        if (loc < 0) return;
        int bound = GL11.glGetInteger(GL20.GL_CURRENT_PROGRAM);
        GlStateManager._glUseProgram(shader.getId());
        GL20.glUniform1i(loc, value);
        GlStateManager._glUseProgram(bound);
    }
}
