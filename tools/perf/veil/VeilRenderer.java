package foundry.veil.api.client.render;

import foundry.veil.api.client.render.dynamicbuffer.DynamicBufferType;
import foundry.veil.api.client.render.framebuffer.FramebufferManager;
import foundry.veil.api.client.render.light.renderer.LightRenderer;
import net.minecraft.resources.ResourceLocation;

/** Supply the two real managers without the rest of the game or shader reloads. */
public final class VeilRenderer {
    private final FramebufferManager manager;
    private final LightRenderer lights = new LightRenderer();
    public int active, disables, enables;

    public VeilRenderer(FramebufferManager manager) { this.manager = manager; }
    public FramebufferManager getFramebufferManager() { return manager; }
    public LightRenderer getLightRenderer() { return lights; }
    public int getActiveBuffers() { return active; }

    public boolean disableBuffers(ResourceLocation id, DynamicBufferType... types) {
        assert id.getPath().equals("lights");
        disables++;
        int previous = active;
        active &= ~DynamicBufferType.encode(types);
        return previous != active;
    }

    public boolean enableBuffers(ResourceLocation id, DynamicBufferType... types) {
        assert id.getPath().equals("lights");
        enables++;
        int previous = active;
        active |= DynamicBufferType.encode(types);
        return previous != active;
    }
}
