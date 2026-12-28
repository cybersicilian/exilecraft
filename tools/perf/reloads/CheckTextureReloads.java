import com.cybersicilian.exile_core.client.perf.GuideLayers;
import com.cybersicilian.exile_frontier.client.CheckCrackSteps;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackLocationInfo;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.PathPackResources;
import net.minecraft.server.packs.resources.FallbackResourceManager;
import net.minecraft.server.packs.resources.PreparableReloadListener.PreparationBarrier;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.util.Unit;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;

/** Real pack resolution and a transformed Modonomicon screen, no game launch. */
public final class CheckTextureReloads {
    private static final GuideLayers LISTENER = new GuideLayers();
    private static final String ROOT = "textures/gui/parallax/";
    private static final ResourceLocation FIRST = id("alchemy_array_base.png");
    private static final ResourceLocation SECOND = id("altar_base.png");
    private static final ResourceLocation THIRD = id("dungeons_base.png");

    private static ResourceLocation id(String file) {
        return ResourceLocation.fromNamespaceAndPath("neovitae", ROOT + file);
    }

    private static void weave() throws Exception {
        var transformer = OfflineMixin.start("layers.json");
        String name = "com.klikli_dev.modonomicon.client.gui.book.node.BookCategoryNodeScreen";
        var node = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(name.replace('.', '/') + ".class")) {
            new ClassReader(transformer.transformClassBytes(name, name, in.readAllBytes())).accept(node, 0);
        }
        int calls = 0, hooks = 0;
        for (var m : node.methods) {
            for (var op : m.instructions) {
                if (!(op instanceof MethodInsnNode call)) continue;
                if (m.name.equals("renderBackgroundParallaxLayer") && call.name.contains("exile$guideLayer")) calls++;
                if (call.owner.endsWith("/GuideLayers") && call.name.equals("resolve")) hooks++;
            }
        }
        assert calls == 2 && hooks == 1 : calls + " redirects and " + hooks + " handlers";
        String logo = "net.minecraft.client.gui.components.LogoRenderer";
        var renderer = new ClassNode();
        try (var in = ClassLoader.getSystemResourceAsStream(logo.replace('.', '/') + ".class")) {
            new ClassReader(transformer.transformClassBytes(logo, logo, in.readAllBytes())).accept(renderer, 0);
        }
        int injected = 0;
        for (var method : renderer.methods) {
            if (!method.name.equals("renderLogo")) continue;
            for (var op : method.instructions)
                if (op instanceof MethodInsnNode call && call.name.contains("exile$drawLogo")) injected++;
        }
        assert injected == 1 : "Expected one static title hook";
        System.out.println("PASS static title hook in LogoRenderer");
    }

    private static CompletableFuture<Void> reload(ResourceManager resources, CompletableFuture<Void> ready) {
        return LISTENER.reload(new PreparationBarrier() {
            public <T> CompletableFuture<T> wait(T value) { return ready.thenApply(ignored -> value); }
        }, resources, null, null, Runnable::run, Runnable::run);
    }

    private static void load(ResourceManager resources) {
        reload(resources, CompletableFuture.completedFuture(null)).join();
    }

    private static void guide(Path root) throws Exception {
        var bundled = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "neovitae");
        var mod = new PathPackResources(new PackLocationInfo("mod/neovitae", null, null, Optional.empty()), root);
        bundled.push(mod);
        load(bundled);
        var targets = new HashSet<ResourceLocation>();
        int count = 0;
        for (String chapter : new String[]{"alchemy_array", "altar", "dungeons", "rituals", "spiritus", "tabula_vitae", "utility"}) {
            for (String suffix : new String[]{"_base.png", "_layer_1.png", "_layer_2.png"}) {
                var path = id(chapter + suffix);
                var target = GuideLayers.resolve(path);
                assert target.equals(GuideLayers.resolve(target));
                try (var a = bundled.open(path); var b = bundled.open(target)) {
                    assert Arrays.equals(a.readAllBytes(), b.readAllBytes());
                }
                targets.add(target);
                count++;
            }
        }
        if (!Boolean.parseBoolean(System.getProperty("exilecraft.optimize.guideLayers", "true"))) {
            assert count == 21 && targets.size() == 21;
            System.out.println("PASS independent guide layers");
            return;
        }
        assert count == 21 && targets.size() == 3;
        var custom = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "neovitae");
        custom.push(mod);
        Path pack = Path.of("pack-" + Boolean.getBoolean("exilecraft.compact"));
        Path folder = Files.createDirectories(pack.resolve("assets/neovitae/" + ROOT));
        var override = new PathPackResources(new PackLocationInfo("file/override", null, null, Optional.empty()), pack);
        custom.push(override);
        Path source = root.resolve("assets/neovitae/" + ROOT);
        // Replace the original representative. A former follower now leads the remaining group.
        Files.copy(source.resolve("altar_layer_2.png"), folder.resolve("alchemy_array_base.png"));
        // A future bundled release with modified artwork must also retain those different bytes.
        var changed = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "neovitae");
        changed.push(mod);
        changed.push(new PathPackResources(new PackLocationInfo("mod/neovitae", null, null, Optional.empty()), pack));
        load(changed);
        assert GuideLayers.resolve(SECOND).equals(SECOND);
        load(custom);
        assert GuideLayers.resolve(FIRST).equals(FIRST);
        assert GuideLayers.resolve(THIRD).equals(SECOND);
        Files.delete(folder.resolve("alchemy_array_base.png"));
        // Even an identical replacement belongs to the custom pack. A sidecar alone is enough too.
        Files.copy(source.resolve("altar_base.png"), folder.resolve("altar_base.png"));
        Files.writeString(folder.resolve("dungeons_base.png.mcmeta"), "{\"texture\":{\"blur\":true}}");
        load(custom);
        assert GuideLayers.resolve(SECOND).equals(SECOND);
        assert GuideLayers.resolve(THIRD).equals(THIRD);
        assert GuideLayers.resolve(id("utility_base.png")).equals(FIRST);
        Files.writeString(folder.resolve("dungeons_base.png.mcmeta"), "{!");
        load(custom);
        assert GuideLayers.resolve(THIRD).equals(THIRD);
        Files.delete(folder.resolve("dungeons_base.png.mcmeta"));
        var filtered = new FallbackResourceManager(PackType.CLIENT_RESOURCES, "neovitae");
        filtered.push(mod);
        filtered.pushFilterOnly("hide", FIRST::equals);
        load(filtered);
        assert !GuideLayers.resolve(id("utility_base.png")).equals(FIRST);

        var slow = new CompletableFuture<Void>();
        var pending = reload(bundled, slow);
        assert GuideLayers.resolve(SECOND).equals(SECOND);
        load(custom);
        slow.complete(null);
        pending.join();
        assert GuideLayers.resolve(SECOND).equals(SECOND);
        load(bundled);
        assert GuideLayers.resolve(SECOND).equals(FIRST);
        try {
            reload(custom, CompletableFuture.failedFuture(new IllegalStateException("test"))).join();
            throw new AssertionError("Expected failed barrier");
        } catch (CompletionException expected) {
            assert GuideLayers.resolve(SECOND).equals(SECOND);
        }
        try (var manager = new ReloadableResourceManager(PackType.CLIENT_RESOURCES)) {
            var register = GuideLayers.class.getDeclaredMethod("register", RegisterClientReloadListenersEvent.class);
            register.setAccessible(true);
            register.invoke(null, new RegisterClientReloadListenersEvent(manager));
            for (int i = 0; i < 20; i++) {
                boolean stock = i % 2 == 0;
                manager.createReload(Runnable::run, Runnable::run, CompletableFuture.completedFuture(Unit.INSTANCE),
                        stock ? List.of(mod) : List.of(mod, override)).done().get(10, java.util.concurrent.TimeUnit.SECONDS);
                assert GuideLayers.resolve(SECOND).equals(stock ? FIRST : SECOND);
            }
        }
        System.out.println("PASS guide: two transformed reads, 21 -> 3, overrides, metadata, filters, failed and overlapping reloads");
    }

    public static void main(String[] args) throws Exception {
        if (!CheckTextureReloads.class.desiredAssertionStatus()) throw new IllegalStateException("Use -ea");
        System.out.println("compact=" + Boolean.getBoolean("exilecraft.compact"));
        weave();
        try (var assets = FileSystems.newFileSystem(Path.of(args[0]))) {
            guide(assets.getPath("/"));
        }
        try (var assets = FileSystems.newFileSystem(Path.of(args[1]))) {
            CheckCrackSteps.check(assets.getPath("/"));
        }
    }
}
