package net.minecraft.client;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.renderer.texture.TextureManager;

/** Isolated window and texture registry, no game or user data. */
public final class Minecraft {
    public static final boolean ON_OSX = System.getProperty("os.name").startsWith("Mac");
    private static final Minecraft SELF = new Minecraft();
    public static RenderTarget main;
    public static TextureManager textures;
    public static Minecraft getInstance() { return SELF; }
    public boolean local;
    public boolean isLocalServer() { return local; }
    public net.minecraft.client.server.IntegratedServer getSingleplayerServer() {
        return new net.minecraft.client.server.IntegratedServer();
    }
    public Window getWindow() { return new Window(main.width, main.height); }
    public RenderTarget getMainRenderTarget() { return main; }
    public TextureManager getTextureManager() { return textures; }
}
