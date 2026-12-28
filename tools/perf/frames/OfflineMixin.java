import com.llamalad7.mixinextras.MixinExtrasBootstrap;
import java.io.*;
import java.net.URL;
import java.util.*;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.launch.MixinBootstrap;
import org.spongepowered.asm.launch.platform.container.ContainerHandleVirtual;
import org.spongepowered.asm.mixin.MixinEnvironment;
import org.spongepowered.asm.mixin.Mixins;
import org.spongepowered.asm.mixin.transformer.IMixinTransformer;
import org.spongepowered.asm.mixin.transformer.IMixinTransformerFactory;
import org.spongepowered.asm.service.*;

/** Minimal classpath service for an isolated Java 21 Mixin transformation. Never load in a client. */
public final class OfflineMixin extends MixinServiceAbstract implements IClassProvider, IClassBytecodeProvider {
    public String getName() { return "Offline"; }
    public boolean isValid() { return true; }
    public IClassProvider getClassProvider() { return this; }
    public IClassBytecodeProvider getBytecodeProvider() { return this; }
    public ITransformerProvider getTransformerProvider() { return null; }
    public IClassTracker getClassTracker() { return null; }
    public IMixinAuditTrail getAuditTrail() { return null; }
    public Collection<String> getPlatformAgents() { return List.of(); }
    public ContainerHandleVirtual getPrimaryContainer() { return new ContainerHandleVirtual("offline"); }
    public InputStream getResourceAsStream(String name) { return getClass().getClassLoader().getResourceAsStream(name); }
    public URL[] getClassPath() { return new URL[0]; }
    public Class<?> findClass(String name) throws ClassNotFoundException { return findClass(name, false); }
    public Class<?> findClass(String name, boolean init) throws ClassNotFoundException {
        return Class.forName(name, init, getClass().getClassLoader());
    }
    public Class<?> findAgentClass(String name, boolean init) throws ClassNotFoundException { return findClass(name, init); }
    public ClassNode getClassNode(String name) throws IOException, ClassNotFoundException { return getClassNode(name, true); }
    public ClassNode getClassNode(String name, boolean transform) throws IOException, ClassNotFoundException {
        return getClassNode(name, transform, ClassReader.EXPAND_FRAMES);
    }
    public ClassNode getClassNode(String name, boolean transform, int flags) throws IOException, ClassNotFoundException {
        try (var in = getResourceAsStream(name.replace('.', '/') + ".class")) {
            if (in == null) throw new ClassNotFoundException(name);
            var node = new ClassNode();
            new ClassReader(in).accept(node, flags);
            return node;
        }
    }
    public static final class Properties implements IGlobalPropertyService {
        private record Key(String name) implements IPropertyKey {}
        private final Map<IPropertyKey, Object> values = new HashMap<>();
        public IPropertyKey resolveKey(String name) { return new Key(name); }
        @SuppressWarnings("unchecked")
        public <T> T getProperty(IPropertyKey key) { return (T) values.get(key); }
        public void setProperty(IPropertyKey key, Object value) { values.put(key, value); }
        public <T> T getProperty(IPropertyKey key, T fallback) { return values.containsKey(key) ? getProperty(key) : fallback; }
        public String getPropertyString(IPropertyKey key, String fallback) { return getProperty(key, fallback); }
    }
    static IMixinTransformer start(String... configs) throws Exception {
        MixinBootstrap.init();
        var service = (OfflineMixin) MixinService.getService();
        var transformer = service.getInternal(IMixinTransformerFactory.class).createTransformer();
        MixinExtrasBootstrap.init();
        for (var config : configs) Mixins.addConfiguration(config);
        var go = MixinEnvironment.class.getDeclaredMethod("gotoPhase", MixinEnvironment.Phase.class);
        go.setAccessible(true);
        go.invoke(null, MixinEnvironment.Phase.DEFAULT);
        return transformer;
    }
}
