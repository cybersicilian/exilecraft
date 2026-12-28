import com.google.common.collect.ImmutableMap;
import java.lang.reflect.Proxy;
import java.util.*;
import java.nio.file.*;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.locale.Language;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.profiling.*;
import net.minecraft.network.chat.Component;
import com.atsuishio.superbwarfare.client.language.ClientLanguageGetter;

/** Replay the pinned Kotlin listener in fresh JVMs before and after the client mixins. */
public final class CheckFallbackText {
    private static void transform() throws Exception {
        var transformer = OfflineMixin.start("language.json");
        for (String name : List.of("net.minecraft.client.resources.language.ClientLanguage",
                "com.atsuishio.superbwarfare.client.language.ClientLanguageGetter$onResourcePackReload$1",
                "com.cybersicilian.exile_core.mixin.compat.superbwarfare.ClientLanguageAccess")) {
            String resource = name.replace('.', '/') + ".class";
            try (var input = CheckFallbackText.class.getClassLoader().getResourceAsStream(resource)) {
                byte[] raw = input.readAllBytes();
                byte[] applied = transformer.transformClassBytes(name, name, raw);
                if (Arrays.equals(raw, applied)) throw new AssertionError(name);
                var file = Path.of("transformed", resource);
                Files.createDirectories(file.getParent());
                Files.write(file, applied);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        if (args[0].equals("transform")) {
            transform();
            return;
        }
        boolean enabled = Boolean.parseBoolean(args[0]);
        var ctor = ClientLanguage.class.getDeclaredConstructor(Map.class, boolean.class, Map.class);
        ctor.setAccessible(true);
        String key = new String("key"), value = new String("active");
        var primary = new HashMap<>(Map.of(key, value, "override", "other"));
        Language.inject(ctor.newInstance(primary, false, Map.of()));
        var type = Class.forName(ClientLanguageGetter.class.getName() + "$onResourcePackReload$1");
        var make = type.getDeclaredConstructor();
        make.setAccessible(true);
        var listener = make.newInstance();
        var apply = type.getDeclaredMethod("apply", ClientLanguage.class, ResourceManager.class, ProfilerFiller.class);
        apply.setAccessible(true);
        var resources = Proxy.newProxyInstance(type.getClassLoader(), new Class[]{ResourceManager.class},
            (proxy, method, params) -> { throw new AssertionError(); });
        var components = new HashMap<String, Component>();
        var field = ClientLanguage.class.getDeclaredField("componentStorage");
        field.setAccessible(true);
        for (int i = 0; i < 3; i++) {
            var builder = ImmutableMap.<String, String>builder();
            builder.put(new String("key"), new String(value)).put("override", "English" + i);
            if (i == 1) for (int j = 0; j < 6000; j++) builder.put("extra" + j, "value" + j);
            var text = builder.buildOrThrow();
            var input = ctor.newInstance(text, i == 1, components);
            apply.invoke(listener, input, resources, InactiveProfiler.INSTANCE);
            var output = ClientLanguageGetter.getEN_US();
            if (output.isDefaultRightToLeft() != (i == 1) || !output.getLanguageData().equals(text)
                    || field.get(output) != components || (output == input) == enabled
                    || (output.getLanguageData().keySet().iterator().next() == key) != enabled
                    || (output.getLanguageData().get(key) == value) != enabled) throw new AssertionError();
            if (i == 1) {
                boolean dense = enabled && Boolean.getBoolean("exilecraft.compact")
                        && Boolean.getBoolean("exilecraft.experiment.denseFallback");
                if (!output.getOrDefault("extra5999", "bad").equals("value5999")
                        || (output.getLanguageData() instanceof ImmutableMap) == dense) throw new AssertionError();
            }
            primary.put("override", "changed");
            if (!output.getOrDefault("override", "bad").equals("English" + i)) throw new AssertionError();
        }
        System.out.println("Reloads passed sharing=" + enabled);
    }
}
