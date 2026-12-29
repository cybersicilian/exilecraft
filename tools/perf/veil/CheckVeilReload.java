import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.Window;
import com.mojang.serialization.JsonOps;
import foundry.veil.Veil;
import foundry.veil.api.client.render.framebuffer.*;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import static org.lwjgl.opengl.GL32C.*;

final class CheckVeilReload {
    private static FramebufferDefinition read(net.minecraft.resources.ResourceLocation id) throws Exception {
        String path = "/assets/" + id.getNamespace() + "/pinwheel/framebuffers/" + id.getPath() + ".json";
        try (var reader = new InputStreamReader(CheckVeilReload.class.getResourceAsStream(path), StandardCharsets.UTF_8)) {
            var def = FramebufferDefinition.CODEC.parse(JsonOps.INSTANCE, JsonParser.parseReader(reader)).getOrThrow();
            assert !def.autoClear();
            return def;
        }
    }

    static void run(boolean optimized) throws Exception {
        var manager = new FramebufferManager();
        var light = Veil.veilPath("light");
        var post = Veil.veilPath("post");
        var shadow = net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("simulated", "end_sea_shadows");
        var a = read(light);
        var b = read(post);
        var c = read(shadow);
        Minecraft.window = new Window(64, 48);
        manager.setDefinition(light, a);
        manager.setDefinition(post, b);
        var original = manager.getFramebuffer(light);
        manager.resizeFramebuffers(96, 64);
        assert original.getId() == -1;
        var borrowed = manager.removeFramebuffer(post);
        assert borrowed != null;
        manager.setFramebuffer(post, borrowed);
        int external = borrowed.getId();
        manager.free();
        assert glIsFramebuffer(external);
        borrowed.free();
        assert !glIsFramebuffer(external);
        manager.setDefinition(post, b);
        var old = manager.getFramebuffer(post);
        manager.setDefinition(light, a);
        var replacement = manager.removeFramebuffer(light);
        manager.setFramebuffer(post, replacement);
        int owner = replacement.getId();
        manager.free();
        assert glIsFramebuffer(owner);
        replacement.free();
        old.free();
        int width = Boolean.getBoolean("fixture.high") ? 3456 : 1920;
        int height = Boolean.getBoolean("fixture.high") ? 2168 : 1080;
        Minecraft.window = new Window(width,height);
        CheckVeilGL.sample("beforeReload");
        for (int i=0; i<3; i++) {
            manager.setDefinition(light, a);
            manager.setDefinition(post, b);
            manager.setDefinition(shadow, c);
            var third = manager.getFramebuffer(shadow);
            int h = third.getId(), z = third.getColorTextureAttachment(0).getId();
            int shadowDepth = third.getDepthTextureAttachment().getId();
            assert glIsFramebuffer(h) && glIsTexture(z) && glIsTexture(shadowDepth);
            var first = manager.getFramebuffer(light);
            var second = manager.getFramebuffer(post);
            int f = first.getId(), g = second.getId();
            int depth = first.getDepthRenderAttachment().getId();
            int x = first.getColorTextureAttachment(0).getId();
            int y = second.getColorTextureAttachment(0).getId();
            assert glIsFramebuffer(f) && glIsFramebuffer(g) && glIsRenderbuffer(depth);
            assert glIsTexture(x) && glIsTexture(y);
            CheckVeilGL.sample("loaded"+i);
            manager.free();
            assert glIsFramebuffer(f) != optimized && glIsFramebuffer(g) != optimized;
            assert glIsTexture(x) != optimized && glIsTexture(y) != optimized;
            assert glIsRenderbuffer(depth) != optimized;
            assert glIsFramebuffer(h) != optimized && glIsTexture(z) != optimized;
            assert glIsTexture(shadowDepth) != optimized;
            CheckVeilGL.sample("freed"+i);
            manager.free();
        }
        System.out.println("Verified Veil framebuffer ownership optimized=" + optimized);
    }
}
