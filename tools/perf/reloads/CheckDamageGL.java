package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.client.perf.GeneratedTexture;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.FallbackResourceManager;
import org.lwjgl.opengl.GL;
import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.opengl.GL33C.*;

/** Optional hidden-context upload/readback. Only the game's missing texture singleton is stubbed. */
public final class CheckDamageGL {
    public static void main(String[] args) throws Exception {
        if (!CheckDamageGL.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        glfwInitHint(GLFW_COCOA_MENUBAR, GLFW_FALSE);
        if (!glfwInit()) throw new IllegalStateException("No GLFW");
        long window = 0;
        try {
            glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 4);
            glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 1);
            glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_CORE_PROFILE);
            glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_TRUE);
            window = glfwCreateWindow(64, 64, "Damage sheet test", 0, 0);
            if (window == 0) throw new IllegalStateException("No OpenGL 4.1");
            glfwMakeContextCurrent(window);
            GL.createCapabilities();
            RenderSystem.initRenderThread();
            try (var assets = FileSystems.newFileSystem(Path.of(args[0]))) {
                verify(assets.getPath("/"));
            }
        } finally {
            if (window != 0) glfwDestroyWindow(window);
            glfwTerminate();
        }
    }

    static void verify(Path root) throws Exception {
        var resources = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "exile_frontier");
        resources.push(new PathPackResources(new PackLocationInfo("mod/exile_frontier", null, null, Optional.empty()), root));
        var folder = root.resolve("assets/exile_frontier");
        boolean compact = Boolean.getBoolean("exilecraft.compact");
        long bytes = 0, retained = 0;
        int sheets = 0;
        try (var textures = new TextureManager(resources); var files = Files.walk(folder.resolve("textures"))) {
            for (var file : files.filter(p -> p.toString().endsWith("_cracks.png")).toList()) {
                var map = ResourceLocation.fromNamespaceAndPath("exile_frontier", folder.relativize(file).toString());
                try (var src = NativeImage.read(resources.open(map));
                     var copy = new NativeImage(src.getWidth(), src.getHeight(), false)) {
                    for (int k = 1; k <= 8; k++) {
                        var at = CrackSteps.sheet(map, k, resources, textures);
                        var texture = textures.getTexture(at, null);
                        assert compact ? texture instanceof GeneratedTexture : texture instanceof DynamicTexture;
                        texture.bind();
                        int id = texture.getId();
                        copy.downloadTexture(0, false);
                        CheckCrackSteps.compare(src, copy, k);
                        long size = 4L * src.getWidth() * src.getHeight();
                        if (texture instanceof DynamicTexture dynamic && dynamic.getPixels() != null) retained += size;
                        sheets++;
                        bytes += size;
                        CrackSteps.sweep(textures);
                        assert glIsTexture(id);
                        CrackSteps.sweep(textures);
                        assert !glIsTexture(id) && textures.getTexture(at, null) == null;
                        assert glGetError() == GL_NO_ERROR;
                    }
                }
            }
        }
        assert sheets > 0 && retained == (compact ? 0 : bytes);
        System.out.println("PASS GL compact=" + compact + " sheets=" + sheets +
                " total pixel bytes=" + bytes + " CPU pixel bytes across uploads=" + retained);
    }
}
