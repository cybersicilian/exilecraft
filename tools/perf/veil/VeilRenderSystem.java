package foundry.veil.api.client.render;

import java.util.concurrent.Executor;
import static org.lwjgl.opengl.GL32C.*;

/** No game renderer. Use the real GL context's limits and the legacy backend. */
public final class VeilRenderSystem {
    public static VeilRenderer renderer;
    public static VeilRenderer renderer() { return renderer; }
    public static boolean drawLights(net.minecraft.util.profiling.ProfilerFiller profiler, CullFrustum frustum) {
        throw new AssertionError("WeaveVeil must supply the installed method");
    }
    public static void bindVertexArray(int id) { glBindVertexArray(id); }
    public static boolean pipelineStatisticsQuerySupported() { return false; }
    public static boolean directStateAccessSupported() { return false; }
    public static int maxFramebufferWidth() { return glGetInteger(GL_MAX_TEXTURE_SIZE); }
    public static int maxFramebufferHeight() { return maxFramebufferWidth(); }
    public static int maxColorAttachments() { return glGetInteger(GL_MAX_COLOR_ATTACHMENTS); }
    public static int maxSamples() { return glGetInteger(GL_MAX_SAMPLES); }
    public static boolean textureAnisotropySupported() { return false; }
    public static float maxTextureAnisotropy() { return 1; }
    public static boolean textureCubeMapSeamlessSupported() { return false; }
    public static Executor renderThreadExecutor() { return Runnable::run; }
    public static int createTextures(int target) { return glGenTextures(); }
}
