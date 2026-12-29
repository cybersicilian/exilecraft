package net.minecraft.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.server.packs.resources.ResourceManager;

/** No game. Only the framebuffer, file provider and window used by the three post chains. */
public final class Minecraft {
    public static final boolean ON_OSX = System.getProperty("os.name").startsWith("Mac");
    private static final Minecraft SELF = new Minecraft();
    public static RenderTarget main;
    public static ResourceManager resources;
    public static Minecraft getInstance() { return SELF; }
    public static Window window;
    public Window getWindow() { return window != null ? window : new Window(main.width, main.height); }
    public RenderTarget getMainRenderTarget() { return main; }
    public ResourceManager getResourceManager() { return resources; }
    public TextureManager getTextureManager() { return null; }
}
