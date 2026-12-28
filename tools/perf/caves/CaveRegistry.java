import com.mojang.blaze3d.pipeline.RenderTarget;
import java.lang.reflect.Field;
import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.PostChain;
import net.minecraft.resources.ResourceLocation;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;

/** Define the real registration and private effect together, isolated from the game's class loader. */
final class CaveRegistry extends ClassLoader {
    private static final String OWNER = "com.github.alexmodguy.alexscaves.citadel.client.shader.PostEffectRegistry";
    private final Class<?> registry;
    private final Field effects;
    private final Field chain;
    private final Field target;

    CaveRegistry(IMixinTransformer transformer) throws Exception {
        registry = load(OWNER,transformer);
        Class<?> entry = load(OWNER + "$PostEffect",transformer);
        effects = access(registry,"postEffects");
        chain = access(entry,"postChain");
        target = access(entry,"renderTarget");
        for (String name : CheckCaveGL.EFFECTS) {
            registry.getMethod("registerEffect", ResourceLocation.class).invoke(null,id(name));
        }
    }

    private Class<?> load(String name, IMixinTransformer transformer) throws Exception {
        try (var stream = getSystemResourceAsStream(name.replace('.','/') + ".class")) {
            byte[] source = stream.readAllBytes();
            byte[] bytes = transformer == null ? source : transformer.transformClassBytes(name,name,source);
            if (transformer != null) assert !Arrays.equals(source,bytes) : name;
            return defineClass(name,bytes,0,bytes.length);
        }
    }

    private static ResourceLocation id(String name) {
        return ResourceLocation.fromNamespaceAndPath("alexscaves","shaders/post/"+name+".json");
    }

    private static Field access(Class<?> owner, String name) throws Exception {
        var f = owner.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private Object entry(String name) throws Exception {
        return ((Map<?,?>)effects.get(null)).get(id(name));
    }

    PostChain chain(String name) throws Exception { return (PostChain)chain.get(entry(name)); }
    RenderTarget before(String name) throws Exception { return (RenderTarget)target.get(entry(name)); }

    void reload() throws Exception { registry.getMethod("onInitializeOutline").invoke(null); }
    void clear() throws Exception { registry.getMethod("clear").invoke(null); }

    void resize(int w, int h) throws Exception {
        Minecraft.main.resize(w,h,Minecraft.ON_OSX);
        registry.getMethod("resize",int.class,int.class).invoke(null,w,h);
    }

    RenderTarget request(String name) throws Exception {
        return (RenderTarget)registry.getMethod("getRenderTargetFor",ResourceLocation.class).invoke(null,id(name));
    }

    void enable(String name) throws Exception {
        registry.getMethod("renderEffectForNextTick",ResourceLocation.class).invoke(null,id(name));
    }

    void process() throws Exception {
        registry.getMethod("processEffects",RenderTarget.class).invoke(null,Minecraft.main);
    }

    void clearEnabled() throws Exception {
        registry.getMethod("clearAndBindWrite",RenderTarget.class).invoke(null,Minecraft.main);
    }
}
