import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys.PackedGeometry.DeferredBone;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Executors;
import org.joml.Matrix4f;
import software.bernie.geckolib.cache.object.GeoBone;

/** Exercise the actual 4.9.5 class, including first access by renderers that only write. */
public final class CheckBoneMatrices {
    private static final String NAME = "software.bernie.geckolib.cache.object.GeoBone";

    private static void weave() throws Exception {
        var transformer = OfflineMixin.start("bones.json");
        var file = NAME.replace('.', '/') + ".class";
        try (var in = CheckBoneMatrices.class.getClassLoader().getResourceAsStream(file)) {
            byte[] bytes = transformer.transformClassBytes(NAME, NAME, in.readAllBytes());
            var path = Path.of("woven", file);
            Files.createDirectories(path.getParent());
            Files.write(path, bytes);
        }
    }

    private static GeoBone bone() {
        return new GeoBone(null, "test", false, 0d, false, false);
    }

    private static void defer(GeoBone bone) throws Exception {
        ((DeferredBone) bone).exile$deferMatrices();
        for (String name : List.of("modelSpaceMatrix", "worldSpaceMatrix", "localSpaceMatrix")) {
            var field = GeoBone.class.getDeclaredField(name);
            field.setAccessible(true);
            assert field.get(bone) == null;
        }
    }

    static int track(List<GeoBone> bones) {
        int count = 0;
        for (var b : bones) {
            var model = b.getModelSpaceMatrix();
            var local = b.getLocalSpaceMatrix();
            var world = b.getWorldSpaceMatrix();
            assert b.isTrackingMatrices() && model != local && local != world && world != model;
            assert model != null && local != null && world != null;
            count += 1 + track(b.getChildBones());
        }
        return count;
    }

    public static void main(String[] args) throws Exception {
        if (args.length > 0) {
            weave();
            return;
        }
        for (int i = 0; i < 3; i++) {
            var a = bone();
            var b = bone();
            var normal = a.getWorldSpaceNormal();
            defer(a);
            defer(b);
            var input = new Matrix4f().translation(1, 2, 3);
            switch (i) {
                case 0 -> a.setModelSpaceMatrix(input);
                case 1 -> a.setLocalSpaceMatrix(input);
                case 2 -> a.setWorldSpaceMatrix(input);
            }
            assert !a.isTrackingMatrices() && normal == a.getWorldSpaceNormal();
            var result = List.of(a.getModelSpaceMatrix(), a.getLocalSpaceMatrix(), a.getWorldSpaceMatrix());
            var initial = switch (i) {
                case 0 -> b.getModelSpaceMatrix();
                case 1 -> b.getLocalSpaceMatrix();
                default -> b.getWorldSpaceMatrix();
            };
            assert b.isTrackingMatrices() && initial.equals(new Matrix4f());
            assert a.isTrackingMatrices() && result.get(i) != input && result.get(i).equals(input);
            input.identity();
            a.setModelSpaceMatrix(input);
            a.setLocalSpaceMatrix(input);
            a.setWorldSpaceMatrix(input);
            assert result.stream().allMatch(input::equals);
            assert result.get(0) == a.getModelSpaceMatrix() && result.get(1) == a.getLocalSpaceMatrix()
                    && result.get(2) == a.getWorldSpaceMatrix();
        }
        var concurrent = bone();
        defer(concurrent);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var first = pool.submit(concurrent::getWorldSpaceMatrix);
            var second = pool.submit(concurrent::getWorldSpaceMatrix);
            assert first.get() == second.get();
        }
        System.out.println("PASS matrix identity, first reads, first writes, tracking and concurrent initialization");
    }
}
